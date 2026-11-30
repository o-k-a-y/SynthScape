package com.synthscape.effects;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.synthscape.style.LiveStyle;
import com.synthscape.style.SoundSettings;
import com.synthscape.style.TestStyles;
import com.synthscape.style.Wave;
import com.synthscape.synth.AudioBlock;
import org.junit.Test;

public class EffectsChainTest
{
	private static final int BLOCK = 32;

	private final EffectsChain effects = new EffectsChain(44100, new LiveStyle(TestStyles.synthwave()));

	private float run(int blocks, float input, SoundSettings sound, double beat)
	{
		float peak = 0;
		for (int b = 0; b < blocks; b++)
		{
			AudioBlock block = new AudioBlock(BLOCK);
			float[] left = block.left;
			float[] right = block.right;
			for (int i = 0; i < BLOCK; i++)
			{
				left[i] = right[i] = block.sendLeft[i] = block.sendRight[i] = (i & 8) == 0 ? input : -input;
			}
			effects.process(block, sound, beat);
			for (int i = 0; i < BLOCK; i++)
			{
				assertTrue(Float.isFinite(left[i]) && Float.isFinite(right[i]));
				peak = Math.max(peak, Math.max(Math.abs(left[i]), Math.abs(right[i])));
			}
		}
		return peak;
	}

	@Test
	public void neverExceedsTheCeiling()
	{
		assertTrue(run(5000, 20, new SoundSettings(Wave.SAW, 1, 1, 1, 1, 1), 0.5) <= 0.951f);
	}

	@Test
	public void echoAndReverbDieAway()
	{
		SoundSettings sound = new SoundSettings(Wave.SAW, 1, 1, 1, 1, 1);
		run(1000, 1, sound, 0.5);
		run(40_000, 0, sound, 0.5);
		assertEquals(0, run(100, 0, sound, 0.5), 0.01f);
	}

	@Test
	public void zeroVolumeIsSilent()
	{
		SoundSettings sound = new SoundSettings(Wave.SAW, 1, 1, 1, 1, 0);
		run(1000, 1, sound, 0.5);
		assertEquals(0, run(1000, 1, sound, 0.5), 1e-6f);
	}

	@Test
	public void survivesExtremeBeats()
	{
		SoundSettings sound = new SoundSettings(Wave.SAW, 1, 1, 1, 1, 1);
		run(3000, 1, sound, 100);
		run(3000, 1, sound, 0);
	}
}
