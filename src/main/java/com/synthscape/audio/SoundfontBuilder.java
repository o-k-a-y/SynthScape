package com.synthscape.audio;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Assembles a SoundFont 2 file in memory from generated samples, for {@code MidiSystem.getSoundbank}. Each
 * preset has one instrument of its own.
 */
class SoundfontBuilder
{
	static final int DRUM_BANK = 128;

	// SF2 generator numbers
	private static final int ATTACK = 34;
	private static final int DECAY = 36;
	private static final int SUSTAIN = 37;
	private static final int RELEASE = 38;
	private static final int INSTRUMENT = 41;
	private static final int KEY_RANGE = 43;
	private static final int ATTENUATION = 48;
	private static final int SAMPLE_ID = 53;
	private static final int SAMPLE_MODES = 54;
	private static final int SCALE_TUNING = 56;
	private static final int ROOT_KEY = 58;

	// Silence the format requires after each sample, and points it requires around a loop
	private static final int SAMPLE_GAP = 46;
	private static final int LOOP_MARGIN = 8;

	private final Chunk samples = new Chunk();
	private final Chunk sampleHeaders = new Chunk();
	private final Chunk presets = new Chunk();
	private final Chunk presetBags = new Chunk();
	private final Chunk presetGens = new Chunk();
	private final Chunk instruments = new Chunk();
	private final Chunk instrumentBags = new Chunk();
	private final Chunk instrumentGens = new Chunk();
	private final List<Boolean> looped = new ArrayList<>();
	private int instrumentCount;

	/**
	 * @param wave a whole number of cycles, -1 to 1
	 * @param rate the sample rate at which the wave sounds at its root key's pitch
	 * @return the sample's id
	 */
	int addLoop(float[] wave, int rate, int rootKey)
	{
		float[] data = new float[wave.length + 2 * LOOP_MARGIN];
		for (int i = 0; i < data.length; i++)
		{
			data[i] = wave[Math.floorMod(i - LOOP_MARGIN, wave.length)];
		}
		return addSample(data, LOOP_MARGIN, LOOP_MARGIN + wave.length, rate, rootKey, true);
	}

	/**
	 * @return the id of a sample that plays once
	 */
	int addOneShot(float[] wave, int rate)
	{
		return addSample(wave, 0, wave.length, rate, 60, false);
	}

	private int addSample(float[] data, int loopStart, int loopEnd, int rate, int rootKey, boolean loop)
	{
		int start = samples.size() / 2;
		for (float value : data)
		{
			samples.word(Math.round(Math.max(-1, Math.min(1, value)) * 32767));
		}
		for (int i = 0; i < SAMPLE_GAP; i++)
		{
			samples.word(0);
		}
		int id = looped.size();
		looped.add(loop);
		sampleHeader("s" + id, start, start + data.length, start + loopStart, start + loopEnd, rate, rootKey, 1);
		return id;
	}

	void addPreset(int bank, int program, List<Zone> zones)
	{
		String name = "p" + bank + "." + program;
		presetHeader(name, program, bank);
		presetBags.word(presetGens.size() / 4).word(0);
		generator(presetGens, INSTRUMENT, instrumentCount++);

		instruments.name(name).word(instrumentBags.size() / 4);
		for (Zone zone : zones)
		{
			instrumentBags.word(instrumentGens.size() / 4).word(0);
			// The key range has to come first and the sample last
			generator(instrumentGens, KEY_RANGE, zone.lowKey | zone.highKey << 8);
			generator(instrumentGens, ATTENUATION, zone.attenuation);
			generator(instrumentGens, ATTACK, timecents(zone.attack));
			generator(instrumentGens, DECAY, timecents(zone.decay));
			generator(instrumentGens, SUSTAIN, zone.sustainDrop);
			generator(instrumentGens, RELEASE, timecents(zone.release));
			generator(instrumentGens, SAMPLE_MODES, looped.get(zone.sample) ? 1 : 0);
			if (!looped.get(zone.sample))
			{
				// Drum keys choose a sound rather than a pitch
				generator(instrumentGens, SCALE_TUNING, 0);
				generator(instrumentGens, ROOT_KEY, 60);
			}
			generator(instrumentGens, SAMPLE_ID, zone.sample);
		}
	}

	/**
	 * Call once, when everything has been added.
	 */
	byte[] build()
	{
		// Each list ends with a terminator record
		presetHeader("EOP", 0, 0);
		presetBags.word(presetGens.size() / 4).word(0);
		generator(presetGens, 0, 0);
		instruments.name("EOI").word(instrumentBags.size() / 4);
		instrumentBags.word(instrumentGens.size() / 4).word(0);
		generator(instrumentGens, 0, 0);
		sampleHeader("EOS", 0, 0, 0, 0, 0, 0, 0);

		Chunk info = new Chunk().tag("INFO")
			.chunk("ifil", new Chunk().word(2).word(1))
			.chunk("isng", new Chunk().tag("EMU8").tag("000\0").word(0))
			.chunk("INAM", new Chunk().tag("SynthScape").word(0));
		Chunk data = new Chunk().tag("sdta").chunk("smpl", samples);
		Chunk hydra = new Chunk().tag("pdta")
			.chunk("phdr", presets)
			.chunk("pbag", presetBags)
			.chunk("pmod", new Chunk().zeros(10))
			.chunk("pgen", presetGens)
			.chunk("inst", instruments)
			.chunk("ibag", instrumentBags)
			.chunk("imod", new Chunk().zeros(10))
			.chunk("igen", instrumentGens)
			.chunk("shdr", sampleHeaders);
		Chunk body = new Chunk().tag("sfbk").chunk("LIST", info).chunk("LIST", data).chunk("LIST", hydra);
		return new Chunk().chunk("RIFF", body).toBytes();
	}

	private void presetHeader(String name, int program, int bank)
	{
		presets.name(name).word(program).word(bank).word(presetBags.size() / 4).zeros(12);
	}

	private void sampleHeader(String name, int start, int end, int loopStart, int loopEnd, int rate, int key, int type)
	{
		sampleHeaders.name(name).dword(start).dword(end).dword(loopStart).dword(loopEnd).dword(rate)
			.word(key).word(0).word(type);
	}

	private static void generator(Chunk chunk, int type, int value)
	{
		chunk.word(type).word(value);
	}

	private static int timecents(double seconds)
	{
		return (int) Math.round(1200 * Math.log(Math.max(0.001, seconds)) / Math.log(2));
	}

	/**
	 * How one range of keys sounds. Times are in seconds; attenuation and sustain drop in tenths of a dB.
	 */
	static class Zone
	{
		final int lowKey;
		final int highKey;
		final int sample;
		final int attenuation;
		final double attack;
		final double decay;
		final int sustainDrop;
		final double release;

		Zone(int lowKey, int highKey, int sample, int attenuation, double attack, double decay, int sustainDrop,
			double release)
		{
			this.lowKey = lowKey;
			this.highKey = highKey;
			this.sample = sample;
			this.attenuation = attenuation;
			this.attack = attack;
			this.decay = decay;
			this.sustainDrop = sustainDrop;
			this.release = release;
		}
	}

	/**
	 * A little-endian byte buffer.
	 */
	private static class Chunk
	{
		private final ByteArrayOutputStream out = new ByteArrayOutputStream();

		int size()
		{
			return out.size();
		}

		byte[] toBytes()
		{
			return out.toByteArray();
		}

		Chunk word(int value)
		{
			out.write(value);
			out.write(value >> 8);
			return this;
		}

		Chunk dword(int value)
		{
			return word(value).word(value >> 16);
		}

		Chunk zeros(int count)
		{
			for (int i = 0; i < count; i++)
			{
				out.write(0);
			}
			return this;
		}

		Chunk tag(String text)
		{
			byte[] bytes = text.getBytes(StandardCharsets.US_ASCII);
			out.write(bytes, 0, bytes.length);
			return this;
		}

		Chunk name(String text)
		{
			return tag(text).zeros(20 - text.length());
		}

		Chunk chunk(String tag, Chunk content)
		{
			tag(tag).dword(content.size());
			byte[] bytes = content.toBytes();
			out.write(bytes, 0, bytes.length);
			return this;
		}
	}
}
