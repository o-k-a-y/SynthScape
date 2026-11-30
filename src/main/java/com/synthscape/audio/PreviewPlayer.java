package com.synthscape.audio;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.Sequence;
import javax.sound.midi.Sequencer;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.SysexMessage;

/**
 * Plays a sequence through the JDK's synth so decoding can be checked by ear, in developer mode only.
 * Instruments will be wrong, since the game's programs aren't General MIDI. Opening the synth blocks, so
 * this must not be used on the client thread. To be replaced by the real engine.
 */
class PreviewPlayer
{
	private Synthesizer synth;
	private Sequencer sequencer;
	private Receiver receiver;
	private boolean closed;

	synchronized void play(Sequence sequence, int volume) throws MidiUnavailableException, InvalidMidiDataException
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

	private void open() throws MidiUnavailableException
	{
		Synthesizer newSynth = MidiSystem.getSynthesizer();
		newSynth.open();
		synth = newSynth;
		receiver = newSynth.getReceiver();
		Sequencer newSequencer = MidiSystem.getSequencer(false);
		newSequencer.open();
		newSequencer.getTransmitter().setReceiver(newSynth.getReceiver());
		sequencer = newSequencer;
	}

	static SysexMessage masterVolume(int percent) throws InvalidMidiDataException
	{
		int value = Math.max(0, Math.min(100, percent)) * 16383 / 100;
		byte[] data = {(byte) 0xF0, 0x7F, 0x7F, 0x04, 0x01, (byte) (value & 127), (byte) (value >> 7), (byte) 0xF7};
		return new SysexMessage(data, data.length);
	}
}
