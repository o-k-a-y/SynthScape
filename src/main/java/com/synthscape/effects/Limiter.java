package com.synthscape.effects;

import com.synthscape.style.EffectSettings;

/**
 * Turns down at once when the sound would go over the ceiling, and back up slowly.
 */
class Limiter
{
	private float gain = 1;

	float gainFor(float left, float right, EffectSettings.Limiter settings)
	{
		float peak = Math.max(Math.abs(left), Math.abs(right));
		float wanted = peak > settings.getCeiling() ? settings.getCeiling() / peak : 1;
		gain = wanted < gain ? wanted : gain + (wanted - gain) * settings.getRecovery();
		return gain;
	}
}
