package com.synthscape.lab;

import com.google.gson.Gson;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.synthscape.player.AudioOutput;
import com.synthscape.player.LineOutput;
import com.synthscape.song.SongSource;
import com.synthscape.style.InvalidStyleException;
import com.synthscape.style.Style;
import com.synthscape.style.StyleLoader;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ThreadFactory;
import java.util.stream.Collectors;
import javax.inject.Singleton;

/**
 * Everything the lab is put together from. The plugin will have one of its own.
 */
class LabModule extends AbstractModule
{
	static final String STYLE = "synthwave";

	private final Path cache;
	private final Path styles;

	LabModule(Path cache, Path styles)
	{
		this.cache = cache;
		this.styles = styles;
	}

	@Override
	protected void configure()
	{
		bind(AudioOutput.class).to(LineOutput.class);
		bind(SongSource.class).to(CacheSongs.class);
		bind(Gson.class).toInstance(new Gson());
		bind(Path.class).annotatedWith(StyleFilePath.class).toInstance(styles.resolve(STYLE + ".json"));
		bind(ThreadFactory.class).toInstance(LabModule::audioThread);
	}

	private static Thread audioThread(Runnable task)
	{
		Thread thread = new Thread(task, "SynthScape audio");
		thread.setDaemon(true);
		thread.setPriority(Thread.MAX_PRIORITY);
		return thread;
	}

	@Provides
	@Singleton
	Style style(StyleLoader loader) throws IOException, InvalidStyleException
	{
		return loader.loadBuiltIn(STYLE);
	}

	@Provides
	@Singleton
	CacheSongs songs() throws IOException
	{
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(
			LabModule.class.getResourceAsStream("songs.txt"), StandardCharsets.UTF_8)))
		{
			List<String> names = reader.lines().collect(Collectors.toList());
			return new CacheSongs(cache, names);
		}
	}
}
