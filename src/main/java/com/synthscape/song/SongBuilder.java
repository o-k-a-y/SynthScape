package com.synthscape.song;

import com.synthscape.midi.Midi;
import java.util.ArrayList;
import java.util.List;
import javax.sound.midi.ShortMessage;

/**
 * Collects events in order, turning ticks into seconds as the tempo changes.
 */
class SongBuilder
{
	private static final double DEFAULT_BEAT = 0.5;

	private final int ticksPerBeat;
	private final List<Double> seconds = new ArrayList<>();
	private final List<Float> beats = new ArrayList<>();
	private final List<Integer> messages = new ArrayList<>();
	private final PitchHistogram pitches = new PitchHistogram();
	private double now;
	private double beat = DEFAULT_BEAT;
	private long lastTick;

	SongBuilder(int ticksPerBeat)
	{
		this.ticksPerBeat = ticksPerBeat;
	}

	void advanceTo(long tick)
	{
		now += (tick - lastTick) * beat / ticksPerBeat;
		lastTick = tick;
	}

	/**
	 * @param data the length of a beat in microseconds, as three bytes
	 */
	void tempo(byte[] data)
	{
		if (data.length >= 3)
		{
			int micros = (data[0] & 0xFF) << 16 | (data[1] & 0xFF) << 8 | data[2] & 0xFF;
			beat = Math.max(1, micros) / 1e6;
		}
	}

	void add(ShortMessage message)
	{
		seconds.add(now);
		beats.add((float) beat);
		messages.add(message.getStatus() << 16 | message.getData1() << 8 | message.getData2());

		boolean noteOn = message.getCommand() == ShortMessage.NOTE_ON;
		boolean note = noteOn || message.getCommand() == ShortMessage.NOTE_OFF;
		if (note && message.getChannel() != Midi.DRUM_CHANNEL)
		{
			// A silent note on is a note off
			pitches.note(message.getChannel(), message.getData1(), noteOn && message.getData2() > 0, now);
		}
	}

	Song build(KeyFinder keyFinder)
	{
		float[] beatLengths = new float[beats.size()];
		for (int i = 0; i < beatLengths.length; i++)
		{
			beatLengths[i] = beats.get(i);
		}
		return new Song(seconds.stream().mapToDouble(Double::doubleValue).toArray(), beatLengths,
			messages.stream().mapToInt(Integer::intValue).toArray(), keyFinder.findRoot(pitches.seconds()));
	}
}
