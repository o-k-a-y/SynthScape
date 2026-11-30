package com.synthscape.player;

import java.io.IOException;
import java.util.concurrent.ThreadFactory;
import javax.inject.Inject;
import javax.inject.Provider;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the output fed from the player, on a thread of its own. Starting and stopping don't wait for it.
 */
@Slf4j
@Singleton
public class AudioLoop
{
	static final int FRAMES = Player.BLOCK * 8;

	private final Player player;
	private final Provider<AudioOutput> outputs;
	private final ThreadFactory threads;

	private Run run;

	@Inject
	public AudioLoop(Player player, Provider<AudioOutput> outputs, ThreadFactory threads)
	{
		this.player = player;
		this.outputs = outputs;
		this.threads = threads;
	}

	public synchronized void start()
	{
		if (run == null)
		{
			// Follows any earlier run, as two threads mustn't render at once
			run = new Run(outputs.get());
			threads.newThread(run).start();
		}
	}

	public synchronized void stop()
	{
		if (run != null)
		{
			run.stopping = true;
			run = null;
		}
	}

	private class Run implements Runnable
	{
		private final AudioOutput output;
		private volatile boolean stopping;

		Run(AudioOutput output)
		{
			this.output = output;
		}

		@Override
		public void run()
		{
			synchronized (player)
			{
				try
				{
					output.open();
					float[] buffer = new float[FRAMES * 2];
					while (!stopping)
					{
						player.render(buffer);
						output.write(buffer);
					}
				}
				catch (IOException e)
				{
					log.warn("Unable to play audio", e);
				}
				finally
				{
					output.close();
				}
			}
		}
	}
}
