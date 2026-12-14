package dev.rngdropfx.gametest;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieCamera;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.stats.DropStats;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Starts a real Minecraft client with the mod, opens a world and checks the whole path:
 * server chat line, detection, banner, cutscene, MovieMode film, Nucleus Plinko, client
 * commands and the settings menu. Screenshots land in the run folder under "screenshots".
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

			// 7. The menu, opened with /rngmation. First in the small default window (compact sidebar)...
			context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
			context.waitTicks(8);
			check(context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "/rngmation did not open the menu");
			context.runOnClient(client -> menu(client).openTab("general"));
			context.waitTicks(6);
			context.takeScreenshot("rngdropfx-10-menu-compact");

			// ... then like a 1280x720 window with GUI scale 2: the full layout, every tab, top and scrolled down.
			context.runOnClient(client -> client.options.guiScale().set(2));
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(6);
			for (String tab : new String[] {"general", "effects", "images", "cutscenes", "plinko", "categories", "design"}) {
				context.runOnClient(client -> menu(client).openTab(tab));
				context.waitTicks(tab.equals("images") ? 40 : 8);
				context.takeScreenshot("rngdropfx-11-menu-" + tab);
				if (tab.equals("general") || tab.equals("design") || tab.equals("images") || tab.equals("cutscenes")) {
					context.getInput().setCursorPos(760, 420);
					context.getInput().scroll(-12);
					context.waitTicks(12);
					context.takeScreenshot("rngdropfx-11-menu-" + tab + "-scrolled");
				}
			}

			// 8. Typing starts a search; clicking a result switches it, like a player would.
			context.runOnClient(client -> menu(client).openTab("general"));
			context.waitTicks(4);
			context.getInput().typeChars("confetti");
			context.waitTicks(6);
			check("confetti".equals(context.computeOnClient(client -> menu(client).searchText())), "typing did not start a search");
			context.takeScreenshot("rngdropfx-12-menu-search");
			boolean confettiBefore = context.computeOnClient(client -> RngConfig.get().confetti);
			clickRow(context, Component.translatable("rngdropfx.menu.option.confetti").getString());
			check(context.computeOnClient(client -> RngConfig.get().confetti) != confettiBefore, "clicking the switch did not change the setting");
			clickRow(context, Component.translatable("rngdropfx.menu.option.confetti").getString());
			check(context.computeOnClient(client -> RngConfig.get().confetti) == confettiBefore, "clicking the switch again did not change it back");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(2);
			check(context.computeOnClient(client -> menu(client).searchText().isEmpty()), "escape did not clear the search");

			// 9. Another accent colour: the menu and the HUD follow it.
			context.runOnClient(client -> {
				RngConfig.get().themeAccent = "#E07A9B";
				menu(client).openTab("design");
			});
			context.waitTicks(6);
			context.takeScreenshot("rngdropfx-13-menu-design-rose");
			context.runOnClient(client -> client.gui.screen().onClose());
			context.waitTicks(3);
			check(context.computeOnClient(client -> client.gui.screen() == null), "the menu did not close");
			context.runOnClient(client -> client.player.connection.sendCommand("rngfx test crazy_rare dungeons"));
			context.waitTicks(24);
			context.takeScreenshot("rngdropfx-14-banner-rose");
			context.runOnClient(client -> AnimationManager.INSTANCE.clear());
			context.runOnClient(client -> client.player.connection.sendCommand("rngfx plinko alloy"));
			context.waitTicks(70);
			context.takeScreenshot("rngdropfx-15-plinko-rose");
			context.runOnClient(client -> {
				AnimationManager.INSTANCE.clear();
				RngConfig.get().themeAccent = "#6482D2";
			});

			// 10. MovieMode: a real drop plays as a short film with titles, countdown, camera move and credits.
			context.runOnClient(client -> RngConfig.get().movieMode = true);
			world.getServer().runCommand("tellraw @a {\"text\":\"CRAZY RARE DROP!  \",\"color\":\"light_purple\",\"bold\":true,"
					+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Judgement Core\",\"color\":\"gold\",\"bold\":false},"
					+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false},{\"text\":\"(+245% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(3);
			check("MovieCutscene".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no film although Movie Mode is on");
			check(context.computeOnClient(client -> MovieHud.isHidden()), "the HUD is not hidden during the film");
			waitForPhase(context, "TITLE");
			context.waitTicks(12);
			context.takeScreenshot("rngdropfx-16-movie-title");
			context.waitTicks(28);
			context.takeScreenshot("rngdropfx-17-movie-title-2");
			waitForPhase(context, "COUNTDOWN");
			context.waitTicks(20);
			context.takeScreenshot("rngdropfx-18-movie-countdown");
			waitForPhase(context, "REVEAL");
			context.waitTicks(4);
			check(context.computeOnClient(client -> client.options.getCameraType() == CameraType.THIRD_PERSON_BACK), "the film did not switch to the third-person view");
			check(context.computeOnClient(client -> MovieCamera.isActive()), "the film camera does not move");
			context.waitTicks(46);
			context.takeScreenshot("rngdropfx-19-movie-reveal");
			context.waitTicks(40);
			context.takeScreenshot("rngdropfx-20-movie-orbit");
			waitForPhase(context, "CREDITS");
			context.waitTicks(40);
			context.takeScreenshot("rngdropfx-21-movie-credits");
			waitForPhase(context, "FINALE");
			context.takeScreenshot("rngdropfx-22-movie-the-end");
			for (int i = 0; i < 100 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
				context.waitTicks(2);
			}
			check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the film did not end");
			check(context.computeOnClient(client -> client.options.getCameraType() == CameraType.FIRST_PERSON), "the camera view was not restored");
			check(!context.computeOnClient(client -> MovieCamera.isActive()), "the film camera is still active");
			check(!context.computeOnClient(client -> MovieHud.isHidden()), "the HUD stayed hidden");

			// 11. The skip key ends a film with its short fade; damage ends it as well.
			context.runOnClient(client -> client.player.connection.sendCommand("rngfx movie rngesus_incarnate"));
			waitForPhase(context, "TITLE");
			context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
			context.waitTicks(3);
			check("FINALE".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "the skip key did not skip the film");
			for (int i = 0; i < 60 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
				context.waitTicks(2);
			}
			check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the skipped film did not end");
			context.runOnClient(client -> {
				RngConfig.get().movieIntro = false;
				client.player.connection.sendCommand("rngfx movie");
			});
			waitForPhase(context, "REVEAL");
			context.waitTicks(10);
			world.getServer().runCommand("damage @p 1 minecraft:out_of_world");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(3);
			check("FINALE".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "damage did not end the film");
			for (int i = 0; i < 60 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
				context.waitTicks(2);
			}
			check(context.computeOnClient(client -> client.options.getCameraType() == CameraType.FIRST_PERSON), "the camera view was not restored after damage");
			context.runOnClient(client -> {
				RngConfig.get().movieMode = false;
				RngConfig.get().movieIntro = true;
			});

			check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hadRenderError()), "an animation frame failed to render");
		}
	}

	/** Waits until the running animation reaches this part (e.g. "COUNTDOWN" in a film). */
	private static void waitForPhase(ClientGameTestContext context, String phase) {
		for (int i = 0; i < 400; i++) {
			if (phase.equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase()))) {
				return;
			}
			context.waitTick();
		}
		throw new AssertionError("the film never reached " + phase);
	}

	private static RngMenuScreen menu(Minecraft client) {
		if (client.gui.screen() instanceof RngMenuScreen menu) {
			return menu;
		}
		throw new AssertionError("the menu is not open");
	}

	/** Moves the real mouse to the row with this title and clicks it. */
	private static void clickRow(ClientGameTestContext context, String title) {
		double[] point = context.computeOnClient(client -> {
			int[] gui = menu(client).locateRow(title);
			if (gui == null) {
				return null;
			}
			double scale = client.getWindow().getGuiScale();
			return new double[] {(gui[0] + 0.5) * scale, (gui[1] + 0.5) * scale};
		});
		check(point != null, "row not visible: " + title);
		context.getInput().setCursorPos(point[0], point[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
