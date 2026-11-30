package com.synthscape.notes;

/**
 * Cycles through a channel's held notes, lowest first. A note held alone just sounds.
 */
class Arpeggio
{
	private static final int MAX_HELD = 16;

	private static final int NONE = -1;

	private final SoundingNotes sounding;
	private final int channel;
	private final int[] sources = new int[MAX_HELD];
	private final int[] keys = new int[MAX_HELD];
	private final int[] velocities = new int[MAX_HELD];
	private int held;
	private int position;
	private int playing = NONE;
	private double wait;
	private boolean restart;

	Arpeggio(SoundingNotes sounding, int channel)
	{
		this.sounding = sounding;
		this.channel = channel;
	}

	void add(int source, int key, int velocity)
	{
		if (held == MAX_HELD)
		{
			return;
		}
		int at = held;
		while (at > 0 && keys[at - 1] > key)
		{
			sources[at] = sources[at - 1];
			keys[at] = keys[at - 1];
			velocities[at] = velocities[at - 1];
			at--;
		}
		sources[at] = source;
		keys[at] = key;
		velocities[at] = velocity;
		held++;
		if (held == 1)
		{
			restart = true;
			play(0);
		}
		else if (at <= position)
		{
			position++;
		}
	}

	void remove(int source)
	{
		int at = 0;
		while (at < held && sources[at] != source)
		{
			at++;
		}
		if (at == held)
		{
			return;
		}
		held--;
		for (int i = at; i < held; i++)
		{
			sources[i] = sources[i + 1];
			keys[i] = keys[i + 1];
			velocities[i] = velocities[i + 1];
		}
		if (at < position)
		{
			position--;
		}
		if (held == 0)
		{
			silence();
		}
		else if (held == 1 && playing != keys[0])
		{
			play(0);
		}
	}

	void clear()
	{
		held = 0;
		silence();
	}

	void advance(double seconds, double step)
	{
		if (restart)
		{
			wait = step;
			restart = false;
		}
		wait -= seconds;
		while (wait <= 0)
		{
			wait += step;
			if (held > 1)
			{
				play((position + 1) % held);
			}
		}
	}

	private void play(int index)
	{
		silence();
		position = index;
		playing = keys[index];
		sounding.start(channel, playing, velocities[index]);
	}

	private void silence()
	{
		if (playing != NONE)
		{
			sounding.stop(channel, playing);
			playing = NONE;
		}
	}
}
