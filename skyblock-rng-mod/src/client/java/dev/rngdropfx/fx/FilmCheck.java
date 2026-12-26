package dev.rngdropfx.fx;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Looks at the films the way the player sees them. On some computers a green veil lay over every film that went
 * through the shaders of the {@link FilmStage}, and which computers do that cannot be known beforehand. So at the start
 * of every film and now and then while it runs the mod compares three very small pictures of the same moment, see
 * {@link FilmTint}:
 *
 * <ol>
 *   <li>the scene drawn plainly, as in the preview of the menu,</li>
 *   <li>the finished film,</li>
 *   <li>the screen at the end of the frame, once the film fills it.</li>
 * </ol>
 *
 * <p>If the film is green and the scene is not, or the screen is and the film is not, twice in a row, the films are
 * drawn plainly from then on. If the screen is green even then, the veil is not the films' and they get their look back.
 * Whatever was found is in the log, with the graphics card and its driver. The card copies the small pictures into
 * memory in its own time; the game never waits for them.
 */
final class FilmCheck {
	private static final int WIDTH = 32;
	private static final int HEIGHT = 18;
	/** Without a picture for this long the next one belongs to a new film, in seconds; a slow computer takes a while for one. */
	private static final float PAUSE = 2.0F;
	/** What only flashes up over the film for a moment is gone when it is looked at again after this long, in seconds. */
	private static final float AGAIN = 0.5F;
	/** The time between two looks while all is well, in seconds: with every new set and light other steps of the film take part. */
	private static final float WELL = 1.5F;
	/**
	 * The time between two looks if nothing could be told, for instance because the picture was still black, in seconds;
	 * it doubles with every look, because each costs the time of drawing the scene once more.
	 */
	private static final float LATER = 0.5F;
	/** An answer of the graphics card that takes longer than this does not come any more, in seconds. */
	private static final float LOST = 3.0F;
	/** After so many looks in a row that told nothing a film is left alone. */
	private static final int LOOKS = 6;
	/** For measuring: looks all the time and writes every result into the log. */
	private static final boolean ALWAYS = Boolean.getBoolean(RngDropFxClient.MOD_ID + ".filmcheck");
	private static final FilmPass SMALL = new FilmPass("film_small", null);

	private static final int SCENE = 0;
	private static final int FILM = 1;
	private static final int SCREEN = 2;

	/** The small pictures of one look, as they come back. */
	private static final class Look {
		final long time = System.nanoTime();
		final int[][] pictures = new int[3][];
		boolean screenWanted;
		int missing;
	}

	/** One of the two things that can go wrong with a film: in the stage, or on the way from there to the screen. */
	private static final class Question {
		/** How many times greener than it should be when that could be told the last time, NaN before that. */
		float greener = Float.NaN;
		/** So many times in a row it was too green. */
		int faults;
		/** True once a picture for it was taken in this film, and once it turned out right. */
		boolean asked;
		boolean answered;

		void forget() {
			faults = 0;
			asked = false;
			answered = false;
		}

		/** @return false if nothing could be told */
		boolean answer(float value) {
			if (Float.isNaN(value)) {
				return false;
			}
			greener = value;
			if (value > FilmTint.FAULT) {
				faults++;
			} else {
				faults = 0;
				answered = true;
			}
			return true;
		}

		boolean faulty() {
			return faults >= 2;
		}
	}

	private final TextureTarget[] small = new TextureTarget[3];
	private final Question inFilm = new Question();
	private final Question onScreen = new Question();
	private Look open;
	private long lastFrame = System.nanoTime() - nanos(3600.0F);
	private long nextLook;
	/** So many looks in a row told nothing. */
	private int blank;
	private FilmColours colours;
	/** Set once the screen was right with the films drawn plainly, or it does not matter any more. */
	private boolean proven;
	private boolean reported;
	/** Set if the pictures cannot be read here; then the films go on without being looked at. */
	private boolean blind;

	/** What was found, now or when the mod last ran on this computer. */
	FilmColours colours() {
		if (colours == null) {
			String known = RngConfig.get().filmFault;
			colours = !known.isEmpty() && known.equals(computer()) ? FilmColours.TINTED : FilmColours.UNSEEN;
			if (colours == FilmColours.TINTED) {
				RngDropFxClient.LOGGER.info("The films came out green on this computer the last time, so they are drawn plainly. {}", known);
			}
		}
		return colours;
	}

	/** Forgets what was found: the next film goes through the shaders again and is looked at. */
	void tryAgain() {
		colours = FilmColours.UNSEEN;
		proven = false;
		reported = false;
		open = null;
		lastFrame = System.nanoTime() - nanos(3600.0F);
		RngConfig.get().filmFault = "";
	}

	/** How many times greener the last film was than its scene, and the screen than the film; NaN for what could not be told. */
	float[] last() {
		return new float[] {inFilm.greener, onScreen.greener};
	}

	/** The same in words, with the graphics card. */
	List<String> report() {
		boolean none = Float.isNaN(inFilm.greener) && Float.isNaN(onScreen.greener);
		return List.of("Colours: " + colours() + (blind ? ", cannot be checked here" : ""),
				"Last film: " + (none ? "none since the game was started" : numbers(colours() == FilmColours.TINTED)), computer());
	}

	/**
	 * Counts the frames of a film.
	 *
	 * @param whole true if the film covers the whole screen now
	 * @return true if this one is to be looked at
	 */
	private boolean due(boolean whole) {
		long now = System.nanoTime();
		if (now - lastFrame > nanos(PAUSE)) {
			start();
		}
		lastFrame = now;
		if (open != null && now - open.time > nanos(LOST)) {
			open = null;
		}
		if (open != null || blind || !FilmPass.works(SMALL)) {
			return false;
		}
		// The screen is asked as soon as the film fills it.
		return ALWAYS || blank < LOOKS && (now - nextLook >= 0L || whole && !onScreen.asked);
	}

	/** A film begins, or it begins to be drawn in another way. */
	private void start() {
		inFilm.forget();
		onScreen.forget();
		blank = 0;
		nextLook = System.nanoTime();
	}

	/**
	 * Called for every finished picture of a film, before it is put onto the screen.
	 *
	 * @param scene draws the same moment plainly
	 * @param whole true if the film covers the whole screen now
	 */
	void film(FilmStage stage, RenderTarget film, Consumer<GuiGraphicsExtractor> scene, boolean whole) {
		// A veil that is known not to be the films' need not be found again.
		boolean screen = whole && colours() != FilmColours.VEILED;
		if (due(screen)) {
			look(stage, film, scene, screen);
		}
	}

	/**
	 * Called instead for every picture of a film that is not filmed because of what was found.
	 *
	 * @return true if this one is wanted by {@link #plain}, to see whether the screen is right now
	 */
	boolean wantsPlain(boolean whole) {
		return due(whole) && whole && !proven;
	}

	/** Looks at a film that is drawn plainly. */
	void plain(FilmStage stage, Consumer<GuiGraphicsExtractor> scene) {
		look(stage, null, scene, true);
	}

	private void look(FilmStage stage, RenderTarget film, Consumer<GuiGraphicsExtractor> scene, boolean screen) {
		open = new Look();
		open.screenWanted = screen;
		open.missing = 1 + (film == null ? 0 : 1) + (screen ? 1 : 0);
		onScreen.asked |= screen;
		nextIn(LATER * (1 << blank++));
		try {
			// A film is finished by now, so the picture of its set is free.
			FilmStage.clear(stage.sharp);
			stage.draw(stage.sharp, scene);
			read(open, SCENE, stage.sharp);
			if (film != null) {
				read(open, FILM, film);
			}
		} catch (RuntimeException e) {
			stage.forget();
			giveUp(e);
		}
	}

	/** The next look comes so many seconds after the one that is open. */
	private void nextIn(float seconds) {
		nextLook = open.time + nanos(seconds);
	}

	/** Called at the end of every frame with what the window is about to show. */
	void screen(RenderTarget screen) {
		if (open != null && open.screenWanted) {
			open.screenWanted = false;
			try {
				read(open, SCREEN, screen);
			} catch (RuntimeException e) {
				giveUp(e);
			}
		}
	}

	private void giveUp(RuntimeException e) {
		blind = true;
		open = null;
		RngDropFxClient.LOGGER.warn("The colours of the films cannot be checked on this computer", e);
	}

	private void read(Look look, int picture, RenderTarget from) {
		if (small[picture] == null) {
			small[picture] = new TextureTarget("RNG Drop FX film check", WIDTH, HEIGHT, false, GpuFormat.RGBA8_UNORM);
		}
		SMALL.run(from, small[picture], 1.0F / WIDTH, 1.0F / HEIGHT, 0.0F, 0.0F);
		GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "RNG Drop FX film check", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, WIDTH * HEIGHT * 4L);
		RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(small[picture].getColorTexture(), buffer, 0L, () -> {
			int[] rgb = new int[WIDTH * HEIGHT * 3];
			try (GpuBufferSlice.MappedView view = buffer.map(true, false)) {
				ByteBuffer data = view.data();
				for (int i = 0; i < rgb.length; i++) {
					rgb[i] = data.get(i / 3 * 4 + i % 3) & 0xFF;
				}
			} catch (RuntimeException e) {
				giveUp(e);
			} finally {
				buffer.close();
			}
			look.pictures[picture] = rgb;
			if (--look.missing == 0 && open == look) {
				judge(look);
				open = null;
			}
		}, 0);
	}

	private void judge(Look look) {
		int[] scene = look.pictures[SCENE];
		int[] film = look.pictures[FILM];
		int[] screen = look.pictures[SCREEN];
		boolean told = film != null && inFilm.answer(FilmTint.inFilm(scene, film));
		told |= screen != null && onScreen.answer(FilmTint.onScreen(film == null ? scene : film, screen));
		if (ALWAYS) {
			RngDropFxClient.LOGGER.info("Film check: {}{}", numbers(film == null), told ? "" : " (nothing new)");
		}
		if (told) {
			blank = 0;
			// Nothing of another mod gets into the stage's own pictures, so a fault there need not wait for its second look.
			nextIn(onScreen.faults > 0 ? AGAIN : inFilm.faults > 0 ? 0.0F : onScreen.asked && !onScreen.answered ? LATER : WELL);
		}
		if (film == null) {
			judgePlain();
		} else {
			judgeFilm();
		}
	}

	private void judgeFilm() {
		if (inFilm.faulty() || onScreen.faulty()) {
			colours = FilmColours.TINTED;
			RngConfig.get().filmFault = computer();
			RngConfig.save();
			RngDropFxClient.LOGGER.warn("The films come out green on this computer: {}. They are drawn plainly from now on. {}", numbers(false), computer());
			start();
			return;
		}
		if (inFilm.answered && inFilm.faults == 0 && onScreen.faults == 0 && colours() != FilmColours.VEILED) {
			colours = FilmColours.RIGHT;
		}
		if (!reported && inFilm.answered && onScreen.answered) {
			reported = true;
			RngDropFxClient.LOGGER.info("The films have the right colours on this computer: {}. {}", numbers(false), computer());
		}
	}

	private void judgePlain() {
		if (onScreen.faulty()) {
			// The films' shaders are not to blame, so nothing is won without them.
			colours = FilmColours.VEILED;
			proven = true;
			RngConfig.get().filmFault = "";
			RngConfig.save();
			RngDropFxClient.LOGGER.warn("The screen is green even without the films' shaders, so something else lies over it: {}. {}", numbers(true), computer());
			start();
		} else if (onScreen.answered) {
			proven = true;
			RngDropFxClient.LOGGER.info("Drawn plainly the films have the right colours: {}", numbers(true));
		}
	}

	private String numbers(boolean plain) {
		return plain ? "a grey of the scene is " + times(onScreen.greener) + " times as green on the screen"
				: "the film is " + times(inFilm.greener) + " times as green as its scene, a grey of it " + times(onScreen.greener) + " times as green on the screen";
	}

	private static String times(float greener) {
		return Float.isNaN(greener) ? "?" : String.format(Locale.ROOT, "%.2f", greener);
	}

	/** What decides whether the films come out right: the graphics card, its driver, what the game draws with, and this version of the mod. */
	private static String computer() {
		DeviceInfo info = RenderSystem.getDevice().getDeviceInfo();
		String version = FabricLoader.getInstance().getModContainer(RngDropFxClient.MOD_ID).map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("?");
		return "Graphics card: " + info.name() + " (" + info.vendorName() + "), driver: " + info.driverInfo() + ", backend: " + info.backendName() + ", mod: " + version;
	}

	private static long nanos(float seconds) {
		return (long) (seconds * 1.0E9);
	}
}
