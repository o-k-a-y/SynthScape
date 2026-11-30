package com.synthscape.lab;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.synthscape.player.AudioLoop;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 * Plays the game's songs through the synth, without the game. For tuning the sound; not part of the plugin.
 */
public class SoundLab
{
	// From the project's folder, where Gradle runs it
	private static final String STYLES = "src/main/resources/com/synthscape/style";

	public static void main(String[] args)
	{
		Path cache = args.length > 0 ? Paths.get(args[0])
			: Paths.get(System.getProperty("user.home"), ".runelite", "jagexcache", "oldschool", "LIVE");
		Injector injector = Guice.createInjector(new LabModule(cache, Paths.get(STYLES)));
		SwingUtilities.invokeLater(() ->
		{
			JFrame frame = new JFrame("SynthScape sound lab");
			frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
			frame.setContentPane(injector.getInstance(LabWindow.class).build());
			frame.setSize(820, 640);
			frame.setLocationRelativeTo(null);
			frame.setVisible(true);
			injector.getInstance(AudioLoop.class).start();
		});
	}
}
