package com.synthscape;

import java.util.List;
import java.util.Objects;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.MidiRequest;

/**
 * Combines the selected track, which is known even when the game's music is muted, with any active jingle,
 * which is only reported while it is not, into a single current request. Must be used on the client thread.
 */
class TrackWatcher
{
	static final int NO_TRACK = -1;

	@Value
	static class TrackRequest
	{
		// Tracks and jingles are separate cache indexes with overlapping ids, so both fields are needed
		int archiveId;
		boolean jingle;
	}

	/**
	 * What should be playing, or null for silence.
	 */
	@Getter
	private TrackRequest current;

	private int trackId = NO_TRACK;
	private int jingleId = NO_TRACK;

	/**
	 * @param archiveId the selected track's archive, or {@link #NO_TRACK}
	 * @return true if {@link #getCurrent()} changed
	 */
	boolean setTrack(int archiveId)
	{
		trackId = archiveId;
		return update();
	}

	/**
	 * Picks out a jingle from the active requests. Tracks in the list are ignored.
	 *
	 * @return true if {@link #getCurrent()} changed
	 */
	boolean setRequests(List<MidiRequest> requests)
	{
		jingleId = NO_TRACK;
		if (requests != null)
		{
			for (MidiRequest request : requests)
			{
				if (request.isJingle())
				{
					jingleId = request.getArchiveId();
					break;
				}
			}
		}
		return update();
	}

	/**
	 * @return true if something was playing
	 */
	boolean reset()
	{
		trackId = NO_TRACK;
		jingleId = NO_TRACK;
		return update();
	}

	/**
	 * Reads an archive id out of a music table midi field.
	 */
	static int archiveId(Object[] midiField)
	{
		return midiField != null && midiField.length > 0 && midiField[0] instanceof Integer
			? (Integer) midiField[0]
			: NO_TRACK;
	}

	private boolean update()
	{
		TrackRequest next = null;
		if (jingleId != NO_TRACK)
		{
			next = new TrackRequest(jingleId, true);
		}
		else if (trackId != NO_TRACK)
		{
			next = new TrackRequest(trackId, false);
		}

		if (Objects.equals(next, current))
		{
			return false;
		}
		current = next;
		return true;
	}
}
