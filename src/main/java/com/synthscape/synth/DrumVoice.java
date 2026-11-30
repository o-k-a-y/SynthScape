package com.synthscape.synth;

import com.synthscape.style.Drum;

/**
 * One drum hit.
 */
class DrumVoice
{
	private static final float SILENCE = 0.0005f;
	private static final float FADE_IN_STEP = 0.02f;
	private static final float DECAY_SHAPE = 5;
	private static final float SWEEP_SHAPE = 4;

	private final float rate;
	private int random = 1;
	private boolean active;
	private long age;
	private float gainLeft;
	private float gainRight;
	private float send;
	private float tone;
	private float toneDecay;
	private float noise;
	private float noiseDecay;
	private float hz;
	private float endHz;
	private float sweep;
	private float phase;
	private float smoothed;
	private float smoothing;
	private float fadeIn;

	DrumVoice(float rate)
	{
		this.rate = rate;
	}

	void start(Drum drum, int key, float gain, float pan, long newAge)
	{
		age = newAge;
		active = true;
		float angle = (pan + 1) * (float) Math.PI / 4;
		gainLeft = gain * (float) Math.cos(angle);
		gainRight = gain * (float) Math.sin(angle);
		send = drum.getSend();
		tone = drum.getTone();
		toneDecay = decay(DECAY_SHAPE, drum.getToneSeconds());
		noise = drum.getNoise();
		noiseDecay = decay(DECAY_SHAPE, drum.getNoiseSeconds());
		float pitch = drum.pitchFactor(key);
		hz = drum.getFromHz() * pitch;
		endHz = drum.getToHz() * pitch;
		sweep = decay(SWEEP_SHAPE, drum.getSweepSeconds());
		smoothing = 0.05f + drum.getNoiseHighpass() * 0.5f;
		smoothed = 0;
		phase = 0;
		fadeIn = 0;
	}

	private float decay(float shape, float seconds)
	{
		return (float) Math.exp(-shape / (seconds * rate));
	}

	boolean isActive()
	{
		return active;
	}

	boolean isOlderThan(DrumVoice other)
	{
		return age < other.age;
	}

	void render(AudioBlock out)
	{
		for (int i = 0; i < out.frames; i++)
		{
			float white = nextNoise();
			smoothed += (white - smoothed) * smoothing;
			hz = endHz + (hz - endHz) * sweep;
			phase += hz / rate;
			if (phase >= 1)
			{
				phase -= 1;
			}
			tone *= toneDecay;
			noise *= noiseDecay;
			fadeIn = Math.min(1, fadeIn + FADE_IN_STEP);
			float value = (Sine.at(phase) * tone + (white - smoothed) * noise) * fadeIn;
			out.add(i, value * gainLeft, value * gainRight, send);
		}
		active = tone + noise > SILENCE;
	}

	// xorshift
	private float nextNoise()
	{
		random ^= random << 13;
		random ^= random >>> 17;
		random ^= random << 5;
		return random * (1f / Integer.MAX_VALUE);
	}
}
