package com.synthscape.song;

/**
 * A song's events in order, with their times worked out. Never modified once built.
 */
public final class Song
{
	private final double[] seconds;
	private final float[] beats;
	private final int[] messages;
	private final int keyRoot;

	Song(double[] seconds, float[] beats, int[] messages, int keyRoot)
	{
		this.seconds = seconds;
		this.beats = beats;
		this.messages = messages;
		this.keyRoot = keyRoot;
	}

	public int size()
	{
		return messages.length;
	}

	public double seconds(int index)
	{
		return seconds[index];
	}

	/**
	 * The length of a beat, in seconds, from this event on.
	 */
	public float beat(int index)
	{
		return beats[index];
	}

	/**
	 * The MIDI command, with the channel removed.
	 */
	public int command(int index)
	{
		return messages[index] >> 16 & 0xF0;
	}

	public int channel(int index)
	{
		return messages[index] >> 16 & 0x0F;
	}

	public int data1(int index)
	{
		return messages[index] >> 8 & 0xFF;
	}

	public int data2(int index)
	{
		return messages[index] & 0xFF;
	}

	public double lengthSeconds()
	{
		return messages.length == 0 ? 0 : seconds[messages.length - 1];
	}

	/**
	 * The most likely tonic, 0 (C) to 11 (B).
	 */
	public int keyRoot()
	{
		return keyRoot;
	}
}
