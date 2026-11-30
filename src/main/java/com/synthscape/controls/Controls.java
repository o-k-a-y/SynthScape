package com.synthscape.controls;

import com.synthscape.midi.Midi;
import com.synthscape.notes.ArpMode;
import com.synthscape.notes.NoteSettings;
import com.synthscape.notes.Scale;
import com.synthscape.player.Settings;
import com.synthscape.style.SoundSettings;
import com.synthscape.style.Wave;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Every control there is. Interfaces build themselves from these, so this is the only place to add one.
 */
public class Controls
{
	private final List<Control<?>> notes = List.of(
		new SliderControl("Transpose", -24, 24, n -> (n > 0 ? "+" : "") + n + " st",
			note(NoteSettings::getTranspose), setNote(NoteSettings::withTranspose)),
		new ChoiceControl<>("Scale", Scale.values(), note(NoteSettings::getScale), setNote(NoteSettings::withScale)),
		new SliderControl("Tempo", 50, 200, Controls::percent, note(n -> toPercent(n.getTempo())),
			setNote((n, value) -> n.withTempo(value / 100.0))),
		new ChoiceControl<>("Arpeggiate", ArpMode.values(), note(NoteSettings::getArp), setNote(NoteSettings::withArp)));

	private final List<Control<?>> parts = IntStream.range(0, Midi.CHANNELS)
		.mapToObj(Controls::part)
		.collect(Collectors.toList());

	private final List<Control<?>> sound = List.of(
		new ChoiceControl<>("Wave", Wave.values(), sound(SoundSettings::getWave), setSound(SoundSettings::withWave)),
		knob("Brightness", SoundSettings::getBrightness, SoundSettings::withBrightness),
		knob("Release", SoundSettings::getRelease, SoundSettings::withRelease),
		knob("Echo", SoundSettings::getEcho, SoundSettings::withEcho),
		knob("Reverb", SoundSettings::getReverb, SoundSettings::withReverb),
		knob("Volume", SoundSettings::getVolume, SoundSettings::withVolume));

	public List<Control<?>> notes()
	{
		return notes;
	}

	/**
	 * One for each channel, on when it can be heard.
	 */
	public List<Control<?>> parts()
	{
		return parts;
	}

	public List<Control<?>> sound()
	{
		return sound;
	}

	private static Control<?> part(int channel)
	{
		String name = channel == Midi.DRUM_CHANNEL ? "Dr" : String.valueOf(channel + 1);
		return new ToggleControl(name, note(n -> !n.isMuted(channel)), setNote((n, on) -> n.withMuted(channel, !on)));
	}

	private static Control<?> knob(String name, Function<SoundSettings, Float> get,
		BiFunction<SoundSettings, Float, SoundSettings> set)
	{
		return new SliderControl(name, 0, 100, Controls::percent, sound(s -> toPercent(get.apply(s))),
			setSound((s, value) -> set.apply(s, value / 100f)));
	}

	private static <T> Function<Settings, T> note(Function<NoteSettings, T> get)
	{
		return settings -> get.apply(settings.getNotes());
	}

	private static <T> BiFunction<Settings, T, Settings> setNote(BiFunction<NoteSettings, T, NoteSettings> set)
	{
		return (settings, value) -> settings.withNotes(set.apply(settings.getNotes(), value));
	}

	private static <T> Function<Settings, T> sound(Function<SoundSettings, T> get)
	{
		return settings -> get.apply(settings.getSound());
	}

	private static <T> BiFunction<Settings, T, Settings> setSound(BiFunction<SoundSettings, T, SoundSettings> set)
	{
		return (settings, value) -> settings.withSound(set.apply(settings.getSound(), value));
	}

	private static int toPercent(double value)
	{
		return (int) Math.round(value * 100);
	}

	private static String percent(int value)
	{
		return value + "%";
	}
}
