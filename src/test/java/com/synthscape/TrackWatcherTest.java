package com.synthscape;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import net.runelite.api.MidiRequest;
import org.junit.Test;

public class TrackWatcherTest
{
	private final TrackWatcher watcher = new TrackWatcher();

	private static MidiRequest request(int archiveId, boolean jingle)
	{
		return new MidiRequest()
		{
			@Override
			public boolean isJingle()
			{
				return jingle;
			}

			@Override
			public int getArchiveId()
			{
				return archiveId;
			}
		};
	}

	private static TrackWatcher.TrackRequest track(int archiveId)
	{
		return new TrackWatcher.TrackRequest(archiveId, false);
	}

	private static TrackWatcher.TrackRequest jingle(int archiveId)
	{
		return new TrackWatcher.TrackRequest(archiveId, true);
	}

	@Test
	public void reportsOnlyChanges()
	{
		assertTrue(watcher.setTrack(10));
		assertEquals(track(10), watcher.getCurrent());
		assertFalse(watcher.setTrack(10));
		assertTrue(watcher.setTrack(11));
		assertEquals(track(11), watcher.getCurrent());
	}

	@Test
	public void trackSurvivesEmptyRequestsWhenMuted()
	{
		watcher.setTrack(10);
		assertFalse(watcher.setRequests(Collections.emptyList()));
		assertFalse(watcher.setRequests(null));
		assertEquals(track(10), watcher.getCurrent());
	}

	@Test
	public void ignoresTracksInRequests()
	{
		watcher.setTrack(10);
		assertFalse(watcher.setRequests(Arrays.asList(request(9, false), request(10, false))));
		assertEquals(track(10), watcher.getCurrent());
	}

	@Test
	public void jingleInterruptsThenTrackReturns()
	{
		watcher.setTrack(10);
		assertTrue(watcher.setRequests(Arrays.asList(request(10, false), request(3, true))));
		assertEquals(jingle(3), watcher.getCurrent());
		assertTrue(watcher.setRequests(Collections.singletonList(request(10, false))));
		assertEquals(track(10), watcher.getCurrent());
	}

	@Test
	public void trackChangeDuringJingleAppliesAfterwards()
	{
		watcher.setTrack(10);
		watcher.setRequests(Collections.singletonList(request(3, true)));
		assertFalse(watcher.setTrack(11));
		assertEquals(jingle(3), watcher.getCurrent());
		assertTrue(watcher.setRequests(Collections.emptyList()));
		assertEquals(track(11), watcher.getCurrent());
	}

	@Test
	public void jingleWithSameIdAsTrackIsAChange()
	{
		watcher.setTrack(92);
		assertTrue(watcher.setRequests(Collections.singletonList(request(92, true))));
		assertEquals(jingle(92), watcher.getCurrent());
	}

	@Test
	public void archiveZeroIsARealTrack()
	{
		assertTrue(watcher.setTrack(0));
		assertEquals(track(0), watcher.getCurrent());
	}

	@Test
	public void resetSilencesOnce()
	{
		watcher.setTrack(10);
		watcher.setRequests(Collections.singletonList(request(3, true)));
		assertTrue(watcher.reset());
		assertNull(watcher.getCurrent());
		assertFalse(watcher.reset());
	}

	@Test
	public void readsMidiField()
	{
		assertEquals(458, TrackWatcher.archiveId(new Object[]{458}));
		assertEquals(TrackWatcher.NO_TRACK, TrackWatcher.archiveId(null));
		assertEquals(TrackWatcher.NO_TRACK, TrackWatcher.archiveId(new Object[0]));
		assertEquals(TrackWatcher.NO_TRACK, TrackWatcher.archiveId(new Object[]{"458"}));
	}
}
