package com.synthscape.controls;

import com.synthscape.player.Settings;
import java.util.function.BiFunction;
import java.util.function.Function;

public class ToggleControl extends Control<Boolean>
{
	ToggleControl(String name, Function<Settings, Boolean> get, BiFunction<Settings, Boolean, Settings> set)
	{
		super(name, get, set);
	}

	@Override
	public <R> R accept(ControlVisitor<R> visitor)
	{
		return visitor.toggle(this);
	}
}
