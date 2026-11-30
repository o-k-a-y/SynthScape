package com.synthscape.synth;

import lombok.experimental.UtilityClass;

@UtilityClass
public class Sine
{
	private final float TWO_PI = (float) (2 * Math.PI);

	/**
	 * A fast parabolic approximation.
	 *
	 * @param phase 0 to 1 for a whole cycle
	 */
	public float at(float phase)
	{
		float x = phase * TWO_PI;
		x = x > Math.PI ? x - TWO_PI : x;
		float y = 1.27323954f * x - 0.405284735f * x * Math.abs(x);
		return 0.225f * (y * Math.abs(y) - y) + y;
	}
}
