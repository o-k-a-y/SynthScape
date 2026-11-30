package com.synthscape.synth;

import com.synthscape.style.Instrument;

/**
 * How a note's loudness rises and falls, and how its filter closes.
 */
class Envelope
{
	private static final float SILENCE = 0.0004f;
	// How many time constants fit in the times that instruments give
	private static final float DECAY_SHAPE = 3;
	private static final float RELEASE_SHAPE = 4;
	private static final float MIN_FILTER_DECAY = 0.03f;

	private float level;
	private float filter;
	private boolean attacking;
	private boolean released;

	float level()
	{
		return level;
	}

	/**
	 * From 1 at the start of a note towards 0.
	 */
	float filter()
	{
		return filter;
	}

	boolean isReleased()
	{
		return released;
	}

	boolean isFinished()
	{
		return !attacking && level < SILENCE;
	}

	/**
	 * Attacks from the current level, which hides most of the click when a voice is reused.
	 */
	void start()
	{
		filter = 1;
		attacking = true;
		released = false;
	}

	void release()
	{
		attacking = false;
		released = true;
	}

	void clear()
	{
		level = 0;
	}

	/**
	 * @param releaseSetting the player's control, 0 to 1
	 */
	void advance(float seconds, Instrument instrument, float releaseSetting)
	{
		filter *= (float) Math.exp(-DECAY_SHAPE * seconds / Math.max(MIN_FILTER_DECAY, instrument.getDecay()));
		if (attacking)
		{
			level += seconds / instrument.getAttack();
			if (level >= 1)
			{
				level = 1;
				attacking = false;
			}
		}
		else if (released)
		{
			// From a quarter to four times the instrument's own
			float time = instrument.getRelease() * (float) Math.pow(4, releaseSetting * 2 - 1);
			level *= (float) Math.exp(-RELEASE_SHAPE * seconds / time);
		}
		else
		{
			float target = instrument.getSustain();
			level = target + (level - target) * (float) Math.exp(-DECAY_SHAPE * seconds / instrument.getDecay());
		}
	}
}
