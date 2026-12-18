package dev.rngdropfx.gui;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.NativeImage;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.clips.AviReader;
import dev.rngdropfx.clips.JpegCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Plays a clip in the game: pictures are decoded a few frames ahead on a background thread and shown
 * through one texture; the microphone track plays through Java's sound output. The clock is the wall
 * clock, so pictures and sound stay together without either waiting for the other.
 */
final class ClipPlayback implements AutoCloseable {
	private static final int AHEAD = 6;
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "clip_player");

	private final AviReader reader;
	private final short[] audio;
	private final int sampleRate;
	private final int frames;
	private final int fps;
	private final ExecutorService decoder = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX clip player");
		thread.setDaemon(true);
		return thread;
	});
	private final Map<Integer, int[]> decoded = new ConcurrentHashMap<>();
	private final Set<Integer> requested = ConcurrentHashMap.newKeySet();
	private NativeImage image;
	private DynamicTexture texture;
	private int shownFrame = -1;
	private boolean playing;
	private long playStartNanos;
	private float playStartPosition;
	private float pausedPosition;
	private volatile float volume = 1.0F;
	private volatile int soundGeneration;
	private volatile SourceDataLine line;
	private volatile boolean closed;

	private ClipPlayback(AviReader reader, short[] audio) {
		this.reader = reader;
		this.audio = audio;
		this.sampleRate = audio.length > 0 ? reader.sampleRate() : 0;
		this.frames = reader.frameCount();
		this.fps = reader.fps();
	}

	static ClipPlayback open(Path file) throws IOException {
		AviReader reader = AviReader.open(file);
		try {
			return new ClipPlayback(reader, reader.audio());
		} catch (RuntimeException e) {
			reader.close();
			throw e;
		}
	}

	int width() {
		return reader.width();
	}

	int height() {
		return reader.height();
	}

	float duration() {
		return frames / (float) fps;
	}

	boolean hasSound() {
		return sampleRate > 0;
	}

	boolean playing() {
		return playing;
	}

	/** Seconds into the clip. */
	float position() {
		if (!playing) {
			return pausedPosition;
		}
		return Math.min(duration(), playStartPosition + (System.nanoTime() - playStartNanos) / 1.0E9F);
	}

	void setVolume(float volume) {
		this.volume = Math.max(0.0F, Math.min(2.0F, volume));
	}

	void play() {
		if (playing) {
			return;
		}
		if (pausedPosition >= duration() - 0.05F) {
			pausedPosition = 0.0F;
		}
		playing = true;
		playStartPosition = pausedPosition;
		playStartNanos = System.nanoTime();
		startSound(pausedPosition);
	}

	void pause() {
		if (!playing) {
			return;
		}
		pausedPosition = position();
		playing = false;
		stopSound();
	}

	void toggle() {
		if (playing) {
			pause();
		} else {
			play();
		}
	}

	void seek(float seconds) {
		float target = Math.max(0.0F, Math.min(duration(), seconds));
		pausedPosition = target;
		if (playing) {
			playStartPosition = target;
			playStartNanos = System.nanoTime();
			startSound(target);
		}
	}

	/** The texture with the current picture, or null before the first one is decoded. */
	Identifier texture() {
		return texture == null ? null : TEXTURE;
	}

	/** Called every frame on the render thread: shows the picture for the current moment. */
	void update() {
		if (closed) {
			return;
		}
		float position = position();
		if (playing && position >= duration()) {
			pausedPosition = duration();
			playing = false;
			stopSound();
		}
		int index = Math.max(0, Math.min(frames - 1, (int) (position * fps)));
		for (int i = index; i < Math.min(frames, index + AHEAD); i++) {
			request(i);
		}
		decoded.keySet().removeIf(key -> key < index - 1 || key > index + AHEAD * 2);
		int[] pixels = decoded.get(index);
		if (pixels != null && index != shownFrame) {
			show(pixels);
			shownFrame = index;
		}
	}

	private void request(int index) {
		if (decoded.containsKey(index) || !requested.add(index)) {
			return;
		}
		decoder.execute(() -> {
			try {
				if (closed) {
					return;
				}
				JpegCodec.Decoded picture = JpegCodec.decode(reader.frame(index));
				if (picture != null && picture.width() == width() && picture.height() == height()) {
					decoded.put(index, picture.abgr());
				}
			} catch (IOException | RuntimeException | LinkageError e) {
				RngDropFxClient.LOGGER.debug("Clip player: frame {} cannot be read: {}", index, e.toString());
			} finally {
				requested.remove(index);
			}
		});
	}

	private void show(int[] pixels) {
		if (image == null) {
			image = new NativeImage(width(), height(), false);
			texture = new DynamicTexture(() -> "RNG Drop FX clip player", image);
			Minecraft.getInstance().getTextureManager().register(TEXTURE, texture);
		}
		MemoryUtil.memIntBuffer(image.getPointer(), pixels.length).put(pixels);
		texture.upload();
	}

	// ----- Sound -----

	private void startSound(float from) {
		stopSound();
		if (sampleRate <= 0) {
			return;
		}
		int mine = ++soundGeneration;
		Thread thread = new Thread(() -> playSound(mine, from), "RNG Drop FX clip sound");
		thread.setDaemon(true);
		thread.start();
	}

	private void stopSound() {
		soundGeneration++;
		SourceDataLine current = line;
		if (current != null) {
			try {
				current.stop();
				current.flush();
			} catch (RuntimeException e) {
				// Already closed.
			}
		}
	}

	private void playSound(int mine, float from) {
		AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, false);
		SourceDataLine output;
		try {
			output = AudioSystem.getSourceDataLine(format);
			output.open(format, sampleRate / 10 * 2);
			output.start();
		} catch (Exception | LinkageError e) {
			RngDropFxClient.LOGGER.warn("Clip player: no sound output: {}", e.toString());
			return;
		}
		line = output;
		try {
			int chunk = sampleRate / 50;
			byte[] bytes = new byte[chunk * 2];
			int at = Math.max(0, Math.min(audio.length, Math.round(from * sampleRate)));
			while (at < audio.length && soundGeneration == mine && !closed) {
				int count = Math.min(chunk, audio.length - at);
				float gain = volume;
				for (int i = 0; i < count; i++) {
					int value = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(audio[at + i] * gain)));
					bytes[i * 2] = (byte) value;
					bytes[i * 2 + 1] = (byte) (value >> 8);
				}
				output.write(bytes, 0, count * 2);
				at += count;
			}
			if (soundGeneration == mine && !closed) {
				output.drain();
			}
		} finally {
			output.stop();
			output.close();
			if (line == output) {
				line = null;
			}
		}
	}

	@Override
	public void close() {
		closed = true;
		stopSound();
		decoder.shutdownNow();
		try {
			reader.close();
		} catch (IOException e) {
			// Nothing to do.
		}
		if (texture != null) {
			Minecraft.getInstance().getTextureManager().release(TEXTURE);
			texture = null;
			image = null;
		}
		decoded.clear();
	}
}
