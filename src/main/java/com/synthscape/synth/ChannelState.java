package com.synthscape.synth;

import com.synthscape.midi.Midi;

/**
 * What a song has set on one channel.
 */
class ChannelState
{
	private static final float DEFAULT_VOLUME = 100f / Midi.MAX_VALUE;
	private static final int CENTER_PAN = 64;
	private static final int CENTER_BEND = 8192;
	private static final float BEND_SEMITONES = 2;

	int program;
	float pan;
	float bend;
	float modulation;
	boolean pedal;
	private float volume;
	private float expression;

	ChannelState()
	{
		reset();
	}

	void reset()
	{
		program = 0;
		volume = DEFAULT_VOLUME;
		pan = 0;
		resetControllers();
	}

	void resetControllers()
	{
		expression = 1;
		bend = 0;
		modulation = 0;
		pedal = false;
	}

	void setVolume(int value)
	{
		volume = (float) value / Midi.MAX_VALUE;
	}

	void setExpression(int value)
	{
		expression = (float) value / Midi.MAX_VALUE;
	}

	void setModulation(int value)
	{
		modulation = (float) value / Midi.MAX_VALUE;
	}

	void setPan(int value)
	{
		pan = Math.max(-1, (value - CENTER_PAN) / (float) (Midi.MAX_VALUE - CENTER_PAN));
	}

	void setBend(int value)
	{
		bend = (value - CENTER_BEND) * BEND_SEMITONES / CENTER_BEND;
	}

	float loudness()
	{
		return volume * volume * expression * expression;
	}
}
