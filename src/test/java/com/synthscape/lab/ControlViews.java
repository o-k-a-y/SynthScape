package com.synthscape.lab;

import com.synthscape.controls.ChoiceControl;
import com.synthscape.controls.Control;
import com.synthscape.controls.ControlVisitor;
import com.synthscape.controls.SliderControl;
import com.synthscape.controls.ToggleControl;
import com.synthscape.player.LiveSettings;
import com.synthscape.player.Settings;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import javax.inject.Inject;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;

/**
 * Draws controls with Swing and keeps them showing the current settings.
 */
class ControlViews implements ControlVisitor<JComponent>
{
	private final LiveSettings settings;
	private final List<Runnable> refreshers = new ArrayList<>();
	private boolean refreshing;

	@Inject
	ControlViews(LiveSettings settings)
	{
		this.settings = settings;
	}

	@Override
	public JComponent slider(SliderControl control)
	{
		JSlider slider = new JSlider(control.getMin(), control.getMax());
		JLabel value = new JLabel();
		value.setPreferredSize(new Dimension(52, 18));
		slider.addChangeListener(e -> set(control, slider.getValue()));
		refreshers.add(() ->
		{
			slider.setValue(control.read(settings.get()));
			value.setText(control.getLabel().apply(slider.getValue()));
		});
		JPanel panel = new JPanel(new BorderLayout());
		panel.add(slider, BorderLayout.CENTER);
		panel.add(value, BorderLayout.EAST);
		return panel;
	}

	@Override
	public <T> JComponent choice(ChoiceControl<T> control)
	{
		JComboBox<T> box = new JComboBox<>();
		control.getOptions().forEach(box::addItem);
		box.addActionListener(e -> set(control, box.getItemAt(box.getSelectedIndex())));
		refreshers.add(() -> box.setSelectedItem(control.read(settings.get())));
		return box;
	}

	@Override
	public JComponent toggle(ToggleControl control)
	{
		JCheckBox box = new JCheckBox(control.getName());
		box.addActionListener(e -> set(control, box.isSelected()));
		refreshers.add(() -> box.setSelected(control.read(settings.get())));
		return box;
	}

	private <T> void set(Control<T> control, T value)
	{
		change(s -> control.change(s, value));
	}

	// Showing a setting fires the same events as changing it, so those are ignored
	void change(UnaryOperator<Settings> change)
	{
		if (!refreshing)
		{
			settings.update(change);
			refresh();
		}
	}

	void refresh()
	{
		refreshing = true;
		refreshers.forEach(Runnable::run);
		refreshing = false;
	}
}
