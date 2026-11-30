package com.synthscape.synth;

import com.synthscape.midi.Midi;
import com.synthscape.style.Instrument;
import com.synthscape.style.SoundSettings;
import com.synthscape.style.Wave;

/**
 * One sounding note: two detuned oscillators and a sub, through a filter and an envelope.
 */
class Voice
{
	// Out of step, so the oscillators don't begin by reinforcing each other
	private static final float SECOND_PHASE = 0.37f;
	// How far the controls and the note itself move the filter, in octaves
	private static final float BRIGHTNESS_RANGE = 6;
	private static final float KEY_TRACKING = 0.5f;
	private static final int TRACKING_CENTER = 60;
	private static final float NEUTRAL_VELOCITY = 0.7f;
	private static final float CENTS_PER_OCTAVE = 1200;

	private final float rate;
	private final Oscillator first;
	private final Oscillator second;
	private final Oscillator sub;
	private final Filter filter;
	private final Envelope envelope = new Envelope();

	private Instrument instrument;
	private int channel;
	private int key;
	private float velocity;
	private long age;
	private boolean active;
	private boolean keyUp;
	private float gainLeft;
	private float gainRight;

	Voice(float rate)
	{
		this.rate = rate;
		first = new Oscillator(rate);
		second = new Oscillator(rate);
		sub = new Oscillator(rate);
		filter = new Filter(rate);
	}

	void start(Instrument newInstrument, int newChannel, int newKey, float newVelocity, long newAge)
	{
		if (!active)
		{
			envelope.clear();
			filter.clear();
			first.restart(0);
			second.restart(SECOND_PHASE);
			sub.restart(0);
			gainLeft = 0;
			gainRight = 0;
		}
		instrument = newInstrument;
		channel = newChannel;
		key = newKey;
		velocity = newVelocity;
		age = newAge;
		active = true;
		keyUp = false;
		envelope.start();
	}

	void release()
	{
		envelope.release();
	}

	/**
	 * Lets go of the key, though a pedal may keep the note sounding.
	 */
	void liftKey(boolean pedal)
	{
		keyUp = true;
		if (!pedal)
		{
			release();
		}
	}

	boolean isActive()
	{
		return active;
	}

	boolean isHeld()
	{
		return active && !envelope.isReleased();
	}

	boolean isKeyUp()
	{
		return keyUp;
	}

	int channel()
	{
		return channel;
	}

	boolean plays(int onChannel, int onKey)
	{
		return active && channel == onChannel && key == onKey;
	}

	/**
	 * Whether this would be missed less than the other: released voices first, then quieter, then older.
	 */
	boolean isMoreExpendableThan(Voice other)
	{
		if (envelope.isReleased() != other.envelope.isReleased())
		{
			return envelope.isReleased();
		}
		if (envelope.level() != other.envelope.level())
		{
			return envelope.level() < other.envelope.level();
		}
		return age < other.age;
	}

	void render(AudioBlock out, SoundSettings sound, ChannelState state, float vibrato, float headroom)
	{
		envelope.advance(out.frames / rate, instrument, sound.getRelease());
		tune(state, vibrato);
		filter.tune(cutoff(sound.getBrightness()), instrument.getResonance());
		Wave wave = sound.getWave() == Wave.MIXED ? instrument.getWave() : sound.getWave();

		float gain = headroom * state.loudness() * velocity * velocity * instrument.getGain() * wave.getGain();
		float angle = (state.pan + 1) * (float) Math.PI / 4;
		float targetLeft = envelope.level() * gain * (float) Math.cos(angle);
		float targetRight = envelope.level() * gain * (float) Math.sin(angle);
		// The gains move in a straight line across the block, so nothing steps
		float moveLeft = (targetLeft - gainLeft) / out.frames;
		float moveRight = (targetRight - gainRight) / out.frames;

		float subLevel = instrument.getSub();
		for (int i = 0; i < out.frames; i++)
		{
			float in = (first.next(wave) + second.next(wave)) * 0.5f;
			if (subLevel > 0)
			{
				in += subLevel * sub.next(Wave.SINE);
			}
			float value = filter.next(in);
			gainLeft += moveLeft;
			gainRight += moveRight;
			out.add(i, value * gainLeft, value * gainRight, instrument.getSend());
		}
		gainLeft = targetLeft;
		gainRight = targetRight;

		if (envelope.isFinished())
		{
			active = false;
		}
	}

	private void tune(ChannelState state, float vibrato)
	{
		float hz = Midi.frequency(key + state.bend + vibrato * state.modulation);
		// Half up and half down
		float spread = (float) Math.pow(2, instrument.getDetuneCents() / (2 * CENTS_PER_OCTAVE));
		first.setFrequency(hz * spread);
		second.setFrequency(hz / spread);
		sub.setFrequency(hz / 2);
	}

	private float cutoff(float brightness)
	{
		float octaves = (brightness - 0.5f) * BRIGHTNESS_RANGE
			+ instrument.getSweepOctaves() * envelope.filter()
			+ (float) (key - TRACKING_CENTER) / Midi.KEYS_PER_OCTAVE * KEY_TRACKING
			+ velocity - NEUTRAL_VELOCITY;
		return instrument.getCutoffHz() * (float) Math.pow(2, octaves);
	}
}
