package com.synthscape.style;

import com.google.gson.Gson;
import com.synthscape.midi.Midi;
import java.io.IOException;
import java.util.Arrays;

/**
 * Styles for tests to inject.
 */
public class TestStyles
{
	public static Style synthwave()
	{
		try
		{
			return new StyleLoader(new Gson()).loadBuiltIn("synthwave");
		}
		catch (IOException | InvalidStyleException e)
		{
			throw new AssertionError(e);
		}
	}

	/**
	 * One instrument for every program, with Synthwave's drums and effects.
	 */
	public static Style playing(Instrument instrument)
	{
		Style base = synthwave();
		Instrument[] instruments = new Instrument[Midi.PROGRAMS];
		Arrays.fill(instruments, instrument);
		Drum[] drums = new Drum[Midi.KEYS];
		Arrays.setAll(drums, base::drum);
		return new Style("Test", base.getDefaults(), base.getEffects(), instruments, drums);
	}
}
