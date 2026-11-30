package com.synthscape.lab;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * A searchable list of songs.
 */
class SongPicker extends JPanel
{
	private final List<SongEntry> songs;
	private final DefaultListModel<SongEntry> shown = new DefaultListModel<>();

	SongPicker(List<SongEntry> songs, Consumer<SongEntry> onPick)
	{
		super(new BorderLayout(4, 4));
		this.songs = songs;

		JTextField search = new JTextField();
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				filter(search.getText());
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				filter(search.getText());
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				filter(search.getText());
			}
		});

		JList<SongEntry> list = new JList<>(shown);
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.addListSelectionListener(e ->
		{
			if (!e.getValueIsAdjusting() && list.getSelectedValue() != null)
			{
				onPick.accept(list.getSelectedValue());
			}
		});
		filter("");

		add(search, BorderLayout.NORTH);
		add(new JScrollPane(list), BorderLayout.CENTER);
		setPreferredSize(new Dimension(230, 0));
	}

	private void filter(String text)
	{
		shown.clear();
		songs.stream()
			.filter(song -> song.toString().toLowerCase().contains(text.trim().toLowerCase()))
			.forEach(shown::addElement);
	}
}
