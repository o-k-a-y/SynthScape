package com.synthscape.effects;

import com.synthscape.style.EffectSettings;
import com.synthscape.style.LiveStyle;
import com.synthscape.style.SoundSettings;
import com.synthscape.synth.AudioBlock;

/**
 * Chorus on the dry sound; echo and reverb on what's sent to them; then volume and a limiter. Only for the
 * render thread, and doesn't allocate once built.
 */
public class EffectsChain
{
	private static final int STEREO_SPREAD = 23;
	// Too small to hear; keeps the reverb's tail from slowing the processor down as it fades
	private static final float ANTI_DENORMAL = 1e-18f;

	private final LiveStyle style;
	private final Chorus chorus;
	private final Echo echo;
	private final Reverb reverbLeft;
	private final Reverb reverbRight;
	private final Limiter limiter = new Limiter();
	private final SmoothedValue volume = new SmoothedValue();
	private final SmoothedValue echoAmount = new SmoothedValue();
	private final SmoothedValue reverbAmount = new SmoothedValue();

	public EffectsChain(float rate, LiveStyle style)
	{
		this.style = style;
		chorus = new Chorus(rate);
		echo = new Echo(rate);
		reverbLeft = new Reverb(rate, 0);
		reverbRight = new Reverb(rate, STEREO_SPREAD);
	}

	/**
	 * Replaces the dry sound with the finished one.
	 *
	 * @param beat in seconds, which the echo keeps time with
	 */
	public void process(AudioBlock block, SoundSettings sound, double beat)
	{
		EffectSettings settings = style.get().getEffects();
		EffectSettings.Echo echoSettings = settings.getEcho();
		EffectSettings.Reverb reverbSettings = settings.getReverb();
		echo.startBlock(echoSettings, sound.getEcho(), beat, block.frames);
		volume.startBlock(sound.getVolume() * sound.getVolume() * settings.getOutputGain(), block.frames);
		echoAmount.startBlock(sound.getEcho(), block.frames);
		reverbAmount.startBlock(sound.getReverb(), block.frames);
		float room = reverbSettings.getMinRoom()
			+ (reverbSettings.getMaxRoom() - reverbSettings.getMinRoom()) * sound.getReverb();

		for (int i = 0; i < block.frames; i++)
		{
			chorus.advance(settings.getChorus());
			float left = chorus.left(block.left[i], settings.getChorus());
			float right = chorus.right(block.right[i], settings.getChorus());

			echo.process(block.sendLeft[i], block.sendRight[i], echoSettings);
			float echoGain = echoAmount.next();
			left += echo.left() * echoGain * echoSettings.getLevel();
			right += echo.right() * echoGain * echoSettings.getLevel();

			float toReverb = block.sendLeft[i] + block.sendRight[i]
				+ (echo.left() + echo.right()) * echoGain * echoSettings.getToReverb();
			float reverbIn = toReverb * reverbSettings.getInput() + ANTI_DENORMAL;
			float reverbGain = reverbAmount.next() * reverbSettings.getLevel();
			left += reverbLeft.process(reverbIn, reverbSettings, room) * reverbGain;
			right += reverbRight.process(reverbIn, reverbSettings, room) * reverbGain;

			float gain = volume.next();
			left *= gain;
			right *= gain;
			float limit = limiter.gainFor(left, right, settings.getLimiter());
			block.left[i] = left * limit;
			block.right[i] = right * limit;
		}
	}
}
