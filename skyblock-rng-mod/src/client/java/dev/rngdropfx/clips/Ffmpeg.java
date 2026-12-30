package dev.rngdropfx.clips;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Converts a clip to MP4 (H.264 and AAC) with ffmpeg, if the player has it installed, so it can be
 * shared on Discord and other sites. The mod brings no ffmpeg of its own.
 */
public final class Ffmpeg {
	private static String cachedFor;
	private static Path cached;
	private static long cachedAt;
	private static boolean searching;

	private Ffmpeg() {
	}

	/**
	 * The ffmpeg program: the configured path, or the first one in PATH; null if there is none, or it was not found yet.
	 * The menu asks in every frame, and going through every folder in PATH takes a while: that happens in the background.
	 */
	public static synchronized Path find(String configured) {
		String key = configured == null ? "" : configured.trim();
		long now = System.currentTimeMillis();
		if (key.equals(cachedFor) && now - cachedAt < 30_000L) {
			return cached;
		}
		if (!key.equals(cachedFor)) {
			cached = null;
		}
		if (!searching) {
			searching = true;
			Thread thread = new Thread(() -> {
				Path found = search(key);
				synchronized (Ffmpeg.class) {
					cachedFor = key;
					cached = found;
					cachedAt = System.currentTimeMillis();
					searching = false;
				}
			}, "RNG Drop FX ffmpeg search");
			thread.setDaemon(true);
			thread.start();
		}
		return cached;
	}

	private static Path search(String configured) {
		if (!configured.isEmpty()) {
			try {
				// "Copy as path" in Windows puts the path in quotes.
				Path path = Path.of(configured.replace("\"", "").trim());
				return Files.isRegularFile(path) ? path : null;
			} catch (RuntimeException e) {
				// No path at all, for example with characters the system does not allow.
				return null;
			}
		}
		String path = System.getenv("PATH");
		if (path == null) {
			return null;
		}
		boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
		for (String dir : path.split(File.pathSeparator)) {
			if (dir.isBlank()) {
				continue;
			}
			try {
				Path candidate = Path.of(dir.trim(), windows ? "ffmpeg.exe" : "ffmpeg");
				if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) {
					return candidate;
				}
			} catch (RuntimeException e) {
				// An odd PATH entry: skip it.
			}
		}
		return null;
	}

	/**
	 * Writes {@code target} from the clip. Blocks until ffmpeg is done; run it on a background thread.
	 *
	 * @throws IOException if ffmpeg fails or takes longer than five minutes
	 */
	public static void toMp4(Path ffmpeg, Path clip, Path target, int fps) throws IOException {
		Files.createDirectories(target.getParent());
		ProcessBuilder builder = new ProcessBuilder(ffmpeg.toString(), "-y", "-loglevel", "error", "-i", clip.toString(),
				"-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-pix_fmt", "yuv420p", "-r", String.valueOf(fps),
				"-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart", target.toString());
		builder.redirectErrorStream(true);
		Process process = builder.start();
		StringBuilder output = new StringBuilder();
		try (InputStream in = process.getInputStream()) {
			byte[] buffer = new byte[4096];
			int read;
			while ((read = in.read(buffer)) > 0) {
				if (output.length() < 2000) {
					output.append(new String(buffer, 0, read, java.nio.charset.StandardCharsets.UTF_8));
				}
			}
		}
		try {
			if (!process.waitFor(5, TimeUnit.MINUTES)) {
				process.destroyForcibly();
				throw new IOException("ffmpeg took too long");
			}
		} catch (InterruptedException e) {
			process.destroyForcibly();
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted");
		}
		if (process.exitValue() != 0 || !Files.isRegularFile(target)) {
			throw new IOException("ffmpeg failed: " + output.toString().trim());
		}
	}
}
