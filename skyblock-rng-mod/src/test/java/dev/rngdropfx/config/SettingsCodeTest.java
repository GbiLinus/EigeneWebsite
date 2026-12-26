package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsCodeTest {
	@TempDir
	Path dir;

	private static RngConfig defaults() {
		RngConfig config = new RngConfig();
		config.repairValues();
		return config;
	}

	@Test
	void roundTripKeepsEveryChangedSetting() {
		RngConfig mine = defaults();
		mine.hudScale = 1.4F;
		mine.themeAccent = "#FF8800";
		mine.minTier = "VERY_RARE";
		mine.voidgloom = false;
		mine.donFirstWarning = 90;
		mine.setClipItem("Warden Heart", false);
		String code = SettingsCode.export(mine);
		assertTrue(code.startsWith(SettingsCode.PREFIX));
		assertTrue(code.length() < 400, "code too long: " + code.length());

		SettingsCode.Decoded decoded = SettingsCode.decode("  " + code.substring(0, 20) + "\n" + code.substring(20) + " ");
		assertTrue(decoded.ok());
		RngConfig friend = SettingsCode.build(decoded.settings(), defaults());
		assertNotNull(friend);
		assertEquals(1.4F, friend.hudScale);
		assertEquals("#FF8800", friend.themeAccent);
		assertEquals("VERY_RARE", friend.minTier);
		assertFalse(friend.voidgloom);
		assertEquals(90, friend.donFirstWarning);
		assertEquals(Boolean.FALSE, friend.clipItemChoice("Warden Heart"));
		assertEquals(0, SettingsCode.changes(mine, friend));
	}

	@Test
	void defaultsMakeAnEmptyCode() {
		String code = SettingsCode.export(defaults());
		SettingsCode.Decoded decoded = SettingsCode.decode(code);
		assertTrue(decoded.ok());
		assertEquals(0, decoded.settings().size());
	}

	@Test
	void recordingAndOwnSettingsNeverTravel() {
		RngConfig mine = defaults();
		mine.clips = true;
		mine.clipMic = true;
		mine.clipMicDevice = "Studio Mic";
		mine.chatLog = true;
		mine.internetAccess = false;
		mine.ffmpegPath = "C:\\\\tools\\\\ffmpeg.exe";
		mine.sounds = false;
		String code = SettingsCode.export(mine);
		RngConfig friendBefore = defaults();
		RngConfig friend = SettingsCode.build(SettingsCode.decode(code).settings(), friendBefore);
		assertFalse(friend.clips);
		assertFalse(friend.clipMic);
		assertEquals("", friend.clipMicDevice);
		assertFalse(friend.chatLog);
		assertTrue(friend.internetAccess);
		assertEquals("", friend.ffmpegPath);
		// Ordinary settings do travel.
		assertFalse(friend.sounds);
	}

	@Test
	void aForgedCodeCannotSwitchOnRecording() {
		String json = "{\"clips\":true,\"clipMic\":true,\"chatLog\":true,\"hudScale\":1.2}";
		java.util.zip.Deflater deflater = new java.util.zip.Deflater();
		deflater.setInput(json.getBytes(StandardCharsets.UTF_8));
		deflater.finish();
		byte[] buffer = new byte[512];
		int length = deflater.deflate(buffer);
		String code = SettingsCode.PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOf(buffer, length));
		RngConfig mine = defaults();
		RngConfig result = SettingsCode.build(SettingsCode.decode(code).settings(), mine);
		assertFalse(result.clips);
		assertFalse(result.clipMic);
		assertFalse(result.chatLog);
		assertEquals(1.2F, result.hudScale);
	}

	@Test
	void brokenCodesAreRefused() {
		assertEquals("rngdropfx.profile.error.empty", SettingsCode.decode("  ").error());
		assertEquals("rngdropfx.profile.error.prefix", SettingsCode.decode("hello").error());
		assertEquals("rngdropfx.profile.error.broken", SettingsCode.decode(SettingsCode.PREFIX + "!!!").error());
		assertEquals("rngdropfx.profile.error.broken", SettingsCode.decode(SettingsCode.PREFIX + "AAAA").error());
		// Valid packing, but a value of the wrong type.
		java.util.zip.Deflater deflater = new java.util.zip.Deflater();
		deflater.setInput("{\"hudScale\":\"big\"}".getBytes(StandardCharsets.UTF_8));
		deflater.finish();
		byte[] buffer = new byte[256];
		int length = deflater.deflate(buffer);
		String code = SettingsCode.PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOf(buffer, length));
		assertEquals("rngdropfx.profile.error.broken", SettingsCode.decode(code).error());
		assertNull(SettingsCode.decode(code).settings());
	}

	@Test
	void unknownSettingsAreLeftOut() {
		java.util.zip.Deflater deflater = new java.util.zip.Deflater();
		deflater.setInput("{\"settingFromTheFuture\":5,\"confetti\":false}".getBytes(StandardCharsets.UTF_8));
		deflater.finish();
		byte[] buffer = new byte[256];
		int length = deflater.deflate(buffer);
		String code = SettingsCode.PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOf(buffer, length));
		SettingsCode.Decoded decoded = SettingsCode.decode(code);
		assertTrue(decoded.ok());
		assertFalse(SettingsCode.build(decoded.settings(), defaults()).confetti);
	}

	@Test
	void settingsThatMeanTheSameAreNoChange() {
		RngConfig empty = defaults();
		empty.cutsceneAreas.clear();
		assertEquals(0, SettingsCode.changes(empty, defaults()));
		assertEquals(SettingsCode.export(defaults()), SettingsCode.export(empty));
	}

	@Test
	void savedProfiles() {
		SettingsProfiles.useFile(dir.resolve("profiles.json"));
		assertTrue(SettingsProfiles.save("Grind", "RNGFX1-abc"));
		assertTrue(SettingsProfiles.save("Chill", "RNGFX1-def"));
		assertTrue(SettingsProfiles.save("grind", "RNGFX1-xyz"));
		assertFalse(SettingsProfiles.save("  ", "RNGFX1-def"));
		SettingsProfiles.useFile(dir.resolve("profiles.json"));
		assertEquals(2, SettingsProfiles.all().size());
		assertEquals("grind", SettingsProfiles.all().get(0).name);
		assertEquals("RNGFX1-xyz", SettingsProfiles.all().get(0).code);
		SettingsProfiles.delete("Chill");
		assertEquals(1, SettingsProfiles.all().size());
	}
}
