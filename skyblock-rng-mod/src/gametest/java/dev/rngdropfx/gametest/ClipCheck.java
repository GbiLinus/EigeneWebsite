package dev.rngdropfx.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.clips.AviReader;
import dev.rngdropfx.clips.ClipRecorder;
import dev.rngdropfx.clips.JpegCodec;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.stats.Trophies;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Every drop gets its clip, whatever goes wrong meanwhile: the graphics card refuses or never answers, the window changes
 * its size, clips are switched off in the middle, the game ends. Part of the client test; alone with
 * {@code -Drngdropfx.clipcheck=true}.
 */
public final class ClipCheck implements FabricClientGameTest {
	private static final int WAIT = 1500;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Boolean.getBoolean("rngdropfx.clipcheck")) {
			return;
		}
		context.runOnClient(client -> {
			RngConfig.get().onlyOnHypixel = false;
			client.options.guiScale().set(2);
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(5);
			String end = System.getProperty("rngdropfx.clipcheck.end", "");
			if (end.isEmpty()) {
				run(context);
			}
			// At the very end a drop, and the game closes at once ("close" and "crash" do only this). Its clip is there
			// afterwards: rngdropfx/clips in the game folder, and "clip" at the first trophy of rngdropfx-trophies.json.
			context.runOnClient(client -> RngConfig.get().clipMinTier = "RARE");
			clips(context, true);
			drop(context, "Snake Rune");
			context.waitTicks(20);
			if (end.equals("crash")) {
				// What Minecraft does after it has written a crash report.
				context.runOnClient(client -> System.exit(-1));
			}
		}
	}

	static void run(ClientGameTestContext context) {
		RngConfig before = context.computeOnClient(client -> RngConfig.get());
		String tier = before.clipMinTier;
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig config = RngConfig.get();
			config.clipSecondsBefore = 3;
			config.clipHeight = 480;
			config.clipFps = 20;
			config.clipMinTier = "RARE";
		});
		clips(context, true);
		look("an ordinary drop", clipOf(context, "Beating Heart", c -> { }), 3.0F);

		// Three failures in a row switch to the next way to read the screen, six to Minecraft's own screenshots.
		context.runOnClient(client -> ClipRecorder.INSTANCE.breakForTest(3, 0));
		look("the first way fails", clipOf(context, "Smite Rune", c -> { }), 2.0F);
		check("WHOLE".equals(way(context)), "after three failures the screen is still read as " + way(context));
		context.runOnClient(client -> ClipRecorder.INSTANCE.breakForTest(3, 0));
		look("the second way fails", clipOf(context, "Scythe Blade", c -> { }), 2.0F);
		check("SCREENSHOT".equals(way(context)), "after six failures the screen is still read as " + way(context));
		context.runOnClient(client -> ClipRecorder.INSTANCE.breakForTest(0, 12));
		look("the graphics card never answers", clipOf(context, "Shard of Shredded", c -> { }), 2.0F);
		for (int i = 0; i < WAIT && !"SMALL".equals(way(context)); i++) {
			context.waitTick();
		}
		check("SMALL".equals(way(context)), "after three times without an answer the screen is read as " + way(context));

		// The window changes in the middle: pictures of both sizes are in the clip, none is left out.
		look("the window changes its size", clipOf(context, "Warden Heart", c -> {
			c.getInput().resizeWindow(900, 700);
			c.waitTicks(20);
			c.getInput().resizeWindow(1280, 720);
		}), 3.0F);

		// Switched off in the middle: what there is of it is kept.
		look("clips are switched off", clipOf(context, "Revenant Catalyst", c -> c.runOnClient(client -> RngConfig.get().clips = false)), 0.4F);
		clips(context, true);

		// A drop of a low tier gets a clip if it has a film of its own.
		context.runOnClient(client -> {
			RngConfig.get().clipMinTier = "RNGESUS_INCARNATE";
			RngConfig.get().scatha = true;
			AnimationManager.INSTANCE.clear();
		});
		context.waitTicks(30);
		context.runOnClient(client -> DropPipeline.play(new DropEvent(DropTier.RARE, DropCategory.PETS, "PET DROP!", "Scatha", 0xFFFFFF, "", "")));
		check(context.computeOnClient(client -> ClipRecorder.INSTANCE.status().pending()), "a drop with a film of its own gets no clip");
		context.waitTicks(40);
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		look("a low drop with a film", waitForClip(context, "Scatha"), 1.0F);
		context.runOnClient(client -> RngConfig.get().clipMinTier = tier);
	}

	private static String way(ClientGameTestContext context) {
		return context.computeOnClient(client -> ClipRecorder.INSTANCE.status().way());
	}

	/** Switches recording on and waits until there is something in memory. */
	private static void clips(ClientGameTestContext context, boolean on) {
		context.runOnClient(client -> RngConfig.get().clips = on);
		for (int i = 0; i < WAIT && context.computeOnClient(client -> ClipRecorder.INSTANCE.status().seconds()) < 2.5F; i++) {
			context.waitTick();
		}
	}

	private static void drop(ClientGameTestContext context, String item) {
		context.runOnClient(client -> DropPipeline.play(new DropEvent(DropTier.RARE, DropCategory.GENERAL, "RARE DROP!", item, 0x5555FF, "", item)));
	}

	private static Trophies.Trophy clipOf(ClientGameTestContext context, String item, Consumer<ClientGameTestContext> meanwhile) {
		drop(context, item);
		context.waitTicks(10);
		meanwhile.accept(context);
		return waitForClip(context, item);
	}

	private static Trophies.Trophy waitForClip(ClientGameTestContext context, String item) {
		for (int i = 0; i < WAIT; i++) {
			Trophies.Trophy found = context.computeOnClient(client -> Trophies.all().stream().filter(t -> item.equals(t.item) && t.hasClip()).findFirst().orElse(null));
			if (found != null) {
				return found;
			}
			context.waitTick();
		}
		throw new AssertionError(item + " got no clip: " + context.computeOnClient(client -> ClipRecorder.INSTANCE.status()));
	}

	/** The clip is there, long enough, moves on to its end, and shows something. */
	private static void look(String what, Trophies.Trophy trophy, float seconds) {
		check(trophy.hasClip(), what + ": no clip");
		Path file = ClipRecorder.folder().resolve(trophy.clip);
		check(Files.isRegularFile(file.resolveSibling(ClipRecorder.thumbnailName(trophy.clip))), what + ": no card picture");
		try (AviReader reader = AviReader.open(file)) {
			check(reader.seconds() >= seconds, what + ": only " + reader.seconds() + " s");
			int different = 0;
			byte[] before = null;
			for (int i = 0; i < reader.frameCount(); i++) {
				byte[] frame = reader.frame(i);
				if (before != null && !java.util.Arrays.equals(before, frame)) {
					different++;
				}
				before = frame;
			}
			JpegCodec.Decoded picture = JpegCodec.decode(reader.frame(reader.frameCount() - 1));
			long light = 0L;
			for (int pixel : picture.abgr()) {
				light += (pixel & 0xFF) + (pixel >> 8 & 0xFF) + (pixel >> 16 & 0xFF);
			}
			light /= picture.abgr().length * 3L;
			System.out.printf(java.util.Locale.ROOT, "RNG Drop FX test: clip when %s: %.1f s, %dx%d, %d frames, %d different, light %d%n", what, reader.seconds(), reader.width(),
					reader.height(), reader.frameCount(), different, light);
			check(light > 10L, what + ": the clip is black");
			check(different >= 3, what + ": the clip stands still");
		} catch (IOException e) {
			throw new AssertionError(what + ": the clip cannot be read", e);
		}
	}

	private static void check(boolean fine, String message) {
		if (!fine) {
			throw new AssertionError(message);
		}
	}
}
