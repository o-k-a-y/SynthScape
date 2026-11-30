package com.synthscape.player;

import com.synthscape.notes.NoteSettings;
import com.synthscape.style.SoundSettings;
import com.synthscape.style.Style;
import lombok.Value;
import lombok.With;

/**
 * Where all the controls are set. Immutable, so a change is a whole new one.
 */
@Value
@With
public class Settings
{
	NoteSettings notes;
	SoundSettings sound;

	public static Settings defaultsFor(Style style)
	{
		return new Settings(NoteSettings.ORIGINAL, style.getDefaults());
	}
}
