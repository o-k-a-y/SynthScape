package com.synthscape;

import com.google.inject.Provides;
import com.synthscape.audio.AudioEngine;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

@Slf4j
@PluginDescriptor(
	name = "SynthScape",
	description = "Re-synthesize the game's music with selectable synth vibes and effects",
	tags = {"music", "midi", "synth", "audio", "sound"}
)
public class SynthScapePlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private SynthScapeConfig config;

	@Inject
	private AudioEngine audioEngine;

	// Plugins are made by RuneLite, which injects their fields rather than a constructor
	@Inject
	private TrackWatcher trackWatcher;

	// Written by startUp and shutDown, read on the client thread, so work queued before a shutdown sees it
	private volatile boolean running;

	@Override
	protected void startUp()
	{
		audioEngine.start(config);
		running = true;
		clientThread.invoke(() ->
		{
			syncTrack();
		});
		log.debug("SynthScape started");
	}

	@Override
	protected void shutDown()
	{
		running = false;
		audioEngine.stop();
		clientThread.invoke(() ->
		{
			trackWatcher.reset();
		});
		log.debug("SynthScape stopped");
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		switch (event.getGameState())
		{
			case LOGGED_IN:
				syncTrack();
				break;
			case LOGIN_SCREEN:
			case HOPPING:
				if (trackWatcher.reset())
				{
					apply();
				}
				break;
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarpId() == VarPlayerID.MUSIC_CURRENT_TRACK)
		{
			syncTrack();
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		// Only jingles come from here, and only while the game's music isn't muted
		if (running && trackWatcher.setRequests(client.getActiveMidiRequests()))
		{
			apply();
		}
	}

	private boolean syncTrack()
	{
		// The varp can hold or receive values from a session that's over
		GameState state = client.getGameState();
		if (!running || (state != GameState.LOGGED_IN && state != GameState.LOADING))
		{
			return false;
		}

		int row = client.getVarpValue(VarPlayerID.MUSIC_CURRENT_TRACK);
		int archiveId = row > 0
			? TrackWatcher.archiveId(client.getDBTableField(row, DBTableID.Music.COL_MIDI, 0))
			: TrackWatcher.NO_TRACK;
		if (!trackWatcher.setTrack(archiveId))
		{
			return false;
		}
		log.debug("Track row {} -> archive {}", row, archiveId);
		apply();
		return true;
	}

	private void apply()
	{
		TrackWatcher.TrackRequest current = trackWatcher.getCurrent();
		log.debug("Track changed: {}", current);
		if (current == null)
		{
			audioEngine.silence();
		}
		else
		{
			audioEngine.play(current.getArchiveId(), current.isJingle());
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (SynthScapeConfig.GROUP.equals(event.getGroup()))
		{
			audioEngine.applyConfig(config);
		}
	}

	@Provides
	SynthScapeConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(SynthScapeConfig.class);
	}
}
