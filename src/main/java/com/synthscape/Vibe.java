package com.synthscape;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Built-in presets. Each will eventually map to a {@code VibeDefinition}
 * (patches per instrument family plus an effects chain) loaded from resources.
 */
@Getter
@RequiredArgsConstructor
public enum Vibe
{
	SYNTHWAVE("Synthwave"),
	CHIPTUNE("Chiptune"),
	AMBIENT("Ambient"),
	LOFI("Lo-fi");

	private final String displayName;

	@Override
	public String toString()
	{
		return displayName;
	}
}
