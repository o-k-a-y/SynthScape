package com.synthscape.notes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.synthscape.midi.Midi;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.Test;

public class NoteEditorTest
{
	private static final NoteSettings ORIGINAL = NoteSettings.ORIGINAL;

	private final List<String> heard = new ArrayList<>();
	private final int[][] sounding = new int[16][128];
	private final NoteEditor editor = new NoteEditor(new NoteSink()
	{
		@Override
		public void noteOn(int channel, int key, int velocity)
		{
			heard.add("+" + key);
			sounding[channel][key] = 1;
		}

		@Override
		public void noteOff(int channel, int key)
		{
			heard.add("-" + key);
			sounding[channel][key] = 0;
		}

		@Override
		public void releaseChannel(int channel)
		{
			Arrays.fill(sounding[channel], 0);
		}
	});

	private void hears(String... expected)
	{
		assertEquals(Arrays.asList(expected), heard);
	}

	private int soundingNotes()
	{
		return Arrays.stream(sounding).flatMapToInt(Arrays::stream).sum();
	}

	@Test
	public void originalIsUntouched()
	{
		editor.noteOn(0, 60, 100);
		editor.noteOff(0, 60);
		hears("+60", "-60");
	}

	@Test
	public void transposingMidNoteStillEndsTheNoteThatStarted()
	{
		editor.apply(ORIGINAL.withTranspose(3), 0);
		editor.noteOn(0, 60, 100);
		editor.apply(ORIGINAL.withTranspose(-5), 0);
		editor.noteOff(0, 60);
		hears("+63", "-63");
	}

	@Test
	public void drumsKeepTheirKeys()
	{
		editor.apply(ORIGINAL.withTranspose(3).withScale(Scale.MINOR).withArp(ArpMode.EIGHTHS), 0);
		editor.noteOn(Midi.DRUM_CHANNEL, 40, 100);
		hears("+40");
	}

	@Test
	public void outOfRangeNotesFoldByOctaves()
	{
		editor.apply(ORIGINAL.withTranspose(24), 0);
		editor.noteOn(0, 120, 100);
		editor.apply(ORIGINAL.withTranspose(-24), 0);
		editor.noteOn(0, 5, 100);
		hears("+120", "+5");
	}

	@Test
	public void notesMergedByAScaleSoundUntilTheLastEnds()
	{
		editor.apply(ORIGINAL.withScale(Scale.MINOR), 0);
		editor.noteOn(0, 63, 100);
		editor.noteOn(0, 64, 100);
		editor.noteOff(0, 63);
		hears("+63", "+63");
		editor.noteOff(0, 64);
		hears("+63", "+63", "-63");
	}

	@Test
	public void mutingEndsNotesAndUnmutingWaitsForNewOnes()
	{
		editor.noteOn(2, 60, 100);
		editor.apply(ORIGINAL.withMuted(2, true), 0);
		hears("+60", "-60");
		editor.noteOn(2, 62, 100);
		editor.apply(ORIGINAL, 0);
		editor.noteOff(2, 62);
		hears("+60", "-60");
		editor.noteOn(2, 64, 100);
		hears("+60", "-60", "+64");
	}

	@Test
	public void repeatedNoteOnEndsTheFirst()
	{
		editor.noteOn(0, 60, 100);
		editor.noteOn(0, 60, 100);
		editor.noteOff(0, 60);
		hears("+60", "-60", "+60", "-60");
	}

	@Test
	public void unmatchedNoteOffIsIgnored()
	{
		editor.noteOff(0, 60);
		hears();
	}

	@Test
	public void arpeggioCyclesAChord()
	{
		editor.apply(ORIGINAL.withArp(ArpMode.EIGHTHS), 0);
		editor.noteOn(0, 60, 100);
		editor.noteOn(0, 67, 100);
		editor.noteOn(0, 64, 100);
		for (int i = 0; i < 3; i++)
		{
			editor.advance(0.25, 0.5);
		}
		hears("+60", "-60", "+64", "-64", "+67", "-67", "+60");
	}

	@Test
	public void arpeggioLeavesASingleNoteAlone()
	{
		editor.apply(ORIGINAL.withArp(ArpMode.SIXTEENTHS), 0);
		editor.noteOn(0, 60, 100);
		editor.advance(2, 0.5);
		editor.noteOff(0, 60);
		hears("+60", "-60");
	}

	@Test
	public void turningTheArpeggioOffSilencesIt()
	{
		editor.apply(ORIGINAL.withArp(ArpMode.EIGHTHS), 0);
		editor.noteOn(0, 60, 100);
		editor.noteOn(0, 64, 100);
		editor.apply(ORIGINAL, 0);
		assertEquals(0, soundingNotes());
		editor.noteOff(0, 60);
		editor.noteOff(0, 64);
		hears("+60", "-60");
	}

	@Test
	public void nothingSticksHoweverTheControlsMove()
	{
		Random random = new Random(7);
		boolean[][] held = new boolean[16][128];
		for (int i = 0; i < 200_000; i++)
		{
			int channel = random.nextInt(16);
			int key = random.nextInt(128);
			switch (random.nextInt(8))
			{
				case 0:
					editor.apply(new NoteSettings(random.nextInt(49) - 24,
						Scale.values()[random.nextInt(Scale.values().length)], 1,
						ArpMode.values()[random.nextInt(ArpMode.values().length)],
						random.nextInt(1 << 16)), random.nextInt(12));
					break;
				case 1:
					editor.advance(random.nextDouble() * 0.2, 0.5);
					break;
				case 2:
				case 3:
				case 4:
					editor.noteOn(channel, key, 100);
					held[channel][key] = true;
					break;
				default:
					editor.noteOff(channel, key);
					held[channel][key] = false;
			}
		}
		for (int channel = 0; channel < 16; channel++)
		{
			for (int key = 0; key < 128; key++)
			{
				if (held[channel][key])
				{
					editor.noteOff(channel, key);
				}
			}
		}
		assertEquals(0, soundingNotes());
		assertTrue(heard.size() > 1000);
	}
}
