package com.synthscape.style;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * The current style, replaced from the interface and read by the render thread without locking.
 */
@Singleton
public class LiveStyle
{
	private volatile Style current;

	@Inject
	public LiveStyle(Style initial)
	{
		current = initial;
	}

	public Style get()
	{
		return current;
	}

	public void set(Style style)
	{
		current = style;
	}
}
