package dev.rngdropfx.compat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** Fabric starts what fabric.mod.json names; a class that was moved would only be missed in the game. */
class EntrypointsTest {
	@Test
	void everyEntrypointIsThere() throws IOException {
		JsonObject entrypoints = mod().getAsJsonObject("entrypoints");
		assertTrue(entrypoints.has("modmenu"));
		for (Map.Entry<String, JsonElement> kind : entrypoints.entrySet()) {
			for (JsonElement name : kind.getValue().getAsJsonArray()) {
				// Looked up as a file: Mod Menu's own classes are not there without Mod Menu.
				String file = "/" + name.getAsString().replace('.', '/') + ".class";
				assertNotNull(EntrypointsTest.class.getResource(file), kind.getKey() + " " + name);
			}
		}
	}

	@Test
	void modMenuIsNotNeeded() throws IOException {
		assertFalse(mod().getAsJsonObject("depends").has("modmenu"));
	}

	private static JsonObject mod() throws IOException {
		try (InputStream in = EntrypointsTest.class.getResourceAsStream("/assets/rngdropfx/lang/en_us.json")) {
			assertNotNull(in);
		}
		// Other mods on the class path have a fabric.mod.json as well: take ours.
		var files = EntrypointsTest.class.getClassLoader().getResources("fabric.mod.json");
		while (files.hasMoreElements()) {
			try (InputStream in = files.nextElement().openStream()) {
				JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				if ("rngdropfx".equals(json.get("id").getAsString())) {
					return json;
				}
			}
		}
		throw new IOException("our fabric.mod.json is not on the class path");
	}
}
