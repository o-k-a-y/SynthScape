package com.synthscape.notes;

import com.synthscape.midi.Midi;
import java.util.Arrays;

/**
 * Reshapes a song's notes on their way to the synth. Remembers what every sounding note became, so that it's
 * always that note which ends, whatever the settings have changed to since. Only for the render thread, and
 * doesn't allocate once built.
 */
public class NoteEditor
{
	// What became of a source note, when it isn't a key
	private static final int NONE = -1;
	private static final int SILENT = -2;
	private static final int ARPED = -3;

	private final SoundingNotes sounding;
	private final PitchShaper pitches = new PitchShaper();
	private final int[][] became = new int[Midi.CHANNELS][Midi.KEYS];
	private final Arpeggio[] arpeggios = new Arpeggio[Midi.CHANNELS];

	private NoteSettings settings = NoteSettings.ORIGINAL;
	private int root;

	public NoteEditor(NoteSink sink)
	{
		sounding = new SoundingNotes(sink);
		for (int channel = 0; channel < Midi.CHANNELS; channel++)
		{
			Arrays.fill(became[channel], NONE);
			arpeggios[channel] = new Arpeggio(sounding, channel);
		}
	}

	/**
	 * Pitch changes reach new notes only. Muting takes effect at once.
	 */
	public void apply(NoteSettings newSettings, int newRoot)
	{
		root = newRoot;
		if (newSettings == settings)
		{
			return;
		}
		NoteSettings old = settings;
		settings = newSettings;
		for (int channel = 0; channel < Midi.CHANNELS; channel++)
		{
			if (settings.isMuted(channel) && !old.isMuted(channel))
			{
				mute(channel);
			}
			if (settings.getArp() == ArpMode.OFF)
			{
				arpeggios[channel].clear();
			}
		}
	}

	public void noteOn(int channel, int key, int velocity)
	{
		if (became[channel][key] != NONE)
		{
			noteOff(channel, key);
		}
		if (settings.isMuted(channel))
		{
			became[channel][key] = SILENT;
			return;
		}
		int target = pitches.shape(channel, key, settings, root);
		if (channel != Midi.DRUM_CHANNEL && settings.getArp() != ArpMode.OFF)
		{
			became[channel][key] = ARPED;
			arpeggios[channel].add(key, target, velocity);
			return;
		}
		became[channel][key] = target;
		sounding.start(channel, target, velocity);
	}

	public void noteOff(int channel, int key)
	{
		int target = became[channel][key];
		became[channel][key] = NONE;
		if (target == ARPED)
		{
			arpeggios[channel].remove(key);
		}
		else if (target >= 0)
		{
			sounding.stop(channel, target);
		}
	}

	public void allNotesOff(int channel)
	{
		for (int key = 0; key < Midi.KEYS; key++)
		{
			noteOff(channel, key);
		}
	}

	public void reset()
	{
		for (int channel = 0; channel < Midi.CHANNELS; channel++)
		{
			allNotesOff(channel);
		}
	}

	/**
	 * Moves the arpeggios on.
	 *
	 * @param seconds how much time has passed
	 * @param beat the length of a beat in the same time
	 */
	public void advance(double seconds, double beat)
	{
		if (settings.getArp() == ArpMode.OFF)
		{
			return;
		}
		double step = Math.max(0.01, beat / settings.getArp().getStepsPerBeat());
		for (Arpeggio arpeggio : arpeggios)
		{
			arpeggio.advance(seconds, step);
		}
	}

	private void mute(int channel)
	{
		arpeggios[channel].clear();
		for (int key = 0; key < Midi.KEYS; key++)
		{
			if (became[channel][key] != NONE)
			{
				noteOff(channel, key);
				became[channel][key] = SILENT;
			}
		}
		sounding.releaseChannel(channel);
	}
}
