package dev.rngdropfx.fx;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.system.MemoryUtil;

/**
 * A film that was shot beforehand, for computers on which the {@link FilmStage} does not work or that are too slow for
 * it, from {@code assets/rngdropfx/film/<name>.reel}.
 *
 * <p>In the file stand, first to last, how wide and high the pictures are, how many are shown in a hundred seconds and how
 * many there are; then for each of them its mean colour and how many bytes it has; then the pictures themselves, packed by
 * the {@link ReelCodec}. {@code film/tarantula/bake.sh} makes it.
 *
 * <p>A thread of its own unpacks the pictures a little ahead of time. Everything else happens on the render thread.
 */
final class FilmReel {
	/** So many pictures lie ready. */
	private static final int AHEAD = 6;
	/** The thread that unpacks them ends when it had nothing to do for this long, in seconds. */
	private static final int IDLE = 5;

	/**
	 * What is known of a film before its pictures are read. A resource pack can put another file in the place of the mod's:
	 * nothing in it is taken on trust, and it gets no more memory than a film needs.
	 */
	record Head(int width, int height, double perSecond, int[] means, int[] sizes) {
		private static final int WIDEST = 1920;
		private static final int HIGHEST = 1080;
		private static final int MOST_PICTURES = 20_000;
		private static final int BIGGEST_PICTURE = 1 << 20;
		private static final long BIGGEST_FILM = 64L << 20;

		static Head read(DataInputStream from) throws IOException {
			int width = from.readUnsignedShort();
			int height = from.readUnsignedShort();
			double perSecond = from.readInt() / 100.0;
			int count = from.readInt();
			if (width == 0 || width > WIDEST || height == 0 || height > HIGHEST || perSecond < 1.0 || perSecond > 240.0 || count <= 0 || count > MOST_PICTURES) {
				throw new IOException("Not a film: " + width + " x " + height + ", " + perSecond + " per second, " + count + " pictures");
			}
			int[] means = new int[count];
			int[] sizes = new int[count];
			long all = 0;
			for (int i = 0; i < count; i++) {
				means[i] = from.readUnsignedByte() << 16 | from.readUnsignedShort();
				sizes[i] = from.readInt();
				all += sizes[i];
				if (sizes[i] <= 0 || sizes[i] > BIGGEST_PICTURE || all > BIGGEST_FILM) {
					throw new IOException("Not a film: picture " + i + " has " + sizes[i] + " bytes, all up to it " + all);
				}
			}
			return new Head(width, height, perSecond, means, sizes);
		}

		/** The bytes of all pictures, which follow in the file. */
		byte[][] pictures(DataInputStream from) throws IOException {
			byte[][] all = new byte[sizes.length][];
			for (int i = 0; i < all.length; i++) {
				all[i] = from.readNBytes(sizes[i]);
				if (all[i].length < sizes[i]) {
					throw new EOFException("The film ends in picture " + i);
				}
			}
			return all;
		}

		/** The picture that is shown at this moment. */
		int at(double seconds) {
			return Math.clamp((int) Math.floor(seconds * perSecond), 0, means.length - 1);
		}
	}

	/** A picture that was unpacked: its colours in the order of the game's textures. */
	private static final class Picture {
		int index = -1;
		int[] colours;
	}

	private final String name;
	private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, IDLE, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
		Thread thread = new Thread(task, "RNG Drop FX film reel");
		thread.setDaemon(true);
		return thread;
	});

	/** Read in the background; null until then, and for good if there is no such film. */
	private volatile Head head;
	private boolean opened;
	/** Guarded by this. */
	private final Picture[] ready = new Picture[AHEAD];
	private int wanted;
	private boolean rolling;
	private boolean working;
	private boolean broken;

	/** Used by the worker alone: the packed pictures, what unpacks them, and the last one it unpacked. */
	private byte[][] packed;
	private ReelCodec codec;
	private int position = -1;
	private int lastReady = -1;

	/** Whether the last picture that was drawn is not the one that was wanted. */
	private static boolean late;

	/** What is on the texture now. */
	private NativeImage image;
	private DynamicTexture texture;
	private int shownIndex = -1;

	FilmReel(String name) {
		this.name = name;
		worker.allowCoreThreadTimeOut(true);
	}

	private DataInputStream file() throws IOException {
		InputStream from = Minecraft.getInstance().getResourceManager().open(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "film/" + name + ".reel"));
		return new DataInputStream(new BufferedInputStream(from, 1 << 16));
	}

	/** Reads in the background what is known of the film without its pictures. */
	void open() {
		if (opened) {
			return;
		}
		opened = true;
		Util.backgroundExecutor().execute(() -> {
			try (DataInputStream from = file()) {
				head = Head.read(from);
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.warn("The film {} cannot be read", name, e);
			}
		});
	}

	/**
	 * Has the pictures from this moment on unpacked. Called with every picture of the film while they are needed, or may be
	 * needed soon.
	 */
	void roll(double seconds) {
		open();
		Head film = head;
		if (film == null) {
			return;
		}
		synchronized (this) {
			rolling = true;
			wanted = film.at(seconds);
			if (!working && !broken) {
				working = true;
				worker.execute(this::unpack);
			}
		}
	}

	/** The worker: one picture after the other, until enough of them lie ready. */
	private void unpack() {
		Head film = head;
		try {
			if (packed == null) {
				try (DataInputStream from = file()) {
					packed = Head.read(from).pictures(from);
				}
				if (packed.length != film.sizes().length) {
					throw new IOException("The file changed while it was read");
				}
				codec = new ReelCodec(film.width(), film.height());
				position = -1;
			}
			while (true) {
				int next;
				Picture to = null;
				synchronized (this) {
					next = next();
					if (!rolling || next >= Math.min(packed.length, wanted + AHEAD)) {
						working = false;
						return;
					}
					// A computer that cannot keep up shows at least some of the pictures that are late.
					if (next >= wanted || next < lastReady || next - lastReady >= AHEAD) {
						to = free();
					}
				}
				codec.read(packed[next]);
				position = next;
				if (to != null) {
					if (to.colours == null) {
						to.colours = new int[film.width() * film.height()];
					}
					codec.show(to.colours, film.width(), film.height(), next);
					synchronized (this) {
						to.index = next;
						lastReady = next;
					}
				}
			}
		} catch (IOException | RuntimeException | LinkageError | OutOfMemoryError e) {
			RngDropFxClient.LOGGER.warn("The film {} cannot be shown", name, e);
			synchronized (this) {
				// It goes on with a plain colour.
				broken = true;
				working = false;
			}
		}
	}

	/** The next picture to unpack: each needs the one before, but for those that start anew. Call with the lock. */
	private int next() {
		int start = wanted;
		while (start > 0 && !ReelCodec.first(packed[start])) {
			start--;
		}
		return position < start || position >= wanted + AHEAD ? start : position + 1;
	}

	/** A picture nobody needs any more. Call with the lock. */
	private Picture free() {
		for (int i = 0; i < AHEAD; i++) {
			if (ready[i] == null) {
				ready[i] = new Picture();
			}
			if (ready[i].index < wanted || ready[i].index >= wanted + AHEAD) {
				ready[i].index = -1;
				return ready[i];
			}
		}
		return null;
	}

	/** The mean colour of the film at this moment: 0xRRGGBB, or black if nothing is known of it yet. */
	int mean(double seconds) {
		Head film = head;
		return film == null ? 0 : film.means()[film.at(seconds)];
	}

	/**
	 * Draws the picture of this moment, or the last one if it is not there yet. Without any picture the rectangle gets the
	 * colour the film has on the whole at this moment: there is never a black hole.
	 */
	void draw(GuiGraphicsExtractor graphics, double seconds, float x0, float y0, float x1, float y1) {
		Head film = head;
		if (film != null) {
			show(film, film.at(seconds));
		}
		late = film == null || shownIndex != film.at(seconds);
		if (film == null || shownIndex < 0 || Math.abs(shownIndex - film.at(seconds)) > film.perSecond()) {
			Paint.rect(graphics, x0, y0, x1, y1, 0xFF000000 | mean(seconds));
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x0, y0);
		graphics.pose().scale((x1 - x0) / film.width(), (y1 - y0) / film.height());
		graphics.blit(texture.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), 0, 0, film.width(), film.height(), 0.0F, 1.0F, 0.0F, 1.0F);
		graphics.pose().popMatrix();
	}

	/** Puts the picture onto the texture, or the last one before it that is there. */
	private void show(Head film, int index) {
		synchronized (this) {
			Picture best = null;
			for (Picture picture : ready) {
				if (picture != null && picture.index <= index && picture.index > shownIndex && (best == null || picture.index > best.index)) {
					best = picture;
				}
			}
			if (best == null) {
				return;
			}
			if (image == null) {
				image = new NativeImage(film.width(), film.height(), false);
			}
			MemoryUtil.memIntBuffer(image.getPointer(), best.colours.length).put(best.colours);
			shownIndex = best.index;
		}
		if (texture == null) {
			texture = new DynamicTexture(() -> "RNG Drop FX film reel " + name, image);
		} else {
			texture.upload();
		}
	}

	/** Gives the memory of the pictures back; they are read again when they are needed. */
	void close() {
		synchronized (this) {
			if (!rolling) {
				return;
			}
			rolling = false;
			Arrays.fill(ready, null);
		}
		worker.execute(() -> {
			packed = null;
			codec = null;
			position = -1;
			lastReady = -1;
		});
		shownIndex = -1;
		late = false;
		if (texture != null) {
			// The picture belongs to the texture.
			texture.close();
			texture = null;
			image = null;
		}
	}

	/** The film is shot live again: nobody waits for a picture of this one. */
	void rest() {
		late = false;
	}

	static boolean isLate() {
		return late;
	}
}
