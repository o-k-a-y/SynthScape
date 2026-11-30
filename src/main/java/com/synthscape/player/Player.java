package com.synthscape.player;

import com.synthscape.effects.EffectsChain;
import com.synthscape.notes.NoteEditor;
import com.synthscape.song.Song;
import com.synthscape.style.LiveStyle;
import com.synthscape.synth.AudioBlock;
import com.synthscape.synth.Synth;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Plays a song through the note editor, synth and effects. The public methods are for any thread, apart from
 * {@link #render}, which is for one thread only and neither allocates nor locks.
 */
@Singleton
public class Player
{
	public static final int RATE = 44100;

	/**
	 * Settings, events and envelopes are looked at once per block, which is under a millisecond.
	 */
	static final int BLOCK = 32;

	private final LiveSettings settings;
	private final Synth synth;
	private final NoteEditor editor;
	private final SongEvents events;
	private final EffectsChain effects;
	private final SongCursor cursor = new SongCursor();
	private final AudioBlock block = new AudioBlock(BLOCK);

	// Empty means to stop, and null that nothing has been asked for
	private final AtomicReference<Optional<Song>> requested = new AtomicReference<>();
	private volatile double visiblePosition;
	private volatile int visibleVoices;

	@Inject
	public Player(LiveSettings settings, LiveStyle style)
	{
		this.settings = settings;
		synth = new Synth(RATE, style);
		editor = new NoteEditor(synth);
		events = new SongEvents(editor, synth);
		effects = new EffectsChain(RATE, style);
	}

	/**
	 * Starts the song from the beginning. What's playing is let go rather than cut off.
	 */
	public void play(Song song)
	{
		requested.set(Optional.of(song));
	}

	public void stop()
	{
		requested.set(Optional.empty());
	}

	public double positionSeconds()
	{
		return visiblePosition;
	}

	public int activeVoices()
	{
		return visibleVoices;
	}

	int heldVoices()
	{
		return synth.heldVoices();
	}

	/**
	 * @param out left and right samples in turn, for a whole number of blocks
	 */
	public void render(float[] out)
	{
		for (int at = 0; at < out.length; at += BLOCK * 2)
		{
			renderBlock();
			for (int i = 0; i < BLOCK; i++)
			{
				out[at + i * 2] = block.left[i];
				out[at + i * 2 + 1] = block.right[i];
			}
		}
		visiblePosition = cursor.position();
		visibleVoices = synth.activeVoices();
	}

	private void renderBlock()
	{
		Optional<Song> request = requested.getAndSet(null);
		if (request != null)
		{
			letGo();
			cursor.start(request.orElse(null));
		}

		Settings now = settings.get();
		double tempo = now.getNotes().getTempo();
		double elapsed = (double) BLOCK / RATE * tempo;
		editor.apply(now.getNotes(), cursor.keyRoot());
		if (cursor.advance(elapsed, events))
		{
			letGo();
		}
		editor.advance(elapsed, cursor.beat());

		block.clear();
		synth.render(block, now.getSound());
		effects.process(block, now.getSound(), cursor.beat() / tempo);
	}

	private void letGo()
	{
		editor.reset();
		synth.reset();
	}
}
