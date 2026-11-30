package com.synthscape.style;

import lombok.Value;
import lombok.With;

/**
 * Everything but the wave goes from 0 to 1.
 */
@Value
@With
public class SoundSettings
{
	Wave wave;
	float brightness;
	float release;
	float echo;
	float reverb;
	float volume;
}
