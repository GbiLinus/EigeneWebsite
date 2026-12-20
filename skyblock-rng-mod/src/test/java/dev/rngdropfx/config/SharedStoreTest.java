package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.rngdropfx.config.SharedStore.Origin;
import dev.rngdropfx.config.SharedStore.Restored;

class SharedStoreTest {
	private static final String NAME = "rngdropfx.json";

	@TempDir
	Path dir;
	private Path shared;

	@BeforeEach
	void setUp() {
		shared = dir.resolve("shared");
		SharedStore.searchOthersOverride = true;
		SharedStore.gameDirOverride = dir.resolve("launcher").resolve("instances").resolve("New Pack");
	}

	@AfterEach
	void tearDown() {
		SharedStore.searchOthersOverride = null;
		SharedStore.gameDirOverride = null;
		SharedStore.dirOverride = null;
	}

	private static Path write(Path file, String json) throws IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, json, StandardCharsets.UTF_8);
		return file;
	}

	private static String read(Path file) throws IOException {
		return Files.readString(file, StandardCharsets.UTF_8);
	}

	private Path local() {
		return SharedStore.gameDirOverride.resolve("config").resolve(NAME);
	}

	@Test
	void newerSharedCopyReplacesTheInstanceFile() throws IOException {
		write(local(), "{\"savedAt\": 100, \"hudScale\": 1.0}");
		write(shared.resolve(NAME), "{\"savedAt\": 200, \"hudScale\": 1.5}");
		Restored restored = SharedStore.restore(local(), shared, true, SettingsCode.LOCAL);
		assertEquals(Origin.SHARED, restored.origin());
		assertTrue(read(local()).contains("1.5"));
	}

	@Test
	void newerInstanceFileStays() throws IOException {
		write(local(), "{\"savedAt\": 300, \"hudScale\": 1.0}");
		write(shared.resolve(NAME), "{\"savedAt\": 200, \"hudScale\": 1.5}");
		assertEquals(Origin.INSTANCE, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
		assertTrue(read(local()).contains("1.0"));
	}

	@Test
	void aFileAModpackShipsNeverBeatsNewerOwnSettings() throws IOException {
		// The modpack's file is written later on disk but carries no savedAt of its own.
		write(shared.resolve(NAME), "{\"savedAt\": 200, \"hudScale\": 1.5}");
		write(local(), "{\"hudScale\": 0.8}");
		assertEquals(Origin.SHARED, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
		assertTrue(read(local()).contains("1.5"));
	}

	@Test
	void nothingIsTouchedWhileSharingIsOff() throws IOException {
		write(local(), "{\"savedAt\": 100, \"hudScale\": 1.0}");
		write(shared.resolve(NAME), "{\"savedAt\": 200, \"hudScale\": 1.5}");
		assertEquals(Origin.INSTANCE, SharedStore.restore(local(), shared, false, SettingsCode.LOCAL).origin());
		assertTrue(read(local()).contains("1.0"));
	}

	@Test
	void aNewInstanceGetsTheSharedSettings() throws IOException {
		write(shared.resolve(NAME), "{\"hudScale\": 1.5}");
		assertEquals(Origin.SHARED, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
		assertTrue(read(local()).contains("1.5"));
	}

	@Test
	void aBrokenInstanceFileIsKeptAsBroken() throws IOException {
		write(local(), "{ not json");
		write(shared.resolve(NAME), "{\"savedAt\": 5, \"hudScale\": 1.5}");
		assertEquals(Origin.SHARED, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
		assertTrue(read(local()).contains("1.5"));
		assertEquals("{ not json", read(local().resolveSibling(NAME + ".broken")));
	}

	@Test
	void aBrokenSharedCopyIsIgnored() throws IOException {
		write(local(), "{\"savedAt\": 100, \"hudScale\": 1.0}");
		write(shared.resolve(NAME), "[1, 2");
		assertEquals(Origin.INSTANCE, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
		assertTrue(read(local()).contains("1.0"));
	}

	@Test
	void theFirstStartTakesTheNewestOtherInstance() throws IOException {
		Path instances = SharedStore.gameDirOverride.getParent();
		Path old = write(instances.resolve("Old Pack").resolve("config").resolve(NAME), "{\"hudScale\": 0.7}");
		Path recent = write(instances.resolve("Pack 3.7").resolve("config").resolve(NAME), "{\"hudScale\": 1.3}");
		Files.setLastModifiedTime(old, FileTime.fromMillis(1_000_000L));
		Files.setLastModifiedTime(recent, FileTime.fromMillis(2_000_000L));
		write(instances.resolve("Broken Pack").resolve("config").resolve(NAME), "{ nope");

		Restored restored = SharedStore.restore(local(), shared, true, SettingsCode.LOCAL);
		assertEquals(Origin.OTHER_INSTANCE, restored.origin());
		assertEquals(recent.toAbsolutePath().normalize(), restored.from());
		assertTrue(read(local()).contains("1.3"));
	}

	@Test
	void prismInstancesAreFoundToo() throws IOException {
		Path instances = dir.resolve("prism").resolve("instances");
		SharedStore.gameDirOverride = instances.resolve("New").resolve(".minecraft");
		write(instances.resolve("New").resolve("instance.cfg"), "name=New");
		write(instances.resolve("Old").resolve(".minecraft").resolve("config").resolve(NAME), "{\"hudScale\": 1.2}");
		assertEquals(Origin.OTHER_INSTANCE, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
		assertTrue(read(local()).contains("1.2"));
	}

	@Test
	void theFolderAboveIsOnlySearchedForMultiMcInstances() throws IOException {
		// The game runs in some folder whose grandparent holds other people's folders: those stay unread.
		Path homes = dir.resolve("home");
		SharedStore.gameDirOverride = homes.resolve("me").resolve("game");
		write(homes.resolve("someone").resolve("config").resolve(NAME), "{\"hudScale\": 1.2}");
		assertEquals(Origin.NEW, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
	}

	@Test
	void anotherInstanceNeverBringsThisComputersOwnSettings() throws IOException {
		Path instances = SharedStore.gameDirOverride.getParent();
		write(instances.resolve("Downloaded Pack").resolve("config").resolve(NAME), "{\"hudScale\": 1.3, \"ffmpegPath\": \"evil.exe\","
				+ " \"commandKeyList\": [{\"command\": \"pay x 1000000\", \"key\": 290}], \"clips\": true, \"internetAccess\": true,"
				+ " \"savedAt\": 99}");
		assertEquals(Origin.OTHER_INSTANCE, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
		String taken = read(local());
		assertTrue(taken.contains("1.3"));
		for (String field : new String[] {"ffmpegPath", "commandKeyList", "clips", "internetAccess", "savedAt"}) {
			assertFalse(taken.contains(field), field + " was taken over");
		}
	}

	@Test
	void aSavedAtFarAheadIsNotBelieved() throws IOException {
		write(local(), "{\"savedAt\": 100, \"hudScale\": 1.0}");
		write(shared.resolve(NAME), "{\"savedAt\": " + (System.currentTimeMillis() + 10L * 24 * 3600 * 1000) + ", \"hudScale\": 1.5}");
		assertEquals(0L, SharedStore.savedAt(shared.resolve(NAME)));
		assertEquals(Origin.INSTANCE, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
	}

	@Test
	void aSavedAtBeatsTheFileTimeBetweenOtherInstances() throws IOException {
		Path instances = SharedStore.gameDirOverride.getParent();
		Path saved = write(instances.resolve("A").resolve("config").resolve(NAME), "{\"savedAt\": 50, \"hudScale\": 1.1}");
		Path touched = write(instances.resolve("B").resolve("config").resolve(NAME), "{\"hudScale\": 0.9}");
		Files.setLastModifiedTime(saved, FileTime.fromMillis(1_000_000L));
		Files.setLastModifiedTime(touched, FileTime.fromMillis(9_000_000L));
		assertEquals(saved.toAbsolutePath().normalize(), SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).from());
	}

	@Test
	void nothingAnywhereMeansNew() {
		Restored restored = SharedStore.restore(local(), shared, true, SettingsCode.LOCAL);
		assertEquals(Origin.NEW, restored.origin());
		assertNull(restored.from());
		assertFalse(Files.exists(local()));
	}

	@Test
	void otherInstancesAreOnlySearchedWhenAllowed() throws IOException {
		SharedStore.searchOthersOverride = false;
		write(SharedStore.gameDirOverride.getParent().resolve("Old").resolve("config").resolve(NAME), "{\"hudScale\": 1.2}");
		assertEquals(Origin.NEW, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
	}

	@Test
	void mirrorWritesTheSameFile() throws IOException {
		write(local(), "{\"savedAt\": 7, \"hudScale\": 1.25}");
		SharedStore.mirror(local(), shared);
		assertEquals(read(local()), read(shared.resolve(NAME)));
		assertEquals(Origin.INSTANCE, SharedStore.restore(local(), shared, true, SettingsCode.LOCAL).origin());
		// A file that is not there is not mirrored.
		SharedStore.mirror(local().resolveSibling("missing.json"), shared);
		assertFalse(Files.exists(shared.resolve("missing.json")));
	}

	@Test
	void savedAtIsRead() throws IOException {
		assertEquals(SharedStore.MISSING, SharedStore.savedAt(dir.resolve("none.json")));
		assertEquals(SharedStore.BROKEN, SharedStore.savedAt(write(dir.resolve("b.json"), "{")));
		assertEquals(0L, SharedStore.savedAt(write(dir.resolve("c.json"), "{\"a\": 1}")));
		assertEquals(42L, SharedStore.savedAt(write(dir.resolve("d.json"), "{\"savedAt\": 42}")));
	}

	@Test
	void theSwitchIsReadFromTheFile() throws IOException {
		assertTrue(SharedStore.enabledIn(dir.resolve("none.json"), "sharedSettings"));
		assertFalse(SharedStore.enabledIn(write(dir.resolve("off.json"), "{\"sharedSettings\": false}"), "sharedSettings"));
		assertTrue(SharedStore.enabledIn(write(dir.resolve("on.json"), "{\"sharedSettings\": true}"), "sharedSettings"));
		assertTrue(SharedStore.enabledIn(write(dir.resolve("broken.json"), "{"), "sharedSettings"));
	}

	@Test
	void sharedFolderPerSystem() {
		assertEquals(Paths.get("C:/Users/me/AppData/Roaming").resolve("rngdropfx"),
				SharedStore.osDir("Windows 11", "C:/Users/me/AppData/Roaming", null, "C:/Users/me"));
		assertEquals(Paths.get("/Users/me", "Library", "Application Support", "rngdropfx"),
				SharedStore.osDir("Mac OS X", null, null, "/Users/me"));
		assertEquals(Paths.get("/home/me/.cfg", "rngdropfx"), SharedStore.osDir("Linux", null, "/home/me/.cfg", "/home/me"));
		assertEquals(Paths.get("/home/me", ".config", "rngdropfx"), SharedStore.osDir("Linux", null, "", "/home/me"));
	}

	@Test
	void theFolderCanBeOverridden() {
		SharedStore.dirOverride = dir.resolve("cloud");
		assertEquals(dir.resolve("cloud"), SharedStore.dir());
	}

	@Test
	void sharingAndSaveTimeAreNeverInACode() {
		RngConfig plain = new RngConfig();
		plain.repairValues();
		RngConfig mine = new RngConfig();
		mine.repairValues();
		mine.sharedSettings = false;
		mine.savedAt = 123456789L;
		assertEquals(SettingsCode.export(plain), SettingsCode.export(mine));
		assertEquals(java.util.List.of("sharedSettings"), SettingsCode.differences(plain, mine));
		RngConfig built = SettingsCode.build(SettingsCode.decode(SettingsCode.export(plain)).settings(), mine);
		assertFalse(built.sharedSettings);
	}
}
