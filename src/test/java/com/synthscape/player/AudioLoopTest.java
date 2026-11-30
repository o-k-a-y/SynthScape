package com.synthscape.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.synthscape.style.LiveStyle;
import com.synthscape.style.TestStyles;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * The thread factory hands us the work instead of running it, so there are no real threads to wait for.
 */
public class AudioLoopTest
{
	private final List<Runnable> threads = new ArrayList<>();
	private final FakeOutput output = new FakeOutput();
	private final AudioLoop loop = new AudioLoop(
		new Player(new LiveSettings(TestStyles.synthwave()), new LiveStyle(TestStyles.synthwave())), () -> output, task ->
		{
			threads.add(task);
			return new Thread(() ->
			{
			});
		});

	@Test
	public void feedsTheOutputUntilStopped()
	{
		output.onWrite = () ->
		{
			if (output.writes == 3)
			{
				loop.stop();
			}
		};
		loop.start();
		threads.get(0).run();
		assertEquals(3, output.writes);
		assertTrue(output.closed);
	}

	@Test
	public void startingTwiceRunsOnce()
	{
		loop.start();
		loop.start();
		assertEquals(1, threads.size());
	}

	@Test
	public void stoppingBeforeTheThreadRunsPlaysNothing()
	{
		loop.start();
		loop.stop();
		threads.get(0).run();
		assertEquals(0, output.writes);
		assertTrue(output.closed);
	}

	@Test
	public void canStartAgain()
	{
		loop.start();
		loop.stop();
		loop.start();
		assertEquals(2, threads.size());
	}

	@Test
	public void survivesHavingNoDevice()
	{
		output.broken = true;
		loop.start();
		threads.get(0).run();
		assertEquals(0, output.writes);
		assertTrue(output.closed);
	}

	private static class FakeOutput implements AudioOutput
	{
		private Runnable onWrite = () ->
		{
		};
		private boolean broken;
		private boolean closed;
		private int writes;

		@Override
		public void open() throws IOException
		{
			if (broken)
			{
				throw new IOException("No device");
			}
		}

		@Override
		public void write(float[] samples)
		{
			writes++;
			onWrite.run();
		}

		@Override
		public void close()
		{
			closed = true;
		}
	}
}
