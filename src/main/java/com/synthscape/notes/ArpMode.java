package com.synthscape.notes;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ArpMode
{
	OFF("Off", 0),
	EIGHTHS("1/8", 2),
	SIXTEENTHS("1/16", 4),
	THIRTY_SECONDS("1/32", 8);

	private final String displayName;
	@Getter
	private final int stepsPerBeat;

	@Override
	public String toString()
	{
		return displayName;
	}
}
