package dev.rngdropfx.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import dev.rngdropfx.RngDropFxClient;

/**
 * Writes files on a thread of its own, so a drop never waits for the disk: the statistics and the trophy
 * cabinet are saved the moment a drop comes in, while its animation starts. The text of
 * small files is made on the caller's thread; only the writing waits. If a file is saved again before the last version was written,
 * only the newest is written. Every file is written to a temporary file first and then moved into place,
 * so a crash never leaves half a file. {@link #flush} waits for everything when the game closes.
 */
public final class BackgroundWriter {
	private static final Map<Path, Supplier<String>> PENDING = new LinkedHashMap<>();
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX saver");
		thread.setDaemon(true);
		thread.setPriority(Thread.NORM_PRIORITY - 1);
		return thread;
	});
	/** What else is to be done, in this order, before the files above. Guarded by {@link #PENDING}. */
	private static final java.util.ArrayDeque<Job> JOBS = new java.util.ArrayDeque<>();
	/** True while the worker has files to write or is writing one. Guarded by {@link #PENDING}. */
	private static boolean busy;
	private static final java.util.concurrent.atomic.AtomicInteger WRITTEN = new java.util.concurrent.atomic.AtomicInteger();

	private BackgroundWriter() {
	}

	/** Saves {@code text} to {@code path} soon, on the writer's thread. */
	public static void write(Path path, String text) {
		write(path, () -> text);
	}

	/**
	 * Like the other, but the text is made on the writer's thread too: for big files. What the text is made of
	 * must not change any more once it is handed in.
	 */
	public static void write(Path path, Supplier<String> text) {
		synchronized (PENDING) {
			PENDING.put(path, text);
			if (!busy) {
				busy = true;
				WORKER.execute(BackgroundWriter::drain);
			}
		}
	}

	/** Adds a line to the end of {@code path} soon, on the writer's thread. The line before it stays whole even if the game crashes. */
	public static void append(Path path, Supplier<String> line) {
		run(() -> {
			String text = line.get();
			Files.createDirectories(path.toAbsolutePath().getParent());
			boolean whole = true;
			if (Files.isRegularFile(path) && Files.size(path) > 0L) {
				// A crash may have left half a line: the next one must not be stuck to it.
				try (java.nio.channels.SeekableByteChannel end = Files.newByteChannel(path)) {
					java.nio.ByteBuffer last = java.nio.ByteBuffer.allocate(1);
					end.position(end.size() - 1L).read(last);
					whole = last.get(0) == '\n';
				}
			}
			Files.writeString(path, (whole ? "" : "\n") + text + "\n", StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE,
					java.nio.file.StandardOpenOption.APPEND);
		});
	}

	/** Something to do with files. */
	@FunctionalInterface
	public interface Job {
		void run() throws IOException;
	}

	/** Does something with files on the writer's thread, before whatever is handed in later. */
	public static void run(Job job) {
		synchronized (PENDING) {
			JOBS.add(job);
			if (!busy) {
				busy = true;
				WORKER.execute(BackgroundWriter::drain);
			}
		}
	}

	private static void drain() {
		while (true) {
			Path path;
			Supplier<String> text;
			Job job;
			synchronized (PENDING) {
				job = JOBS.poll();
			}
			if (job != null) {
				try {
					job.run();
					WRITTEN.incrementAndGet();
				} catch (IOException | RuntimeException | LinkageError e) {
					RngDropFxClient.LOGGER.error("Could not save", e);
				}
				continue;
			}
			synchronized (PENDING) {
				if (!JOBS.isEmpty()) {
					continue;
				}
				Iterator<Map.Entry<Path, Supplier<String>>> next = PENDING.entrySet().iterator();
				if (!next.hasNext()) {
					busy = false;
					PENDING.notifyAll();
					return;
				}
				Map.Entry<Path, Supplier<String>> entry = next.next();
				path = entry.getKey();
				text = entry.getValue();
				next.remove();
			}
			try {
				writeNow(path, text.get());
				WRITTEN.incrementAndGet();
			} catch (IOException | RuntimeException | LinkageError e) {
				RngDropFxClient.LOGGER.error("Could not save {}", path, e);
			}
		}
	}

	/** Writes a file now, through a temporary file next to it; for a {@link Job} that does more with the file afterwards. */
	public static void writeNow(Path path, String text) throws IOException {
		Path parent = path.toAbsolutePath().getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		Path temp = path.resolveSibling(path.getFileName() + ".tmp");
		Files.writeString(temp, text, StandardCharsets.UTF_8);
		try {
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/** How many files were written since the game started; for the Performance tab. */
	public static int written() {
		return WRITTEN.get();
	}

	/**
	 * Waits until every file handed in so far is written, at most {@code timeoutMillis}.
	 *
	 * @return true if nothing is left to write
	 */
	public static boolean flush(long timeoutMillis) {
		long deadline = System.currentTimeMillis() + timeoutMillis;
		synchronized (PENDING) {
			while (busy || !PENDING.isEmpty() || !JOBS.isEmpty()) {
				long left = deadline - System.currentTimeMillis();
				if (left <= 0L) {
					return false;
				}
				try {
					PENDING.wait(left);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return false;
				}
			}
			return true;
		}
	}
}
