package com.synthscape;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup(SynthScapeConfig.GROUP)
public interface SynthScapeConfig extends Config
{
	String GROUP = "synthscape";

	@ConfigItem(
		keyName = "vibe",
		name = "Vibe",
		description = "The synth preset used to re-voice the music",
		position = 0
	)
	default Vibe vibe()
	{
		return Vibe.SYNTHWAVE;
	}

	@Range(max = 100)
	@ConfigItem(
		keyName = "volume",
		name = "Volume",
		description = "SynthScape output volume",
		position = 1
	)
	default int volume()
	{
		return 70;
	}

	@Range(max = 100)
	@ConfigItem(
		keyName = "reverbMix",
		name = "Reverb",
		description = "Wet/dry mix of the reverb effect",
		position = 2
	)
	default int reverbMix()
	{
		return 25;
	}
}
