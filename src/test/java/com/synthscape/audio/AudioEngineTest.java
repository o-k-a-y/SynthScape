package com.synthscape.audio;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.google.inject.Guice;
import com.google.inject.name.Names;
import com.synthscape.SynthScapeConfig;
import com.synthscape.midi.TrackDecoderTest;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BooleanSupplier;
import net.runelite.api.Client;
import net.runelite.api.IndexDataBase;
import net.runelite.client.callback.ClientThread;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Covers loading. Developer mode is off, so nothing is played.
 */
public class AudioEngineTest
{
	private final Client client = mock(Client.class);
	private final IndexDataBase tracks = mock(IndexDataBase.class);
	private final IndexDataBase jingles = mock(IndexDataBase.class);
	private final ClientThread clientThread = mock(ClientThread.class);
	private final Deque<BooleanSupplier> queued = new ArrayDeque<>();
	private final AudioEngine engine = new AudioEngine();

	@Before
	public void before()
	{
		doAnswer(call ->
		{
			queued.add(call.getArgument(0));
			return null;
		}).when(clientThread).invoke(any(BooleanSupplier.class));
		when(client.getIndex(6)).thenReturn(tracks);
		when(client.getIndex(11)).thenReturn(jingles);
		Guice.createInjector(binder ->
		{
			binder.bind(Client.class).toInstance(client);
			binder.bind(ClientThread.class).toInstance(clientThread);
			binder.bind(ScheduledExecutorService.class).toInstance(mock(ScheduledExecutorService.class));
			binder.bindConstant().annotatedWith(Names.named("developerMode")).to(false);
		}).injectMembers(engine);
		engine.start(mock(SynthScapeConfig.class));
	}

	@After
	public void after()
	{
		engine.stop();
	}

	private boolean tick()
	{
		return queued.peekLast().getAsBoolean();
	}

	@Test
	public void tracksAndJinglesUseTheirOwnIndex()
	{
		when(tracks.loadData(5, 0)).thenReturn(TrackDecoderTest.NOTE);
		when(jingles.loadData(5, 0)).thenReturn(TrackDecoderTest.NOTE);
		engine.play(5, false);
		assertTrue(tick());
		verify(tracks).loadData(5, 0);
		verify(jingles, never()).loadData(anyInt(), anyInt());
		engine.play(5, true);
		assertTrue(tick());
		verify(jingles).loadData(5, 0);
	}

	@Test
	public void retriesUntilDownloaded()
	{
		when(tracks.loadData(5, 0)).thenReturn(null, null, TrackDecoderTest.NOTE);
		engine.play(5, false);
		assertFalse(tick());
		assertFalse(tick());
		assertTrue(tick());
	}

	@Test
	public void givesUpEventually()
	{
		engine.play(5, false);
		int ticks = 1;
		while (!tick())
		{
			ticks++;
			assertTrue(ticks <= 500);
		}
		verify(tracks, times(ticks)).loadData(5, 0);
	}

	@Test
	public void supersededLoadStops()
	{
		engine.play(5, false);
		BooleanSupplier first = queued.peekLast();
		assertFalse(first.getAsBoolean());
		engine.play(6, false);
		assertTrue(first.getAsBoolean());
		verify(tracks, times(1)).loadData(5, 0);
	}

	@Test
	public void silenceAndStopCancelLoading()
	{
		engine.play(5, false);
		engine.silence();
		assertTrue(tick());
		engine.play(5, false);
		engine.stop();
		assertTrue(tick());
		verify(tracks, never()).loadData(anyInt(), anyInt());
	}

	@Test
	public void masterVolumeIsClampedAndScaled() throws Exception
	{
		assertArrayEquals(new byte[]{(byte) 0xF0, 0x7F, 0x7F, 4, 1, 127, 127, (byte) 0xF7},
			PreviewPlayer.masterVolume(150).getMessage());
		assertArrayEquals(new byte[]{(byte) 0xF0, 0x7F, 0x7F, 4, 1, 0, 0, (byte) 0xF7},
			PreviewPlayer.masterVolume(0).getMessage());
	}
}
