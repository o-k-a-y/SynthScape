package com.synthscape.lab;

import com.synthscape.controls.Control;
import com.synthscape.controls.Controls;
import com.synthscape.notes.NoteSettings;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.List;
import javax.inject.Inject;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * Lays out the lab.
 */
class LabWindow
{
	private static final int GAP = 8;
	private static final int PART_ROWS = 2;
	private static final int STATUS_REFRESH_MILLIS = 200;

	private final LabSession session;
	private final CacheSongs songs;
	private final Controls controls;
	private final ControlViews views;

	@Inject
	LabWindow(LabSession session, CacheSongs songs, Controls controls, ControlViews views)
	{
		this.session = session;
		this.songs = songs;
		this.controls = controls;
		this.views = views;
	}

	JComponent build()
	{
		JPanel middle = new JPanel();
		middle.setLayout(new BoxLayout(middle, BoxLayout.Y_AXIS));
		middle.add(labelled("Notes", controls.notes()));
		middle.add(Box.createVerticalStrut(GAP));
		middle.add(grid("Parts", controls.parts()));
		middle.add(Box.createVerticalStrut(GAP));
		middle.add(labelled("Sound", controls.sound()));

		JPanel root = new JPanel(new BorderLayout(GAP, GAP));
		root.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
		root.add(new SongPicker(songs.list(), session::play), BorderLayout.WEST);
		root.add(middle, BorderLayout.CENTER);
		root.add(bottom(), BorderLayout.SOUTH);
		views.refresh();
		return root;
	}

	private JComponent labelled(String title, List<Control<?>> group)
	{
		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBorder(BorderFactory.createTitledBorder(title));
		Insets insets = new Insets(2, 6, 2, 6);
		for (int row = 0; row < group.size(); row++)
		{
			JLabel label = new JLabel(group.get(row).getName());
			label.setPreferredSize(new Dimension(80, 18));
			panel.add(label, new GridBagConstraints(0, row, 1, 1, 0, 0, GridBagConstraints.WEST,
				GridBagConstraints.NONE, insets, 0, 0));
			panel.add(group.get(row).accept(views), new GridBagConstraints(1, row, 1, 1, 1, 0,
				GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, insets, 0, 0));
		}
		return panel;
	}

	private JComponent grid(String title, List<Control<?>> group)
	{
		JPanel panel = new JPanel(new GridLayout(PART_ROWS, 0));
		panel.setBorder(BorderFactory.createTitledBorder(title));
		group.forEach(control -> panel.add(control.accept(views)));
		return panel;
	}

	private JComponent bottom()
	{
		JLabel status = new JLabel();
		new Timer(STATUS_REFRESH_MILLIS, e -> status.setText(session.status())).start();

		JPanel buttons = new JPanel();
		buttons.add(button("Restart", session::restart));
		buttons.add(button("Stop", session::stop));
		buttons.add(button("Reset notes", () -> views.change(s -> s.withNotes(NoteSettings.ORIGINAL))));
		buttons.add(button("Reset sound", () -> views.change(s -> s.withSound(session.style().getDefaults()))));
		buttons.add(button("Reload style", session::reloadStyle));

		JPanel panel = new JPanel(new BorderLayout());
		panel.add(status, BorderLayout.CENTER);
		panel.add(buttons, BorderLayout.SOUTH);
		return panel;
	}

	private static JButton button(String text, Runnable action)
	{
		JButton button = new JButton(text);
		button.addActionListener(e -> action.run());
		return button;
	}
}
