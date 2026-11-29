package com.synthscape;

import com.google.inject.Provides;
import com.synthscape.audio.AudioEngine;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.events.GameTick;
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
	private SynthScapeConfig config;

	@Inject
	private AudioEngine audioEngine;

	private final TrackWatcher trackWatcher = new TrackWatcher();

	@Override
	protected void startUp()
	{
		audioEngine.start(config);
		log.debug("SynthScape started");
	}

	@Override
	protected void shutDown()
	{
		audioEngine.stop();
		trackWatcher.reset();
		log.debug("SynthScape stopped");
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (!trackWatcher.poll(client.getActiveMidiRequests()))
		{
			return;
		}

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
