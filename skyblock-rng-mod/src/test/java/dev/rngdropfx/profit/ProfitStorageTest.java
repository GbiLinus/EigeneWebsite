package dev.rngdropfx.profit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.Gson;
import dev.rngdropfx.config.BackgroundWriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Nothing booked gets lost, and nothing comes back twice. */
class ProfitStorageTest {
	private static final long START = 1_800_000_000_000L;
	private static final long HOUR = 3_600_000L;
	@TempDir
	Path folder;

	private static ProfitSession session(int number, long coins) {
		ProfitSession session = new ProfitSession(TrackerId.of(Gather.DIAMOND), ProfitArea.DEEP_CAVERNS, START + number * HOUR);
		session.id = "test-" + number;
		session.addCoins(coins, START + number * HOUR + 1000L);
		session.activeMs = 60_000L;
		session.endedAt = START + number * HOUR + 2000L;
		return session;
	}

	private ProfitJournal journal() {
		return new ProfitJournal(folder.resolve("journal"));
	}

	private void write(String name, ProfitData data) throws IOException {
		Files.writeString(folder.resolve(name), new Gson().toJson(data));
	}

	private ProfitSession load() {
		ProfitTrackers.open(folder.resolve("profit.json"), null, journal(), START + 100 * HOUR);
		return ProfitTrackers.total(TrackerId.of(Gather.DIAMOND));
	}

	@Test
	void theJournalFillsWhatACrashLost() throws IOException {
		ProfitData data = new ProfitData();
		data.version = ProfitData.VERSION;
		data.book(session(1, 100));
		data.savedAt = START + HOUR + 5000L;
		write("profit.json", data);
		ProfitJournal journal = journal();
		journal.booked(session(1, 100), START + HOUR + 2000L);
		journal.booked(session(2, 200), START + 2 * HOUR + 2000L);
		assertTrue(BackgroundWriter.flush(5000L));
		assertEquals(300L, load().coins);
		assertEquals(300L, load().coins, "however often it starts");
	}

	@Test
	void drillsCountedByOlderVersionsGo() throws IOException {
		ProfitSession with = session(1, 100);
		with.add("DIVAN_DRILL", "DIVAN_DRILL", "Divan's Drill", 1, with.startedAt);
		with.items.get("DIVAN_DRILL").each = 1_000_000_000.0;
		with.items.get("DIVAN_DRILL").market = "AUCTION";
		with.endedAt = with.startedAt + 2000L;
		ProfitData data = new ProfitData();
		data.version = ProfitData.VERSION;
		data.book(with);
		data.book(session(2, 50));
		data.savedAt = START + 3 * HOUR;
		assertEquals(1_000_000_150L, ProfitStats.of(data, List.of(), ProfitStats.Period.ALL, java.time.LocalDate.now()).total());
		write("profit.json", data);
		journal().booked(with, with.endedAt);
		assertTrue(BackgroundWriter.flush(5000L));
		for (int start = 0; start < 2; start++) {
			ProfitSession total = load();
			assertEquals(150L, total.coins);
			assertTrue(total.items.isEmpty(), "start " + start);
			assertEquals(120_000L, total.activeMs);
			assertTrue(BackgroundWriter.flush(5000L));
		}
		// The journal alone tells the same.
		Files.delete(folder.resolve("profit.json"));
		ProfitSession total = load();
		assertEquals(100L, total.coins);
		assertTrue(total.items.isEmpty());
	}

	@Test
	void withoutAReadableFileTheJournalIsEnough() throws IOException {
		Files.writeString(folder.resolve("profit.json"), "{\"trackers\": {\"MINING");
		ProfitJournal journal = journal();
		for (int i = 1; i <= 3; i++) {
			journal.booked(session(i, 100), START + i * HOUR + 2000L);
		}
		journal.deleted(session(2, 100), START + 4 * HOUR);
		assertTrue(BackgroundWriter.flush(5000L));
		// The last line broke off when the power went.
		Path file;
		try (var files = Files.list(folder.resolve("journal"))) {
			file = files.findFirst().orElseThrow();
		}
		Files.writeString(file, Files.readString(file) + "{\"at\":18000");
		assertEquals(200L, load().coins);
		assertTrue(Files.exists(folder.resolve("rngdropfx-profit.json.broken")));
	}

	@Test
	void aResetStaysAReset() {
		ProfitJournal journal = journal();
		journal.booked(session(1, 100), START + HOUR);
		journal.reset("MINING/DIAMOND", START + 2 * HOUR);
		journal.booked(session(3, 50), START + 3 * HOUR);
		assertTrue(BackgroundWriter.flush(5000L));
		assertEquals(50L, load().coins);
	}

	@Test
	void theTrackersOfOlderVersionsAreTakenOver() throws IOException {
		String old = "{\"areas\":{\"CRYSTAL_HOLLOWS\":{\"total\":{\"area\":\"CRYSTAL_HOLLOWS\",\"coins\":900,\"runs\":4,\"items\":{}},"
				+ "\"history\":[{\"area\":\"CRYSTAL_HOLLOWS\",\"startedAt\":" + START + ",\"endedAt\":" + (START + HOUR) + ",\"coins\":400,\"runs\":2,"
				+ "\"items\":{\"DIAMOND\":{\"name\":\"Diamond\",\"id\":\"DIAMOND\",\"count\":10,\"each\":8,\"market\":\"BAZAAR\"}}}]}},"
				+ "\"saved\":[{\"area\":\"CUSTOM\",\"name\":\"Mein Lauf\",\"startedAt\":5,\"endedAt\":9,\"coins\":7,\"items\":{}}]}";
		Files.writeString(folder.resolve("profit.json"), old);
		load();
		ProfitSession total = ProfitTrackers.total(new TrackerId(Activity.OTHER, "CRYSTAL_HOLLOWS"));
		assertEquals(900L, total.coins, "older sessions are in the total");
		assertEquals(10L, total.items.get("DIAMOND").count);
		assertEquals("Mein Lauf", ProfitTrackers.saved().get(0).name);
		assertEquals(old, Files.readString(folder.resolve("rngdropfx-profit.v1.json")), "the old file is kept");
		assertTrue(BackgroundWriter.flush(5000L));
		assertEquals(1, journal().read(0L).size());
	}

	@Test
	void whatIsSavedDoesNotChangeWhileItIsWritten() {
		ProfitData data = new ProfitData();
		data.book(session(1, 100));
		ProfitSession open = session(2, 5);
		data.open.put("a", open);
		data.custom = session(3, 1);
		data.customRunning = true;
		ProfitData copy = data.snapshot();
		open.addCoins(50L, START);
		data.custom.addCoins(50L, START);
		data.book(session(4, 1000));
		data.open.clear();
		assertEquals(5L, copy.open.get("a").coins);
		assertEquals(1L, copy.custom.coins);
		assertTrue(copy.customRunning);
		assertEquals(100L, copy.trackers.get("MINING/DIAMOND").total.coins);
		assertEquals(1, copy.trackers.get("MINING/DIAMOND").history.size());
		assertEquals(1, copy.days.values().stream().mapToInt(day -> day.values().stream().mapToInt(row -> row.sessions).sum()).sum());
	}

	@Test
	void nothingIsBookedTwice() {
		ProfitData data = new ProfitData();
		assertTrue(data.book(session(1, 100)));
		assertFalse(data.book(session(1, 100)));
		ProfitJournal.Line line = new ProfitJournal.Line();
		line.at = START;
		line.session = session(1, 100);
		assertEquals(0, ProfitJournal.replay(data, List.of(line)));
		assertEquals(100L, data.trackers.get("MINING/DIAMOND").total.coins);
	}
}
