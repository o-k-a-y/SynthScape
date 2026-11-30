package com.synthscape.synth;

import java.util.Arrays;

/**
 * A short stretch of sound on its way through the synth: the dry sound, and what's sent to echo and reverb.
 */
public class AudioBlock
{
	public final int frames;
	public final float[] left;
	public final float[] right;
	public final float[] sendLeft;
	public final float[] sendRight;

	public AudioBlock(int frames)
	{
		this.frames = frames;
		left = new float[frames];
		right = new float[frames];
		sendLeft = new float[frames];
		sendRight = new float[frames];
	}

	public void clear()
	{
		Arrays.fill(left, 0);
		Arrays.fill(right, 0);
		Arrays.fill(sendLeft, 0);
		Arrays.fill(sendRight, 0);
	}

	void add(int frame, float outLeft, float outRight, float send)
	{
		left[frame] += outLeft;
		right[frame] += outRight;
		sendLeft[frame] += outLeft * send;
		sendRight[frame] += outRight * send;
	}
}
