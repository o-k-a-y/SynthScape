package com.synthscape.player;

import com.synthscape.midi.Midi;
import com.synthscape.notes.NoteEditor;
import com.synthscape.song.Song;
import com.synthscape.synth.Synth;
import javax.sound.midi.ShortMessage;

/**
 * Sends a song's notes to the note editor, and everything else to the synth.
 */
class SongEvents
{
	private final NoteEditor editor;
	private final Synth synth;

	SongEvents(NoteEditor editor, Synth synth)
	{
		this.editor = editor;
		this.synth = synth;
	}

	void send(Song song, int event)
	{
		int channel = song.channel(event);
		int data1 = song.data1(event);
		int data2 = song.data2(event);
		switch (song.command(event))
		{
			case ShortMessage.NOTE_ON:
				noteOn(channel, data1, data2);
				break;
			case ShortMessage.NOTE_OFF:
				editor.noteOff(channel, data1);
				break;
			case ShortMessage.CONTROL_CHANGE:
				controller(channel, data1, data2);
				break;
			case ShortMessage.PROGRAM_CHANGE:
				synth.program(channel, data1);
				break;
			case ShortMessage.PITCH_BEND:
				synth.pitchBend(channel, data2 << 7 | data1);
				break;
		}
	}

	private void noteOn(int channel, int key, int velocity)
	{
		if (velocity > 0)
		{
			editor.noteOn(channel, key, velocity);
		}
		else
		{
			// A silent note on is a note off
			editor.noteOff(channel, key);
		}
	}

	private void controller(int channel, int number, int value)
	{
		switch (number)
		{
			case Midi.CC_ALL_NOTES_OFF:
				editor.allNotesOff(channel);
				break;
			case Midi.CC_ALL_SOUND_OFF:
				editor.allNotesOff(channel);
				synth.releaseChannel(channel);
				break;
			default:
				synth.controller(channel, number, value);
		}
	}
}
