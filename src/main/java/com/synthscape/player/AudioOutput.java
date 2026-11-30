package com.synthscape.player;

import java.io.IOException;

/**
 * Somewhere to send sound. Used by one thread.
 */
public interface AudioOutput
{
	void open() throws IOException;

	/**
	 * Waits until there's room.
	 *
	 * @param samples left and right in turn, -1 to 1
	 */
	void write(float[] samples);

	void close();
}
