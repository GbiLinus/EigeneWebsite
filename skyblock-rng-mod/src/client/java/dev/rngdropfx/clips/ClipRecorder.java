package dev.rngdropfx.clips;

import java.nio.file.AccessDeniedException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import dev.rngdropfx.config.BackgroundWriter;
import net.minecraft.ChatFormatting;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.stats.Trophies;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * The replay buffer behind the trophy cabinet. While clips are on, the screen (and, if switched on, the
 * microphone) is recorded all the time, but only the last seconds stay in memory. When a drop is
 * celebrated, those seconds and everything until the animation has ended are saved as a clip file and
 * linked to the drop's trophy. Several drops in a row end up in one clip.
 *
 * <p>A clip that was begun is always finished: when clips are switched off, the window changes its size or is minimised,
 * the game closes or crashes. If one cannot be saved after several tries, the player is told why.
 */
public final class ClipRecorder {
	public static final ClipRecorder INSTANCE = new ClipRecorder();

	private static final long SECOND = 1_000_000_000L;
	/** Seconds the clip goes on after the animation has ended. */
	private static final float TAIL = 1.5F;
	/** A clip ends at the latest this many seconds after the last drop, even if animations still play. */
	private static final float MAX_AFTER = 45.0F;
	/** The most memory for pictures; at 720p one second is about 2 MB. */
	private static final long MAX_FRAME_MEMORY = 400L * 1024 * 1024;
	private static final float JPEG_QUALITY = 0.72F;

	/** What the microphone is doing, for the menu. */
	public enum MicState {
		OFF, STARTING, RECORDING, NO_DEVICE, FAILED
	}

	/**
	 * What became of the last drop or clip, for the menu.
	 *
	 * @param saved whether there is a clip
	 * @param key   the text that says so
	 */
	public record Last(boolean saved, String key, String detail) {
	}

	/** A summary for the menu. */
	public record Status(boolean recording, boolean failed, float seconds, long bytes, int skippedPerSecond, MicState mic, float micLevel,
			int saving, boolean pending, int requested, int readBack, int encoded, int shrunk, String way, Last last) {
	}

	private final FrameRing frames = new FrameRing(frameMemory());
	private final PcmRing sound = new PcmRing(MicRecorder.SAMPLE_RATE, 30.0F + MAX_AFTER + 30.0F);
	private final FrameGrabber grabber = new FrameGrabber(frames);
	private final MicRecorder mic = new MicRecorder(sound);
	private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX clip writer");
		thread.setDaemon(true);
		thread.setPriority(Thread.NORM_PRIORITY - 1);
		return thread;
	});
	private boolean active;
	private volatile boolean closing;
	private volatile Pending pending;
	private final AtomicInteger saving = new AtomicInteger();
	private volatile Last last;
	private int skippedPerSecond;
	private long skippedSince;

	/** A clip that is still being recorded. */
	private static final class Pending {
		final long start;
		final long firstDrop;
		final List<String> ids = new ArrayList<>();
		final String name;
		long lastDrop;
		long animationEnd;
		long end;

		Pending(long start, long drop, String name) {
			this.start = start;
			this.firstDrop = drop;
			this.lastDrop = drop;
			this.name = name;
		}
	}

	private ClipRecorder() {
	}

	/**
	 * Memory for pictures: a sixth of Java's memory, at most {@link #MAX_FRAME_MEMORY}. A method, not a
	 * constant: {@link #INSTANCE} is built before the class's other static fields are set.
	 */
	private static long frameMemory() {
		return Math.max(32L * 1024 * 1024, Math.min(MAX_FRAME_MEMORY, Runtime.getRuntime().maxMemory() / 6));
	}

	/** The folder the clips are saved in: {@code .minecraft/rngdropfx/clips}. */
	public static Path folder() {
		return FabricLoader.getInstance().getGameDir().resolve("rngdropfx").resolve("clips");
	}

	/** Where MP4 copies go. */
	public static Path exportFolder() {
		return folder().resolve("mp4");
	}

	private static boolean wanted(RngConfig config) {
		return config.enabled && config.clips;
	}

	/** Called by the mixin at the end of every frame, on the render thread. */
	public void onFrameEnd(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		if (!wanted(config)) {
			if (active) {
				stop();
			}
			return;
		}
		active = true;
		grabber.capture(minecraft.gameRenderer.mainRenderTarget(), config.clipFpsValue(), config.clipHeightValue(), JPEG_QUALITY);
	}

	private void stop() {
		active = false;
		Pending clip = pending;
		if (clip != null) {
			// Switched off in the middle of a clip: what there is of it is kept.
			end(clip);
		}
		grabber.release();
		frames.clear();
		mic.stop();
	}

	/** Ends a clip right now. */
	private void end(Pending clip) {
		long now = System.nanoTime();
		clip.animationEnd = clip.animationEnd == 0L ? now : clip.animationEnd;
		clip.end = clip.end == 0L ? now : Math.min(now, clip.end);
		finish(clip);
	}

	/** Called every client tick. */
	public void tick(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		if (pending != null && !active && wanted(config)) {
			// No picture yet, or none any more: the clip still comes to its end.
			follow(System.nanoTime());
		}
		if (!active || !wanted(config)) {
			if (mic.state() != MicRecorder.State.OFF) {
				mic.stop();
			}
			return;
		}
		if (config.clipMic) {
			mic.start(config.clipMicDevice == null ? "" : config.clipMicDevice);
		} else if (mic.state() != MicRecorder.State.OFF) {
			mic.stop();
		}
		long now = System.nanoTime();
		if (now - skippedSince >= SECOND) {
			skippedPerSecond = grabber.takeSkipped();
			skippedSince = now;
		}
		frames.trimBefore(now - (config.clipSecondsBeforeValue() + 1) * SECOND);
		follow(now);
	}

	/** Sees whether the clip being recorded is over. */
	private void follow(long now) {
		Pending clip = pending;
		if (clip == null) {
			return;
		}
		boolean playing = AnimationManager.INSTANCE.isPlaying();
		if (clip.end == 0L) {
			long sinceDrop = now - clip.lastDrop;
			if ((!playing && sinceDrop > 2 * SECOND) || sinceDrop > (long) (MAX_AFTER * SECOND)) {
				clip.animationEnd = now;
				clip.end = now + (long) (TAIL * SECOND);
			}
		} else if (now >= clip.end) {
			finish(clip);
		}
	}

	/**
	 * Called when a drop is celebrated; starts a clip for it, or adds it to the clip being recorded.
	 *
	 * @param film whether it plays a scene of its own: such a drop gets a clip whatever its tier
	 */
	public void onDrop(DropEvent event, Trophies.Trophy trophy, boolean film) {
		RngConfig config = RngConfig.get();
		if (!wanted(config) || trophy == null) {
			return;
		}
		if (!config.clipFor(event.itemName(), event.tier(), film)) {
			last = new Last(false, Boolean.FALSE.equals(config.clipItemChoice(event.itemName())) ? "rngdropfx.clips.last.item_off" : "rngdropfx.clips.last.tier",
					event.itemName());
			return;
		}
		long now = System.nanoTime();
		Pending clip = pending;
		if (clip == null) {
			clip = new Pending(now - config.clipSecondsBeforeValue() * SECOND, now, trophy.item);
			frames.protectFrom(clip.start - SECOND);
			pending = clip;
		}
		clip.ids.add(trophy.id);
		clip.lastDrop = now;
		clip.end = 0L;
	}

	/**
	 * Saves the last seconds right now, without a drop.
	 *
	 * @return false if clips are off or nothing has been recorded yet
	 */
	public boolean saveNow(Minecraft minecraft, String label) {
		RngConfig config = RngConfig.get();
		if (!active || !wanted(config) || frames.size() == 0) {
			return false;
		}
		Trophies.Trophy trophy = Trophies.recordManual(label);
		long now = System.nanoTime();
		Pending clip = pending;
		if (clip != null) {
			// A clip is being recorded already: the hand-saved one is that clip.
			clip.ids.add(trophy.id);
			return true;
		}
		clip = new Pending(now - config.clipSecondsBeforeValue() * SECOND, now, label);
		clip.ids.add(trophy.id);
		clip.animationEnd = now;
		clip.end = now;
		finish(clip);
		return true;
	}

	/** When the game ends: the clip of a drop just now is still saved. Waits for it, at most {@code timeoutMillis}. */
	public void finishWriting(long timeoutMillis) {
		if (closing) {
			return;
		}
		closing = true;
		Pending clip = pending;
		if (clip == null && saving.get() == 0) {
			return;
		}
		try {
			if (clip != null) {
				end(clip);
			}
			writer.submit(() -> {
			}).get(timeoutMillis, TimeUnit.MILLISECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (ExecutionException | TimeoutException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Clips: the last clip was not finished before the game ended", e);
		}
	}

	/** Looks after the clips once when the game starts, and makes sure that a crash does not take one with it. */
	public void start() {
		writer.execute(ClipRecorder::findLost);
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			// Does nothing after an ordinary end: by then everything is saved.
			if (!closing) {
				finishWriting(8000L);
				BackgroundWriter.flush(3000L);
			}
		}, "RNG Drop FX last clip"));
	}

	private void finish(Pending clip) {
		if (pending == clip) {
			pending = null;
		}
		List<EncodedFrame> pictures = frames.between(clip.start, clip.end);
		frames.unprotect();
		if (pictures.isEmpty()) {
			failed("rngdropfx.clips.last.no_pictures", clip.name, null);
			return;
		}
		RngConfig config = RngConfig.get();
		short[] pcm = config.clipMic && sound.newestNanos() > clip.start ? sound.between(clip.start, clip.end) : null;
		float volume = config.clipMicVolumeValue();
		int fps = config.clipFpsValue();
		long maxBytes = (long) (config.clipMaxGbValue() * 1024 * 1024 * 1024);
		saving.incrementAndGet();
		writer.execute(() -> {
			try {
				Saved saved = writeSurely(clip, pictures, pcm, volume, fps);
				Trophies.attachClip(clip.ids, saved.file(), saved.seconds(), pcm != null, saved.bytes());
				last = new Last(true, "rngdropfx.clips.last.saved", clip.name + ", " + duration(saved.seconds()));
				tell(Component.translatable("rngdropfx.clips.saved", duration(saved.seconds())));
			} catch (IOException | RuntimeException | LinkageError | OutOfMemoryError e) {
				Trophies.forgetEmpty(clip.ids);
				failed(reason(e), clip.name, e);
			} finally {
				saving.decrementAndGet();
			}
			cleanUp(maxBytes);
		});
	}

	private void failed(String key, String name, Throwable e) {
		RngDropFxClient.LOGGER.error("Clips: could not save the clip of {}", name, e);
		last = new Last(false, key, name);
		tell(Component.translatable("rngdropfx.clips.failed", Component.translatable(key, name)).withStyle(ChatFormatting.RED));
	}

	private void tell(Component text) {
		if (closing) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.execute(() -> {
			if (minecraft.gui != null && minecraft.gui.hud != null) {
				minecraft.gui.hud.setOverlayMessage(text, false);
			}
		});
	}

	/** Why a clip could not be written, as a text for the player. */
	private static String reason(Throwable e) {
		if (e instanceof AccessDeniedException) {
			return "rngdropfx.clips.last.denied";
		}
		if (e instanceof IOException && freeSpace() < 100L * 1024 * 1024) {
			return "rngdropfx.clips.last.disk_full";
		}
		return "rngdropfx.clips.last.error";
	}

	private static long freeSpace() {
		try {
			return Files.getFileStore(folder()).getUsableSpace();
		} catch (IOException | RuntimeException e) {
			return Long.MAX_VALUE;
		}
	}

	/** Writes a clip; what fails once (a virus scanner that holds the file, a folder being synced) is tried again. */
	private Saved writeSurely(Pending clip, List<EncodedFrame> pictures, short[] pcm, float volume, int fps) throws IOException {
		for (int attempt = 1;; attempt++) {
			try {
				return write(clip, pictures, pcm, volume, fps);
			} catch (IOException e) {
				if (attempt == 3 || freeSpace() < 100L * 1024 * 1024) {
					throw e;
				}
				RngDropFxClient.LOGGER.warn("Clips: the clip of {} could not be written, trying again", clip.name, e);
				pause(attempt * 700L);
			}
		}
	}

	private static void pause(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** Gives the finished file its name. On Windows a virus scanner may hold a new file for a moment. */
	static void moveSurely(Path from, Path to) throws IOException {
		for (int attempt = 1;; attempt++) {
			try {
				Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
				return;
			} catch (IOException e) {
				if (attempt < 12) {
					pause(150L);
					continue;
				}
				// Reading is mostly still allowed.
				Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
				try {
					Files.deleteIfExists(from);
				} catch (IOException left) {
					RngDropFxClient.LOGGER.debug("Clips: {} is still held", from);
				}
				return;
			}
		}
	}

	private static final Pattern FILE = Pattern.compile("\\d{4}-\\d\\d-\\d\\d_\\d\\d-\\d\\d-\\d\\d_(.+?)(?:_\\d+)?\\.avi");

	/** Clips in the folder that no trophy knows (the game crashed, or the cabinet's file was broken) come back into the cabinet. */
	private static void findLost() {
		Path dir = folder();
		if (!Files.isDirectory(dir)) {
			return;
		}
		Set<String> known = new HashSet<>(Trophies.clipFiles());
		List<Path> lost = new ArrayList<>();
		try (Stream<Path> files = Files.list(dir)) {
			files.filter(path -> !known.contains(path.getFileName().toString()) && FILE.matcher(path.getFileName().toString()).matches()).forEach(lost::add);
		} catch (IOException | java.io.UncheckedIOException e) {
			return;
		}
		lost.sort(Comparator.comparingLong(ClipRecorder::modified));
		for (Path path : lost) {
			String file = path.getFileName().toString();
			try (AviReader reader = AviReader.open(path)) {
				Matcher name = FILE.matcher(file);
				if (reader.frameCount() > 0 && name.matches()) {
					Trophies.adoptClip(name.group(1).replace('_', ' '), modified(path), file, reader.seconds(), reader.sampleRate() > 0, size(path));
					RngDropFxClient.LOGGER.info("Clips: {} is back in the cabinet", file);
				}
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.debug("Clips: {} cannot be read: {}", file, e.toString());
			}
		}
	}

	private record Saved(String file, float seconds, long bytes) {
	}

	private static Saved write(Pending clip, List<EncodedFrame> pictures, short[] pcm, float volume, int fps) throws IOException {
		Path dir = folder();
		Files.createDirectories(dir);
		String base = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + "_" + safeName(clip.name);
		Path file = dir.resolve(base + ".avi");
		for (int i = 2; Files.exists(file); i++) {
			file = dir.resolve(base + "_" + i + ".avi");
		}
		String name = file.getFileName().toString();

		// All pictures of a clip have one size, the one at the drop; others (the window was resized) are fitted into it.
		EncodedFrame sizeOf = nearest(pictures, clip.firstDrop);
		List<EncodedFrame> usable = pictures;
		long[] nanos = new long[usable.size()];
		for (int i = 0; i < nanos.length; i++) {
			nanos[i] = usable.get(i).nanos();
		}
		int[] order = ClipTimeline.frames(nanos, clip.start, clip.end, fps);
		int rate = MicRecorder.SAMPLE_RATE;
		short[] samples = pcm == null ? null : withVolume(pcm, volume, order.length * (long) rate / fps);

		Path temp = dir.resolve(name + ".part");
		JpegCodec codec = new JpegCodec();
		int shown = -1;
		byte[] jpeg = sizeOf.jpeg();
		try (AviWriter avi = new AviWriter(temp, sizeOf.width(), sizeOf.height(), fps, samples == null ? 0 : rate)) {
			for (int i = 0; i < order.length; i++) {
				if (samples != null && i % fps == 0) {
					int from = (int) ((long) i * rate / fps);
					int to = (int) Math.min(samples.length, (long) (i + fps) * rate / fps);
					avi.addAudio(samples, from, to - from);
				}
				int picture = Math.max(0, order[i]);
				if (picture != shown) {
					shown = picture;
					EncodedFrame next = usable.get(picture);
					byte[] fitted = next.width() == sizeOf.width() && next.height() == sizeOf.height() ? next.jpeg()
							: codec.fit(next.jpeg(), sizeOf.width(), sizeOf.height(), JPEG_QUALITY);
					jpeg = fitted == null ? jpeg : fitted;
				}
				avi.addFrame(jpeg);
			}
		} catch (IOException | RuntimeException | Error e) {
			// Half a clip is of no use and would stay forever.
			Files.deleteIfExists(temp);
			throw e;
		}
		moveSurely(temp, file);

		// The picture on the trophy's card: late in the animation, where the drop is shown.
		long thumbAt = clip.firstDrop + (long) ((clip.animationEnd - clip.firstDrop) * 0.75);
		try {
			Files.write(dir.resolve(thumbnailName(name)), nearest(usable, thumbAt).jpeg());
		} catch (IOException e) {
			// The clip counts, not its picture on the card.
			RngDropFxClient.LOGGER.warn("Clips: no card picture for {}", name, e);
		}
		return new Saved(name, order.length / (float) fps, Files.size(file));
	}

	private static EncodedFrame nearest(List<EncodedFrame> pictures, long nanos) {
		EncodedFrame best = pictures.get(0);
		for (EncodedFrame picture : pictures) {
			if (Math.abs(picture.nanos() - nanos) < Math.abs(best.nanos() - nanos)) {
				best = picture;
			}
		}
		return best;
	}

	/** The sound at the chosen volume, exactly as long as the film. */
	static short[] withVolume(short[] pcm, float volume, long length) {
		short[] result = new short[(int) length];
		for (int i = 0; i < result.length && i < pcm.length; i++) {
			int value = Math.round(pcm[i] * volume);
			result[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, value));
		}
		return result;
	}

	/** The file name of a clip's card picture. */
	public static String thumbnailName(String clipFile) {
		return clipFile.replaceFirst("\\.avi$", "") + ".jpg";
	}

	static String safeName(String name) {
		String cleaned = name == null ? "" : name.replaceAll("§.", "").replaceAll("[^A-Za-z0-9äöüÄÖÜß' -]", "").trim().replace(' ', '_');
		if (cleaned.length() > 40) {
			cleaned = cleaned.substring(0, 40);
		}
		return cleaned.isEmpty() ? "Clip" : cleaned;
	}

	/** Deletes the oldest clips while the folder is bigger than allowed. */
	private static void cleanUp(long maxBytes) {
		Path dir = folder();
		List<Path> clips = new ArrayList<>();
		try (Stream<Path> files = Files.list(dir)) {
			for (Path path : (Iterable<Path>) files::iterator) {
				String name = path.getFileName().toString();
				if (name.endsWith(".avi")) {
					clips.add(path);
				} else if (name.endsWith(".part")) {
					// Left behind when the game crashed; the clip just written has its name already.
					Files.deleteIfExists(path);
				}
			}
		} catch (IOException | java.io.UncheckedIOException e) {
			return;
		}
		clips.sort(Comparator.comparingLong(ClipRecorder::modified));
		long total = 0L;
		for (Path clip : clips) {
			total += size(clip);
		}
		// The newest always stays.
		for (Path clip : clips.subList(0, Math.max(0, clips.size() - 1))) {
			if (total <= maxBytes) {
				break;
			}
			total -= size(clip);
			String name = clip.getFileName().toString();
			delete(name);
			Trophies.detachClip(name);
		}
	}

	/** Deletes a clip and its card picture. */
	public static void delete(String clipFile) {
		try {
			Files.deleteIfExists(folder().resolve(clipFile));
			Files.deleteIfExists(folder().resolve(thumbnailName(clipFile)));
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Clips: could not delete {}", clipFile, e);
		}
	}

	private static long modified(Path path) {
		try {
			return Files.getLastModifiedTime(path).toMillis();
		} catch (IOException e) {
			return 0L;
		}
	}

	private static long size(Path path) {
		try {
			return Files.size(path);
		} catch (IOException e) {
			return 0L;
		}
	}

	/** "0:24" */
	public static String duration(float seconds) {
		int whole = Math.max(0, Math.round(seconds));
		return String.format(Locale.ROOT, "%d:%02d", whole / 60, whole % 60);
	}

	public Status status() {
		MicState micState = switch (mic.state()) {
			case OFF -> MicState.OFF;
			case STARTING -> MicState.STARTING;
			case RECORDING -> MicState.RECORDING;
			case NO_DEVICE -> MicState.NO_DEVICE;
			case FAILED -> MicState.FAILED;
		};
		return new Status(active, grabber.failed(), frames.seconds(), frames.bytes(), skippedPerSecond, micState,
				micState == MicState.RECORDING ? sound.level() : 0.0F, saving.get(), pending != null, grabber.requested.get(), grabber.readBack.get(),
				grabber.encoded.get(), grabber.shrunk(), grabber.way().name(), last);
	}

	/** For the tests: the next pictures fail, or the graphics card never answers for them. */
	public void breakForTest(int fail, int lose) {
		grabber.failNext = fail;
		grabber.loseNext = lose;
	}

	private static volatile List<String> microphones = List.of();
	private static volatile boolean listening;

	/** Microphones that can record, by name, as they were found by the last {@link #findMicrophones}. */
	public static List<String> microphones() {
		return microphones;
	}

	/** Looks for the microphones in the background: asking the sound system for its devices can take a tenth of a second and more. */
	public static void findMicrophones() {
		if (listening) {
			return;
		}
		listening = true;
		Thread thread = new Thread(() -> {
			try {
				List<String> found = List.copyOf(MicRecorder.devices());
				if (!found.equals(microphones)) {
					microphones = found;
				}
			} finally {
				listening = false;
			}
		}, "RNG Drop FX microphones");
		thread.setDaemon(true);
		thread.start();
	}
}
