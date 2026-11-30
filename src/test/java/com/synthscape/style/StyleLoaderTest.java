package com.synthscape.style;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.synthscape.midi.Midi;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.util.function.Consumer;
import org.junit.Test;

public class StyleLoaderTest
{
	private final Gson gson = new Gson();
	private final StyleLoader loader = new StyleLoader(gson);

	/**
	 * Breaks a copy of Synthwave and checks that the complaint names what's wrong.
	 */
	private void rejects(String complaint, Consumer<JsonObject> breakage) throws Exception
	{
		JsonObject json = gson.fromJson(
			new InputStreamReader(StyleLoader.class.getResourceAsStream("synthwave.json")), JsonObject.class);
		breakage.accept(json);
		rejectsText(complaint, json.toString());
	}

	private void rejectsText(String complaint, String text)
	{
		try
		{
			loader.load(new StringReader(text));
		}
		catch (InvalidStyleException e)
		{
			assertTrue(e.getMessage(), e.getMessage().contains(complaint));
			return;
		}
		fail("Accepted");
	}

	private static JsonObject object(JsonObject json, String... path)
	{
		for (String name : path)
		{
			json = json.getAsJsonObject(name);
		}
		return json;
	}

	@Test
	public void synthwaveCoversEverything()
	{
		Style style = TestStyles.synthwave();
		assertEquals("Synthwave", style.getName());
		for (int i = 0; i < Midi.PROGRAMS; i++)
		{
			assertNotNull(style.instrument(i));
			assertNotNull(style.drum(i));
		}
	}

	@Test
	public void laterRangesWin()
	{
		Style style = TestStyles.synthwave();
		assertSame(style.instrument(24), style.instrument(45));
		assertTrue(style.instrument(44) != style.instrument(45));
	}

	@Test
	public void unlistedDrumsFallBack()
	{
		Style style = TestStyles.synthwave();
		assertSame(style.drum(60), style.drum(100));
		assertTrue(style.drum(36) != style.drum(60));
	}

	@Test
	public void tunedDrumsRiseWithTheKey()
	{
		Drum drum = TestStyles.synthwave().drum(60);
		assertEquals(2, drum.pitchFactor(64) / drum.pitchFactor(48), 0.001);
		assertEquals(drum.pitchFactor(90), drum.pitchFactor(120), 0);
		assertEquals(1, TestStyles.synthwave().drum(36).pitchFactor(90), 0);
	}

	@Test
	public void rejectsMistakes() throws Exception
	{
		rejects("bass.attack", json -> object(json, "instruments", "bass").remove("attack"));
		rejects("bass.wave", json -> object(json, "instruments", "bass").addProperty("wave", "SWA"));
		rejects("MIXED", json -> object(json, "instruments", "bass").addProperty("wave", "MIXED"));
		rejects("bass.sustain", json -> object(json, "instruments", "bass").addProperty("sustain", 2));
		rejects("no instrument called bass", json -> object(json, "instruments").remove("bass"));
		rejects("kick.toneSeconds", json -> object(json, "drums", "kick").remove("toneSeconds"));
		rejects("no drum called nothing", json -> json.addProperty("otherDrums", "nothing"));
		rejects("covers program 0", json -> json.getAsJsonArray("programs").remove(0));
		rejects("no program 128", json ->
			json.getAsJsonArray("programs").get(0).getAsJsonObject().addProperty("to", 128));
		rejects("maxFeedback", json -> object(json, "effects", "echo").addProperty("maxFeedback", 1));
		rejects("maxRoom", json -> object(json, "effects", "reverb").addProperty("maxRoom", 1.2));
		rejects("Missing: effects", json -> json.remove("effects"));
		rejects("Missing: defaults", json -> json.remove("defaults"));
	}

	@Test
	public void rejectsWhatIsNotAStyle()
	{
		rejectsText("Not valid JSON", "{ \"name\": ");
		rejectsText("empty", "");
		rejectsText("Missing: name", "{}");
	}
}
