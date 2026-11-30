package com.synthscape.midi;

import lombok.experimental.UtilityClass;

/**
 * The parts of the MIDI standard that more than one class needs.
 */
@UtilityClass
public class Midi
{
	public final int CHANNELS = 16;
	public final int KEYS = 128;
	public final int PROGRAMS = 128;
	public final int MAX_VALUE = 127;
	public final int DRUM_CHANNEL = 9;
	public final int KEYS_PER_OCTAVE = 12;

	public final int CC_MODULATION = 1;
	public final int CC_VOLUME = 7;
	public final int CC_PAN = 10;
	public final int CC_EXPRESSION = 11;
	public final int CC_PEDAL = 64;
	public final int CC_ALL_SOUND_OFF = 120;
	public final int CC_RESET_CONTROLLERS = 121;
	public final int CC_ALL_NOTES_OFF = 123;

	public final int META_TEMPO = 0x51;

	public float frequency(float key)
	{
		return 440 * (float) Math.pow(2, (key - 69) / KEYS_PER_OCTAVE);
	}
}
