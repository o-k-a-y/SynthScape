package com.synthscape.audio;

import com.synthscape.audio.SoundfontBuilder.Zone;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Generates the Chiptune vibe: pulse and triangle waves, and noise drums. The programs are treated as if
 * they were General MIDI, which the game's only loosely follow.
 */
class ChiptuneSoundfont
{
	private static final int RATE = 44100;

	// One sample per octave, so that high notes have fewer harmonics and alias less
	private static final int FIRST_ROOT = 12;
	private static final int LAST_ROOT = 120;

	private final SoundfontBuilder builder = new SoundfontBuilder();

	static byte[] generate()
	{
		return new ChiptuneSoundfont().build();
	}

	private byte[] build()
	{
		int[] thin = waves(0.125);
		int[] quarter = waves(0.25);
		int[] square = waves(0.5);
		int[] triangle = waves(0);

		for (int program = 0; program < 128; program++)
		{
			builder.addPreset(0, program, instrument(program, thin, quarter, square, triangle));
		}
		builder.addPreset(SoundfontBuilder.DRUM_BANK, 0, drums());
		return builder.build();
	}

	private static List<Zone> instrument(int program, int[] thin, int[] quarter, int[] square, int[] triangle)
	{
		// General MIDI groups its programs in eights
		switch (program / 8)
		{
			case 0: // piano
				return zones(quarter, 170, 0.001, 1.6, 600, 0.12);
			case 1: // tuned percussion
				return zones(triangle, 60, 0.001, 1.0, 1000, 0.2);
			case 2: // organ
				return zones(square, 190, 0.005, 1, 0, 0.06);
			case 3: // guitar
				return zones(thin, 150, 0.001, 1.2, 500, 0.1);
			case 4: // bass
				return zones(triangle, 20, 0.001, 3, 200, 0.06);
			case 5: // solo strings, but 45 to 47 are pizzicato, harp and timpani
				return program >= 45
					? zones(program == 47 ? triangle : quarter, program == 47 ? 30 : 160, 0.001, 0.6, 1000, 0.15)
					: zones(quarter, 190, 0.04, 1, 0, 0.15);
			case 6: // ensembles
				return zones(quarter, 200, 0.06, 1, 0, 0.2);
			case 7: // brass
				return zones(square, 180, 0.015, 0.4, 40, 0.1);
			case 8: // reeds
				return zones(thin, 160, 0.015, 1, 0, 0.1);
			case 9: // pipes
				return zones(triangle, 60, 0.02, 1, 0, 0.1);
			case 10: // leads
				return zones(square, 180, 0.002, 1, 0, 0.06);
			case 11: // pads
			case 12: // effects
				return zones(thin, 190, 0.08, 1, 0, 0.3);
			case 13: // plucked instruments from around the world
				return zones(thin, 160, 0.001, 0.8, 800, 0.1);
			default: // percussive and sound effects
				return zones(triangle, 60, 0.001, 0.4, 1000, 0.1);
		}
	}

	private static List<Zone> zones(int[] samples, int attenuation, double attack, double decay, int sustainDrop,
		double release)
	{
		List<Zone> zones = new ArrayList<>();
		for (int i = 0; i < samples.length; i++)
		{
			// Roots sit at the top of their range, as pitching up is what causes aliasing
			int root = FIRST_ROOT + i * 12;
			int low = i == 0 ? 0 : root - 11;
			int high = i == samples.length - 1 ? 127 : root;
			zones.add(new Zone(low, high, samples[i], attenuation, attack, decay, sustainDrop, release));
		}
		return zones;
	}

	/**
	 * @param duty the fraction of a pulse wave spent high, or 0 for a triangle
	 */
	private int[] waves(double duty)
	{
		int[] ids = new int[(LAST_ROOT - FIRST_ROOT) / 12 + 1];
		for (int i = 0; i < ids.length; i++)
		{
			int root = FIRST_ROOT + i * 12;
			double frequency = 440 * Math.pow(2, (root - 69) / 12.0);
			// Enough cycles for the loop to be a sensible length, with the rate absorbing the rounding
			int cycles = Math.max(1, (int) Math.ceil(64 * frequency / RATE));
			int length = (int) Math.round(cycles * RATE / frequency);
			int rate = (int) Math.round(frequency * length / cycles);
			ids[i] = builder.addLoop(wave(duty, cycles, length), rate, root);
		}
		return ids;
	}

	private static float[] wave(double duty, int cycles, int length)
	{
		float[] wave = new float[length];
		// Stays below Nyquist, and the cap is already past what's audible in the low octaves
		int harmonics = Math.max(1, Math.min(64, (length / cycles - 1) / 2));
		double peak = 0;
		for (int i = 0; i < length; i++)
		{
			double phase = 2 * Math.PI * cycles * i / length;
			double value = 0;
			for (int h = 1; h <= harmonics; h++)
			{
				if (duty > 0)
				{
					value += Math.sin(Math.PI * h * duty) / h * Math.cos(h * phase);
				}
				else if (h % 2 == 1)
				{
					value += Math.cos(h * phase) / (h * h);
				}
			}
			wave[i] = (float) value;
			peak = Math.max(peak, Math.abs(value));
		}
		for (int i = 0; i < length; i++)
		{
			wave[i] /= peak;
		}
		return wave;
	}

	private List<Zone> drums()
	{
		int kick = builder.addOneShot(tone(150, 45, 0.18), RATE);
		int tomLow = builder.addOneShot(tone(160, 80, 0.22), RATE);
		int tomHigh = builder.addOneShot(tone(300, 160, 0.18), RATE);
		int block = builder.addOneShot(tone(900, 800, 0.06), RATE);
		int snare = builder.addOneShot(noise(0.16, 3), RATE);
		int hat = builder.addOneShot(noise(0.04, 1), RATE);
		int openHat = builder.addOneShot(noise(0.22, 1), RATE);
		int cymbal = builder.addOneShot(noise(0.7, 1), RATE);

		List<Zone> zones = new ArrayList<>();
		for (int key = 0; key < 128; key++)
		{
			int sample;
			int attenuation = 100;
			switch (key)
			{
				case 35:
				case 36:
					sample = kick;
					attenuation = 20;
					break;
				case 37:
				case 38:
				case 39:
				case 40:
					sample = snare;
					attenuation = 110;
					break;
				case 46:
					sample = openHat;
					attenuation = 180;
					break;
				case 49:
				case 51:
				case 52:
				case 53:
				case 55:
				case 57:
				case 59:
					sample = cymbal;
					attenuation = 200;
					break;
				case 41:
				case 43:
				case 45:
				case 64:
				case 66:
					sample = tomLow;
					attenuation = 60;
					break;
				case 47:
				case 48:
				case 50:
				case 60:
				case 61:
				case 62:
				case 63:
				case 65:
					sample = tomHigh;
					attenuation = 80;
					break;
				case 42:
				case 44:
				case 54:
				case 69:
				case 70:
				case 82:
					sample = hat;
					attenuation = 180;
					break;
				default:
					sample = key < 35 ? kick : block;
			}
			// The release covers the whole sample, as drum notes end early
			zones.add(new Zone(key, key, sample, attenuation, 0.001, 1, 0, 1));
		}
		return Collections.unmodifiableList(zones);
	}

	private static float[] tone(double from, double to, double seconds)
	{
		float[] data = new float[(int) (seconds * RATE)];
		double phase = 0;
		for (int i = 0; i < data.length; i++)
		{
			double t = (double) i / data.length;
			phase += (from * Math.pow(to / from, t)) / RATE;
			double triangle = 4 * Math.abs(phase - Math.floor(phase + 0.5)) - 1;
			data[i] = (float) (triangle * (1 - t) * (1 - t));
		}
		return data;
	}

	/**
	 * @param hold how many samples each random value lasts; more sounds darker
	 */
	private static float[] noise(double seconds, int hold)
	{
		// Seeded so it's the same every time
		Random random = new Random(1);
		float[] data = new float[(int) (seconds * RATE)];
		float value = 0;
		for (int i = 0; i < data.length; i++)
		{
			if (i % hold == 0)
			{
				value = random.nextBoolean() ? 1 : -1;
			}
			float left = 1 - (float) i / data.length;
			data[i] = value * left * left;
		}
		return data;
	}
}
