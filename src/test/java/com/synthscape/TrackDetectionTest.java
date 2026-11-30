package com.synthscape;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.google.inject.Guice;
import com.synthscape.audio.AudioEngine;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.Queue;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MidiRequest;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InOrder;

/**
 * Drives the plugin with mocked events. These check what we do with what the client tells us, not that the
 * client really behaves this way.
 */
public class TrackDetectionTest
{
	private static final int PLAY_SCRIPT = 9630;

	private static final int SEA_SHANTY_ROW = 3027;
	private static final int SEA_SHANTY = 92;
	private static final int SCAPE_CAVE_ROW = 3012;
	private static final int SCAPE_CAVE = 144;

	private final Client client = mock(Client.class);
	private final AudioEngine engine = mock(AudioEngine.class);
	private final ClientThread clientThread = mock(ClientThread.class);
	private final Queue<Runnable> queued = new ArrayDeque<>();
	private final SynthScapePlugin plugin = new SynthScapePlugin();

	@Before
	public void before()
	{
		doAnswer(call ->
		{
			queued.add(call.getArgument(0));
			return null;
		}).when(clientThread).invoke(any(Runnable.class));

		Guice.createInjector(binder ->
		{
			binder.bind(Client.class).toInstance(client);
			// A provider, because Guice would inject the fields of an instance
			binder.bind(AudioEngine.class).toProvider(() -> engine);
			binder.bind(ClientThread.class).toInstance(clientThread);
			binder.bind(ConfigManager.class).toInstance(mock(ConfigManager.class));
			binder.bind(SynthScapeConfig.class).toInstance(mock(SynthScapeConfig.class));
		}).injectMembers(plugin);

		when(client.getActiveMidiRequests()).thenReturn(Collections.emptyList());
		midi(SEA_SHANTY_ROW, SEA_SHANTY);
		midi(SCAPE_CAVE_ROW, SCAPE_CAVE);
		row(-1);
		state(GameState.LOGIN_SCREEN);
	}

	private void midi(int row, int archive)
	{
		when(client.getDBTableField(row, DBTableID.Music.COL_MIDI, 0)).thenReturn(new Object[]{archive});
	}

	private void row(int row)
	{
		when(client.getVarpValue(VarPlayerID.MUSIC_CURRENT_TRACK)).thenReturn(row);
	}

	private void state(GameState state)
	{
		when(client.getGameState()).thenReturn(state);
	}

	private void runClientThread()
	{
		while (!queued.isEmpty())
		{
			queued.remove().run();
		}
	}

	private void start()
	{
		plugin.startUp();
		runClientThread();
	}

	private void startLoggedIn(int row)
	{
		state(GameState.LOGGED_IN);
		row(row);
		start();
		clearInvocations(engine);
	}

	private void varpChanged(int varp)
	{
		VarbitChanged event = new VarbitChanged();
		event.setVarpId(varp);
		plugin.onVarbitChanged(event);
	}

	private void trackVarp(int row)
	{
		row(row);
		varpChanged(VarPlayerID.MUSIC_CURRENT_TRACK);
	}

	private void game(GameState state)
	{
		state(state);
		GameStateChanged event = new GameStateChanged();
		event.setGameState(state);
		plugin.onGameStateChanged(event);
	}

	private void requests(MidiRequest... requests)
	{
		when(client.getActiveMidiRequests()).thenReturn(Arrays.asList(requests));
		plugin.onGameTick(new GameTick());
	}

	private static MidiRequest request(int archive, boolean jingle)
	{
		MidiRequest request = mock(MidiRequest.class);
		when(request.getArchiveId()).thenReturn(archive);
		when(request.isJingle()).thenReturn(jingle);
		return request;
	}

	private void verifyNothingPlayed()
	{
		verify(engine, never()).play(anyInt(), anyBoolean());
		verify(engine, never()).silence();
	}

	@Test
	public void startedWhileLoggedInPicksUpTrack()
	{
		state(GameState.LOGGED_IN);
		row(SEA_SHANTY_ROW);
		plugin.startUp();
		verifyNothingPlayed();
		runClientThread();
		verify(engine).play(SEA_SHANTY, false);
	}

	@Test
	public void startedAtLoginScreenIgnoresStaleVarp()
	{
		row(SEA_SHANTY_ROW);
		start();
		verifyNothingPlayed();
	}

	@Test
	public void varpChangePlaysTrackWhileMuted()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		trackVarp(SCAPE_CAVE_ROW);
		requests();
		verify(engine, times(1)).play(SCAPE_CAVE, false);
		verify(engine, never()).silence();
	}

	@Test
	public void otherVarpsAreIgnored()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		row(SCAPE_CAVE_ROW);
		varpChanged(VarPlayerID.OPTION_MUSIC);
		verifyNothingPlayed();
	}

	@Test
	public void scriptAloneIsEnough()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		row(SCAPE_CAVE_ROW);
		plugin.onScriptPostFired(new ScriptPostFired(PLAY_SCRIPT));
		verify(engine).play(SCAPE_CAVE, false);
	}

	@Test
	public void varpAloneIsEnoughAndScriptDoesNotRepeatIt()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		trackVarp(SCAPE_CAVE_ROW);
		plugin.onScriptPostFired(new ScriptPostFired(PLAY_SCRIPT));
		verify(engine, times(1)).play(SCAPE_CAVE, false);
	}

	@Test
	public void replayOrEarlyExitDoesNotRestart()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		plugin.onScriptPostFired(new ScriptPostFired(PLAY_SCRIPT));
		verifyNothingPlayed();
	}

	@Test
	public void otherScriptsAreIgnored()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		row(SCAPE_CAVE_ROW);
		plugin.onScriptPostFired(new ScriptPostFired(PLAY_SCRIPT + 1));
		verifyNothingPlayed();
	}

	@Test
	public void unmutedTrackRequestsDoNotCauseChanges()
	{
		startLoggedIn(SCAPE_CAVE_ROW);
		// The client lists the outgoing track first during a change
		requests(request(SEA_SHANTY, false), request(SCAPE_CAVE, false));
		requests(request(SCAPE_CAVE, false));
		verifyNothingPlayed();
	}

	@Test
	public void jingleInterruptsThenTrackReturns()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		requests(request(SEA_SHANTY, false), request(SEA_SHANTY, true));
		requests(request(SEA_SHANTY, false));
		InOrder order = inOrder(engine);
		order.verify(engine).play(SEA_SHANTY, true);
		order.verify(engine).play(SEA_SHANTY, false);
	}

	@Test
	public void unknownRowIsSilent()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		trackVarp(9999);
		verify(engine).silence();
	}

	@Test
	public void logoutSilencesOnceAndLoginResumes()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		game(GameState.LOGIN_SCREEN);
		game(GameState.LOGIN_SCREEN);
		verify(engine, times(1)).silence();

		row(-1);
		game(GameState.LOGGED_IN);
		verify(engine, never()).play(anyInt(), anyBoolean());
		trackVarp(SEA_SHANTY_ROW);
		verify(engine).play(SEA_SHANTY, false);
	}

	@Test
	public void lateVarpClearAfterLogoutDoesNotPlay()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		game(GameState.LOGIN_SCREEN);
		trackVarp(-1);
		verify(engine, never()).play(anyInt(), anyBoolean());
	}

	@Test
	public void hopSilencesThenPicksTrackUpEvenIfVarpIsUnchanged()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		game(GameState.HOPPING);
		game(GameState.LOGGED_IN);
		InOrder order = inOrder(engine);
		order.verify(engine).silence();
		order.verify(engine).play(SEA_SHANTY, false);
	}

	@Test
	public void varpEventWhileLoggedOutDoesNotPlay()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		game(GameState.LOGIN_SCREEN);
		trackVarp(SCAPE_CAVE_ROW);
		verify(engine, never()).play(anyInt(), anyBoolean());
	}

	@Test
	public void loadingKeepsPlaying()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		game(GameState.LOADING);
		game(GameState.LOGGED_IN);
		verifyNothingPlayed();
	}

	@Test
	public void trackChangeWhileLoadingIsPlayed()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		game(GameState.LOADING);
		trackVarp(SCAPE_CAVE_ROW);
		verify(engine).play(SCAPE_CAVE, false);
	}

	@Test
	public void toggleOffThenOnReplaysTrack()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		plugin.shutDown();
		runClientThread();
		verify(engine).stop();
		start();
		verify(engine).play(SEA_SHANTY, false);
	}

	@Test
	public void quickToggleDoesNotPlayAfterShutdown()
	{
		state(GameState.LOGGED_IN);
		row(SEA_SHANTY_ROW);
		// Both queued before the client thread gets to either
		plugin.startUp();
		plugin.shutDown();
		runClientThread();
		verify(engine, never()).play(anyInt(), anyBoolean());
	}

	@Test
	public void quickOffAndOnEndsUpPlaying()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		plugin.shutDown();
		plugin.startUp();
		runClientThread();
		verify(engine).play(SEA_SHANTY, false);
	}

	@Test
	public void eventsAfterShutdownAreIgnored()
	{
		startLoggedIn(SEA_SHANTY_ROW);
		plugin.shutDown();
		runClientThread();
		trackVarp(SCAPE_CAVE_ROW);
		plugin.onScriptPostFired(new ScriptPostFired(PLAY_SCRIPT));
		requests(request(3, true));
		verifyNothingPlayed();
	}
}
