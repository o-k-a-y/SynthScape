package com.synthscape.midi;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import java.io.ByteArrayInputStream;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import org.junit.Test;

/**
 * Uses hand-made data, since the game's can't be committed.
 */
public class TrackDecoderTest
{
	// One track: tempo, note on, note off a beat later, end. Each kind of value is stored in its own block
	public static final byte[] NOTE = {
		23, 0, 1, 7,           // opcodes
		0, 0, 96, 0,           // delta times
		60, 0,                 // note numbers, as differences
		100,                   // note on velocity
		64,                    // note off velocity
		0x07, (byte) 0xA1, 0x20, // tempo, 500000 us per beat
		1, 0, 96               // track count, division
	};

	@Test
	public void convertsToStandardMidi() throws Exception
	{
		byte[] expected = {
			'M', 'T', 'h', 'd', 0, 0, 0, 6, 0, 0, 0, 1, 0, 96,
			'M', 'T', 'r', 'k', 0, 0, 0, 19,
			0, (byte) 0xFF, 81, 3, 0x07, (byte) 0xA1, 0x20,
			0, (byte) 0x90, 60, 100,
			96, (byte) 0x80, 60, 64,
			0, (byte) 0xFF, 47, 0
		};
		assertArrayEquals(expected, TrackDecoder.decode(NOTE));
	}

	@Test
	public void resultLoadsWithTheRightLength() throws Exception
	{
		Sequence sequence = MidiSystem.getSequence(new ByteArrayInputStream(TrackDecoder.decode(NOTE)));
		assertEquals(500_000, sequence.getMicrosecondLength());
	}

	@Test(expected = InvalidMidiDataException.class)
	public void emptyIsRejected() throws Exception
	{
		TrackDecoder.decode(new byte[0]);
	}

	@Test(expected = InvalidMidiDataException.class)
	public void unknownOpcodeIsRejected() throws Exception
	{
		TrackDecoder.decode(new byte[]{9, 1, 0, 96});
	}

	@Test
	public void truncatedIsNeverAnUncheckedFailure()
	{
		for (int length = 0; length < NOTE.length; length++)
		{
			try
			{
				TrackDecoder.decode(java.util.Arrays.copyOf(NOTE, length));
			}
			catch (InvalidMidiDataException expected)
			{
				// Either outcome is fine; anything else fails the test
			}
		}
	}
}
