package com.synthscape.controls;

import com.synthscape.player.Settings;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import lombok.Getter;

@Getter
public class ChoiceControl<T> extends Control<T>
{
	private final List<T> options;

	ChoiceControl(String name, T[] options, Function<Settings, T> get, BiFunction<Settings, T, Settings> set)
	{
		super(name, get, set);
		this.options = List.of(options);
	}

	@Override
	public <R> R accept(ControlVisitor<R> visitor)
	{
		return visitor.choice(this);
	}
}
