package dev.rngdropfx.gametest;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.stats.DropStats;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Starts a real Minecraft client with the mod, opens a world and checks the whole path:
 * server chat line, detection, banner, cutscene, Nucleus Plinko, client commands and the
 * settings menu. Screenshots land in the run folder under "screenshots".
 *
 * <p>Run with {@code ./gradlew runClientGameTest} (on a machine without a screen: inside xvfb-run).
 */
public class RngDropFxClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		// Outside Hypixel the mod ignores chat; let it listen in the test world.
		context.runOnClient(client -> RngConfig.get().onlyOnHypixel = false);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			// The item list for the pictures loads in the background; give it a moment (it may be offline).
			for (int i = 0; i < 60 && context.computeOnClient(client -> SkyblockItemIndex.state() == SkyblockItemIndex.State.LOADING); i++) {
				context.waitTicks(10);
			}
			int before = context.computeOnClient(client -> DropStats.sessionTotal());

			// 1. A real server chat line, coloured like Hypixel's. Judgement Core is a PRAY RNGESUS drop: a cutscene.
			world.getServer().runCommand("tellraw @a {\"text\":\"CRAZY RARE DROP!  \",\"color\":\"light_purple\",\"bold\":true,"
					+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Judgement Core\",\"color\":\"gold\",\"bold\":false},"
					+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false},{\"text\":\"(+245% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(16);
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 1, "chat line was not detected as a drop");
			check("Cutscene".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no cutscene for a PRAY RNGESUS drop");
			context.takeScreenshot("rngdropfx-01-cutscene-rise");
			context.waitTicks(34);
			context.takeScreenshot("rngdropfx-02-cutscene-impact");
			context.waitTicks(30);
			context.takeScreenshot("rngdropfx-03-cutscene-title");
			context.waitTicks(80);

			// 2. Player chat must never trigger.
			world.getServer().runCommand("tellraw @a \"[MVP+] Steve: RARE DROP! Necron's Handle\"");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(5);
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 1, "player chat was counted as a drop");

			// 3. A small drop: the banner.
			world.getServer().runCommand("tellraw @a [{\"text\":\"RARE DROP! \",\"color\":\"gold\",\"bold\":true},"
					+ "{\"text\":\"Foul Flesh \",\"color\":\"blue\",\"bold\":false},{\"text\":\"(+57% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(15);
			context.takeScreenshot("rngdropfx-04-banner-rare");
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 2, "RARE DROP line was not detected");
			check("DropAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no banner for a RARE drop");
			context.waitTicks(80);

			// 4. A banner with an item picture, started directly.
			context.runOnClient(client -> DropPipeline.play(new DropEvent(DropTier.CRAZY_RARE, DropCategory.SLAYER_SVEN,
					"", "Overflux Capacitor", 0xAA00AA, "+180% ✯ Magic Find", "Test")));
			context.waitTicks(30);
			context.takeScreenshot("rngdropfx-05-banner-crazy-rare");
			context.waitTicks(100);

			// 5. A Crystal Nucleus run, as chat lines: the Plinko board, with Divan's Alloy in the middle.
			String bar = "▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬";
			world.getServer().runCommand("tellraw @a {\"text\":\"" + bar + "\",\"color\":\"dark_purple\"}");
			world.getServer().runCommand("tellraw @a {\"text\":\"  CRYSTAL NUCLEUS LOOT BUNDLE\",\"color\":\"dark_purple\",\"bold\":true}");
			world.getServer().runCommand("tellraw @a {\"text\":\"  REWARDS\",\"color\":\"green\",\"bold\":true}");
			String[][] loot = {
					{"Fine Ruby Gemstone", "blue"}, {"Fine Topaz Gemstone", "blue"}, {"Flawed Amber Gemstone x40", "green"},
					{"Bob-omb x20", "blue"}, {"Jaderald", "dark_purple"}, {"Helix Fossil", "gold"}, {"Treasurite x10", "dark_purple"},
					{"Flawless Sapphire Gemstone", "dark_purple"}, {"Divan's Alloy", "gold"}, {"Gemstone Powder 4,325", "light_purple"}
			};
			for (String[] line : loot) {
				world.getServer().runCommand("tellraw @a {\"text\":\"    " + line[0] + "\",\"color\":\"" + line[1] + "\"}");
			}
			world.getServer().runCommand("tellraw @a {\"text\":\"" + bar + "\",\"color\":\"dark_purple\"}");
			world.getServer().runCommand("tellraw @a {\"text\":\"  Pick it up near the Nucleus Vault!\",\"color\":\"yellow\"}");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(5);
			check("PlinkoAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no Plinko board after a Nucleus run");
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 3, "Nucleus loot lines were counted as drops");
			context.waitTicks(45);
			context.takeScreenshot("rngdropfx-06-plinko-falling");
			context.waitTicks(60);
			context.takeScreenshot("rngdropfx-07-plinko-more");
			// 10 balls: the jackpot is the last one, released at about 4.8 s, landing at about 6.6 s.
			context.waitTicks(36);
			context.takeScreenshot("rngdropfx-08-plinko-jackpot");
			// When the board is done, the jackpot plays as a drop (cutscene for Divan's Alloy).
			for (int i = 0; i < 300 && context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind().equals("PlinkoAnimation")); i++) {
				context.waitTicks(2);
			}
			context.waitTicks(40);
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 4, "the Plinko jackpot did not play as a drop");
			context.takeScreenshot("rngdropfx-09-plinko-jackpot-cutscene");
			context.runOnClient(client -> AnimationManager.INSTANCE.clear());

			// 6. The client command.
			context.runOnClient(client -> client.player.connection.sendCommand("rngfx test very_rare garden"));
			context.waitTicks(15);
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 5, "/rngfx test did not play a drop");
			context.waitTicks(100);
			context.runOnClient(client -> AnimationManager.INSTANCE.clear());

			// 7. The menu, opened with /rngmation.
			context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
			context.waitTicks(5);
			check(context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "/rngmation did not open the menu");
			context.takeScreenshot("rngdropfx-10-menu-general");
			for (String tab : new String[] {"effects", "images", "cutscenes", "plinko", "categories"}) {
				context.runOnClient(client -> ((RngMenuScreen) client.gui.screen()).openTab(tab));
				context.waitTicks(tab.equals("images") ? 40 : 3);
				context.takeScreenshot("rngdropfx-11-menu-" + tab);
			}
			context.runOnClient(client -> client.gui.screen().onClose());
			context.waitTicks(3);
			check(context.computeOnClient(client -> client.gui.screen() == null), "the menu did not close");

			check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hadRenderError()), "an animation frame failed to render");
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
