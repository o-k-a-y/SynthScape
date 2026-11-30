package com.synthscape.player;

import com.synthscape.style.Style;
import java.util.function.UnaryOperator;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * The current settings, changed from the interface and read by the render thread without locking.
 */
@Singleton
public class LiveSettings
{
	private volatile Settings current;

	@Inject
	public LiveSettings(Style initial)
	{
		current = Settings.defaultsFor(initial);
	}

	public Settings get()
	{
		return current;
	}

	public synchronized void update(UnaryOperator<Settings> change)
	{
		current = change.apply(current);
	}
}
