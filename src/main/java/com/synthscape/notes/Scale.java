package com.synthscape.notes;

import com.synthscape.midi.Midi;
import lombok.Getter;

public enum Scale
{
	ORIGINAL("Original", true, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
	MAJOR("Major", true, 0, 2, 4, 5, 7, 9, 11),
	MINOR("Minor", false, 0, 2, 3, 5, 7, 8, 10),
	HARMONIC_MINOR("Harmonic minor", false, 0, 2, 3, 5, 7, 8, 11),
	DORIAN("Dorian", false, 0, 2, 3, 5, 7, 9, 10),
	PHRYGIAN("Phrygian", false, 0, 1, 3, 5, 7, 8, 10),
	PENTATONIC("Minor pentatonic", false, 0, 3, 5, 7, 10),
	WHOLE_TONE("Whole tone", true, 0, 2, 4, 6, 8, 10);

	@Getter
	private final String displayName;
	// How far to move each pitch class, counted from the root, to land on the scale
	private final int[] shift = new int[Midi.KEYS_PER_OCTAVE];

	Scale(String displayName, boolean tiesUp, int... degrees)
	{
		this.displayName = displayName;
		for (int pitch = 0; pitch < Midi.KEYS_PER_OCTAVE; pitch++)
		{
			int best = 99;
			for (int degree : degrees)
			{
				for (int octave = -12; octave <= 12; octave += 12)
				{
					int move = degree + octave - pitch;
					// A note midway goes up in bright scales and down in dark ones, so that a major third
					// becomes a minor one and the other way round
					if (Math.abs(move) < Math.abs(best)
						|| Math.abs(move) == Math.abs(best) && move > best == tiesUp)
					{
						best = move;
					}
				}
			}
			shift[pitch] = best;
		}
	}

	int apply(int key, int root)
	{
		return key + shift[Math.floorMod(key - root, Midi.KEYS_PER_OCTAVE)];
	}

	@Override
	public String toString()
	{
		return displayName;
	}
}
