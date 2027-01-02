package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackgroundWriterTest {
	@TempDir
	Path dir;

	@Test
	void writesInTheBackgroundAndTheNewestWins() throws IOException {
		Path file = dir.resolve("deep").resolve("stats.json");
		for (int i = 0; i < 50; i++) {
			BackgroundWriter.write(file, "{\"total\": " + i + "}");
		}
		assertTrue(BackgroundWriter.flush(5000L), "the writer did not finish");
		assertEquals("{\"total\": 49}", Files.readString(file, StandardCharsets.UTF_8));
		assertFalse(Files.exists(file.resolveSibling("stats.json.tmp")), "a temporary file was left behind");
	}

	@Test
	void severalFilesAreAllWritten() throws IOException {
		BackgroundWriter.write(dir.resolve("a.json"), "a");
		BackgroundWriter.write(dir.resolve("b.json"), "b");
		assertTrue(BackgroundWriter.flush(5000L));
		assertEquals("a", Files.readString(dir.resolve("a.json"), StandardCharsets.UTF_8));
		assertEquals("b", Files.readString(dir.resolve("b.json"), StandardCharsets.UTF_8));
	}

	@Test
	void flushWithNothingToDoReturnsAtOnce() {
		assertTrue(BackgroundWriter.flush(10L));
	}

	@Test
	void textMadeOnTheWritersThread() throws IOException {
		Thread caller = Thread.currentThread();
		Path file = dir.resolve("big.json");
		BackgroundWriter.write(file, () -> Thread.currentThread() == caller ? "caller" : "writer");
		assertTrue(BackgroundWriter.flush(5000L));
		assertEquals("writer", Files.readString(file, StandardCharsets.UTF_8));
	}

	@Test
	void textThatCannotBeMadeStopsNothing() throws IOException {
		BackgroundWriter.write(dir.resolve("broken.json"), () -> {
			throw new IllegalStateException("on purpose");
		});
		BackgroundWriter.write(dir.resolve("after.json"), "after");
		assertTrue(BackgroundWriter.flush(5000L));
		assertFalse(Files.exists(dir.resolve("broken.json")));
		assertEquals("after", Files.readString(dir.resolve("after.json"), StandardCharsets.UTF_8));
	}
}
