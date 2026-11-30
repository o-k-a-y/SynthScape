package com.synthscape.synth;

/**
 * A resonant low-pass (a state variable filter), which stays stable as its cutoff moves.
 */
class Filter
{
	private static final float MIN_HZ = 40;
	private static final float MAX_OF_RATE = 0.4f;

	private final float rate;
	private float a1;
	private float a2;
	private float a3;
	private float low;
	private float band;

	Filter(float rate)
	{
		this.rate = rate;
	}

	void clear()
	{
		low = 0;
		band = 0;
	}

	void tune(float hz, float resonance)
	{
		float cutoff = Math.max(MIN_HZ, Math.min(rate * MAX_OF_RATE, hz));
		float g = (float) Math.tan(Math.PI * cutoff / rate);
		float damping = 2 - 1.8f * resonance;
		a1 = 1 / (1 + g * (g + damping));
		a2 = g * a1;
		a3 = g * a2;
	}

	float next(float in)
	{
		float v3 = in - low;
		float v1 = a1 * band + a2 * v3;
		float v2 = low + a2 * band + a3 * v3;
		band = 2 * v1 - band;
		low = 2 * v2 - low;
		return v2;
	}
}
