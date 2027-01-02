package dev.rngdropfx.fx;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.TextureTarget;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.FxPipelines;
import net.minecraft.client.Minecraft;

/**
 * Gets the shaders of the films ready before the first film. A graphics card's driver translates a shader the first time
 * it is asked for it, and some of them only when something is drawn with it: for all steps of a film together that takes
 * a fifth of a second, which was a hitch right at the start of the first film. Now it happens after the loading screen,
 * one shader per frame; in a world, where a single slow frame can be seen, they are spread out further.
 */
public final class FilmWarmUp {
	/** The time between two shaders while a world is shown. */
	private static final long PAUSE_NANOS = 150_000_000L;
	private static final int SIZE = 8;

	private static ArrayDeque<Runnable> left;
	private static long nextAt;
	private static TextureTarget from;
	private static final Map<GpuFormat, TextureTarget> TO = new IdentityHashMap<>();

	private FilmWarmUp() {
	}

	/** Render thread, once per frame. */
	public static void frame() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gui.overlay() != null) {
			// The game throws the translated shaders away whenever it reads its resources, and its item models change.
			left = null;
			ItemImages.forget();
			return;
		}
		if (left == null) {
			left = steps();
		}
		if (left.isEmpty()) {
			return;
		}
		long now = System.nanoTime();
		if (minecraft.level != null && now < nextAt) {
			return;
		}
		nextAt = now + PAUSE_NANOS;
		try {
			left.poll().run();
		} catch (RuntimeException e) {
			// The films find out by themselves what does not work here, and say so.
			RngDropFxClient.LOGGER.debug("A shader could not be prepared", e);
		}
		if (left.isEmpty()) {
			close();
		}
	}

	/** The part any thread may do: classes and long loops of the films. */
	public static void prepare() {
		Models3D.warmUp();
		TimeWarp.warmUp();
		TarantulaActors.warmUp();
	}

	/** Makes the Enderman of the Voidgloom film once: Java reads some of its classes only then. */
	public static void firstWorld(Minecraft minecraft) {
		Models3D.enderman(minecraft);
	}

	/** Whether every shader is ready. Used by the automated client test. */
	public static boolean done() {
		return left != null && left.isEmpty();
	}

	private static ArrayDeque<Runnable> steps() {
		FilmStage.forgetShaders();
		List<RenderPipeline> shaders = new ArrayList<>(List.of(FxPipelines.COPY, FxPipelines.LAYER));
		shaders.addAll(FilmStage.shaders());
		shaders.addAll(CinemaStage.shaders());
		shaders.addAll(PhoenixStudio.shaders());
		shaders.addAll(TarantulaStudio.shaders());
		shaders.addAll(AnimeStage.shaders());
		shaders.add(Cosmos.shader());
		ArrayDeque<Runnable> steps = new ArrayDeque<>();
		// The steps of the films, each with a tiny picture: they made themselves known when their stages were loaded above.
		for (FilmPass pass : FilmPass.all()) {
			steps.add(() -> FilmStage.works(pass.pipeline));
			steps.add(() -> draw(pass));
		}
		for (RenderPipeline shader : shaders) {
			steps.add(() -> FilmStage.works(shader));
		}
		steps.add(TarantulaStudio::warmUp);
		return steps;
	}

	private static void draw(FilmPass pass) {
		if (!FilmPass.works(pass)) {
			return;
		}
		if (from == null) {
			from = small(GpuFormat.RGBA8_UNORM);
			FilmStage.clear(from);
		}
		pass.run(from, TO.computeIfAbsent(pass.format, FilmWarmUp::small));
		FilmPass.endFrame();
	}

	private static TextureTarget small(GpuFormat format) {
		return new TextureTarget("RNG Drop FX warm-up", SIZE, SIZE, true, format);
	}

	private static void close() {
		if (from != null) {
			from.destroyBuffers();
			from = null;
		}
		TO.values().forEach(TextureTarget::destroyBuffers);
		TO.clear();
	}
}
