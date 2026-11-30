package com.synthscape.notes;

/**
 * Receives the edited notes.
 */
public interface NoteSink
{
	void noteOn(int channel, int key, int velocity);

	void noteOff(int channel, int key);

	/**
	 * Lets go of everything on the channel, including notes its pedal is holding.
	 */
	void releaseChannel(int channel);
}
