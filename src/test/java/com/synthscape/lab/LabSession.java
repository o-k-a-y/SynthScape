package com.synthscape.lab;

import com.synthscape.player.Player;
import com.synthscape.song.Song;
import com.synthscape.song.SongParser;
import com.synthscape.song.SongSource;
import com.synthscape.style.InvalidStyleException;
import com.synthscape.style.LiveStyle;
import com.synthscape.style.Style;
import com.synthscape.style.StyleLoader;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.inject.Inject;
import javax.sound.midi.InvalidMidiDataException;

/**
 * What the lab does, apart from how it looks.
 */
class LabSession
{
	private final Player player;
	private final SongSource source;
	private final SongParser parser;
	private final LiveStyle style;
	private final StyleLoader styles;
	private final Path styleFile;

	private SongEntry entry;
	private double length;
	private String message = "Pick a song";

	@Inject
	LabSession(Player player, SongSource source, SongParser parser, LiveStyle style, StyleLoader styles,
		@StyleFilePath Path styleFile)
	{
		this.player = player;
		this.source = source;
		this.parser = parser;
		this.style = style;
		this.styles = styles;
		this.styleFile = styleFile;
	}

	void play(SongEntry newEntry)
	{
		entry = newEntry;
		byte[] packed = source.load(newEntry.id);
		try
		{
			if (packed == null)
			{
				throw new IOException("it's missing");
			}
			Song song = parser.parse(packed);
			length = song.lengthSeconds();
			message = null;
			player.play(song);
		}
		catch (InvalidMidiDataException | IOException e)
		{
			message = newEntry + " couldn't be read: " + e.getMessage();
			player.stop();
		}
	}

	void restart()
	{
		if (entry != null)
		{
			play(entry);
		}
	}

	void stop()
	{
		player.stop();
	}

	/**
	 * Picks up edits to the style's file. A mistake in it leaves the current style in place.
	 */
	void reloadStyle()
	{
		try (Reader reader = Files.newBufferedReader(styleFile))
		{
			style.set(styles.load(reader));
			message = null;
		}
		catch (InvalidStyleException | IOException e)
		{
			message = "Style not reloaded. " + e.getMessage();
		}
	}

	Style style()
	{
		return style.get();
	}

	String status()
	{
		if (message != null)
		{
			return message;
		}
		if (entry == null)
		{
			return "Style reloaded";
		}
		return String.format("%s   %s / %s   %d voices", entry,
			clock(Math.min(player.positionSeconds(), length)), clock(length), player.activeVoices());
	}

	private static String clock(double seconds)
	{
		return String.format("%d:%02d", (int) seconds / 60, (int) seconds % 60);
	}
}
