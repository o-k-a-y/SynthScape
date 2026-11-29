package com.synthscape;

import java.util.List;
import java.util.Objects;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.MidiRequest;

/**
 * Turns the client's active midi requests into change events. Must be polled on the client thread.
 */
class TrackWatcher
{
	@Value
	static class TrackRequest
	{
		int archiveId;
		boolean jingle;
	}

	/**
	 * The request currently playing, or null when no music is playing.
	 */
	@Getter
	private TrackRequest current;

	/**
	 * @return true if the playing track changed (including to silence) since the last poll
	 */
	boolean poll(List<MidiRequest> requests)
	{
		TrackRequest next = null;
		if (requests != null && !requests.isEmpty())
		{
			// Prefer a jingle when one is interrupting a track
			MidiRequest pick = requests.get(0);
			for (MidiRequest request : requests)
			{
				if (request.isJingle())
				{
					pick = request;
					break;
				}
			}
			next = new TrackRequest(pick.getArchiveId(), pick.isJingle());
		}

		if (Objects.equals(next, current))
		{
			return false;
		}
		current = next;
		return true;
	}

	void reset()
	{
		current = null;
	}
}
