package com.synthscape.synth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.synthscape.style.Instrument;
import com.synthscape.style.LiveStyle;
import com.synthscape.style.SoundSettings;
import com.synthscape.style.TestStyles;
import com.synthscape.style.Wave;
import org.junit.Test;

public class SynthTest
{
	private static final int RATE = 44100;
	private static final int BLOCK = 32;

	private final SoundSettings sound = new SoundSettings(Wave.MIXED, 0.5f, 0.5f, 0, 0, 1);
	// A plain sustained sine, so that what's measured is the synth rather than a style
	private final Synth synth = new Synth(RATE, new LiveStyle(TestStyles.playing(
		new Instrument(Wave.SINE, 0, 0, 0.002f, 0.1f, 1, 0.05f, 12000, 0, 0, 1, 0))));

	private float[] render(double seconds, SoundSettings settings)
	{
		int blocks = (int) (seconds * RATE / BLOCK);
		float[] out = new float[blocks * BLOCK];
		for (int b = 0; b < blocks; b++)
		{
			AudioBlock block = new AudioBlock(BLOCK);
			synth.render(block, settings);
			System.arraycopy(block.left, 0, out, b * BLOCK, BLOCK);
		}
		return out;
	}

	private static double frequency(float[] samples)
	{
		int crossings = 0;
		for (int i = 1; i < samples.length; i++)
		{
			if (samples[i - 1] < 0 && samples[i] >= 0)
			{
				crossings++;
			}
		}
		return crossings / ((double) samples.length / RATE);
	}

	private static float peak(float[] samples)
	{
		float peak = 0;
		for (float sample : samples)
		{
			assertTrue(Float.isFinite(sample));
			peak = Math.max(peak, Math.abs(sample));
		}
		return peak;
	}

	@Test
	public void playsInTune()
	{
		synth.noteOn(0, 69, 100);
		assertEquals(440, frequency(render(4, sound)), 1);
	}

	@Test
	public void bendsPitch()
	{
		synth.pitchBend(0, 16383);
		synth.noteOn(0, 69, 100);
		assertEquals(440 * Math.pow(2, 2 / 12.0), frequency(render(4, sound)), 1);
	}

	@Test
	public void fallsSilentAfterNoteOff()
	{
		synth.noteOn(0, 60, 100);
		assertTrue(peak(render(0.1, sound)) > 0.01f);
		synth.noteOff(0, 60);
		render(1, sound);
		assertEquals(0, synth.activeVoices());
		assertEquals(0, peak(render(0.1, sound)), 0);
	}

	@Test
	public void pedalHoldsNotesUntilItLifts()
	{
		synth.controller(0, 64, 127);
		synth.noteOn(0, 60, 100);
		synth.noteOff(0, 60);
		assertEquals(1, synth.heldVoices());
		synth.controller(0, 64, 0);
		assertEquals(0, synth.heldVoices());
	}

	@Test
	public void releasingAChannelBeatsThePedal()
	{
		synth.controller(0, 64, 127);
		synth.noteOn(0, 60, 100);
		synth.noteOff(0, 60);
		synth.releaseChannel(0);
		assertEquals(0, synth.heldVoices());
	}

	@Test
	public void neverUsesMoreThanItsVoices()
	{
		for (int key = 0; key < 128; key++)
		{
			synth.noteOn(0, key, 100);
			render(0.002, sound);
		}
		assertEquals(Synth.VOICES, synth.activeVoices());
	}

	@Test
	public void volumeAndExpressionScaleTheSound()
	{
		synth.controller(0, 7, 127);
		synth.noteOn(0, 60, 100);
		render(0.1, sound);
		float full = peak(render(0.2, sound));
		synth.controller(0, 11, 64);
		render(0.05, sound);
		assertTrue(peak(render(0.2, sound)) < full * 0.4f);
	}

	@Test
	public void everyWaveAndExtremeStaysFinite()
	{
		for (Wave wave : Wave.values())
		{
			for (float brightness = 0; brightness <= 1; brightness += 0.5f)
			{
				for (int key : new int[]{0, 60, 127})
				{
					synth.noteOn(0, key, 127);
					peak(render(0.05, new SoundSettings(wave, brightness, 1, 0, 0, 1)));
					synth.noteOff(0, key);
				}
			}
		}
	}

	@Test
	public void everyDrumSoundsAndEnds()
	{
		for (int key = 0; key < 128; key++)
		{
			synth.noteOn(9, key, 100);
			assertTrue("drum " + key, peak(render(0.1, sound)) > 0.001f);
			assertEquals("drum " + key, 0, peak(tail()), 0.001f);
		}
	}

	private float[] tail()
	{
		render(2, sound);
		return render(0.1, sound);
	}
}
