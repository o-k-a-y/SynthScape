package com.synthscape.song;

import static org.junit.Assert.assertEquals;
import com.synthscape.midi.TrackDecoderTest;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;
import org.junit.Test;

public class SongParserTest
{
	private final SongParser parser = new SongParser(new KeyFinder());

	private static void note(Track track, int key, long from, long to) throws Exception
	{
		track.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_ON, 0, key, 100), from));
		track.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_OFF, 0, key, 0), to));
	}

	@Test
	public void readsPackedTracks() throws Exception
	{
		Song song = parser.parse(TrackDecoderTest.NOTE);
		assertEquals(2, song.size());
		assertEquals(ShortMessage.NOTE_ON, song.command(0));
		assertEquals(60, song.data1(0));
		assertEquals(100, song.data2(0));
		assertEquals(0.5, song.seconds(1), 1e-9);
	}

	@Test
	public void tempoChangesAffectOnlyWhatFollows() throws Exception
	{
		Sequence sequence = new Sequence(Sequence.PPQ, 100);
		Track track = sequence.createTrack();
		note(track, 60, 0, 100);
		track.add(new MidiEvent(new MetaMessage(0x51, new byte[]{0x0F, 0x42, 0x40}, 3), 100));
		note(track, 62, 200, 300);
		Song song = parser.fromSequence(sequence);
		assertEquals(0.5, song.seconds(1), 1e-9);
		assertEquals(1.5, song.seconds(2), 1e-9);
		assertEquals(2.5, song.lengthSeconds(), 1e-9);
		assertEquals(0.5f, song.beat(0), 0);
		assertEquals(1f, song.beat(2), 0);
	}

	@Test
	public void mergesTracksInOrder() throws Exception
	{
		Sequence sequence = new Sequence(Sequence.PPQ, 100);
		note(sequence.createTrack(), 60, 0, 300);
		note(sequence.createTrack(), 64, 100, 200);
		Song song = parser.fromSequence(sequence);
		int[] keys = {60, 64, 64, 60};
		for (int i = 0; i < keys.length; i++)
		{
			assertEquals(keys[i], song.data1(i));
		}
	}

	@Test
	public void findsTheKey() throws Exception
	{
		int[] majorScale = {0, 2, 4, 5, 7, 9, 11, 12, 7, 4, 0};
		for (int root = 0; root < 12; root++)
		{
			Sequence sequence = new Sequence(Sequence.PPQ, 100);
			Track track = sequence.createTrack();
			for (int i = 0; i < majorScale.length; i++)
			{
				note(track, 60 + root + majorScale[i], i * 100, i * 100 + 90);
			}
			assertEquals(root, parser.fromSequence(sequence).keyRoot());
		}
	}

	@Test
	public void emptySongIsFine() throws Exception
	{
		Sequence sequence = new Sequence(Sequence.PPQ, 100);
		sequence.createTrack();
		Song song = parser.fromSequence(sequence);
		assertEquals(0, song.size());
		assertEquals(0, song.lengthSeconds(), 0);
	}
}
