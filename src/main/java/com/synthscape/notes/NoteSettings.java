package com.synthscape.notes;

import lombok.Value;
import lombok.With;

@Value
@With
public class NoteSettings
{
	public static final NoteSettings ORIGINAL = new NoteSettings(0, Scale.ORIGINAL, 1, ArpMode.OFF, 0);

	/**
	 * In semitones.
	 */
	int transpose;
	Scale scale;
	/**
	 * Relative to the song's own, so 1 leaves it alone.
	 */
	double tempo;
	ArpMode arp;
	/**
	 * One bit per channel.
	 */
	int mutedChannels;

	public boolean isMuted(int channel)
	{
		return (mutedChannels >> channel & 1) != 0;
	}

	public NoteSettings withMuted(int channel, boolean muted)
	{
		return withMutedChannels(muted ? mutedChannels | 1 << channel : mutedChannels & ~(1 << channel));
	}
}
