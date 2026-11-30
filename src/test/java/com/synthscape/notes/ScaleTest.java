package com.synthscape.notes;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import java.util.stream.IntStream;
import org.junit.Test;

public class ScaleTest
{
	private static int[] applied(Scale scale, int root, int... keys)
	{
		return IntStream.of(keys).map(key -> scale.apply(key, root)).toArray();
	}

	@Test
	public void originalChangesNothing()
	{
		for (int key = 0; key < 128; key++)
		{
			assertEquals(key, Scale.ORIGINAL.apply(key, key % 12));
		}
	}

	@Test
	public void majorBecomesParallelMinor()
	{
		assertArrayEquals(new int[]{60, 62, 63, 65, 67, 68, 70},
			applied(Scale.MINOR, 0, 60, 62, 64, 65, 67, 69, 71));
	}

	@Test
	public void minorBecomesParallelMajor()
	{
		assertArrayEquals(new int[]{60, 62, 64, 65, 67, 69, 71},
			applied(Scale.MAJOR, 0, 60, 62, 63, 65, 67, 68, 70));
	}

	@Test
	public void followsTheRoot()
	{
		assertArrayEquals(new int[]{62, 65}, applied(Scale.MINOR, 2, 62, 66));
	}

	@Test
	public void applyingTwiceChangesNothingMore()
	{
		for (Scale scale : Scale.values())
		{
			for (int key = 12; key < 116; key++)
			{
				int once = scale.apply(key, 5);
				assertEquals(once, scale.apply(once, 5));
			}
		}
	}
}
