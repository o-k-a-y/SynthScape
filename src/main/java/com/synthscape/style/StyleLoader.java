package com.synthscape.style;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.synthscape.midi.Midi;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import javax.inject.Inject;

/**
 * Reads styles and checks them, so that a mistake is reported here rather than heard, or thrown, later.
 */
public class StyleLoader
{
	private final Gson gson;

	@Inject
	public StyleLoader(Gson gson)
	{
		this.gson = gson;
	}

	/**
	 * @param id the name of a JSON file beside this class, such as "synthwave"
	 */
	public Style loadBuiltIn(String id) throws IOException, InvalidStyleException
	{
		InputStream in = StyleLoader.class.getResourceAsStream(id + ".json");
		if (in == null)
		{
			throw new InvalidStyleException("There is no style called " + id);
		}
		try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			return load(reader);
		}
	}

	public Style load(Reader reader) throws InvalidStyleException
	{
		StyleFile file;
		try
		{
			file = gson.fromJson(reader, StyleFile.class);
		}
		catch (JsonParseException e)
		{
			throw new InvalidStyleException("Not valid JSON: " + e.getMessage(), e);
		}
		if (file == null)
		{
			throw new InvalidStyleException("The style is empty");
		}
		require(file.name, "name");
		require(file.defaults, "defaults");
		require(file.defaults.getWave(), "defaults.wave (or it isn't a known wave)");
		require(file.programs, "programs");
		require(file.instruments, "instruments");
		require(file.drumKeys, "drumKeys");
		require(file.drums, "drums");
		checkEffects(file.effects);
		for (Map.Entry<String, Instrument> entry : file.instruments.entrySet())
		{
			check(entry.getKey(), entry.getValue());
		}
		for (Map.Entry<String, Drum> entry : file.drums.entrySet())
		{
			check(entry.getKey(), entry.getValue());
		}
		return new Style(file.name, file.defaults, file.effects, instruments(file), drums(file));
	}

	private static Instrument[] instruments(StyleFile file) throws InvalidStyleException
	{
		Instrument[] byProgram = new Instrument[Midi.PROGRAMS];
		for (StyleFile.ProgramRange range : file.programs)
		{
			Instrument instrument = find(file.instruments, range.instrument, "instrument");
			for (int program = range.from; program <= range.to; program++)
			{
				inRange(program, Midi.PROGRAMS, "program");
				byProgram[program] = instrument;
			}
		}
		int gap = Arrays.asList(byProgram).indexOf(null);
		if (gap >= 0)
		{
			throw new InvalidStyleException("Nothing in programs covers program " + gap);
		}
		return byProgram;
	}

	private static Drum[] drums(StyleFile file) throws InvalidStyleException
	{
		Drum[] byKey = new Drum[Midi.KEYS];
		Arrays.fill(byKey, find(file.drums, file.otherDrums, "drum"));
		for (StyleFile.DrumKeys entry : file.drumKeys)
		{
			Drum drum = find(file.drums, entry.drum, "drum");
			require(entry.keys, "drumKeys.keys");
			for (int key : entry.keys)
			{
				inRange(key, Midi.KEYS, "drum key");
				byKey[key] = drum;
			}
		}
		return byKey;
	}

	private static void check(String name, Instrument instrument) throws InvalidStyleException
	{
		require(instrument, name);
		require(instrument.getWave(), name + ".wave (or it isn't a known wave)");
		if (instrument.getWave() == Wave.MIXED)
		{
			throw new InvalidStyleException(name + ".wave can't be MIXED, which means using the instrument's own");
		}
		positive(instrument.getAttack(), name + ".attack");
		positive(instrument.getDecay(), name + ".decay");
		positive(instrument.getRelease(), name + ".release");
		positive(instrument.getCutoffHz(), name + ".cutoffHz");
		positive(instrument.getGain(), name + ".gain");
		fraction(instrument.getSustain(), name + ".sustain");
		fraction(instrument.getResonance(), name + ".resonance");
	}

	private static void check(String name, Drum drum) throws InvalidStyleException
	{
		require(drum, name);
		positive(drum.getToneSeconds(), name + ".toneSeconds");
		positive(drum.getNoiseSeconds(), name + ".noiseSeconds");
		positive(drum.getSweepSeconds(), name + ".sweepSeconds");
		positive(drum.getFromHz(), name + ".fromHz");
		positive(drum.getToHz(), name + ".toHz");
		fraction(drum.getNoiseHighpass(), name + ".noiseHighpass");
	}

	private static void checkEffects(EffectSettings effects) throws InvalidStyleException
	{
		require(effects, "effects");
		require(effects.getChorus(), "effects.chorus");
		require(effects.getEcho(), "effects.echo");
		require(effects.getReverb(), "effects.reverb");
		require(effects.getLimiter(), "effects.limiter");
		positive(effects.getOutputGain(), "effects.outputGain");
		positive(effects.getEcho().getBeats(), "effects.echo.beats");
		positive(effects.getLimiter().getCeiling(), "effects.limiter.ceiling");
		fraction(effects.getLimiter().getCeiling(), "effects.limiter.ceiling");
		// At 1 or above these would grow louder forever
		below1(effects.getEcho().getMaxFeedback(), "effects.echo.maxFeedback");
		below1(effects.getEcho().getMinFeedback(), "effects.echo.minFeedback");
		below1(effects.getReverb().getMaxRoom(), "effects.reverb.maxRoom");
		below1(effects.getReverb().getMinRoom(), "effects.reverb.minRoom");
	}

	private static <T> T find(Map<String, T> all, String name, String kind) throws InvalidStyleException
	{
		T found = name == null ? null : all.get(name);
		if (found == null)
		{
			throw new InvalidStyleException("There is no " + kind + " called " + name);
		}
		return found;
	}

	private static void require(Object value, String name) throws InvalidStyleException
	{
		if (value == null)
		{
			throw new InvalidStyleException("Missing: " + name);
		}
	}

	private static void positive(float value, String name) throws InvalidStyleException
	{
		if (!(value > 0))
		{
			throw new InvalidStyleException(name + " is missing or isn't above 0");
		}
	}

	private static void fraction(float value, String name) throws InvalidStyleException
	{
		if (!(value >= 0 && value <= 1))
		{
			throw new InvalidStyleException(name + " has to be from 0 to 1");
		}
	}

	private static void below1(float value, String name) throws InvalidStyleException
	{
		if (!(value >= 0 && value < 1))
		{
			throw new InvalidStyleException(name + " has to be at least 0 and below 1");
		}
	}

	private static void inRange(int value, int size, String name) throws InvalidStyleException
	{
		if (value < 0 || value >= size)
		{
			throw new InvalidStyleException("There is no " + name + " " + value);
		}
	}
}
