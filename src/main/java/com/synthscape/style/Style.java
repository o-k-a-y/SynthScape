package com.synthscape.style;

import lombok.Getter;

/**
 * A sound to play the game's music with. Immutable.
 */
public final class Style
{
	@Getter
	private final String name;
	@Getter
	private final SoundSettings defaults;
	@Getter
	private final EffectSettings effects;
	private final Instrument[] byProgram;
	private final Drum[] byDrumKey;

	public Style(String name, SoundSettings defaults, EffectSettings effects, Instrument[] byProgram,
		Drum[] byDrumKey)
	{
		this.name = name;
		this.defaults = defaults;
		this.effects = effects;
		this.byProgram = byProgram.clone();
		this.byDrumKey = byDrumKey.clone();
	}

	public Instrument instrument(int program)
	{
		return byProgram[program];
	}

	public Drum drum(int key)
	{
		return byDrumKey[key];
	}
}
