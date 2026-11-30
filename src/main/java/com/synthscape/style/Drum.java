package com.synthscape.style;

import lombok.Value;

/**
 * How a drum sounds: a tone that falls in pitch, plus noise. Times are in seconds.
 */
@Value
public class Drum
{
	float tone;
	float toneSeconds;
	float fromHz;
	float toHz;
	float sweepSeconds;
	float noise;
	float noiseSeconds;
	/** 0 keeps the whole noise; nearer 1 keeps only its top end. */
	float noiseHighpass;
	/** How much goes to echo and reverb. */
	float send;
	/** For drums that change pitch with the key: the key the frequencies are for. */
	int tunedFromKey;
	/** 0 if the drum sounds the same on every key. */
	int keysPerOctave;
	int highestKey;

	public float pitchFactor(int key)
	{
		return keysPerOctave == 0 ? 1
			: (float) Math.pow(2, (Math.min(key, highestKey) - tunedFromKey) / (float) keysPerOctave);
	}
}
