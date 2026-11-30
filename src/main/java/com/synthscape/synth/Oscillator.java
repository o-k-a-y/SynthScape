package com.synthscape.synth;

import com.synthscape.style.Wave;

/**
 * Makes one wave, with its jumps rounded off (PolyBLEP) so that they alias less.
 */
class Oscillator
{
	// Beyond this a wave can't be represented at all
	private static final float MAX_STEP = 0.45f;
	private static final float PULSE_WIDTH = 0.25f;

	private final float rate;
	private float phase;
	private float step;

	Oscillator(float rate)
	{
		this.rate = rate;
	}

	void restart(float newPhase)
	{
		phase = newPhase;
	}

	void setFrequency(float hz)
	{
		step = Math.min(MAX_STEP, hz / rate);
	}

	float next(Wave wave)
	{
		phase += step;
		if (phase >= 1)
		{
			phase -= 1;
		}
		switch (wave)
		{
			case SQUARE:
				return pulse(0.5f);
			case PULSE:
				return pulse(PULSE_WIDTH);
			case TRIANGLE:
				return 4 * Math.abs(phase - 0.5f) - 1;
			case SINE:
				return Sine.at(phase);
			default:
				return 2 * phase - 1 - smoothing(phase);
		}
	}

	private float pulse(float width)
	{
		float falling = phase + 1 - width;
		if (falling >= 1)
		{
			falling -= 1;
		}
		// The last part centers the wave on zero
		return (phase < width ? 1 : -1) + smoothing(phase) - smoothing(falling) + (1 - 2 * width);
	}

	private float smoothing(float at)
	{
		if (at < step)
		{
			float t = at / step;
			return t + t - t * t - 1;
		}
		if (at > 1 - step)
		{
			float t = (at - 1) / step;
			return t * t + t + t + 1;
		}
		return 0;
	}
}
