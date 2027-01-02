package dev.rngdropfx.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.sun.management.ThreadMXBean;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.command.RngCommands;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.perf.ModProfiler;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/**
 * Looks for what of the mod makes the game stutter: long pieces of work on the game's thread, most of them when
 * something is used for the first time. Only runs when asked to, instead of the test: {@code -Drngdropfx.stutter=all} or
 * a comma-separated list of the steps. Every step prints lines that start with STALL; see {@link StallWatch}.
 */
public class StutterBench implements FabricClientGameTest {
	/** Something to do; the watch looks on for so many ticks. */
	private record Step(String name, int ticks, Runnable what) {
	}

	private static DropEvent drop(DropTier tier, String name) {
		return new DropEvent(tier, DropCategory.GARDEN, "CRAZY RARE DROP!", name, 0xFFAA00, "+120% ✯ Magic Find", "CRAZY RARE DROP! " + name);
	}

	private static List<Step> steps() {
		AnimationManager manager = AnimationManager.INSTANCE;
		Minecraft client = Minecraft.getInstance();
		List<Step> steps = new ArrayList<>();
		steps.add(new Step("still", 100, () -> {
		}));
		steps.add(new Step("play", 200, () -> HypixelTraffic.start(false)));
		steps.add(new Step("play kill", 120, () -> {
			// A rare mob whose end the mod waits for: it looks at the name tags around you.
			DropPipeline.play(new DropEvent(DropTier.CRAZY_RARE, DropCategory.FISHING, "", "Titanoboa", 0xFFAA00, "", "A Titanoboa surfaces."));
		}));
		steps.add(new Step("play tab", 60, () -> client.options.keyPlayerList.setDown(true)));
		steps.add(new Step("play menus", 120, () -> {
			client.options.keyPlayerList.setDown(false);
			HypixelTraffic.start(true);
		}));
		steps.add(new Step("play over", 30, () -> {
			HypixelTraffic.stop();
			client.gui.setScreen(null);
		}));
		steps.add(new Step("rare drop", 30, () -> DropPipeline.play(drop(DropTier.CRAZY_RARE, "Overflux Capacitor"))));
		steps.add(new Step("rare drop 2", 30, () -> DropPipeline.play(drop(DropTier.CRAZY_RARE, "Overflux Capacitor"))));
		steps.add(new Step("cutscene", 60, () -> manager.triggerCutscene(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.GARDEN), 1)));
		steps.add(new Step("toggle hud", 10, () -> RngDropFxClient.toggleCustomHud(client, true)));
		steps.add(new Step("toggle hud 2", 10, () -> RngDropFxClient.toggleCustomHud(client, true)));
		steps.add(new Step("menu", 20, () -> client.gui.setScreen(new RngMenuScreen(null))));
		for (String tab : new String[] {"trophies", "profit_live", "profit_stats", "forge", "planner", "shards", "clips", "fishing", "phoenix", "performance"}) {
			steps.add(new Step("menu " + tab, 20, () -> {
				RngMenuScreen menu = new RngMenuScreen(null);
				menu.openTab(tab);
				client.gui.setScreen(menu);
			}));
		}
		steps.add(new Step("menu closed", 10, () -> client.gui.setScreen(null)));
		steps.add(new Step("inventory", 20, () -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player))));
		steps.add(new Step("closed", 40, () -> client.gui.setScreen(null)));
		steps.add(new Step("clips on", 40, () -> RngConfig.get().clips = true));
		steps.add(new Step("clip drop", 60, () -> DropPipeline.play(drop(DropTier.CRAZY_RARE, "Overclocker 3000"))));
		steps.add(new Step("clips off", 10, () -> RngConfig.get().clips = false));
		steps.add(new Step("phoenix", 60, () -> manager.triggerPhoenix(RngCommands.phoenixSample(), 1, false)));
		steps.add(new Step("singularity", 80, () -> manager.triggerPhoenix(RngCommands.phoenixSample(), 1, true)));
		steps.add(new Step("scatha", 80, () -> manager.triggerScatha(RngCommands.scathaSample(), 1)));
		steps.add(new Step("tiki", 80, () -> manager.triggerTiki(RngCommands.tikiSample(4), 1)));
		steps.add(new Step("revenant", 80, () -> manager.triggerRevenant(RngCommands.revenantSample(true), 1, true)));
		steps.add(new Step("tarantula", 80, () -> manager.triggerTarantula(RngCommands.tarantulaSample("mosquito"), 1)));
		steps.add(new Step("inferno", 80, () -> manager.triggerInferno(RngCommands.infernoSample("inverter"), 1)));
		steps.add(new Step("voidgloom", 80, () -> manager.triggerVoidgloom(RngCommands.voidgloomSample(), 1)));
		steps.add(new Step("crash", 60, () -> manager.triggerCrash(RngCommands.dragonSample(dev.rngdropfx.detect.DragonLoot.Kind.PET_LEGENDARY), 4)));
		steps.add(new Step("slots", 60, () -> manager.triggerSlots(RngCommands.slotsSample(), 1)));
		steps.add(new Step("plinko", 60, () -> manager.triggerPlinko(dev.rngdropfx.nucleus.NucleusDemo.rewards("Jade Dye"),
				dev.rngdropfx.profit.ProfitTrackers.Run.sample(), true)));
		steps.add(new Step("dye", 60, () -> DropPipeline.playTest(new DropEvent(DropTier.PRAY_RNGESUS, DropCategory.MINING, "", "Jade Dye", 0xFFAA00, "", "Bench"))));
		return steps;
	}

	/** An album as after some months of playing. */
	private static void album() {
		int left = 300;
		for (DropCategory category : DropCategory.values()) {
			for (dev.rngdropfx.detect.ItemDatabase.Entry entry : dev.rngdropfx.detect.ItemDatabase.inCategory(category)) {
				if (left-- > 0) {
					dev.rngdropfx.stats.Trophies.record(new DropEvent(DropTier.CRAZY_RARE, category, "", String.join(" ", entry.parts()), 0xFFAA00, "", ""), 1, String.join(" ", entry.parts()), null);
				}
			}
		}
	}

	/** Mobs with name tags all around, as in a hub or a dungeon. */
	private static void crowd(TestSingleplayerContext world) {
		for (int i = 0; i < 240; i++) {
			world.getServer().runCommand(String.format(Locale.ROOT, "execute at @p run summon minecraft:armor_stand ~%d ~ ~%d {Invisible:1b,NoGravity:1b,"
					+ "CustomNameVisible:1b,CustomName:[{text:\"[\",color:\"dark_gray\"},{text:\"Lv%d\",color:\"gray\"},{text:\"] \",color:\"dark_gray\"},"
					+ "{text:\"Crypt Ghoul \",color:\"red\"},{text:\"%d\",color:\"green\"},{text:\"/2,000\",color:\"white\"},{text:\"❤\",color:\"red\"}]}",
					i % 16 - 8, 6 + i / 16, i % 60, 1000 + i));
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		String wanted = System.getProperty("rngdropfx.stutter", "");
		if (wanted.isBlank()) {
			return;
		}
		double least = Double.parseDouble(System.getProperty("rngdropfx.stutter.least", "4"));
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.onlyOnHypixel = false;
			client.options.guiScale().set(2);
		});
		// Players are on the title screen for some seconds as well; what the mod does there must not take long either.
		StallWatch title = new StallWatch(context.computeOnClient(client -> Thread.currentThread()));
		title.start();
		long begin = System.nanoTime();
		if (!Boolean.getBoolean("rngdropfx.stutter.rush")) {
			context.waitFor(client -> dev.rngdropfx.perf.WarmUp.done(), 1200);
		}
		System.out.print(title.stop("title screen", 1, 60));
		System.out.printf(Locale.ROOT, "STALL title screen: ready after %.1f s%n", (System.nanoTime() - begin) / 1.0E9);
		ThreadMXBean threads = (ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			AnimationBench.fullHud(context, world);
			crowd(world);
			context.runOnClient(client -> album());
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(60);
			StallWatch watch = new StallWatch(context.computeOnClient(client -> Thread.currentThread()));
			int count = context.computeOnClient(client -> steps().size());
			for (int i = 0; i < count; i++) {
				int index = i;
				String name = context.computeOnClient(client -> steps().get(index).name());
				if (!wanted.equals("all") && !List.of(wanted.split(",")).contains(name)) {
					continue;
				}
				int ticks = context.computeOnClient(client -> steps().get(index).ticks());
				watch.start();
				long before = context.computeOnClient(client -> {
					ModProfiler.reset();
					return threads.getCurrentThreadAllocatedBytes();
				});
				context.runOnClient(client -> steps().get(index).what().run());
				context.waitTicks(ticks);
				long bytes = context.computeOnClient(client -> threads.getCurrentThreadAllocatedBytes()) - before;
				System.out.print(watch.stop(name, least, 6));
				System.out.print(watch.spots(name, 14));
				System.out.println("STALL " + name + ": " + bytes / 1024 / ticks + " KB a tick, game and mod;" + context.computeOnClient(client -> peaks()));
				context.runOnClient(client -> AnimationManager.INSTANCE.clear());
				context.waitTicks(3);
			}
		}
	}

	private static String peaks() {
		StringBuilder text = new StringBuilder();
		ModProfiler.report().parts().forEach((part, cost) -> {
			if (cost.active()) {
				text.append(String.format(Locale.ROOT, " %s %.2f/%.1f", part, cost.msPerFrame(), cost.peakMs()));
			}
		});
		return text.toString();
	}
}
