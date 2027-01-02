package dev.rngdropfx.gui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.mojang.blaze3d.platform.NativeImage;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.clips.ClipRecorder;
import dev.rngdropfx.clips.JpegCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** The card pictures of the trophy cabinet: loaded from the clip folder in the background, kept as small textures. */
final class ClipThumbnails {
	private static final int MAX_WIDTH = 384;
	private static final Map<String, Thumb> THUMBS = new ConcurrentHashMap<>();
	private static final Thumb LOADING = new Thumb(null, 0, 0);
	private static final Thumb MISSING = new Thumb(null, 0, 0);
	private static final ExecutorService LOADER = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX clip pictures");
		thread.setDaemon(true);
		return thread;
	});

	/** A loaded card picture; {@code texture} is null while loading or if there is none. */
	record Thumb(Identifier texture, int width, int height) {
	}

	private ClipThumbnails() {
	}

	/** The card picture of a clip, or null if it is not (yet) there. */
	static Thumb get(String clipFile) {
		Thumb thumb = THUMBS.computeIfAbsent(clipFile, file -> {
			LOADER.execute(() -> load(file));
			return LOADING;
		});
		return thumb.texture() == null ? null : thumb;
	}

	private static void load(String clipFile) {
		try {
			Path path = ClipRecorder.folder().resolve(ClipRecorder.thumbnailName(clipFile));
			if (!Files.isRegularFile(path)) {
				THUMBS.put(clipFile, MISSING);
				return;
			}
			JpegCodec.Decoded decoded = JpegCodec.decode(Files.readAllBytes(path));
			if (decoded == null) {
				THUMBS.put(clipFile, MISSING);
				return;
			}
			int step = Math.max(1, (decoded.width() + MAX_WIDTH - 1) / MAX_WIDTH);
			int width = decoded.width() / step;
			int height = decoded.height() / step;
			NativeImage image = new NativeImage(width, height, false);
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					image.setPixelABGR(x, y, decoded.abgr()[y * step * decoded.width() + x * step]);
				}
			}
			Minecraft.getInstance().execute(() -> upload(clipFile, image));
		} catch (Exception | LinkageError e) {
			RngDropFxClient.LOGGER.debug("No card picture for {}: {}", clipFile, e.toString());
			THUMBS.put(clipFile, MISSING);
		}
	}

	private static Identifier id(String clipFile) {
		return Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID,
				"clip_thumb/" + clipFile.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_"));
	}

	private static void upload(String clipFile, NativeImage image) {
		try {
			Identifier location = id(clipFile);
			DynamicTexture texture = new DynamicTexture(() -> "RNG Drop FX clip picture " + clipFile, image);
			Minecraft.getInstance().getTextureManager().register(location, texture);
			THUMBS.put(clipFile, new Thumb(location, image.getWidth(), image.getHeight()));
		} catch (RuntimeException e) {
			image.close();
			THUMBS.put(clipFile, MISSING);
		}
	}

	/** Frees the picture of a deleted clip. */
	static void forget(String clipFile) {
		Thumb thumb = THUMBS.remove(clipFile);
		if (thumb != null && thumb.texture() != null) {
			Minecraft.getInstance().getTextureManager().release(thumb.texture());
		}
	}
}
