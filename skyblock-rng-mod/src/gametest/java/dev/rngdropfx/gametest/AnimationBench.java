package dev.rngdropfx.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.command.RngCommands;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.GreenVeil;
import dev.rngdropfx.fx.SceneTime;
import dev.rngdropfx.nucleus.NucleusDemo;
import dev.rngdropfx.perf.ModProfiler;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Measures what every animation costs per frame. Only runs when asked to, instead of the test:
 * {@code -Drngdropfx.bench=all} or a comma-separated list of names, e.g. {@code crash,dye_head}. Each result is
 * one line that starts with BENCH; see {@link FrameCost}. With {@code -Drngdropfx.bench.shots=<ticks>} it also
 * takes a screenshot every so many ticks; with {@code -Drngdropfx.bench.times=0.5,1.2} it measures nothing and only
 * takes pictures of these moments of each animation, in seconds since its start. {@code -Drngdropfx.bench.veil=film} or
 * {@code screen} lays a green veil over the finished film or over the whole screen, see {@link GreenVeil}.
 */
public class AnimationBench implements FabricClientGameTest {
	private static DropEvent drop(DropTier tier, DropCategory category, String name) {
		return new DropEvent(tier, category, "", name, 0xFFAA00, "+120% ✯ Magic Find", "Bench");
	}

	private static Map<String, Runnable> animations() {
		AnimationManager manager = AnimationManager.INSTANCE;
		RngConfig config = RngConfig.get();
		Map<String, Runnable> map = new LinkedHashMap<>();
		map.put("idle", () -> {
		});
		// The plain game with a full HUD, as on SkyBlock: sidebar, inventory, hotbar, stats and a profit tracker.
		map.put("hud", () -> {
		});
		map.put("banner_rare", () -> DropPipeline.playTest(drop(DropTier.RARE, DropCategory.GARDEN, "Overflux Capacitor")));
		map.put("banner_crazy", () -> DropPipeline.playTest(drop(DropTier.CRAZY_RARE, DropCategory.GARDEN, "Overflux Capacitor")));
		map.put("cutscene", () -> manager.triggerCutscene(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.GARDEN), 1));
		map.put("movie", () -> manager.triggerMovie(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.GARDEN), 1));
		map.put("dye_head", () -> {
			config.dyeLook = "HEAD";
			DropPipeline.playTest(drop(DropTier.PRAY_RNGESUS, DropCategory.MINING, "Jade Dye"));
		});
		map.put("dye_flask", () -> {
			config.dyeLook = "FLASK";
			DropPipeline.playTest(drop(DropTier.PRAY_RNGESUS, DropCategory.MINING, "Aurora Dye"));
		});
		map.put("plinko", () -> manager.triggerPlinko(NucleusDemo.rewards("Jade Dye"), dev.rngdropfx.profit.ProfitTrackers.Run.sample(), true));
		map.put("slots", () -> manager.triggerSlots(RngCommands.slotsSample(), 1));
		map.put("crash", () -> manager.triggerCrash(RngCommands.dragonSample(DragonLoot.Kind.PET_LEGENDARY), 4));
		map.put("phoenix", () -> manager.triggerPhoenix(RngCommands.phoenixSample(), 1, false));
		map.put("singularity", () -> manager.triggerPhoenix(RngCommands.phoenixSample(), 1, true));
		map.put("singularity_plain", () -> {
			config.filmLook = false;
			manager.triggerPhoenix(RngCommands.phoenixSample(), 1, true);
		});
		map.put("singularity_window", () -> {
			config.setFullscreen(dev.rngdropfx.config.AnimationKind.PHOENIX, false);
			manager.triggerPhoenix(RngCommands.phoenixSample(), 1, true);
		});
		map.put("voidgloom", () -> {
			config.voidgloomStyle = "ANIME";
			manager.triggerVoidgloom(RngCommands.voidgloomSample(), 1);
		});
		map.put("voidgloom_small", () -> {
			config.voidgloomStyle = "ANIME";
			manager.triggerVoidgloom(RngCommands.voidgloomSample("small"), 1);
		});
		map.put("voidgloom_plain", () -> {
			config.voidgloomStyle = "ANIME";
			config.filmLook = false;
			manager.triggerVoidgloom(RngCommands.voidgloomSample(), 1);
		});
		map.put("voidgloom_cinema", () -> {
			config.voidgloomStyle = "CINEMA";
			manager.triggerVoidgloom(RngCommands.voidgloomSample(), 1);
		});
		map.put("voidgloom_cinema_small", () -> {
			config.voidgloomStyle = "CINEMA";
			manager.triggerVoidgloom(RngCommands.voidgloomSample("small"), 1);
		});
		map.put("voidgloom_cinema_plain", () -> {
			config.voidgloomStyle = "CINEMA";
			config.filmLook = false;
			manager.triggerVoidgloom(RngCommands.voidgloomSample(), 1);
		});
		map.put("voidgloom_classic", () -> {
			config.voidgloomStyle = "CLASSIC";
			manager.triggerVoidgloom(RngCommands.voidgloomSample(), 1);
		});
		map.put("revenant", () -> manager.triggerRevenant(RngCommands.revenantSample(true), 1, true));
		map.put("revenant_window", () -> {
			config.setFullscreen(dev.rngdropfx.config.AnimationKind.REVENANT, false);
			manager.triggerRevenant(RngCommands.revenantSample(true), 1, true);
		});
		map.put("slots_full", () -> {
			config.setFullscreen(dev.rngdropfx.config.AnimationKind.SLOTS, true);
			map.get("slots").run();
		});
		map.put("plinko_full", () -> {
			config.setFullscreen(dev.rngdropfx.config.AnimationKind.PLINKO, true);
			map.get("plinko").run();
		});
		map.put("crash_full", () -> {
			config.setFullscreen(dev.rngdropfx.config.AnimationKind.CRASH, true);
			map.get("crash").run();
		});
		map.put("revenant_plain", () -> {
			config.filmLook = false;
			manager.triggerRevenant(RngCommands.revenantSample(true), 1, true);
		});
		map.put("revenant_poor", () -> manager.triggerRevenant(RngCommands.revenantSample(false), 1, false));
		map.put("tarantula", () -> manager.triggerTarantula(RngCommands.tarantulaSample("mosquito"), 1));
		for (String drop : new String[] {"kelvin", "archfiend", "smoldering", "dice", "inverter", "sharpness", "dye"}) {
			map.put("inferno_" + drop, () -> manager.triggerInferno(RngCommands.infernoSample(drop), 1));
		}
		map.put("inferno", map.get("inferno_inverter"));
		map.put("tarantula_small", () -> manager.triggerTarantula(RngCommands.tarantulaSample("swatter"), 1));
		map.put("tarantula_rarest", () -> manager.triggerTarantula(RngCommands.tarantulaSample("eye"), 1));
		map.put("tarantula_window", () -> {
			config.setFullscreen(dev.rngdropfx.config.AnimationKind.TARANTULA, false);
			manager.triggerTarantula(RngCommands.tarantulaSample("mosquito"), 1);
		});
		map.put("tarantula_plain", () -> {
			config.filmLook = false;
			manager.triggerTarantula(RngCommands.tarantulaSample("mosquito"), 1);
		});
		map.put("scatha", () -> manager.triggerScatha(RngCommands.scathaSample(), 1));
		map.put("tiki", () -> manager.triggerTiki(RngCommands.tikiSample(4), 1));
		map.put("tikimiss", () -> manager.triggerTiki(RngCommands.tikiSample(2), 1));
		map.put("tikiaura", () -> manager.triggerTiki(RngCommands.tikiSample(3), 1));
		return map;
	}

	/** What the parts of the HUD cost per frame, from the mod's own profiler. */
	private static String parts() {
		ModProfiler.Report report = ModProfiler.report();
		StringBuilder text = new StringBuilder(String.format(Locale.ROOT, " mod %.3f ms per frame:", report.modMsPerFrame()));
		report.parts().forEach((part, cost) -> {
			if (cost.active()) {
				text.append(String.format(Locale.ROOT, " %s %.3f", part, cost.msPerFrame()));
			}
		});
		return text.toString();
	}

	static void fullHud(ClientGameTestContext context, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("scoreboard objectives add bench dummy {\"text\":\"SKYBLOCK\",\"color\":\"yellow\",\"bold\":true}");
		server.runCommand("scoreboard objectives setdisplay sidebar bench");
		String[] lines = {"12/22/26 m12AB", "Late Winter 20th", "10:20pm", "⏣ Crystal Nucleus", "Purse: 12,345,678", "Bits: 4,280", "Objective", "Talk to the Elder",
				"Mithril Powder: 120,000", "www.hypixel.net"};
		for (int i = 0; i < lines.length; i++) {
			server.runCommand("scoreboard players set line" + i + " bench " + (20 - i));
			server.runCommand("scoreboard players display name line" + i + " bench {\"text\":\"" + lines[i] + "\"}");
		}
		String[] items = {"coal", "diamond", "emerald", "gold_ingot", "iron_ingot", "lapis_lazuli", "redstone", "quartz", "amethyst_shard", "bone", "string",
				"ender_pearl", "blaze_rod", "slime_ball", "feather", "leather", "wheat", "carrot", "potato", "apple", "stick", "flint", "brick", "paper"};
		context.runOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.start("Bench"));
		context.waitTicks(6);
		for (String item : items) {
			server.runCommand("give @a minecraft:" + item + "[minecraft:custom_data={id:\"ENCHANTED_" + item.toUpperCase(Locale.ROOT) + "\"}] 32");
		}
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(120);
	}

	/** The same animations another way: {@code bench.plain} without the shaders, {@code bench.window} not on the whole screen. */
	private static void variant() {
		RngConfig config = RngConfig.get();
		if (Boolean.getBoolean("rngdropfx.bench.plain")) {
			config.filmLook = false;
		}
		if (Boolean.getBoolean("rngdropfx.bench.window")) {
			for (dev.rngdropfx.config.AnimationKind kind : dev.rngdropfx.config.AnimationKind.values()) {
				config.setFullscreen(kind, false);
			}
		}
	}

	/** Pictures of one animation at given moments: its clock is set to each and stands still for the picture. */
	private static void pictures(ClientGameTestContext context, String name, String[] times) {
		AtomicLong now = new AtomicLong(1_000_000_000L);
		context.runOnClient(client -> {
			SceneTime.setSourceForTest(now::get);
			RngConfig.get().filmLook = true;
			variant();
			animations().get(name).run();
		});
		context.waitTicks(3);
		// The painted sets of a film are read in the background.
		for (int i = 0; i < 100 && context.computeOnClient(client -> dev.rngdropfx.ui.Atlas.busy()); i++) {
			context.waitTicks(1);
		}
		context.waitTicks(1);
		for (String time : times) {
			now.set(1_000_000_000L + (long) (Float.parseFloat(time.trim()) * 1.0E9F));
			context.waitTicks(1);
			// A film that was shot beforehand is unpacked in the background, and here its clock jumps.
			for (int i = 0; i < 400 && context.computeOnClient(client -> dev.rngdropfx.fx.FilmStage.reelIsLate()); i++) {
				context.waitTicks(1);
			}
			context.takeScreenshot("at-" + name + "-" + time.trim());
		}
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			SceneTime.setSourceForTest(null);
		});
		context.waitTicks(4);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		String wanted = System.getProperty("rngdropfx.bench", "");
		if (wanted.isBlank()) {
			return;
		}
		int shots = Integer.getInteger("rngdropfx.bench.shots", 0);
		String times = System.getProperty("rngdropfx.bench.times", "");
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.onlyOnHypixel = false;
			config.filmQuality = System.getProperty("rngdropfx.bench.film", "HIGH");
			client.options.guiScale().set(Integer.getInteger("rngdropfx.bench.scale", 2));
			GreenVeil.inFilm = System.getProperty("rngdropfx.bench.veil", "").equals("film");
			GreenVeil.onScreen = System.getProperty("rngdropfx.bench.veil", "").equals("screen");
		});
		List<FrameCost.Result> results = new ArrayList<>();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			// Another shape of the window than 16:9 shows what a film does at its edges.
			String[] size = System.getProperty("rngdropfx.bench.size", "1280x720").split("x");
			context.getInput().resizeWindow(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
			context.waitTicks(60);
			List<String> names = context.computeOnClient(client -> new ArrayList<>(animations().keySet()));
			for (String name : names) {
				if (!wanted.equals("all") && !List.of(wanted.split(",")).contains(name)) {
					continue;
				}
				if (!times.isBlank()) {
					pictures(context, name, times.split(","));
					continue;
				}
				if (name.equals("hud")) {
					fullHud(context, world);
				}
				context.runOnClient(client -> {
					RngConfig.get().filmLook = true;
					animations().get(name).run();
				});
				context.waitTicks(1);
				context.runOnClient(client -> FrameCost.start());
				// At most 20 seconds each; idle: two seconds of the plain HUD.
				boolean still = name.equals("idle") || name.equals("hud");
				if (still) {
					context.runOnClient(client -> ModProfiler.reset());
				}
				int limit = still ? 60 : 400;
				for (int tick = 0; tick < limit && (still || context.computeOnClient(client -> AnimationManager.INSTANCE.isPlaying())); tick++) {
					context.waitTicks(1);
					if (shots > 0 && tick % shots == 0) {
						context.takeScreenshot("bench-" + name + "-" + String.format(Locale.ROOT, "%03d", tick));
					}
				}
				FrameCost.Result result = context.computeOnClient(client -> FrameCost.stop(name));
				System.out.println(result);
				if (still) {
					System.out.println("BENCH-PARTS " + name + context.computeOnClient(client -> parts()));
				}
				results.add(result);
				context.runOnClient(client -> AnimationManager.INSTANCE.clear());
				context.waitTicks(4);
			}
			if (context.computeOnClient(client -> AnimationManager.INSTANCE.hadRenderError())) {
				throw new AssertionError("an animation frame failed to render");
			}
		}
	}
}
