package com.synthscape.song;

import com.synthscape.midi.Midi;

/**
 * Adds up how long each of the twelve pitch classes sounds.
 */
class PitchHistogram
{
	private final double[] seconds = new double[Midi.KEYS_PER_OCTAVE];
	private final double[][] started = new double[Midi.CHANNELS][Midi.KEYS];

	void note(int channel, int key, boolean on, double now)
	{
		if (!on)
		{
			seconds[key % seconds.length] += now - started[channel][key];
		}
		started[channel][key] = now;
	}

	double[] seconds()
	{
		return seconds;
	}
}
