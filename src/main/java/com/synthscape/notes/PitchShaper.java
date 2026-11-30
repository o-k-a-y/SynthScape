package com.synthscape.notes;

import com.synthscape.midi.Midi;

/**
 * Decides which key a note is played on.
 */
class PitchShaper
{
	int shape(int channel, int key, NoteSettings settings, int root)
	{
		// Drum keys choose a drum rather than a pitch
		return channel == Midi.DRUM_CHANNEL ? key
			: fold(settings.getScale().apply(key, root) + settings.getTranspose());
	}

	// Out of range notes come back in by octaves, which keeps them in tune
	private static int fold(int key)
	{
		while (key < 0)
		{
			key += Midi.KEYS_PER_OCTAVE;
		}
		while (key >= Midi.KEYS)
		{
			key -= Midi.KEYS_PER_OCTAVE;
		}
		return key;
	}
}
