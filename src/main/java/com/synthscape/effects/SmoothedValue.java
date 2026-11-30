package com.synthscape.effects;

/**
 * Follows a control gradually, so that moving it doesn't click.
 */
class SmoothedValue
{
	// The share of the way covered each block
	private static final float SPEED = 0.1f;

	private float value;
	private float move;

	void startBlock(float target, int frames)
	{
		move = (target - value) / frames * SPEED;
	}

	float next()
	{
		value += move;
		return value;
	}
}
