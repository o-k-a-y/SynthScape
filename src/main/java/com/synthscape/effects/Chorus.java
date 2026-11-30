package com.synthscape.effects;

import com.synthscape.style.EffectSettings;
import com.synthscape.synth.Sine;

/**
 * Widens the sound by adding a copy whose delay drifts, in opposite directions on each side.
 */
class Chorus
{
	private static final float MAX_SECONDS = 0.05f;

	private final float rate;
	private final DelayLine left;
	private final DelayLine right;
	private float phase;
	private float wobble;

	Chorus(float rate)
	{
		this.rate = rate;
		left = new DelayLine((int) (rate * MAX_SECONDS));
		right = new DelayLine((int) (rate * MAX_SECONDS));
	}

	void advance(EffectSettings.Chorus settings)
	{
		phase += settings.getRateHz() / rate;
		if (phase >= 1)
		{
			phase -= 1;
		}
		wobble = Sine.at(phase) * settings.getDepthSeconds();
	}

	float left(float in, EffectSettings.Chorus settings)
	{
		return apply(left, in, settings, wobble);
	}

	float right(float in, EffectSettings.Chorus settings)
	{
		return apply(right, in, settings, -wobble);
	}

	private float apply(DelayLine line, float in, EffectSettings.Chorus settings, float offset)
	{
		float delay = Math.min(MAX_SECONDS * 0.9f, Math.max(0.0005f, settings.getDelaySeconds() + offset)) * rate;
		float delayed = line.read(delay);
		line.write(in);
		return in + settings.getMix() * delayed;
	}
}
