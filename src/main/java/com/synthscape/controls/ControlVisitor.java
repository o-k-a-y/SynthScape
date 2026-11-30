package com.synthscape.controls;

/**
 * Handles each kind of control. An interface implements this to draw them.
 */
public interface ControlVisitor<R>
{
	R slider(SliderControl control);

	<T> R choice(ChoiceControl<T> control);

	R toggle(ToggleControl control);
}
