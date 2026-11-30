package com.synthscape.song;

/**
 * Where songs come from: the game's cache in the plugin, a file in the sound lab, a fake in tests.
 */
public interface SongSource
{
	/**
	 * @return the packed track, or null if it isn't available
	 */
	byte[] load(int archiveId);
}
