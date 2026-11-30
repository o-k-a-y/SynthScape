package com.synthscape.effects;

import com.synthscape.style.EffectSettings;

/**
 * Repeats in time with the song, crossing from side to side.
 */
class Echo
{
	private static final float MAX_SECONDS = 2;
	private static final double SHORTEST = 0.05;
	private static final double LONGEST = 1.9;
	private static final float START_SECONDS = 0.375f;
	// The share of the way to a new delay covered each block, which makes it glide rather than jump
	private static final float GLIDE = 0.002f;

	private final float rate;
	private final DelayLine leftLine;
	private final DelayLine rightLine;
	private float delay;
	private float move;
	private float feedback;
	private float toneLeft;
	private float toneRight;
	private float left;
	private float right;

	Echo(float rate)
	{
		this.rate = rate;
		leftLine = new DelayLine((int) (rate * MAX_SECONDS));
		rightLine = new DelayLine((int) (rate * MAX_SECONDS));
		delay = rate * START_SECONDS;
	}

	void startBlock(EffectSettings.Echo settings, float amount, double beat, int frames)
	{
		float wanted = (float) Math.max(SHORTEST, Math.min(LONGEST, beat * settings.getBeats())) * rate;
		move = (wanted - delay) * GLIDE / frames;
		feedback = settings.getMinFeedback() + (settings.getMaxFeedback() - settings.getMinFeedback()) * amount;
	}

	void process(float inLeft, float inRight, EffectSettings.Echo settings)
	{
		delay += move;
		left = leftLine.read(delay);
		right = rightLine.read(delay);
		toneLeft += (left - toneLeft) * settings.getTone();
		toneRight += (right - toneRight) * settings.getTone();
		leftLine.write(inLeft + toneRight * feedback);
		rightLine.write(toneLeft * feedback + inRight * settings.getCrossfeed());
	}

	float left()
	{
		return left;
	}

	float right()
	{
		return right;
	}
}
