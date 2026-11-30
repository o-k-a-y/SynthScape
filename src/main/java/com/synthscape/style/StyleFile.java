package com.synthscape.style;

import java.util.List;
import java.util.Map;

/**
 * The shape of a style's JSON.
 */
class StyleFile
{
	String name;
	SoundSettings defaults;
	/** Where they overlap, the later one wins. */
	List<ProgramRange> programs;
	Map<String, Instrument> instruments;
	List<DrumKeys> drumKeys;
	/** The drum for keys that aren't listed. */
	String otherDrums;
	Map<String, Drum> drums;
	EffectSettings effects;

	static class ProgramRange
	{
		int from;
		int to;
		String instrument;
	}

	static class DrumKeys
	{
		List<Integer> keys;
		String drum;
	}
}
