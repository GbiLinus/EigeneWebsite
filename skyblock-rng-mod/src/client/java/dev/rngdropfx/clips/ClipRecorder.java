package dev.rngdropfx.clips;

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

	/** A summary for the menu. */
	public record Status(boolean recording, boolean failed, float seconds, long bytes, int skippedPerSecond, MicState mic, float micLevel,
			int saving, boolean pending, int requested, int readBack, int encoded, int shrunk) {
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
	private Pending pending;
	private volatile int saving;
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
		if (!wanted(config) || grabber.failed()) {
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
		grabber.release();
		frames.clear();
		mic.stop();
		pending = null;
	}

	/** Called every client tick. */
	public void tick(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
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
			finish(minecraft, clip);
		}
	}

	/** Called when a drop is celebrated; starts a clip for it, or adds it to the clip being recorded. */
	public void onDrop(DropEvent event, Trophies.Trophy trophy) {
		RngConfig config = RngConfig.get();
		if (!active || !wanted(config) || trophy == null || !config.clipFor(event.itemName(), event.tier())) {
			return;
		}
		long now = System.nanoTime();
		if (pending == null) {
			pending = new Pending(now - config.clipSecondsBeforeValue() * SECOND, now, trophy.item);
			frames.protectFrom(pending.start - SECOND);
		}
		pending.ids.add(trophy.id);
		pending.lastDrop = now;
		pending.end = 0L;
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
		finish(minecraft, clip);
		return true;
	}

	/** When the game ends: the clip of a drop just now is still saved. Waits for it, at most {@code timeoutMillis}. */
	public void finishWriting(long timeoutMillis) {
		closing = true;
		try {
			Pending clip = pending;
			if (clip != null) {
				clip.animationEnd = clip.animationEnd == 0L ? System.nanoTime() : clip.animationEnd;
				clip.end = System.nanoTime();
				finish(Minecraft.getInstance(), clip);
			}
			writer.submit(() -> {
			}).get(timeoutMillis, java.util.concurrent.TimeUnit.MILLISECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Clips: the last clip was not finished before the game ended", e);
		}
	}

	private void finish(Minecraft minecraft, Pending clip) {
		if (pending == clip) {
			pending = null;
		}
		List<EncodedFrame> pictures = frames.between(clip.start, clip.end);
		frames.unprotect();
		if (pictures.isEmpty()) {
			return;
		}
		RngConfig config = RngConfig.get();
		boolean withMic = config.clipMic && mic.state() == MicRecorder.State.RECORDING && sound.newestNanos() > clip.start;
		short[] pcm = withMic ? sound.between(clip.start, clip.end) : null;
		float volume = config.clipMicVolumeValue();
		int fps = config.clipFpsValue();
		long maxBytes = (long) (config.clipMaxGbValue() * 1024 * 1024 * 1024);
		saving++;
		writer.execute(() -> {
			try {
				Saved saved = write(clip, pictures, pcm, volume, fps);
				if (closing) {
					// The game is ending: nothing handed to it is done any more.
					Trophies.attachClip(clip.ids, saved.file(), saved.seconds(), pcm != null, saved.bytes());
					return;
				}
				minecraft.execute(() -> {
					saving--;
					Trophies.attachClip(clip.ids, saved.file(), saved.seconds(), pcm != null, saved.bytes());
					if (minecraft.gui != null && minecraft.gui.hud != null) {
						minecraft.gui.hud.setOverlayMessage(Component.translatable("rngdropfx.clips.saved",
								duration(saved.seconds())), false);
					}
				});
				cleanUp(maxBytes);
			} catch (IOException | RuntimeException | LinkageError e) {
				RngDropFxClient.LOGGER.error("Clips: could not save the clip of {}", clip.name, e);
				minecraft.execute(() -> saving--);
			}
		});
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

		// All pictures of a clip must have one size; after a window resize the others are left out.
		EncodedFrame sizeOf = nearest(pictures, clip.firstDrop);
		List<EncodedFrame> usable = new ArrayList<>();
		for (EncodedFrame picture : pictures) {
			if (picture.width() == sizeOf.width() && picture.height() == sizeOf.height()) {
				usable.add(picture);
			}
		}
		long[] nanos = new long[usable.size()];
		for (int i = 0; i < nanos.length; i++) {
			nanos[i] = usable.get(i).nanos();
		}
		int[] order = ClipTimeline.frames(nanos, clip.start, clip.end, fps);
		int rate = MicRecorder.SAMPLE_RATE;
		short[] samples = pcm == null ? null : withVolume(pcm, volume, order.length * (long) rate / fps);

		Path temp = dir.resolve(name + ".part");
		try (AviWriter avi = new AviWriter(temp, sizeOf.width(), sizeOf.height(), fps, samples == null ? 0 : rate)) {
			for (int i = 0; i < order.length; i++) {
				if (samples != null && i % fps == 0) {
					int from = (int) ((long) i * rate / fps);
					int to = (int) Math.min(samples.length, (long) (i + fps) * rate / fps);
					avi.addAudio(samples, from, to - from);
				}
				avi.addFrame(usable.get(Math.max(0, order[i])).jpeg());
			}
		} catch (IOException | RuntimeException e) {
			// Half a clip is of no use and would stay forever.
			Files.deleteIfExists(temp);
			throw e;
		}
		Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);

		// The picture on the trophy's card: late in the animation, where the drop is shown.
		long thumbAt = clip.firstDrop + (long) ((clip.animationEnd - clip.firstDrop) * 0.75);
		Files.write(dir.resolve(thumbnailName(name)), nearest(usable, thumbAt).jpeg());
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
		for (Path clip : clips) {
			if (total <= maxBytes) {
				break;
			}
			total -= size(clip);
			String name = clip.getFileName().toString();
			delete(name);
			Minecraft.getInstance().execute(() -> Trophies.detachClip(name));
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
				micState == MicState.RECORDING ? sound.level() : 0.0F, saving, pending != null, grabber.requested.get(), grabber.readBack.get(),
				grabber.encoded.get(), grabber.shrunk());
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
