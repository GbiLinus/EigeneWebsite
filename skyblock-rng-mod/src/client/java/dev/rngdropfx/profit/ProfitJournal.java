package dev.rngdropfx.profit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.BackgroundWriter;

/**
 * The profit trackers' journal: one file a month ("2026-12.jsonl"), one line for every session that was booked, with
 * its items and the prices of that time. Lines are only ever added, never changed, so neither a crash nor a broken
 * main file loses more than the session that runs; what you delete is noted as a line of its own. {@link #replay}
 * makes the statistics again from it.
 */
final class ProfitJournal {
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	/** One line: a booked session, a deleted one ({@code delete}: its number) or a tracker that was reset. */
	static final class Line {
		long at;
		ProfitSession session;
		String delete;
		String reset;
	}

	private final Path folder;

	ProfitJournal(Path folder) {
		this.folder = folder;
	}

	void booked(ProfitSession session, long now) {
		Line line = new Line();
		line.at = now;
		line.session = session.copy();
		write(line);
	}

	void deleted(ProfitSession session, long now) {
		Line line = new Line();
		line.at = now;
		line.delete = session.id;
		write(line);
	}

	void reset(String tracker, long now) {
		Line line = new Line();
		line.at = now;
		line.reset = tracker;
		write(line);
	}

	private void write(Line line) {
		BackgroundWriter.append(folder.resolve(ProfitData.day(line.at).substring(0, 7) + ".jsonl"), () -> GSON.toJson(line));
	}

	/** Every line written at or after {@code from}, oldest first; lines that cannot be read are left out. */
	List<Line> read(long from) {
		List<Line> lines = new ArrayList<>();
		List<Path> files = new ArrayList<>();
		if (!Files.isDirectory(folder)) {
			return lines;
		}
		String first = from <= 0L ? "" : ProfitData.day(from).substring(0, 7) + ".jsonl";
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder, "*.jsonl")) {
			for (Path file : stream) {
				if (file.getFileName().toString().compareTo(first) >= 0) {
					files.add(file);
				}
			}
		} catch (IOException e) {
			RngDropFxClient.LOGGER.warn("Could not look through the profit journal", e);
			return lines;
		}
		files.sort(null);
		int broken = 0;
		for (Path file : files) {
			try {
				for (String text : new String(Files.readAllBytes(file), StandardCharsets.UTF_8).split("\n")) {
					if (text.isBlank()) {
						continue;
					}
					try {
						Line line = GSON.fromJson(text, Line.class);
						if (line != null && line.at >= from) {
							if (line.session != null) {
								line.session.repair();
							}
							lines.add(line);
						}
					} catch (JsonParseException e) {
						broken++;
					}
				}
			} catch (IOException e) {
				RngDropFxClient.LOGGER.warn("Could not read {}", file, e);
			}
		}
		if (broken > 0) {
			RngDropFxClient.LOGGER.warn("{} lines of the profit journal could not be read", broken);
		}
		return lines;
	}

	/**
	 * Books what the journal has and the main file has not.
	 *
	 * @return how many sessions came back
	 */
	static int replay(ProfitData data, List<Line> lines) {
		int found = 0;
		java.util.Set<String> booked = new java.util.HashSet<>(data.booked);
		data.trackers.values().forEach(record -> record.history.forEach(session -> booked.add(session.id)));
		for (Line line : lines) {
			if (line.session != null && line.session.finished() && !booked.contains(line.session.id)) {
				if (data.book(line.session)) {
					booked.add(line.session.id);
					data.open.values().removeIf(session -> session.id.equals(line.session.id));
					data.settling.removeIf(session -> session.id.equals(line.session.id));
					found++;
				}
			} else if (line.delete != null) {
				for (ProfitData.Record record : new ArrayList<>(data.trackers.values())) {
					for (ProfitSession session : new ArrayList<>(record.history)) {
						if (session.id.equals(line.delete)) {
							data.unbook(session);
						}
					}
				}
			} else if (line.reset != null && line.at > data.savedAt) {
				data.forget(line.reset);
			}
		}
		return found;
	}
}
