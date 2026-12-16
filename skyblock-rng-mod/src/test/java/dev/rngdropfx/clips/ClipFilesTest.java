package dev.rngdropfx.clips;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClipFilesTest {
	@TempDir
	Path dir;

	private static byte[] picture(String text) {
		return text.getBytes(StandardCharsets.US_ASCII);
	}

	@Test
	void writesAndReadsPicturesAndSound() throws IOException {
		Path file = dir.resolve("clip.avi");
		short[] sound = new short[48000];
		for (int i = 0; i < sound.length; i++) {
			sound[i] = (short) (i % 2000 - 1000);
		}
		try (AviWriter writer = new AviWriter(file, 1280, 720, 30, 48000)) {
			writer.addAudio(sound, 0, 24000);
			writer.addFrame(picture("first"));
			// An odd size needs a padding byte in the file.
			writer.addFrame(picture("second"));
			writer.addAudio(sound, 24000, 24000);
			writer.addFrame(picture("third!"));
			assertEquals(3, writer.frames());
		}
		byte[] bytes = Files.readAllBytes(file);
		assertEquals("RIFF", new String(bytes, 0, 4, StandardCharsets.US_ASCII));
		assertEquals("AVI ", new String(bytes, 8, 4, StandardCharsets.US_ASCII));
		int riffSize = (bytes[4] & 0xFF) | (bytes[5] & 0xFF) << 8 | (bytes[6] & 0xFF) << 16 | (bytes[7] & 0xFF) << 24;
		assertEquals(bytes.length - 8, riffSize);

		try (AviReader reader = AviReader.open(file)) {
			assertEquals(1280, reader.width());
			assertEquals(720, reader.height());
			assertEquals(30, reader.fps());
			assertEquals(3, reader.frameCount());
			assertEquals(0.1F, reader.seconds(), 1.0E-4F);
			assertArrayEquals(picture("first"), reader.frame(0));
			assertArrayEquals(picture("second"), reader.frame(1));
			assertArrayEquals(picture("third!"), reader.frame(2));
			// Out of range reads the nearest picture.
			assertArrayEquals(picture("third!"), reader.frame(7));
			assertEquals(48000, reader.sampleRate());
			assertArrayEquals(sound, reader.audio());
		}
	}

	@Test
	void clipWithoutSound() throws IOException {
		Path file = dir.resolve("silent.avi");
		try (AviWriter writer = new AviWriter(file, 854, 480, 20, 0)) {
			writer.addFrame(picture("only"));
			writer.addAudio(new short[10], 0, 10);
		}
		try (AviReader reader = AviReader.open(file)) {
			assertEquals(20, reader.fps());
			assertEquals(1, reader.frameCount());
			assertEquals(0, reader.sampleRate());
			assertEquals(0, reader.audio().length);
		}
	}

	@Test
	void refusesOtherFiles() throws IOException {
		Path file = dir.resolve("broken.avi");
		Files.write(file, picture("RIFF....WAVEfmt "));
		assertThrows(IOException.class, () -> AviReader.open(file).close());
	}

	@Test
	void ringSortsPicturesAndKeepsTheNewest() {
		FrameRing ring = new FrameRing(10);
		ring.add(new EncodedFrame(200, new byte[3], 1, 1));
		ring.add(new EncodedFrame(100, new byte[3], 1, 1));
		ring.add(new EncodedFrame(300, new byte[3], 1, 1));
		assertEquals(3, ring.size());
		assertEquals(100, ring.between(0, 1000).get(0).nanos());
		// A fourth picture is over the memory limit: the oldest goes.
		ring.add(new EncodedFrame(400, new byte[3], 1, 1));
		assertEquals(3, ring.size());
		assertEquals(200, ring.between(0, 1000).get(0).nanos());
		ring.trimBefore(350);
		assertEquals(1, ring.size());
	}

	@Test
	void protectedPicturesStay() {
		FrameRing ring = new FrameRing(6);
		ring.add(new EncodedFrame(100, new byte[3], 1, 1));
		ring.protectFrom(100);
		ring.add(new EncodedFrame(200, new byte[3], 1, 1));
		ring.add(new EncodedFrame(300, new byte[3], 1, 1));
		ring.trimBefore(250);
		assertEquals(3, ring.size());
		ring.unprotect();
		ring.trimBefore(250);
		assertEquals(1, ring.size());
	}

	@Test
	void protectionEndsBeforeMemoryRunsOut() {
		FrameRing ring = new FrameRing(10);
		ring.protectFrom(0);
		for (int i = 0; i < 10; i++) {
			ring.add(new EncodedFrame(i, new byte[3], 1, 1));
		}
		// Half over the limit is the most even protected pictures may take.
		assertTrue(ring.bytes() <= 15);
		assertEquals(9, ring.between(0, 100).get(ring.size() - 1).nanos());
	}

	@Test
	void betweenStartsWithThePictureOnScreenAtTheStart() {
		FrameRing ring = new FrameRing(1000);
		for (int i = 0; i < 10; i++) {
			ring.add(new EncodedFrame(i * 100L, new byte[1], 1, 1));
		}
		var frames = ring.between(250, 600);
		assertEquals(200, frames.get(0).nanos());
		assertEquals(600, frames.get(frames.size() - 1).nanos());
		assertEquals(5, frames.size());
	}

	@Test
	void timelineRepeatsPicturesForAnEvenFrameRate() {
		long second = 1_000_000_000L;
		// Pictures at 0, 0.1 s and 0.25 s, film at 10 fps from 0 to 0.4 s.
		long[] pictures = {0, second / 10, second / 4};
		int[] frames = ClipTimeline.frames(pictures, 0, second * 4 / 10, 10);
		assertArrayEquals(new int[] {0, 1, 1, 2}, frames);
		// Before the first picture the first one is shown.
		assertArrayEquals(new int[] {0, 0, 0}, ClipTimeline.frames(new long[] {second}, 0, second * 3 / 10, 10));
		assertArrayEquals(new int[] {-1}, ClipTimeline.frames(new long[0], 0, second / 10, 10));
	}

	@Test
	void soundRingFindsMoments() {
		PcmRing ring = new PcmRing(1000, 2.0F);
		short[] chunk = new short[500];
		for (int i = 0; i < chunk.length; i++) {
			chunk[i] = (short) (i + 1);
		}
		long second = 1_000_000_000L;
		// 500 samples ending at 10 s: they cover 9.5 s to 10 s.
		ring.write(chunk, chunk.length, 10 * second);
		short[] last = ring.between(10 * second - second / 10, 10 * second);
		assertEquals(100, last.length);
		assertEquals(401, last[0]);
		assertEquals(500, last[99]);
		// Before the recording there is silence.
		short[] early = ring.between(9 * second, 9 * second + second / 100);
		assertEquals(10, early.length);
		assertEquals(0, early[0]);
		assertTrue(ring.level() > 0.0F);
	}

	@Test
	void soundRingForgetsTheOldest() {
		PcmRing ring = new PcmRing(1000, 1.0F);
		short[] chunk = new short[1500];
		java.util.Arrays.fill(chunk, (short) 7);
		long second = 1_000_000_000L;
		ring.write(chunk, chunk.length, 5 * second);
		// Only the last second is kept; the half second before it is silence.
		short[] all = ring.between(5 * second - second * 3 / 2, 5 * second);
		assertEquals(0, all[0]);
		assertEquals(7, all[all.length - 1]);
		assertEquals(7, all[600]);
	}
}
