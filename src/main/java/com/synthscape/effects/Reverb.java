package com.synthscape.effects;

import com.synthscape.style.EffectSettings;

/**
 * One side of a room: parallel delays that feed back, then a series that smears them (the Freeverb layout).
 */
class Reverb
{
	// Delays in samples at 44.1 kHz, chosen so their repeats don't line up
	private static final int[] COMBS = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
	private static final int[] ALLPASSES = {556, 441, 341, 225};
	private static final float TUNED_RATE = 44100;
	private static final float SMEAR = 0.5f;

	private final DelayLine[] combs = new DelayLine[COMBS.length];
	private final float[] tones = new float[COMBS.length];
	private final DelayLine[] allpasses = new DelayLine[ALLPASSES.length];

	/**
	 * @param spread extra delay, which should differ between the sides
	 */
	Reverb(float rate, int spread)
	{
		float scale = rate / TUNED_RATE;
		for (int i = 0; i < combs.length; i++)
		{
			combs[i] = new DelayLine(Math.round((COMBS[i] + spread) * scale));
		}
		for (int i = 0; i < allpasses.length; i++)
		{
			allpasses[i] = new DelayLine(Math.round((ALLPASSES[i] + spread) * scale));
		}
	}

	float process(float in, EffectSettings.Reverb settings, float room)
	{
		float out = 0;
		for (int i = 0; i < combs.length; i++)
		{
			float value = combs[i].oldest();
			out += value;
			tones[i] = value * settings.getTone() + tones[i] * (1 - settings.getTone());
			combs[i].write(in + tones[i] * room);
		}
		for (DelayLine allpass : allpasses)
		{
			float value = allpass.oldest();
			allpass.write(out + value * SMEAR);
			out = value - out;
		}
		return out;
	}
}
