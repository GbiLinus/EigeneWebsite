package dev.rngdropfx.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class PicturesTest {
	private static final String FOLDER = "/assets/rngdropfx/textures/baked/";

	@Test
	void shimmerAroundThingsBecomesNothing() {
		assertEquals(0, Pictures.covered(0xFF030201, 2, true));
		assertEquals(0, Pictures.covered(0xFF030201, 2, false));
		// Within its cover nothing glows where nothing is.
		assertEquals(0, Pictures.covered(0xFF803020, 1, true));
	}

	@Test
	void coloursStayWithinTheirCoverUnlessTheyGlow() {
		assertEquals(0x80402080, Pictures.covered(0xFF402090, 0x80, true));
		assertEquals(0x80402090, Pictures.covered(0xFF402090, 0x80, false));
		// Light without anything that covers: the glow of a fire.
		assertEquals(0x00203040, Pictures.covered(0xFF203040, 0, false));
		assertEquals(0xFFFFFFFF, Pictures.covered(0xFFFFFFFF, 0xFF, true));
	}

	@Test
	void fourPixelsBecomeTheirMean() {
		assertEquals(0xFFFFFFFF, Pictures.mean(-1, -1, -1, -1));
		assertEquals(0x40404040, Pictures.mean(-1, 0, 0, 0));
		assertEquals(0x10203040, Pictures.mean(0x10203040, 0x10203040, 0x10203040, 0x10203040));
		assertEquals(0x0A0A0A0A, Pictures.mean(0x04040404, 0x08080808, 0x0C0C0C0C, 0x10101010));
	}

	/** Every sheet and every set the mod knows is there, and as big as {@code atlas.json} says. */
	@Test
	void everyPictureIsThere() throws IOException {
		JsonObject root;
		try (InputStream in = PicturesTest.class.getResourceAsStream(FOLDER + "atlas.json")) {
			assertNotNull(in);
			root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
		for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("pages").entrySet()) {
			JsonObject page = entry.getValue().getAsJsonObject();
			int width = page.get("width").getAsInt();
			int height = page.get("height").getAsInt();
			if (page.has("photo")) {
				assertSize(entry.getKey() + ".jpg", width, height);
				assertSize(entry.getKey() + "_cover.jpg", width, height);
			} else {
				assertSize(entry.getKey() + ".png", width, height);
			}
		}
		for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("pictures").entrySet()) {
			JsonObject picture = entry.getValue().getAsJsonObject();
			assertTrue(root.getAsJsonObject("pages").has(picture.get("page").getAsString()), entry.getKey());
		}
		for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("plates").entrySet()) {
			JsonObject plate = entry.getValue().getAsJsonObject();
			assertSize("plates/" + entry.getKey() + ".jpg", plate.get("width").getAsInt(), plate.get("height").getAsInt());
			if (plate.has("cutout")) {
				assertSize("plates/" + entry.getKey() + "_mask.png", plate.getAsJsonArray("cutout").get(2).getAsInt(), plate.getAsJsonArray("cutout").get(3).getAsInt());
			}
		}
	}

	private static void assertSize(String file, int width, int height) throws IOException {
		try (InputStream in = PicturesTest.class.getResourceAsStream(FOLDER + file)) {
			assertNotNull(in, file);
			try (ImageInputStream stream = ImageIO.createImageInputStream(in)) {
				ImageReader reader = ImageIO.getImageReaders(stream).next();
				reader.setInput(stream);
				assertEquals(width, reader.getWidth(0), file);
				assertEquals(height, reader.getHeight(0), file);
				reader.dispose();
			}
		}
	}
}
