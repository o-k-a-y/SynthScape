package com.synthscape.notes;

import com.synthscape.midi.Midi;

/**
 * Counts who is holding each key, as scales can put several of a song's notes on one. It sounds until the
 * last of them lets go.
 */
class SoundingNotes
{
	private final NoteSink sink;
	private final int[][] holders = new int[Midi.CHANNELS][Midi.KEYS];

	SoundingNotes(NoteSink sink)
	{
		this.sink = sink;
	}

	void start(int channel, int key, int velocity)
	{
		holders[channel][key]++;
		sink.noteOn(channel, key, velocity);
	}

	void stop(int channel, int key)
	{
		if (--holders[channel][key] == 0)
		{
			sink.noteOff(channel, key);
		}
	}

	void releaseChannel(int channel)
	{
		sink.releaseChannel(channel);
	}
}
