package dev.rngdropfx.clips;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;

class ClipEncodingTest {
	@Test
	void sizeKeepsTheShapeAndIsEven() {
		assertArrayEquals(new int[] {1280, 720}, JpegCodec.targetSize(1920, 1080, 720));
		assertArrayEquals(new int[] {852, 480}, JpegCodec.targetSize(1920, 1080, 480));
		// A small window is not made bigger, only even.
		assertArrayEquals(new int[] {854, 480}, JpegCodec.targetSize(855, 481, 720));
		assertArrayEquals(new int[] {1680, 720}, JpegCodec.targetSize(2560, 1097, 720));
	}

	@Test
	void downscaleAveragesAndTurnsThePictureUpright() {
		// 2x2 source from the graphics card: bottom row first, pixels 0xAABBGGRR.
		int red = 0xFF0000FF;
		int blue = 0xFFFF0000;
		int[] source = {red, red, blue, blue};
		int[] target = new int[2];
		JpegCodec.downscale(source, 2, 2, target, 2, 1, true);
		// One row left: half red, half blue in each pixel.
		assertEquals(0x7F007F, target[0]);
		int[] upright = new int[4];
		JpegCodec.downscale(source, 2, 2, upright, 2, 2, true);
		// The top row of the picture is the last row of the buffer: blue on top.
		assertEquals(0x0000FF, upright[0]);
		assertEquals(0xFF0000, upright[2]);
	}

	@Test
	void minecraftsLibraryDoesItWhereJavaCannot() throws IOException {
		JpegCodec.useStbForTest(true);
		try {
			jpegRoundTrip();
			// Left half red, right half blue: nothing is mirrored and no colour swapped.
			JpegCodec codec = new JpegCodec();
			int[] canvas = codec.canvas(32, 16);
			for (int i = 0; i < canvas.length; i++) {
				canvas[i] = i % 32 < 16 ? 0xE01010 : 0x1010E0;
			}
			JpegCodec.Decoded decoded = JpegCodec.decode(codec.encode(0.9F));
			assertTrue((decoded.abgr()[4] & 0xFF) > 200);
			assertTrue((decoded.abgr()[28] >> 16 & 0xFF) > 200);
		} finally {
			JpegCodec.useStbForTest(false);
		}
	}

	@Test
	void aPictureOfAnotherSizeIsFittedIn() throws IOException {
		JpegCodec codec = new JpegCodec();
		java.util.Arrays.fill(codec.canvas(40, 40), 0xF0F0F0);
		JpegCodec.Decoded decoded = JpegCodec.decode(codec.fit(codec.encode(0.9F), 160, 80, 0.9F));
		assertEquals(160, decoded.width());
		assertEquals(80, decoded.height());
		// Bright in the middle, black bars left and right.
		assertTrue((decoded.abgr()[40 * 160 + 80] & 0xFF) > 200);
		assertTrue((decoded.abgr()[40 * 160 + 5] & 0xFF) < 40);
		assertTrue((decoded.abgr()[40 * 160 + 155] & 0xFF) < 40);
	}

	@Test
	void jpegRoundTrip() throws IOException {
		JpegCodec codec = new JpegCodec();
		int[] canvas = codec.canvas(64, 36);
		java.util.Arrays.fill(canvas, 0x2050C0);
		byte[] jpeg = codec.encode(0.8F);
		assertTrue(jpeg.length > 100);
		JpegCodec.Decoded decoded = JpegCodec.decode(jpeg);
		assertNotNull(decoded);
		assertEquals(64, decoded.width());
		assertEquals(36, decoded.height());
		int pixel = decoded.abgr()[decoded.abgr().length / 2];
		// Back in Minecraft's order 0xAABBGGRR, close to the colour that went in.
		assertEquals(0xFF, pixel >>> 24);
		assertTrue(Math.abs((pixel & 0xFF) - 0x20) < 8);
		assertTrue(Math.abs((pixel >> 8 & 0xFF) - 0x50) < 8);
		assertTrue(Math.abs((pixel >> 16 & 0xFF) - 0xC0) < 8);
	}

	@Test
	void volumeClipsInsteadOfWrappingAround() {
		short[] sound = {1000, -1000, 30000, -30000};
		short[] louder = ClipRecorder.withVolume(sound, 2.0F, 6);
		assertArrayEquals(new short[] {2000, -2000, Short.MAX_VALUE, Short.MIN_VALUE, 0, 0}, louder);
		assertEquals(2, ClipRecorder.withVolume(sound, 1.0F, 2).length);
	}

	@Test
	void fileNamesAreSafe() {
		assertEquals("Judgement_Core", ClipRecorder.safeName("Judgement Core"));
		assertEquals("Necron's_Handle", ClipRecorder.safeName("§6Necron's Handle"));
		assertEquals("Clip", ClipRecorder.safeName("../../"));
		assertEquals("Clip", ClipRecorder.safeName(null));
		assertEquals("Enchanted_Book_Power_VII", ClipRecorder.safeName("Enchanted Book (Power VII)"));
		assertEquals("0_24", ClipRecorder.duration(24.2F).replace(':', '_'));
		assertEquals("1:05", ClipRecorder.duration(65.0F));
		assertEquals("Judgement_Core.jpg", ClipRecorder.thumbnailName("Judgement_Core.avi"));
	}
}
