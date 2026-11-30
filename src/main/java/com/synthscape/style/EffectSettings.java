package com.synthscape.style;

import lombok.Value;

/**
 * A style's effects. The player's controls work within these.
 */
@Value
public class EffectSettings
{
	Chorus chorus;
	Echo echo;
	Reverb reverb;
	Limiter limiter;
	float outputGain;

	@Value
	public static class Chorus
	{
		float mix;
		float rateHz;
		float depthSeconds;
		float delaySeconds;
	}

	@Value
	public static class Echo
	{
		/** The time between repeats. */
		float beats;
		float level;
		float minFeedback;
		float maxFeedback;
		/** How much treble each repeat keeps. */
		float tone;
		/** How much of the right side goes straight into the echo. */
		float crossfeed;
		float toReverb;
	}

	@Value
	public static class Reverb
	{
		float level;
		float minRoom;
		float maxRoom;
		/** How much treble the tail keeps. */
		float tone;
		float input;
	}

	@Value
	public static class Limiter
	{
		float ceiling;
		float recovery;
	}
}
