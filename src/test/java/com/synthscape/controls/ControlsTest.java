package com.synthscape.controls;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.synthscape.player.Settings;
import com.synthscape.style.TestStyles;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class ControlsTest
{
	private final Controls controls = new Controls();
	private final Settings defaults = Settings.defaultsFor(TestStyles.synthwave());

	private List<Control<?>> all()
	{
		List<Control<?>> all = new ArrayList<>(controls.notes());
		all.addAll(controls.parts());
		all.addAll(controls.sound());
		return all;
	}

	@Test
	public void everyControlReadsBackWhatItWasSetTo()
	{
		for (Control<?> control : all())
		{
			assertTrue(control.getName(), control.accept(new ReadsBack()));
		}
	}

	@Test
	public void controlsDoNotDisturbEachOther()
	{
		for (Control<?> changed : all())
		{
			Settings after = changed.accept(new Changes());
			for (Control<?> other : all())
			{
				if (!other.getName().equals(changed.getName()))
				{
					assertEquals(changed.getName() + " moved " + other.getName(),
						other.read(defaults), other.read(after));
				}
			}
		}
	}

	private class ReadsBack implements ControlVisitor<Boolean>
	{
		@Override
		public Boolean slider(SliderControl control)
		{
			for (int value = control.getMin(); value <= control.getMax(); value++)
			{
				if (control.read(control.change(defaults, value)) != value || control.getLabel().apply(value).isEmpty())
				{
					return false;
				}
			}
			return true;
		}

		@Override
		public <T> Boolean choice(ChoiceControl<T> control)
		{
			return control.getOptions().stream()
				.allMatch(option -> control.read(control.change(defaults, option)) == option);
		}

		@Override
		public Boolean toggle(ToggleControl control)
		{
			return control.read(control.change(defaults, true)) && !control.read(control.change(defaults, false));
		}
	}

	private class Changes implements ControlVisitor<Settings>
	{
		@Override
		public Settings slider(SliderControl control)
		{
			return control.change(defaults, control.getMax());
		}

		@Override
		public <T> Settings choice(ChoiceControl<T> control)
		{
			return control.change(defaults, control.getOptions().get(control.getOptions().size() - 1));
		}

		@Override
		public Settings toggle(ToggleControl control)
		{
			return control.change(defaults, false);
		}
	}
}
