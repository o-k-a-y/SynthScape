package com.synthscape.audio;

import com.synthscape.SynthScapeConfig;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

/**
 * Owns the render thread and output line. Placeholder until the pipeline in DESIGN.md is built:
 * TrackDecoder -> Sequencer -> SynthEngine (voices + patches) -> EffectsChain -> SourceDataLine.
 */
@Slf4j
@Singleton
public class AudioEngine
{
	public void start(SynthScapeConfig config)
	{
		applyConfig(config);
	}

	public void stop()
	{
	}

	public void applyConfig(SynthScapeConfig config)
	{
		log.debug("Vibe={} volume={} reverb={}", config.vibe(), config.volume(), config.reverbMix());
	}

	public void play(int archiveId, boolean jingle)
	{
		// TODO: decode the track from the cache and schedule it on the render thread
	}

	public void silence()
	{
		// TODO: fade out the current track
	}
}
