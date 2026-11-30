package com.synthscape.audio;

import com.synthscape.Vibe;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;
import javax.sound.midi.Soundbank;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.SysexMessage;

/**
 * Plays a sequence through the JDK's synth so decoding can be checked by ear, in developer mode only.
 * Chiptune has its own soundfont; the other vibes use the JDK's sounds for now. Opening the synth blocks, so
 * this must not be used on the client thread. To be replaced by the real engine.
 */
class PreviewPlayer
{
	private Synthesizer synth;
	private Sequencer sequencer;
	private Receiver receiver;
	private Vibe vibe;
	private Soundbank chiptune;
	// What's loaded now; null when that's the JDK's default
	private Soundbank loaded;
	private boolean closed;

	synchronized void play(Sequence sequence, int volume)
		throws MidiUnavailableException, InvalidMidiDataException, IOException
	{
		if (closed)
		{
			return;
		}
		if (sequencer == null)
		{
			open();
		}
		sequencer.stop();
		sequencer.setSequence(sequence);
		sequencer.setTickPosition(0);
		setVolume(volume);
		sequencer.start();
	}

	synchronized void silence()
	{
		if (sequencer != null)
		{
			// Releases held notes rather than cutting them off
			sequencer.stop();
		}
	}

	synchronized void setVolume(int volume) throws InvalidMidiDataException
	{
		if (receiver != null)
		{
			receiver.send(masterVolume(volume), -1);
		}
	}

	synchronized void setVibe(Vibe newVibe) throws InvalidMidiDataException, IOException
	{
		vibe = newVibe;
		if (synth != null)
		{
			loadVibe();
		}
	}

	private void loadVibe() throws InvalidMidiDataException, IOException
	{
		Soundbank wanted = null;
		if (vibe == Vibe.CHIPTUNE)
		{
			if (chiptune == null)
			{
				chiptune = MidiSystem.getSoundbank(new ByteArrayInputStream(ChiptuneSoundfont.generate()));
			}
			wanted = chiptune;
		}
		if (wanted == loaded)
		{
			return;
		}
		Soundbank fallback = synth.getDefaultSoundbank();
		Soundbank old = loaded == null ? fallback : loaded;
		// Removed rather than overridden, so that gaps in ours don't get filled with the default's sounds
		if (old != null)
		{
			synth.unloadAllInstruments(old);
		}
		Soundbank next = wanted == null ? fallback : wanted;
		if (next != null)
		{
			synth.loadAllInstruments(next);
		}
		loaded = wanted;
	}

	synchronized void close()
	{
		closed = true;
		if (sequencer != null)
		{
			sequencer.close();
			sequencer = null;
		}
		if (synth != null)
		{
			synth.close();
			synth = null;
			receiver = null;
		}
	}

	private void open() throws MidiUnavailableException, InvalidMidiDataException, IOException
	{
		Synthesizer newSynth = MidiSystem.getSynthesizer();
		newSynth.open();
		synth = newSynth;
		receiver = newSynth.getReceiver();
		Sequencer newSequencer = MidiSystem.getSequencer(false);
		newSequencer.open();
		newSequencer.getTransmitter().setReceiver(newSynth.getReceiver());
		loadVibe();
		sequencer = newSequencer;
	}

	static SysexMessage masterVolume(int percent) throws InvalidMidiDataException
	{
		int value = Math.max(0, Math.min(100, percent)) * 16383 / 100;
		byte[] data = {(byte) 0xF0, 0x7F, 0x7F, 0x04, 0x01, (byte) (value & 127), (byte) (value >> 7), (byte) 0xF7};
		return new SysexMessage(data, data.length);
	}
}
