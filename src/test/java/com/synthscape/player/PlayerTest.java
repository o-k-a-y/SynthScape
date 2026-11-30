package com.synthscape.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.synthscape.midi.TrackDecoderTest;
import com.synthscape.song.KeyFinder;
import com.synthscape.song.Song;
import com.synthscape.song.SongParser;
import com.synthscape.style.LiveStyle;
import com.synthscape.style.TestStyles;
import org.junit.Before;
import org.junit.Test;

public class PlayerTest
{
	private final LiveSettings settings = new LiveSettings(TestStyles.synthwave());
	private final Player player = new Player(settings, new LiveStyle(TestStyles.synthwave()));
	// Half a second of one note
	private Song song;

	@Before
	public void before() throws Exception
	{
		song = new SongParser(new KeyFinder()).parse(TrackDecoderTest.NOTE);
	}

	private float render(double seconds)
	{
		float[] out = new float[(int) (seconds * Player.RATE / Player.BLOCK) * Player.BLOCK * 2];
		player.render(out);
		float peak = 0;
		for (float sample : out)
		{
			assertTrue(Float.isFinite(sample));
			peak = Math.max(peak, Math.abs(sample));
		}
		return peak;
	}

	@Test
	public void silentWithNothingToPlay()
	{
		assertEquals(0, render(0.2), 1e-6f);
	}

	@Test
	public void playsThenEnds()
	{
		player.play(song);
		assertTrue(render(0.2) > 0.01f);
		assertEquals(1, player.heldVoices());
		render(0.4);
		assertEquals(0, player.heldVoices());
	}

	@Test
	public void tempoChangesHowLongItTakes()
	{
		settings.update(s -> s.withNotes(s.getNotes().withTempo(2)));
		player.play(song);
		render(0.2);
		assertEquals(0.4, player.positionSeconds(), 0.01);
		render(0.1);
		assertEquals(0, player.heldVoices());
	}

	@Test
	public void settingsApplyToTheNextBlock()
	{
		player.play(song);
		render(0.1);
		settings.update(s -> s.withNotes(s.getNotes().withMuted(0, true)));
		render(0.01);
		assertEquals(0, player.heldVoices());
	}

	@Test
	public void stopLetsNotesGo()
	{
		player.play(song);
		render(0.1);
		player.stop();
		render(0.01);
		assertEquals(0, player.heldVoices());
	}

	@Test
	public void playingAgainStartsOver()
	{
		player.play(song);
		render(0.3);
		player.play(song);
		render(0.1);
		assertEquals(0.1, player.positionSeconds(), 0.01);
		assertEquals(1, player.heldVoices());
	}
}
