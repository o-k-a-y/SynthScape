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

	@Test
	public void reportsOnlyChanges()
	{
		TrackWatcher watcher = new TrackWatcher();
		assertTrue(watcher.poll(Collections.singletonList(request(10, false))));
		assertEquals(new TrackWatcher.TrackRequest(10, false), watcher.getCurrent());
		assertFalse(watcher.poll(Collections.singletonList(request(10, false))));
		assertTrue(watcher.poll(Collections.singletonList(request(11, false))));
		assertEquals(new TrackWatcher.TrackRequest(11, false), watcher.getCurrent());
	}

	@Test
	public void prefersJingle()
	{
		TrackWatcher watcher = new TrackWatcher();
		assertTrue(watcher.poll(Arrays.asList(request(11, false), request(3, true))));
		assertEquals(new TrackWatcher.TrackRequest(3, true), watcher.getCurrent());
	}

	@Test
	public void reportsSilence()
	{
		TrackWatcher watcher = new TrackWatcher();
		assertFalse(watcher.poll(Collections.emptyList()));
		watcher.poll(Collections.singletonList(request(10, false)));
		assertTrue(watcher.poll(Collections.emptyList()));
		assertNull(watcher.getCurrent());
		assertFalse(watcher.poll(Collections.emptyList()));
	}
}
