package com.synthscape.audio;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import java.io.ByteArrayInputStream;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Patch;
import javax.sound.midi.Soundbank;
import org.junit.Test;

public class ChiptuneSoundfontTest
{
	@Test
	public void loadsWithEveryProgramAndDrums() throws Exception
	{
		Soundbank bank = MidiSystem.getSoundbank(new ByteArrayInputStream(ChiptuneSoundfont.generate()));
		assertEquals(129, bank.getInstruments().length);
		for (int program = 0; program < 128; program++)
		{
			assertNotNull(bank.getInstrument(new Patch(0, program)));
		}
	}

	@Test
	public void isDeterministic()
	{
		assertArrayEquals(ChiptuneSoundfont.generate(), ChiptuneSoundfont.generate());
	}
}
