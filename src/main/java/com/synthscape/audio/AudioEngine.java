package com.synthscape.audio;

import com.synthscape.SynthScapeConfig;
import com.synthscape.midi.TrackDecoder;
import java.io.ByteArrayInputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Provider;
import javax.inject.Singleton;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;

/**
 * Loads and decodes the requested track. Until the pipeline in DESIGN.md is built (Sequencer -> SynthEngine
 * (voices + patches) -> EffectsChain -> SourceDataLine), it's only heard in developer mode, through
 * {@link PreviewPlayer}.
 */
@Slf4j
@Singleton
public class AudioEngine
{
	private static final int INDEX_TRACKS = 6;
	private static final int INDEX_JINGLES = 11;

	// Archives not downloaded yet load as null. Client ticks are 20ms, so this is about ten seconds
	private static final int MAX_LOAD_ATTEMPTS = 500;

	private final Client client;
	private final ClientThread clientThread;
	// RuneLite's shared executor, for the cleanup that outlives ours
	private final ScheduledExecutorService sharedExecutor;
	private final Provider<PreviewPlayer> previews;
	private final boolean developerMode;

	// Identifies the latest request, so that work for an earlier one can tell it has been superseded
	private volatile Object request = new Object();
	private volatile int volume;
	private ExecutorService executor;
	private PreviewPlayer preview;

	@Inject
	AudioEngine(Client client, ClientThread clientThread, ScheduledExecutorService sharedExecutor,
		Provider<PreviewPlayer> previews, @Named("developerMode") boolean developerMode)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.sharedExecutor = sharedExecutor;
		this.previews = previews;
		this.developerMode = developerMode;
	}

	public synchronized void start(SynthScapeConfig config)
	{
		executor = Executors.newSingleThreadExecutor(r ->
		{
			Thread thread = new Thread(r, "SynthScape");
			thread.setDaemon(true);
			return thread;
		});
		preview = developerMode ? previews.get() : null;
		applyConfig(config);
	}

	public synchronized void stop()
	{
		request = new Object();
		if (executor != null)
		{
			executor.shutdownNow();
			executor = null;
		}
		if (preview != null)
		{
			// Closing the audio device can block
			sharedExecutor.execute(preview::close);
			preview = null;
		}
	}

	public synchronized void applyConfig(SynthScapeConfig config)
	{
		log.debug("Vibe={} volume={} reverb={}", config.vibe(), config.volume(), config.reverbMix());
		volume = config.volume();
		PreviewPlayer player = preview;
		if (player != null)
		{
			submit(() -> player.setVolume(volume));
		}
	}

	/**
	 * Must be called on the client thread.
	 */
	public void play(int archiveId, boolean jingle)
	{
		Object token = new Object();
		request = token;
		int[] attempts = {0};
		// Retried each client tick until it returns true
		clientThread.invoke(() ->
		{
			if (request != token)
			{
				return true;
			}
			byte[] data = client.getIndex(jingle ? INDEX_JINGLES : INDEX_TRACKS).loadData(archiveId, 0);
			if (data == null)
			{
				if (++attempts[0] < MAX_LOAD_ATTEMPTS)
				{
					return false;
				}
				log.debug("Gave up loading archive {} jingle={}", archiveId, jingle);
				silencePreview(token);
				return true;
			}
			decode(token, archiveId, jingle, data);
			return true;
		});
	}

	public void silence()
	{
		Object token = new Object();
		request = token;
		silencePreview(token);
	}

	private synchronized void decode(Object token, int archiveId, boolean jingle, byte[] data)
	{
		PreviewPlayer player = preview;
		submit(() ->
		{
			if (request != token)
			{
				return;
			}
			Sequence sequence;
			try
			{
				sequence = MidiSystem.getSequence(new ByteArrayInputStream(TrackDecoder.decode(data)));
			}
			catch (Exception e)
			{
				// Don't leave the previous track running under the wrong name
				if (player != null)
				{
					player.silence();
				}
				throw e;
			}
			log.debug("Decoded archive {} jingle={}: {} tracks, {} ms", archiveId, jingle,
				sequence.getTracks().length, sequence.getMicrosecondLength() / 1000);
			if (player != null && request == token)
			{
				player.play(sequence, volume);
			}
		});
	}

	private synchronized void silencePreview(Object token)
	{
		PreviewPlayer player = preview;
		if (player != null)
		{
			submit(() ->
			{
				if (request == token)
				{
					player.silence();
				}
			});
		}
	}

	private interface Task
	{
		void run() throws Exception;
	}

	private synchronized void submit(Task task)
	{
		if (executor == null)
		{
			return;
		}
		try
		{
			executor.execute(() ->
			{
				try
				{
					task.run();
				}
				catch (Exception e)
				{
					log.warn("Audio task failed", e);
				}
			});
		}
		catch (RejectedExecutionException e)
		{
			log.debug("Audio executor is shut down", e);
		}
	}
}
