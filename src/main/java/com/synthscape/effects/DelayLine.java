package com.synthscape.effects;

/**
 * Remembers recent sound, to be read back later at any distance.
 */
class DelayLine
{
	private final float[] buffer;
	private int at;

	DelayLine(int samples)
	{
		buffer = new float[samples];
	}

	/**
	 * Stores a sample and moves on.
	 */
	void write(float value)
	{
		buffer[at] = value;
		at = at + 1 == buffer.length ? 0 : at + 1;
	}

	/**
	 * What was written longest ago, which the next write replaces.
	 */
	float oldest()
	{
		return buffer[at];
	}

	/**
	 * @param delay in samples, counting back from the next write; may fall between two of them
	 */
	float read(float delay)
	{
		float position = at - delay;
		if (position < 0)
		{
			position += buffer.length;
		}
		int index = (int) position;
		float part = position - index;
		if (index >= buffer.length)
		{
			index -= buffer.length;
		}
		int next = index + 1 == buffer.length ? 0 : index + 1;
		return buffer[index] + (buffer[next] - buffer[index]) * part;
	}
}
