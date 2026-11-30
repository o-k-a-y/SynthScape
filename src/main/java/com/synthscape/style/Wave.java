package com.synthscape.style;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum Wave
{
	/**
	 * Each instrument family uses its own.
	 */
	MIXED("Mixed", 1),
	SAW("Saw", 1),
	SQUARE("Square", 0.75f),
	PULSE("Pulse", 0.75f),
	TRIANGLE("Triangle", 1.25f),
	SINE("Sine", 1.25f);

	private final String displayName;
	/**
	 * Evens out how loud the waves seem.
	 */
	@Getter
	private final float gain;

	@Override
	public String toString()
	{
		return displayName;
	}
}
