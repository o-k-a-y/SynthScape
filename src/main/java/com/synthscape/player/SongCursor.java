package com.synthscape.player;

import com.synthscape.song.Song;

/**
 * How far through a song we are.
 */
class SongCursor
{
	private static final float DEFAULT_BEAT = 0.5f;

	private Song song;
	private int next;
	private double position;
	private float beat = DEFAULT_BEAT;

	/**
	 * @param newSong null for nothing
	 */
	void start(Song newSong)
	{
		song = newSong;
		next = 0;
		position = 0;
		beat = song == null || song.size() == 0 ? DEFAULT_BEAT : song.beat(0);
	}

	/**
	 * Passes on every event that has come due.
	 *
	 * @return whether that was the last of them
	 */
	boolean advance(double seconds, SongEvents events)
	{
		if (song == null)
		{
			return false;
		}
		position += seconds;
		while (next < song.size() && song.seconds(next) <= position)
		{
			beat = song.beat(next);
			events.send(song, next);
			next++;
		}
		if (next < song.size())
		{
			return false;
		}
		song = null;
		return true;
	}

	double position()
	{
		return position;
	}

	float beat()
	{
		return beat;
	}

	int keyRoot()
	{
		return song == null ? 0 : song.keyRoot();
	}
}
