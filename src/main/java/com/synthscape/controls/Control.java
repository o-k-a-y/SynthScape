package com.synthscape.controls;

import com.synthscape.player.Settings;
import java.util.function.BiFunction;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Something the player can set: what it's called, and how to read and change it.
 */
@Getter
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public abstract class Control<T>
{
	private final String name;
	@Getter(AccessLevel.NONE)
	private final Function<Settings, T> get;
	@Getter(AccessLevel.NONE)
	private final BiFunction<Settings, T, Settings> set;

	public T read(Settings settings)
	{
		return get.apply(settings);
	}

	public Settings change(Settings settings, T value)
	{
		return set.apply(settings, value);
	}

	public abstract <R> R accept(ControlVisitor<R> visitor);
}
