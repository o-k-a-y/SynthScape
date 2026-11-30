package com.synthscape.controls;

import com.synthscape.player.Settings;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntFunction;
import lombok.Getter;

@Getter
public class SliderControl extends Control<Integer>
{
	private final int min;
	private final int max;
	private final IntFunction<String> label;

	SliderControl(String name, int min, int max, IntFunction<String> label, Function<Settings, Integer> get,
		BiFunction<Settings, Integer, Settings> set)
	{
		super(name, get, set);
		this.min = min;
		this.max = max;
		this.label = label;
	}

	@Override
	public <R> R accept(ControlVisitor<R> visitor)
	{
		return visitor.slider(this);
	}
}
