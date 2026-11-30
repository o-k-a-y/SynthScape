package com.synthscape.player;

import java.io.IOException;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/**
 * The computer's default audio device.
 */
public class LineOutput implements AudioOutput
{
	private static final int BUFFER_FRAMES = Player.RATE * 40 / 1000;

	private SourceDataLine line;
	private byte[] bytes = new byte[0];

	@Override
	public void open() throws IOException
	{
		try
		{
			line = AudioSystem.getSourceDataLine(new AudioFormat(Player.RATE, 16, 2, true, false));
			line.open(line.getFormat(), BUFFER_FRAMES * 4);
			line.start();
		}
		// The second is thrown when there's no audio device at all
		catch (LineUnavailableException | IllegalArgumentException e)
		{
			throw new IOException("No audio output", e);
		}
	}

	@Override
	public void write(float[] samples)
	{
		if (bytes.length != samples.length * 2)
		{
			bytes = new byte[samples.length * 2];
		}
		for (int i = 0; i < samples.length; i++)
		{
			int value = Math.round(Math.max(-1, Math.min(1, samples[i])) * 32767);
			bytes[i * 2] = (byte) value;
			bytes[i * 2 + 1] = (byte) (value >> 8);
		}
		line.write(bytes, 0, bytes.length);
	}

	@Override
	public void close()
	{
		if (line != null)
		{
			line.close();
		}
	}
}
