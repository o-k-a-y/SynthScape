package com.synthscape.song;

import com.synthscape.midi.Midi;
import com.synthscape.midi.TrackDecoder;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.inject.Inject;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;

/**
 * Turns a packed track into a {@link Song}. Too slow for the client and render threads.
 */
public class SongParser
{
	private final KeyFinder keyFinder;

	@Inject
	public SongParser(KeyFinder keyFinder)
	{
		this.keyFinder = keyFinder;
	}

	public Song parse(byte[] packed) throws InvalidMidiDataException, IOException
	{
		return fromSequence(MidiSystem.getSequence(new ByteArrayInputStream(TrackDecoder.decode(packed))));
	}

	Song fromSequence(Sequence sequence)
	{
		List<MidiEvent> events = merge(sequence);
		SongBuilder builder = new SongBuilder(sequence.getResolution());
		for (MidiEvent event : events)
		{
			builder.advanceTo(event.getTick());
			if (event.getMessage() instanceof MetaMessage)
			{
				MetaMessage meta = (MetaMessage) event.getMessage();
				if (meta.getType() == Midi.META_TEMPO)
				{
					builder.tempo(meta.getData());
				}
			}
			else if (event.getMessage() instanceof ShortMessage)
			{
				builder.add((ShortMessage) event.getMessage());
			}
		}
		return builder.build(keyFinder);
	}

	private static List<MidiEvent> merge(Sequence sequence)
	{
		List<MidiEvent> events = new ArrayList<>();
		for (Track track : sequence.getTracks())
		{
			for (int i = 0; i < track.size(); i++)
			{
				events.add(track.get(i));
			}
		}
		// Stable, so events at the same tick keep their track's order
		events.sort(Comparator.comparingLong(MidiEvent::getTick));
		return events;
	}
}
