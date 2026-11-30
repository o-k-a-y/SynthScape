package com.synthscape.song;

/**
 * Estimates the tonic from how long each pitch class sounds (Krumhansl-Schmuckler).
 */
public class KeyFinder
{
	private static final double[] MAJOR = {6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88};
	private static final double[] MINOR = {6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17};

	int findRoot(double[] pitchClassSeconds)
	{
		int best = 0;
		double bestScore = Double.NEGATIVE_INFINITY;
		for (int root = 0; root < 12; root++)
		{
			double score = Math.max(correlate(pitchClassSeconds, MAJOR, root),
				correlate(pitchClassSeconds, MINOR, root));
			if (score > bestScore)
			{
				bestScore = score;
				best = root;
			}
		}
		return best;
	}

	private static double correlate(double[] weights, double[] profile, int root)
	{
		double meanW = 0;
		double meanP = 0;
		for (int i = 0; i < 12; i++)
		{
			meanW += weights[i] / 12;
			meanP += profile[i] / 12;
		}
		double top = 0;
		double sumW = 0;
		double sumP = 0;
		for (int i = 0; i < 12; i++)
		{
			double w = weights[(i + root) % 12] - meanW;
			double p = profile[i] - meanP;
			top += w * p;
			sumW += w * w;
			sumP += p * p;
		}
		return sumW == 0 ? 0 : top / Math.sqrt(sumW * sumP);
	}
}
