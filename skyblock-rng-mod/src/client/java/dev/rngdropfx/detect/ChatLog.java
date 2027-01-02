package dev.rngdropfx.detect;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.RngDropFxClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * The chat log for finding missed drops: server lines that look like a drop are written to
 * {@code .minecraft/rngdropfx/chat-log.txt}, those the mod did not recognise and those it did, each with
 * a {@code /rngfx simulate} line that plays it again with its colours. Player chat is never written.
 * The file stays on the computer; the player can send it to have a missed line added.
 */
public final class ChatLog {
	/** Words that drop lines, rare spawns and loot lines contain. */
	private static final Pattern CANDIDATE = Pattern.compile(
			"(?i)\\b(drop|drops|catch|reward|loot|bundle|spawn|spawned|rng|wow!|found an?|summoning eye|treasure|trophy|pet|obtained)\\b");
	private static final long MAX_BYTES = 512L * 1024L;
	private static final String FILE_NAME = "chat-log.txt";
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
	private static final AtomicInteger WRITTEN = new AtomicInteger();
	private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX chat log");
		thread.setDaemon(true);
		return thread;
	});

	/** What the mod made of a line. */
	public enum Outcome {
		/** Recognised and celebrated. */
		DETECTED,
		/** Recognised, but the settings leave it out (tier, area, ignored items). */
		FILTERED,
		/** Not recognised: the lines to send in. */
		NOT_DETECTED,
		SUMMONING_EYE,
		NUCLEUS
	}

	private ChatLog() {
	}

	public static Path file() {
		return FabricLoader.getInstance().getGameDir().resolve("rngdropfx").resolve(FILE_NAME);
	}

	/** Lines written this session. */
	public static int written() {
		return WRITTEN.get();
	}

	/**
	 * Whether a line is worth writing down: it has a drop word, and it is no player chat. Player chat has a
	 * colon before the message ("[MVP+] Steve: RARE DROP!", "Party > Steve: ..."), drop lines have none before
	 * their first drop word.
	 */
	public static boolean isCandidate(String text) {
		if (text == null || text.isBlank() || text.length() > 300) {
			return false;
		}
		Matcher matcher = CANDIDATE.matcher(text);
		if (!matcher.find()) {
			return false;
		}
		int colon = text.indexOf(':');
		return colon < 0 || colon > matcher.start();
	}

	/** Writes a line down if it is a candidate, or always when the mod detected it. */
	public static void record(Outcome outcome, Component message, String text, DropEvent event) {
		if (outcome != Outcome.DETECTED && outcome != Outcome.FILTERED && !isCandidate(text)) {
			return;
		}
		String entry = entry(LocalDateTime.now(), outcome, text, legacy(message), event);
		WRITTEN.incrementAndGet();
		WRITER.execute(() -> append(entry));
	}

	static String entry(LocalDateTime time, Outcome outcome, String text, String legacy, DropEvent event) {
		StringBuilder line = new StringBuilder();
		line.append(TIME.format(time)).append("  ").append(outcome.name().replace('_', ' ').toLowerCase(Locale.ROOT));
		if (event != null) {
			line.append("  ").append(event.tier().name()).append(' ').append(event.category().name()).append(" \"").append(event.itemName())
					.append('"');
		}
		line.append('\n').append("    ").append(text.replace('\n', ' ')).append('\n');
		line.append("    /rngfx simulate ").append(legacy.replace('\n', ' ')).append('\n');
		return line.toString();
	}

	private static void append(String entry) {
		Path path = file();
		try {
			Files.createDirectories(path.getParent());
			if (Files.exists(path) && Files.size(path) > MAX_BYTES) {
				Files.move(path, path.resolveSibling("chat-log.old.txt"), StandardCopyOption.REPLACE_EXISTING);
			}
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
				writer.write(entry);
			}
		} catch (IOException e) {
			RngDropFxClient.LOGGER.warn("Chat log: could not write {}", path, e);
		}
	}

	/** Empties the log. */
	public static void clear() {
		WRITER.execute(() -> {
			try {
				Files.deleteIfExists(file());
				Files.deleteIfExists(file().resolveSibling("chat-log.old.txt"));
			} catch (IOException e) {
				RngDropFxClient.LOGGER.warn("Chat log: could not delete it", e);
			}
		});
		WRITTEN.set(0);
	}

	/**
	 * The message with {@code &} colour and format codes, as {@code /rngfx simulate} takes it. Colours
	 * that are no chat colour become the nearest one.
	 */
	public static String legacy(Component message) {
		StringBuilder out = new StringBuilder();
		String[] last = {""};
		message.<Object>visit((style, segment) -> {
			if (segment.isEmpty()) {
				return Optional.empty();
			}
			String codes = codes(style);
			if (!codes.equals(last[0])) {
				out.append(codes);
				last[0] = codes;
			}
			out.append(segment.replace('§', '&'));
			return Optional.empty();
		}, Style.EMPTY);
		return out.toString();
	}

	private static String codes(Style style) {
		StringBuilder codes = new StringBuilder();
		TextColor color = style.getColor();
		codes.append('&').append(color == null ? 'f' : nearest(color.getValue()));
		if (style.isBold()) {
			codes.append("&l");
		}
		if (style.isItalic()) {
			codes.append("&o");
		}
		if (style.isUnderlined()) {
			codes.append("&n");
		}
		if (style.isStrikethrough()) {
			codes.append("&m");
		}
		if (style.isObfuscated()) {
			codes.append("&k");
		}
		return codes.toString();
	}

	/** The 16 chat colours, in the order of their codes 0-9 and a-f. */
	private static final int[] COLORS = {
			0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
			0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
	};
	private static final String CODES = "0123456789abcdef";

	/** The code of the chat colour nearest to this one. */
	static char nearest(int rgb) {
		int best = 15;
		long bestDistance = Long.MAX_VALUE;
		for (int i = 0; i < COLORS.length; i++) {
			int value = COLORS[i];
			int dr = (value >> 16 & 0xFF) - (rgb >> 16 & 0xFF);
			int dg = (value >> 8 & 0xFF) - (rgb >> 8 & 0xFF);
			int db = (value & 0xFF) - (rgb & 0xFF);
			long distance = (long) dr * dr + (long) dg * dg + (long) db * db;
			if (distance < bestDistance) {
				bestDistance = distance;
				best = i;
			}
		}
		return CODES.charAt(best);
	}

}
