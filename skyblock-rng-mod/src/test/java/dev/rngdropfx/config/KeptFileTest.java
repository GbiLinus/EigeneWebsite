package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KeptFileTest {
	@TempDir
	Path dir;

	private KeptFile.Result<JsonObject> read(Path file) {
		return KeptFile.read(file, reader -> new Gson().fromJson(reader, JsonObject.class));
	}

	@Test
	void aMissingFileIsNoProblem() {
		KeptFile.Result<JsonObject> result = read(dir.resolve("a.json"));
		assertNull(result.value());
		assertFalse(result.broken());
	}

	@Test
	void aBrokenFileIsKeptAndTheCopyOfTheLastStartTakesItsPlace() throws IOException {
		Path file = dir.resolve("a.json");
		Files.writeString(file, "{\"drops\": 7}");
		assertEquals(7, read(file).value().get("drops").getAsInt());
		// Half a file, an empty one, and one full of zeros as a power cut leaves it.
		for (String broken : new String[] {"{\"drops\": 9, \"it", "", "\0\0\0\0\0\0\0\0"}) {
			Files.writeString(file, broken);
			KeptFile.Result<JsonObject> result = read(file);
			assertTrue(result.broken());
			assertEquals(7, result.value().get("drops").getAsInt());
			assertEquals(broken, Files.readString(dir.resolve("a.json.broken")));
			// The broken one never becomes the copy.
			assertEquals("{\"drops\": 7}", Files.readString(dir.resolve("a.json.bak")));
		}
	}

	@Test
	void withoutACopyItStartsEmptyButKeepsTheFile() throws IOException {
		Path file = dir.resolve("a.json");
		Files.writeString(file, "{oops");
		KeptFile.Result<JsonObject> result = read(file);
		assertTrue(result.broken());
		assertNull(result.value());
		assertEquals("{oops", Files.readString(dir.resolve("a.json.broken")));
	}

	@Test
	void aDeletedFileDoesNotComeBack() throws IOException {
		Path file = dir.resolve("a.json");
		Files.writeString(file, "{\"drops\": 7}");
		read(file);
		Files.delete(file);
		assertNull(read(file).value());
	}
}
