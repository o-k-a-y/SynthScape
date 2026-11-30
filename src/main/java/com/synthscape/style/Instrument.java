package com.synthscape.style;

import lombok.Value;

/**
 * How a pitched instrument sounds. Times are in seconds.
 */
@Value
public class Instrument
{
	Wave wave;
	/** How far apart the two oscillators are. */
	float detuneCents;
	/** Level of a sine an octave down. */
	float sub;
	float attack;
	float decay;
	/** The level held after the decay, 0 to 1. */
	float sustain;
	float release;
	/** Where the filter sits at middle C. */
	float cutoffHz;
	/** How far the start of a note opens the filter. */
	float sweepOctaves;
	float resonance;
	float gain;
	/** How much goes to echo and reverb. */
	float send;
}
