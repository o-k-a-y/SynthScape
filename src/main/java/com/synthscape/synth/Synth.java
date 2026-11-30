package com.synthscape.synth;

import com.synthscape.midi.Midi;
import com.synthscape.notes.NoteSink;
import com.synthscape.style.LiveStyle;
import com.synthscape.style.SoundSettings;
import java.util.Arrays;

/**
 * Plays notes on a fixed pool of voices. Only for the render thread, and doesn't allocate once built.
 */
public class Synth implements NoteSink
{
	static final int VOICES = 48;

	private static final int DRUM_VOICES = 16;
	// Leaves room for many notes at once
	private static final float HEADROOM = 0.22f;
	private static final float VIBRATO_HZ = 5.5f;
	private static final float VIBRATO_SEMITONES = 0.5f;

	private final float rate;
	private final LiveStyle style;
	private final Voice[] voices = new Voice[VOICES];
	private final DrumVoice[] drums = new DrumVoice[DRUM_VOICES];
	private final ChannelState[] channels = new ChannelState[Midi.CHANNELS];
	private long clock;
	private float vibratoPhase;

	public Synth(float rate, LiveStyle style)
	{
		this.rate = rate;
		this.style = style;
		Arrays.setAll(voices, i -> new Voice(rate));
		Arrays.setAll(drums, i -> new DrumVoice(rate));
		Arrays.setAll(channels, i -> new ChannelState());
	}

	/**
	 * Back to how a song expects to find things. Notes ring out.
	 */
	public void reset()
	{
		for (ChannelState channel : channels)
		{
			channel.reset();
		}
		for (Voice voice : voices)
		{
			voice.release();
		}
	}

	@Override
	public void noteOn(int channel, int key, int velocity)
	{
		clock++;
		float strength = (float) velocity / Midi.MAX_VALUE;
		if (channel == Midi.DRUM_CHANNEL)
		{
			float gain = HEADROOM * channels[channel].loudness() * strength * strength;
			pickDrum().start(style.get().drum(key), key, gain, channels[channel].pan, clock);
			return;
		}
		for (Voice voice : voices)
		{
			if (voice.isHeld() && voice.plays(channel, key))
			{
				voice.release();
			}
		}
		pickVoice().start(style.get().instrument(channels[channel].program), channel, key, strength, clock);
	}

	private Voice pickVoice()
	{
		Voice best = voices[0];
		for (Voice voice : voices)
		{
			if (!voice.isActive())
			{
				return voice;
			}
			if (voice.isMoreExpendableThan(best))
			{
				best = voice;
			}
		}
		return best;
	}

	private DrumVoice pickDrum()
	{
		DrumVoice best = drums[0];
		for (DrumVoice drum : drums)
		{
			if (!drum.isActive())
			{
				return drum;
			}
			if (drum.isOlderThan(best))
			{
				best = drum;
			}
		}
		return best;
	}

	@Override
	public void noteOff(int channel, int key)
	{
		for (Voice voice : voices)
		{
			if (voice.isHeld() && !voice.isKeyUp() && voice.plays(channel, key))
			{
				voice.liftKey(channels[channel].pedal);
			}
		}
	}

	@Override
	public void releaseChannel(int channel)
	{
		for (Voice voice : voices)
		{
			if (voice.isActive() && voice.channel() == channel)
			{
				voice.release();
			}
		}
	}

	public void program(int channel, int value)
	{
		channels[channel].program = value;
	}

	public void pitchBend(int channel, int value)
	{
		channels[channel].setBend(value);
	}

	/**
	 * All notes off isn't handled here, as it has to go through the note editor.
	 */
	public void controller(int channel, int number, int value)
	{
		ChannelState state = channels[channel];
		switch (number)
		{
			case Midi.CC_MODULATION:
				state.setModulation(value);
				break;
			case Midi.CC_VOLUME:
				state.setVolume(value);
				break;
			case Midi.CC_PAN:
				state.setPan(value);
				break;
			case Midi.CC_EXPRESSION:
				state.setExpression(value);
				break;
			case Midi.CC_PEDAL:
				state.pedal = value > Midi.MAX_VALUE / 2;
				releaseUnheld(channel);
				break;
			case Midi.CC_RESET_CONTROLLERS:
				state.resetControllers();
				releaseUnheld(channel);
				break;
		}
	}

	private void releaseUnheld(int channel)
	{
		for (Voice voice : voices)
		{
			if (!channels[channel].pedal && voice.isActive() && voice.channel() == channel && voice.isKeyUp())
			{
				voice.release();
			}
		}
	}

	/**
	 * Adds to what's in the block.
	 */
	public void render(AudioBlock out, SoundSettings sound)
	{
		vibratoPhase += VIBRATO_HZ * out.frames / rate;
		vibratoPhase -= (float) Math.floor(vibratoPhase);
		float vibrato = VIBRATO_SEMITONES * Sine.at(vibratoPhase);
		for (Voice voice : voices)
		{
			if (voice.isActive())
			{
				voice.render(out, sound, channels[voice.channel()], vibrato, HEADROOM);
			}
		}
		for (DrumVoice drum : drums)
		{
			if (drum.isActive())
			{
				drum.render(out);
			}
		}
	}

	/**
	 * How many notes are sounding and haven't been let go.
	 */
	public int heldVoices()
	{
		int count = 0;
		for (Voice voice : voices)
		{
			count += voice.isHeld() ? 1 : 0;
		}
		return count;
	}

	public int activeVoices()
	{
		int count = 0;
		for (Voice voice : voices)
		{
			count += voice.isActive() ? 1 : 0;
		}
		return count;
	}
}
