package dev.rngdropfx.gametest;

import com.mojang.blaze3d.platform.NativeImage;
import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.clips.AviReader;
import dev.rngdropfx.clips.ClipRecorder;
import dev.rngdropfx.command.RngCommands;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.FilmColours;
import dev.rngdropfx.fx.FilmStage;
import dev.rngdropfx.fx.GreenVeil;
import dev.rngdropfx.fx.TikiSong;
import dev.rngdropfx.fx.MovieCamera;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.fx.WorldBehind;
import dev.rngdropfx.gui.ClipPlayerScreen;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.items.ItemPrices;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.stats.DropStats;
import dev.rngdropfx.stats.Trophies;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Starts a real Minecraft client with the mod, opens a world and checks the whole path:
 * server chat line, detection, banner, cutscene, MovieMode film, Dragon Crash, Nucleus Plinko,
 * Anti Downtime per area, the Phoenix pet, fullscreen and hide chat per animation, the dungeon slot
 * machine, the Voidgloom film, the Revenant guillotine, the Tarantula and Inferno films, client commands,
 * the settings menu and its preview. Screenshots land in the run folder under "screenshots".
 *
 * <p>Run with {@code ./gradlew runClientGameTest} (on a machine without a screen: inside xvfb-run).
 */
public class RngDropFxClientGameTest implements FabricClientGameTest {
	/** The clock of the animations, in ticks of the game; it can stand still. */
	private static volatile long ticks;
	private static volatile boolean clockStopped;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!System.getProperty("rngdropfx.bench", "").isBlank() || !System.getProperty("rngdropfx.menushots", "").isBlank()
				|| !System.getProperty("rngdropfx.stutter", "").isBlank() || !System.getProperty("rngdropfx.monkey", "").isBlank() || Boolean.getBoolean("rngdropfx.clipcheck") || Boolean.getBoolean("rngdropfx.lootcheck") || Boolean.getBoolean("rngdropfx.waypointcheck") || Boolean.getBoolean("rngdropfx.usercheck")) {
			// Measuring or only looking at a page instead of testing; see AnimationBench and MenuShots.
			return;
		}
		// The animations play by the game's ticks here and not by the clock on the wall: a computer that is busy
		// with four of these tests at once then still takes the same pictures.
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!clockStopped) {
				ticks++;
			}
		});
		context.runOnClient(client -> dev.rngdropfx.fx.SceneTime.setSourceForTest(() -> 1_000_000_000L + ticks * 50_000_000L));
		// Outside Hypixel the mod ignores chat; let it listen in the test world.
		context.runOnClient(client -> RngConfig.get().onlyOnHypixel = false);
		// The area scenes get their own step (19); until then the classic cutscene and film tests run as before.
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.slots = false;
			config.voidgloom = false;
			config.revenant = false;
			config.tarantula = false;
			config.inferno = false;
			// Software rendering in this test is far below 45 frames per second, so the automatic film
			// quality would leave the film look out. The screenshots show the full look; the frame rate
			// governor gets a check of its own after the Voidgloom film.
			config.filmQuality = "HIGH";
		});

		if (part(6)) {
			titleScreen(context);
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			// The item list for the pictures loads in the background; give it a moment (it may be offline).
			for (int i = 0; i < 60 && context.computeOnClient(client -> SkyblockItemIndex.state() == SkyblockItemIndex.State.LOADING); i++) {
				context.waitTicks(10);
			}
			if (part(1)) {
				chatMenuAndFilm(context, world);
			}
			// Part 1 looks at the small default window first and then takes this size itself.
			context.runOnClient(client -> client.options.guiScale().set(2));
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(6);
			if (part(2)) {
				crashPhoenixAndPreview(context, world);
			}
			if (part(3)) {
				areaScenes(context, world);
			}
			if (part(4)) {
				clipsToolsAndHud(context, world);
				WaypointCheck.run(context, world);
				UsersCheck.run(context, world);
			}
			if (part(6)) {
				filmColours(context);
				profit(context, world);
			}
			if (part(5)) {
				newFilms(context, world);
			}
			if (part(7)) {
				tarantula(context, world);
				inferno(context, world);
			}
			check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hadRenderError()), "an animation frame failed to render");
		}
	}

	/**
	 * Whether this run does part 1 to 7 of the test: all of them, or only those in the property
	 * {@code rngdropfx.gametest.parts} (e.g. "1,3"), so that several clients can share the work.
	 */
	private static boolean part(int number) {
		String parts = System.getProperty("rngdropfx.gametest.parts", "");
		return parts.isBlank() || java.util.Arrays.asList(parts.split(",")).contains(String.valueOf(number));
	}

	/**
	 * Before any world: the game does not know the details of its items yet, and everything that makes an item stack then
	 * ends with an error. Mod Menu and the button in the options open the menu here.
	 */
	private static void titleScreen(ClientGameTestContext context) {
		context.waitFor(client -> dev.rngdropfx.perf.WarmUp.done(), 2400);
		check(!context.computeOnClient(client -> dev.rngdropfx.items.Stacks.known(net.minecraft.world.item.Items.STONE)),
				"the game knows its items before the first world, so this step tests nothing");
		for (String tab : RngMenuScreen.tabNames()) {
			context.runOnClient(client -> {
				RngMenuScreen menu = new RngMenuScreen(null);
				menu.openTab(tab);
				client.gui.setScreen(menu);
			});
			context.waitTicks(tab.equalsIgnoreCase("general") || tab.equalsIgnoreCase("fishing") ? 12 : 2);
			if (tab.equalsIgnoreCase("general") || tab.equalsIgnoreCase("fishing")) {
				context.takeScreenshot("rngdropfx-00-title-" + tab.toLowerCase(java.util.Locale.ROOT));
			}
		}
		// A preview of every kind: a scene that needs a world must stay away instead of ending the game.
		context.runOnClient(client -> {
			RngMenuScreen menu = new RngMenuScreen(null);
			menu.openTab("cutscenes");
			client.gui.setScreen(menu);
		});
		List<java.util.function.Consumer<dev.rngdropfx.fx.AnimationPreview>> kinds = List.of(
				preview -> preview.playCutscene(RngCommands.sample(DropTier.PRAY_RNGESUS, DropCategory.GARDEN), 1),
				preview -> preview.playMovie(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS), 1),
				preview -> preview.playPhoenix(RngCommands.phoenixSample(), 1, false),
				preview -> preview.playPhoenix(RngCommands.phoenixSample(), 1, true),
				preview -> preview.playSlots(RngCommands.slotsSample(), 1),
				preview -> preview.playVoidgloom(RngCommands.voidgloomSample(), 1),
				preview -> preview.playRevenant(RngCommands.revenantSample(true), 1, true),
				preview -> preview.playTarantula(RngCommands.tarantulaSample("eye"), 1),
				preview -> preview.playInferno(RngCommands.infernoSample("dye"), 1),
				preview -> preview.playScatha(RngCommands.scathaSample(), 1),
				preview -> preview.playTiki(RngCommands.tikiSample(3), 1),
				preview -> preview.playCrash(RngCommands.dragonSample(dev.rngdropfx.detect.DragonLoot.Kind.PET_LEGENDARY), 4));
		for (java.util.function.Consumer<dev.rngdropfx.fx.AnimationPreview> kind : kinds) {
			context.runOnClient(client -> kind.accept(menu(client).preview()));
			context.waitTicks(30);
		}
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(5);
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hadRenderError()), "an animation frame failed to render on the title screen");
	}

	/** Part 1: drops from chat lines, the menu and the MovieMode film. */
	private static void chatMenuAndFilm(ClientGameTestContext context, TestSingleplayerContext world) {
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
		// Every item has its own number: the second drop of all is the first Foul Flesh.
		context.runOnClient(client -> {
			int next = DropStats.next(RngCommands.voidgloomSample("core"));
			check(next == 2, "the next Judgement Core would be number " + next + ", not 2");
			next = DropStats.next(RngCommands.phoenixSample());
			check(next == 1, "a Phoenix that never dropped would be number " + next);
			// Taken out of the album, its finds do not count any more.
			Trophies.removeItem("foulflesh");
			check(Trophies.all().size() == 1, "the album did not lose the Foul Flesh");
		});
		check("DropAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no banner for a RARE drop");
		context.waitTicks(80);

		// 4. A banner with an item picture, started directly.
		context.runOnClient(client -> DropPipeline.play(new DropEvent(DropTier.CRAZY_RARE, DropCategory.SLAYER_SVEN,
				"", "Overflux Capacitor", 0xAA00AA, "+180% ✯ Magic Find", "Test")));
		// First the build-up in the tier's colour while the sound rises; the banner pops on its hit.
		context.waitTicks(7);
		context.takeScreenshot("rngdropfx-05a-banner-build-up");
		context.waitTicks(8);
		context.takeScreenshot("rngdropfx-05b-banner-pop");
		context.waitTicks(15);
		context.takeScreenshot("rngdropfx-05-banner-crazy-rare");
		context.waitTicks(100);

		// 5. A Crystal Nucleus run, as chat lines: the Plinko board, with Divan's Alloy in the middle.
		nucleusRun(world);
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

		// 6. The client command: a test drop plays, but is not counted and does not go into the album.
		int trophiesBeforeTest = context.computeOnClient(client -> Trophies.all().size());
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx test very_rare garden"));
		context.waitTicks(15);
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "/rngfx test did not play a drop");
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 4, "/rngfx test was counted as a drop");
		check(context.computeOnClient(client -> Trophies.all().size()) == trophiesBeforeTest, "/rngfx test put a trophy in the album");
		context.waitTicks(100);
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());

		// 7a. The menu opens with a key (right shift) and from a button in the pause menu.
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "the menu key did not open the menu");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(3);
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
		context.waitTicks(5);
		context.takeScreenshot("rngdropfx-09b-pause-menu-button");
		double[] buttonPoint = context.computeOnClient(client -> {
			for (var widget : net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(client.gui.screen())) {
				if (widget.getMessage().getString().equals("RNG Drop FX")) {
					double scale = client.getWindow().getGuiScale();
					return new double[] {(widget.getX() + widget.getWidth() / 2.0) * scale, (widget.getY() + widget.getHeight() / 2.0) * scale};
				}
			}
			return null;
		});
		check(buttonPoint != null, "the pause menu has no RNG Drop FX button");
		context.getInput().setCursorPos(buttonPoint[0], buttonPoint[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "the pause menu button did not open the menu");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(3);
		check(context.computeOnClient(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen),
				"closing the menu did not go back to the pause menu");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(3);

		// 7. The menu, opened with /rngmation. First in the small default window (compact sidebar)...
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(8);
		check(context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "/rngmation did not open the menu");
		context.runOnClient(client -> menu(client).openTab("general"));
		context.waitTicks(6);
		context.takeScreenshot("rngdropfx-10-menu-compact");
		// Every tab stays reachable in a small window: the sidebar scrolls to the open one.
		context.runOnClient(client -> menu(client).openTab("profiles"));
		context.waitTicks(8);
		check(context.computeOnClient(client -> menu(client).tabVisible("profiles")), "the profiles tab is outside the small window");
		context.takeScreenshot("rngdropfx-10b-menu-compact-profiles");
		context.runOnClient(client -> menu(client).openTab("general"));
		context.waitTicks(6);
		check(context.computeOnClient(client -> menu(client).tabVisible("general")), "the general tab did not come back into view");

		// ... then like a 1280x720 window with GUI scale 2: the full layout, every tab, top and scrolled down.
		context.runOnClient(client -> client.options.guiScale().set(2));
		context.getInput().resizeWindow(1280, 720);
		context.waitTicks(6);
		for (String tab : new String[] {"general", "effects", "sounds", "cutscenes", "dragon", "dyes", "plinko", "categories", "images", "trophies", "clips",
				"profit_live", "design", "tools", "profiles"}) {
			context.runOnClient(client -> menu(client).openTab(tab));
			context.waitTicks(tab.equals("images") ? 40 : 8);
			context.takeScreenshot("rngdropfx-11-menu-" + tab);
			if (tab.equals("general") || tab.equals("design") || tab.equals("images") || tab.equals("cutscenes") || tab.equals("tools")) {
				context.getInput().setCursorPos(760, 420);
				context.getInput().scroll(-12);
				context.waitTicks(12);
				context.takeScreenshot("rngdropfx-11-menu-" + tab + "-scrolled");
			}
		}

		// No page of the menu shows a key instead of a text.
		for (String tab : RngMenuScreen.tabNames()) {
			context.runOnClient(client -> menu(client).openTab(tab));
			context.waitTicks(3);
		}
		check(context.computeOnClient(client -> RngMenuScreen.untranslated().isEmpty()),
				"the menu has no text for " + context.computeOnClient(client -> RngMenuScreen.untranslated().toString()));
		// Every page shows all of its texts and controls, from the narrowest the menu can have to the widest.
		context.runOnClient(client -> {
			String language = RngConfig.get().language;
			for (String speech : List.of("GERMAN", "ENGLISH")) {
				RngConfig.get().language = speech;
				for (int width = 222; width <= 462; width += 8) {
					List<String> cut = menu(client).tooNarrow(width);
					check(cut.isEmpty(), "in a page " + width + " wide, in " + speech + ", this does not fit: " + String.join("; ", cut));
				}
			}
			RngConfig.get().language = language;
		});
		context.runOnClient(client -> menu(client).openTab("clips"));
		context.waitTicks(8);

		// 7b. The sidebar is grouped: a click on a group's header opens the page last used in that group (the
		// clips, from the round above), the group unfolds and the others fold away.
		context.runOnClient(client -> menu(client).openTab("sounds"));
		context.waitTicks(8);
		clickCategory(context, "collection");
		context.waitTicks(4);
		context.takeScreenshot("rngdropfx-11b-menu-group-unfolding");
		context.waitTicks(10);
		check(context.computeOnClient(client -> menu(client).openTabName()).equals("CLIPS"), "the collection header did not open its last page");
		check(context.computeOnClient(client -> menu(client).tabVisible("trophies")), "the collection group did not unfold");
		check(!context.computeOnClient(client -> menu(client).tabVisible("sounds")), "the animations group did not fold away");
		clickCategory(context, "animations");
		context.waitTicks(14);
		check(context.computeOnClient(client -> menu(client).openTabName()).equals("SOUNDS"), "the animations header did not go back to its last page");
		// The listen pads play a tier's sound in the chosen style.
		context.runOnClient(client -> RngConfig.get().dropSound = "CRYSTAL");
		double[] pad = context.computeOnClient(client -> {
			int[] gui = menu(client).locateRow(Component.translatable("rngdropfx.menu.sound_pads").getString());
			double scale = client.getWindow().getGuiScale();
			// The upper row of pads: the middle of the row is the gap between the two rows.
			return gui == null ? null : new double[] {(gui[0] + 0.5) * scale, (gui[1] - 16.5) * scale};
		});
		check(pad != null, "the listen pads are not visible");
		context.getInput().setCursorPos(pad[0], pad[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(6);
		context.takeScreenshot("rngdropfx-11c-menu-sounds-listen");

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
	}

	/** The chat lines of a Crystal Nucleus run whose best loot is Divan's Alloy. */
	private static void nucleusRun(TestSingleplayerContext world) {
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
	}

	/** Part 5: the two newer Voidgloom films, their shaders, the window, and the choice in the menu. */
	private static void newFilms(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.voidgloomStyle = new RngConfig().voidgloomStyle;
			check("ANIME".equals(config.voidgloomStyle), "the anime is not the style a fresh install plays");
			config.voidgloom = true;
			// The shots are short: half speed, so that a tick is not a whole pose.
			config.durationMultiplier = 2.0F;
		});
		newFilm(context, world, "VoidgloomAnime", "90", "anime", new Object[][] {{"STARE", 14, "stare"}, {"STARE", 20, "eyes"}, {"DASH", 14, "dash"},
				{"CLASH", 9, "impact"}, {"CLASH", 14, "clash"}, {"VANISH", 10, "flash-step"}, {"VANISH", 16, "silhouette"}, {"CUT", 16, "cut"},
				{"BLAST", 16, "blast"}, {"BLACK", 8, "pause"}, {"REVEAL", 60, "reveal"}});
		context.runOnClient(client -> RngConfig.get().voidgloomStyle = "CINEMA");
		newFilm(context, world, "VoidgloomCinema", "91", "cinema", new Object[][] {{"STARE", 20, "stare"}, {"STARE", 28, "its-eyes"},
				{"STARE", 18, "your-eyes"}, {"DASH", 14, "dash"}, {"CLASH", 10, "clash"}, {"VANISH", 12, "smoke"}, {"VANISH", 14, "moon"}, {"CUT", 18, "cut"},
				{"BLAST", 18, "blast"}, {"BLACK", 8, "pause"}, {"REVEAL", 60, "reveal"}});

		// The menu offers all three, and the preview plays the chosen one.
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig config = RngConfig.get();
			config.setFullscreen(AnimationKind.VOIDGLOOM, true);
			config.filmLook = true;
			config.filmQuality = "HIGH";
			client.player.connection.sendCommand("rngmation");
		});
		context.waitTicks(6);
		context.runOnClient(client -> menu(client).openTab("voidgloom"));
		context.runOnClient(client -> menu(client).preview().playVoidgloom(RngCommands.voidgloomSample(), 1));
		for (int i = 0; i < 200 && !"CLASH".equals(context.computeOnClient(client -> menu(client).preview().phase())); i++) {
			context.waitTick();
		}
		context.waitTicks(24);
		context.takeScreenshot("rngdropfx-90m-menu-voidgloom");
		check(!context.computeOnClient(client -> menu(client).preview().hadError()), "a frame of the cinema film's preview failed to render");
		context.runOnClient(client -> {
			menu(client).preview().stop();
			RngConfig.get().voidgloomStyle = "ANIME";
			menu(client).preview().playVoidgloom(RngCommands.voidgloomSample(), 1);
		});
		for (int i = 0; i < 200 && !"CLASH".equals(context.computeOnClient(client -> menu(client).preview().phase())); i++) {
			context.waitTick();
		}
		context.waitTicks(24);
		context.takeScreenshot("rngdropfx-90p-menu-voidgloom-anime");
		check(!context.computeOnClient(client -> menu(client).preview().hadError()), "a frame of the anime's preview failed to render");
		context.runOnClient(client -> {
			menu(client).preview().stop();
			RngConfig.get().voidgloomStyle = "CLASSIC";
			menu(client).preview().playVoidgloom(RngCommands.voidgloomSample(), 1);
		});
		context.waitTicks(20);
		context.takeScreenshot("rngdropfx-90n-menu-voidgloom-classic");
		check(java.util.List.of("IN", "OTS").contains(context.computeOnClient(client -> menu(client).preview().phase())), "the classic film did not play when chosen");
		check(!context.computeOnClient(client -> menu(client).preview().hadError()), "a frame of the Voidgloom preview failed to render");
		context.runOnClient(client -> menu(client).preview().stop());
		context.getInput().setCursorPos(760, 420);
		context.getInput().scroll(-9);
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-90o-menu-voidgloom-style");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(3);
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.voidgloomStyle = "ANIME";
			config.durationMultiplier = 1.0F;
			config.voidgloom = false;
		});
	}

	/**
	 * Plays one of the newer Voidgloom films: with a great drop over the whole screen, then with another one in the window,
	 * at the lowest quality and without the shaders.
	 *
	 * @param shots part, ticks to wait, name of the picture
	 */
	private static void newFilm(ClientGameTestContext context, TestSingleplayerContext world, String kind, String number, String name, Object[][] shots) {
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig config = RngConfig.get();
			config.setFullscreen(AnimationKind.VOIDGLOOM, true);
			config.filmLook = true;
			config.filmQuality = "HIGH";
		});
		world.getServer().runCommand("tellraw @a {\"text\":\"CRAZY RARE DROP!  \",\"color\":\"light_purple\",\"bold\":true,"
				+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Judgement Core\",\"color\":\"gold\",\"bold\":false},"
				+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false},{\"text\":\"(+245% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(kind.equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "Judgement Core did not play the film " + kind);
		String[] film = {"IN", "STARE", "DASH", "CLASH", "VANISH", "CUT", "BLAST", "BLACK", "REVEAL", "OUTRO"};
		for (int i = 0; i < shots.length; i++) {
			waitForShot(context, film, (String) shots[i][0]);
			context.waitTicks((Integer) shots[i][1]);
			Path shot = context.takeScreenshot("rngdropfx-" + number + (char) ('a' + i) + "-" + name + "-" + shots[i][2]);
			if ("BLACK".equals(shots[i][0])) {
				checkBlack(shot);
			} else {
				checkNotBlack(shot);
			}
		}
		check(context.computeOnClient(client -> FilmStage.isWorking()), "the stage failed in the film " + kind + " and switched itself off");

		// Another drop, without the light of the great ones.
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig config = RngConfig.get();
			config.setFullscreen(AnimationKind.VOIDGLOOM, false);
			config.filmQuality = "LOW";
			client.player.connection.sendCommand("rngfx voidgloom small");
		});
		context.waitTicks(3);
		waitForShot(context, new String[] {"IN", "STARE", "DASH", "CLASH", "VANISH", "CUT", "BLAST", "BLACK", "REVEAL", "OUTRO"}, "CUT");
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-" + number + "k-" + name + "-window-low");
		context.runOnClient(client -> RngConfig.get().filmLook = false);
		waitForPhase(context, "REVEAL");
		context.waitTicks(60);
		context.takeScreenshot("rngdropfx-" + number + "l-" + name + "-window-plain");
		check(context.computeOnClient(client -> FilmStage.isWorking()), "the stage failed at low quality in the film " + kind);
	}

	/** The parts of the Tarantula film. */
	private static final String[] TARANTULA = {"COCOON", "TEAR", "REVEAL", "OUTRO"};

	/**
	 * Part 5: the Tarantula film from the chat line to the drop, then the same film shot beforehand for computers that cannot
	 * film it, the window, the menu and the switches.
	 */
	private static void tarantula(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig fresh = new RngConfig();
			check(fresh.tarantula && fresh.isFullscreen(AnimationKind.TARANTULA), "a fresh install does not play the Tarantula film over the whole screen");
			RngConfig config = RngConfig.get();
			config.tarantula = true;
			config.setFullscreen(AnimationKind.TARANTULA, true);
			config.filmLook = true;
			config.filmQuality = "HIGH";
			config.durationMultiplier = 1.0F;
		});
		world.getServer().runCommand(slayerLine("RARE DROP!", "blue", "Toxic Arrow Poison", "green"));
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(!"TarantulaAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "a common drop played the Tarantula film");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.waitTicks(10);

		// The cave is dark on purpose, but there is always something to see.
		Object[][] shots = {{"COCOON", 14, "cocoon", 10}, {"TEAR", 8, "tear", 20}, {"TEAR", 14, "torn", 20}, {"REVEAL", 4, "burst", 20},
				{"REVEAL", 40, "reveal", 20}, {"OUTRO", 6, "outro", 5}};
		Path[] filmed = new Path[shots.length];
		world.getServer().runCommand(slayerLine("CRAZY RARE DROP!", "light_purple", "Digested Mosquito", "gold"));
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("TarantulaAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "Digested Mosquito did not play the Tarantula film");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat was not hidden for the Tarantula film");
		for (int i = 0; i < shots.length; i++) {
			waitForShot(context, TARANTULA, (String) shots[i][0]);
			context.waitTicks((Integer) shots[i][1]);
			// The film stands still for the picture, as the reel does below: the silk flies far within one tick.
			clockStopped = true;
			context.waitTick();
			filmed[i] = context.takeScreenshot("rngdropfx-103" + (char) ('a' + i) + "-tarantula-" + shots[i][2]);
			clockStopped = false;
			checkNotBlack(filmed[i], (Integer) shots[i][3]);
			checkNotGreen(filmed[i]);
		}
		waitForNothing(context, "the Tarantula film did not end");
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat stayed hidden after the Tarantula film");
		check(context.computeOnClient(client -> FilmStage.isWorking()), "the stage failed in the Tarantula film and switched itself off");

		// Without the film look the same film plays that was shot beforehand: the same pictures at the same moments.
		context.runOnClient(client -> {
			RngConfig.get().filmLook = false;
			client.player.connection.sendCommand("rngmation tarantula mosquito");
		});
		context.waitTicks(3);
		for (int i = 0; i < shots.length; i++) {
			waitForShot(context, TARANTULA, (String) shots[i][0]);
			context.waitTicks((Integer) shots[i][1]);
			// Without the shaders this test runs faster than any clock, and the pictures of the reel come one after the other.
			clockStopped = true;
			for (int tries = 0; tries < 400 && context.computeOnClient(client -> FilmStage.reelIsLate()); tries++) {
				context.waitTick();
				pause(10);
			}
			check(!context.computeOnClient(client -> FilmStage.reelIsLate()), "the reel never showed the picture of " + shots[i][2]);
			Path reel = context.takeScreenshot("rngdropfx-104" + (char) ('a' + i) + "-tarantula-reel-" + shots[i][2]);
			clockStopped = false;
			checkSameScene(filmed[i], reel);
		}
		waitForNothing(context, "the Tarantula film shot beforehand did not end");

		// In the window, and ended by the skip key: it fades out where it is.
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.filmLook = true;
			config.filmQuality = "LOW";
			config.setFullscreen(AnimationKind.TARANTULA, false);
			client.player.connection.sendCommand("rngfx tarantula eye");
		});
		context.waitTicks(3);
		waitForShot(context, TARANTULA, "TEAR");
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-105a-tarantula-window");
		context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
		context.waitTicks(14);
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the skip key did not end the Tarantula film");

		// Its page in the menu with the preview.
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.filmQuality = "HIGH";
			config.setFullscreen(AnimationKind.TARANTULA, true);
			client.player.connection.sendCommand("rngmation");
		});
		context.waitTicks(6);
		context.runOnClient(client -> {
			menu(client).openTab("tarantula");
			menu(client).preview().playTarantula(RngCommands.tarantulaSample("swatter"), 3);
		});
		for (int i = 0; i < 300 && !"TEAR".equals(context.computeOnClient(client -> menu(client).preview().phase())); i++) {
			context.waitTick();
		}
		context.waitTicks(16);
		context.takeScreenshot("rngdropfx-105b-menu-tarantula");
		check(!context.computeOnClient(client -> menu(client).preview().hadError()), "a frame of the Tarantula film's preview failed to render");
		context.runOnClient(client -> menu(client).preview().stop());
		context.getInput().setCursorPos(760, 420);
		context.getInput().scroll(-9);
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-105c-menu-tarantula-switches");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(3);

		// Switched off, the drop gets what every other drop gets.
		context.runOnClient(client -> RngConfig.get().tarantula = false);
		world.getServer().runCommand(slayerLine("CRAZY RARE DROP!", "light_purple", "Vial of Venom", "dark_purple"));
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(!List.of("", "TarantulaAnimation").contains(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
				"with the Tarantula film switched off a drop played it, or nothing at all");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.waitTicks(10);
	}

	/** The parts of the Inferno film with all three dice; the other throws leave some of them out. */
	private static final String[] INFERNO = {"STRIKE", "ROLL", "EDGE", "ASK", "AGAIN", "TIP", "THIRD", "SUM", "REVEAL", "OUTRO"};

	/**
	 * Part 7 as well: the Inferno film from the chat line to the drop, with one die, two and three, the last without the shaders, the window, the
	 * menu and the switches.
	 */
	private static void inferno(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig fresh = new RngConfig();
			check(fresh.inferno && fresh.isFullscreen(AnimationKind.INFERNO), "a fresh install does not play the Inferno film over the whole screen");
			RngConfig config = RngConfig.get();
			config.inferno = true;
			config.dyeAnimation = true;
			config.setFullscreen(AnimationKind.INFERNO, true);
			config.filmLook = true;
			config.filmQuality = "HIGH";
			config.infernoFrom = "CRAZY_RARE";
		});
		world.getServer().runCommand(slayerLine("RARE DROP!", "blue", "Kelvin Inverter", "blue"));
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(!"InfernoAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "a drop below the chosen rarity played the Inferno film");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().infernoFrom = new RngConfig().infernoFrom;
		});
		context.waitTicks(10);

		// One die, a six alone, two dice, and the three of a dye, which belongs to this film although it is a dye. The last one without the shaders.
		Object[][] low = {{"STRIKE", 13, "falls", 20}, {"ROLL", 4, "strikes", 25}, {"EDGE", 12, "edge", 30}, {"SUM", 5, "number", 30}, {"REVEAL", 5, "burst", 30}, {"REVEAL", 32, "reveal", 25}, {"OUTRO", 4, "outro", 5}};
		Object[][] six = {{"ASK", 14, "ask", 30}, {"SUM", 4, "number", 30}, {"REVEAL", 32, "reveal", 25}};
		Object[][] two = {{"ROLL", 16, "rolls", 25}, {"ASK", 12, "ask", 30}, {"AGAIN", 4, "second", 20}, {"AGAIN", 16, "strikes", 25}, {"TIP", 12, "tip", 30}, {"SUM", 6, "sum", 30}, {"REVEAL", 38, "reveal", 25}};
		Object[][] devil = {{"EDGE", 12, "edge", 30}, {"ASK", 11, "seventh", 30}, {"TIP", 12, "tip", 30}, {"THIRD", 12, "third", 30}, {"SUM", 10, "devil", 30}, {"REVEAL", 5, "burst", 30}, {"REVEAL", 38, "reveal", 25}, {"OUTRO", 4, "outro", 5}};
		Object[][][] shots = {low, six, two, devil};
		String[] names = {"Kelvin Inverter", "Smoldering VI", "Subzero Inverter", "Flame Dye"};
		String[] lines = {slayerLine("RARE DROP!", "blue", names[0], "blue"), slayerLine("CRAZY RARE DROP!", "light_purple", names[1], "blue"), slayerLine("CRAZY RARE DROP!", "light_purple", names[2], "gold"),
				slayerLine("RNGESUS INCARNATE DROP!", "red", names[3], "gold")};
		for (int film = 0; film < lines.length; film++) {
			boolean look = film < 3;
			String number = "106" + (char) ('a' + film);
			context.runOnClient(client -> RngConfig.get().filmLook = look);
			world.getServer().runCommand(lines[film]);
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(3);
			check("InfernoAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), names[film] + " did not play the Inferno film");
			check(context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat was not hidden for the Inferno film");
			for (int i = 0; i < shots[film].length; i++) {
				Object[] shot = shots[film][i];
				waitForShot(context, INFERNO, (String) shot[0]);
				check(shot[0].equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "the film of " + names[film] + " has no " + shot[0]);
				context.waitTicks((Integer) shot[1]);
				clockStopped = true;
				context.waitTick();
				Path picture = context.takeScreenshot("rngdropfx-" + number + i + "-inferno-" + shot[2]);
				clockStopped = false;
				checkNotBlack(picture, (Integer) shot[3]);
				checkNotGreen(picture);
			}
			// Behind a film that covers everything the world is left out; it is there again as soon as the film melts away.
			int left = context.computeOnClient(client -> WorldBehind.leftOut());
			check(left > 20, "the world was drawn behind the whole Inferno film");
			waitForNothing(context, "the Inferno film did not end");
			int after = context.computeOnClient(client -> WorldBehind.leftOut());
			context.waitTicks(5);
			check(after == context.computeOnClient(client -> WorldBehind.leftOut()), "the world is still left out after the Inferno film");
			checkNotBlack(context.takeScreenshot("rngdropfx-" + number + "9-inferno-over"), 60);
			check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat stayed hidden after the Inferno film");
		}
		check(context.computeOnClient(client -> FilmStage.isWorking()), "the stage failed in the Inferno film and switched itself off");

		// In the window, and ended by the skip key: it fades out where it is.
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.filmLook = true;
			config.setFullscreen(AnimationKind.INFERNO, false);
			client.player.connection.sendCommand("rngfx inferno dye");
		});
		context.waitTicks(3);
		waitForShot(context, INFERNO, "EDGE");
		context.waitTicks(8);
		int window = context.computeOnClient(client -> WorldBehind.leftOut());
		context.takeScreenshot("rngdropfx-108a-inferno-window");
		check(window == context.computeOnClient(client -> WorldBehind.leftOut()), "the world around the window of the Inferno film was left out");
		context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
		context.waitTicks(14);
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the skip key did not end the Inferno film");

		// Its page in the menu with the preview.
		context.runOnClient(client -> {
			RngConfig.get().setFullscreen(AnimationKind.INFERNO, true);
			client.player.connection.sendCommand("rngmation");
		});
		context.waitTicks(6);
		context.runOnClient(client -> {
			menu(client).openTab("inferno");
			menu(client).preview().playInferno(RngCommands.infernoSample("dice"), 3);
		});
		for (int i = 0; i < 300 && !"EDGE".equals(context.computeOnClient(client -> menu(client).preview().phase())); i++) {
			context.waitTick();
		}
		context.waitTicks(8);
		context.takeScreenshot("rngdropfx-108b-menu-inferno");
		check(!context.computeOnClient(client -> menu(client).preview().hadError()), "a frame of the Inferno film's preview failed to render");
		context.runOnClient(client -> menu(client).preview().stop());
		context.getInput().setCursorPos(760, 420);
		context.getInput().scroll(-9);
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-108c-menu-inferno-switches");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(3);

		// With its switch off, the Flame Dye gets what every dye gets; with the film off, a drop gets what every drop gets.
		for (boolean film : new boolean[] {true, false}) {
			context.runOnClient(client -> {
				RngConfig config = RngConfig.get();
				config.inferno = film;
				config.setSceneDrop(AnimationKind.INFERNO, "flame dye", false);
			});
			world.getServer().runCommand(film ? slayerLine("RNGESUS INCARNATE DROP!", "red", "Flame Dye", "gold") : slayerLine("CRAZY RARE DROP!", "light_purple", "High Class Archfiend Dice", "gold"));
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(3);
			String played = context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind());
			check(film ? "DyeAnimation".equals(played) : !List.of("", "InfernoAnimation").contains(played), "switched off in the menu, the Inferno film left the drop with: " + played);
			context.runOnClient(client -> AnimationManager.INSTANCE.clear());
			context.waitTicks(10);
		}
	}

	/** The line of a slayer drop as Hypixel writes it. */
	private static String slayerLine(String headline, String color, String item, String itemColor) {
		return "tellraw @a {\"text\":\"" + headline + "  \",\"color\":\"" + color + "\",\"bold\":true,"
				+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"" + item + "\",\"color\":\"" + itemColor + "\",\"bold\":false},"
				+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false},{\"text\":\"(+263% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}";
	}

	private static void waitForNothing(ClientGameTestContext context, String message) {
		for (int i = 0; i < 200 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
			context.waitTicks(2);
		}
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), message);
	}

	private static void pause(long milliseconds) {
		try {
			Thread.sleep(milliseconds);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/**
	 * Two pictures of the same moment, made in two ways: seen from far away they are one. Only the player looks different in
	 * them, and never fills half of the picture. So the half that fits best counts: two pictures of one moment are at most 2
	 * apart there, those of two moments at least 6.
	 */
	private static void checkSameScene(Path one, Path other) {
		int across = 16;
		int down = 9;
		double[] a = seenFromAfar(one, across, down);
		double[] b = seenFromAfar(other, across, down);
		double[] apart = new double[across * down];
		for (int i = 0; i < a.length; i++) {
			apart[i / 3] += Math.abs(a[i] - b[i]) / 3.0;
		}
		Arrays.sort(apart);
		double half = apart[apart.length / 2];
		check(half < 4.0, other.getFileName() + " shows something else than " + one.getFileName() + ": " + half + " apart");
	}

	private static double[] seenFromAfar(Path screenshot, int across, int down) {
		double[] sums = new double[across * down * 3];
		int[] counts = new int[across * down];
		try (InputStream in = Files.newInputStream(screenshot); NativeImage image = NativeImage.read(in)) {
			for (int y = 0; y < image.getHeight(); y += 2) {
				for (int x = 0; x < image.getWidth(); x += 2) {
					int at = y * down / image.getHeight() * across + x * across / image.getWidth();
					int color = image.getPixel(x, y);
					for (int k = 0; k < 3; k++) {
						sums[at * 3 + k] += color >> 16 - 8 * k & 255;
					}
					counts[at]++;
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		for (int i = 0; i < sums.length; i++) {
			sums[i] /= counts[i / 3];
		}
		return sums;
	}

	/** Puts a piece of dragon loot with an id of its own into a slot, as picking it up does; no name empties the slot. */
	private static void giveDragonLoot(ClientGameTestContext context, int slot, String name, String id) {
		context.runOnClient(client -> {
			var server = client.getSingleplayerServer();
			java.util.UUID player = client.player.getUUID();
			server.execute(() -> {
				net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack.EMPTY;
				if (!name.isEmpty()) {
					net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
					tag.putString("id", name.toUpperCase(java.util.Locale.ROOT).replace(' ', '_'));
					tag.putString("uuid", id);
					stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_CHESTPLATE);
					stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
					stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
							net.minecraft.network.chat.Component.literal(name).withStyle(net.minecraft.ChatFormatting.GOLD));
				}
				server.getPlayerList().getPlayer(player).getInventory().setItem(slot, stack);
			});
		});
	}

	/** Part 2: the Dragon Crash, scenes per area, the preview and the Phoenix. */
	private static void crashPhoenixAndPreview(ClientGameTestContext context, TestSingleplayerContext world) {
		// 12. Dragon Crash: a Legendary Ender Dragon pet climbs to 100x. Loot of the same fight joins the round.
		// Without an own Summoning Eye the drop is counted, but nothing plays.
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			SummoningEyes.INSTANCE.reset();
		});
		int noEyeBefore = context.computeOnClient(client -> DropStats.sessionTotal());
		world.getServer().runCommand(DRAGON_PET_DROP);
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "a dragon drop without an own Summoning Eye played an animation");
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == noEyeBefore + 1, "a dragon drop without an own Summoning Eye was not counted");
		context.runOnClient(client -> RngConfig.get().dragonNeedsEye = false);
		context.waitTicks(10); // the same line again within 0.4 s counts as a Hypixel duplicate
		world.getServer().runCommand(DRAGON_PET_DROP);
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("BETTING".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "with the eye rule off the Crash did not start at the betting");
		// As Hypixel told it until 2022: whoever picks the loot up is named to everyone. Only your own name counts.
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		String finder = context.computeOnClient(client -> client.player.getName().getString());
		for (String name : new String[] {"Dragon_Tamer", finder}) {
			world.getServer().runCommand("tellraw @a [{\"text\":\"[VIP] " + name + " \",\"color\":\"green\"},{\"text\":\"has obtained \",\"color\":\"yellow\"},"
					+ "{\"text\":\"Superior Dragon Chestplate\",\"color\":\"gold\"},{\"text\":\"!\",\"color\":\"yellow\"}]");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(3);
			check((name.equals(finder) ? "CrashAnimation" : "").equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
					"the wrong animation after " + name + " picked up dragon loot");
		}
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().dragonNeedsEye = true;
		});

		// Three own eyes, the rest of the altar is filled by others.
		String self = context.computeOnClient(client -> client.player.getName().getString());
		String[] placers = {self, "Dragon_Tamer", self, "[MVP+] " + self, "Dragon_Tamer", "Eye_Guy", "Eye_Guy", "[VIP] Eye_Guy"};
		for (int i = 0; i < placers.length; i++) {
			String brace = i == 7 ? " Brace yourselves!" : "";
			world.getServer().runCommand("tellraw @a {\"text\":\"☬ " + placers[i] + " placed a Summoning Eye!" + brace + " (" + (i + 1) + "/8)\",\"color\":\"dark_purple\"}");
		}
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(context.computeOnClient(client -> SummoningEyes.INSTANCE.eyes(System.currentTimeMillis())) == 3, "the own Summoning Eyes were not counted as 3");
		check(context.computeOnClient(client -> SummoningEyes.INSTANCE.altarEyes()) == 8, "the full altar was not seen");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "an eye line played an animation");

		// Hypixel does not say what the dragon dropped: the Crash starts with the item that is picked up after the fight.
		int lootBefore = context.computeOnClient(client -> DropStats.sessionTotal());
		giveDragonLoot(context, 12, "Superior Dragon Leggings", "old");
		world.getServer().runCommand("tellraw @a {\"text\":\"                    SUPERIOR DRAGON DOWN!\",\"color\":\"gold\",\"bold\":true}");
		context.waitTicks(20);
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		giveDragonLoot(context, 13, "Superior Dragon Chestplate", "new");
		context.waitTicks(10);
		check("CrashAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no Dragon Crash for loot that was picked up");
		check("EYES".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "the Crash of picked up loot did not open with the Summoning Eyes");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		// The same piece in another slot is no new one.
		giveDragonLoot(context, 13, "", "");
		context.waitTicks(10);
		giveDragonLoot(context, 14, "Superior Dragon Chestplate", "new");
		context.waitTicks(10);
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the same piece in another slot played the Crash again");
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == lootBefore + 2, "the loot of the dragon was not counted once each");
		for (int slot = 12; slot <= 14; slot++) {
			giveDragonLoot(context, slot, "", "");
		}
		context.waitTicks(10);

		String[] eyesAgain = placers;
		LootBoxCheck.run(context, world);
		for (int i = 0; i < eyesAgain.length; i++) {
			world.getServer().runCommand("tellraw @a {\"text\":\"☬ " + eyesAgain[i] + " placed a Summoning Eye! (" + (i + 1) + "/8)\",\"color\":\"dark_purple\"}");
		}
		world.getConnection().waitForClientboundPackets();

		int crashBefore = context.computeOnClient(client -> DropStats.sessionTotal());
		context.waitTicks(10);
		world.getServer().runCommand(DRAGON_PET_DROP);
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("CrashAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no Dragon Crash for the Ender Dragon pet");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentCrashTarget()) == 100.0F, "the Legendary Ender Dragon does not crash at 100x");
		check("EYES".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "the Crash did not open with the Summoning Eyes");
		context.waitTicks(36);
		context.takeScreenshot("rngdropfx-23a-crash-eyes");
		waitForPhase(context, "BETTING");
		context.waitTicks(20);
		context.takeScreenshot("rngdropfx-23-crash-betting");
		waitForPhase(context, "FLIGHT");
		context.waitTicks(90);
		context.takeScreenshot("rngdropfx-24-crash-flight");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat was not hidden during the Crash");
		world.getServer().runCommand("tellraw @a [{\"text\":\"CRAZY RARE DROP! \",\"color\":\"light_purple\",\"bold\":true},"
				+ "{\"text\":\"(Dragon Claw)\",\"color\":\"dark_purple\",\"bold\":false}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == crashBefore + 2, "the Dragon Claw was not counted");
		check("CrashAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "the Dragon Claw broke the running Crash");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentCrashTarget()) == 100.0F, "the Dragon Claw lowered the crash point");
		context.waitTicks(120);
		context.takeScreenshot("rngdropfx-25-crash-high");
		waitForPhase(context, "CRASH");
		context.waitTicks(4);
		context.takeScreenshot("rngdropfx-26-crash-crashed");
		waitForPhase(context, "REVEAL");
		context.waitTicks(24);
		context.takeScreenshot("rngdropfx-27-crash-reveal");
		for (int i = 0; i < 200 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
			context.waitTicks(2);
		}
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the Crash did not end, or the Dragon Claw played on its own");
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat stayed hidden after the Crash");

		// 13. Power VII crashes at 75x; the skip key jumps to the crash, then to the end.
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation crash power_vii 2"));
		waitForPhase(context, "FLIGHT");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentCrashTarget()) == 75.0F, "Power VII does not crash at 75x");
		context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
		context.waitTicks(3);
		check("CRASH".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "the skip key did not crash the line");
		waitForPhase(context, "REVEAL");
		context.waitTicks(16);
		context.takeScreenshot("rngdropfx-28-crash-reveal-power");
		context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
		context.waitTicks(3);
		check("OUTRO".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "the skip key did not end the reveal");
		for (int i = 0; i < 40 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
			context.waitTicks(2);
		}
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the skipped Crash did not end");

		// 14. Per area: Anti Downtime shows only the banner, a lower tier in one area plays a cutscene there.
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.setCutsceneArea(DropCategory.END, RngConfig.AREA_ANTI_DOWNTIME);
			config.setCutsceneArea(DropCategory.DUNGEONS, RngConfig.AREA_ANTI_DOWNTIME);
			config.setCutsceneArea(DropCategory.FISHING, "RARE");
			client.player.connection.sendCommand("rngmation crash pet_legendary");
		});
		context.waitTicks(3);
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).equals("CrashAnimation"), "the test command must play a Crash in any case");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		world.getServer().runCommand(DRAGON_PET_DROP);
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("DropAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "Anti Downtime in The End still played more than the banner");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx test rngesus_incarnate dungeons"));
		context.waitTicks(3);
		check("DropAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "Anti Downtime in Dungeons still played a cutscene");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx test rare fishing"));
		context.waitTicks(3);
		check("Cutscene".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "a RARE fishing drop did not play the cutscene set for Fishing");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().cutsceneAreas.clear();
		});

		// 15. The preview in the menu: plays inside the page, leaves the game alone.
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(6);
		context.runOnClient(client -> menu(client).openTab("cutscenes"));
		context.waitTicks(8);
		context.takeScreenshot("rngdropfx-29-preview-idle");
		context.runOnClient(client -> menu(client).preview().playCrash(RngCommands.dragonSample(DragonLoot.Kind.PET_LEGENDARY), 1));
		context.waitTicks(150);
		check(context.computeOnClient(client -> menu(client).preview().isPlaying()), "the preview does not play");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the preview played on the HUD");
		context.takeScreenshot("rngdropfx-30-preview-crash");
		context.runOnClient(client -> {
			RngConfig.get().movieIntro = true;
			menu(client).preview().playMovie(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS), 2);
		});
		for (int i = 0; i < 200 && !"TITLE".equals(context.computeOnClient(client -> menu(client).preview().phase())); i++) {
			context.waitTick();
		}
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-31-preview-movie");
		check(!context.computeOnClient(client -> MovieHud.isHidden()), "the movie preview hid the HUD");
		check(!context.computeOnClient(client -> MovieCamera.isActive()), "the movie preview moved the camera");
		context.runOnClient(client -> menu(client).preview().playCutscene(RngCommands.sample(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_VOIDGLOOM), 3));
		context.waitTicks(50);
		context.takeScreenshot("rngdropfx-32-preview-cutscene");
		context.runOnClient(client -> menu(client).preview().stop());
		context.getInput().setCursorPos(760, 420);
		context.getInput().scroll(-60);
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-32b-menu-phoenix");
		context.getInput().typeChars("summoning");
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-32c-menu-eye-rule");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(3);
		check(context.computeOnClient(client -> menu(client).searchText().isEmpty()), "escape did not clear the eye search");
		check(context.computeOnClient(client -> client.options.getCameraType() == CameraType.FIRST_PERSON), "the cutscene preview changed the camera view");
		check(!context.computeOnClient(client -> menu(client).preview().hadError()), "a preview frame failed to render");
		context.runOnClient(client -> menu(client).openTab("categories"));
		context.waitTicks(6);
		context.getInput().setCursorPos(760, 420);
		context.getInput().scroll(-30);
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-33-menu-area-cutscenes");

		// 16. Fullscreen and hide chat per animation: real clicks on the two switches of the Dragon Crash row.
		context.runOnClient(client -> menu(client).openTab("general"));
		context.waitTicks(4);
		context.getInput().typeChars("fullscreen");
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-34-menu-animation-switches");
		String crashRow = context.computeOnClient(client -> Component.translatable(AnimationKind.CRASH.translationKey()).getString());
		clickSwitch(context, crashRow, 0);
		check(context.computeOnClient(client -> RngConfig.get().isFullscreen(AnimationKind.CRASH)), "the fullscreen switch did not turn on");
		check(context.computeOnClient(client -> RngConfig.get().hidesChat(AnimationKind.CRASH)), "the fullscreen switch changed hide chat");
		clickSwitch(context, crashRow, 1);
		check(!context.computeOnClient(client -> RngConfig.get().hidesChat(AnimationKind.CRASH)), "the hide chat switch did not turn off");
		context.takeScreenshot("rngdropfx-35-menu-animation-switches-clicked");
		clickSwitch(context, crashRow, 1);
		clickSwitch(context, crashRow, 0);
		check(!context.computeOnClient(client -> RngConfig.get().isFullscreen(AnimationKind.CRASH)), "the fullscreen switch did not turn off again");
		check(context.computeOnClient(client -> RngConfig.get().hidesChat(AnimationKind.CRASH)), "the hide chat switch did not turn on again");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(2);
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(3);

		languageAndAreas(context);

		// 17. The Phoenix pet: another player's find plays nothing, your own blacks out the screen for the flight.
		int phoenixBefore = context.computeOnClient(client -> DropStats.sessionTotal());
		world.getServer().runCommand(phoenixLine("Eye_Guy"));
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "another player's Phoenix played the animation");
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == phoenixBefore, "another player's Phoenix was counted");
		context.waitTicks(10);
		world.getServer().runCommand(phoenixLine(self));
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("PhoenixAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "your Phoenix did not play the Phoenix animation");
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == phoenixBefore + 1, "your Phoenix was not counted");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat was not hidden for the Phoenix");
		waitForPhase(context, "FLIGHT");
		context.waitTicks(28);
		checkNotBlack(context.takeScreenshot("rngdropfx-36-phoenix-flight"));
		context.waitTicks(22);
		checkNotBlack(context.takeScreenshot("rngdropfx-37-phoenix-flight-2"));
		waitForPhase(context, "IGNITE");
		context.waitTicks(8);
		checkNotBlack(context.takeScreenshot("rngdropfx-38-phoenix-ignite"));
		waitForPhase(context, "REVEAL");
		context.waitTicks(30);
		checkNotBlack(context.takeScreenshot("rngdropfx-39-phoenix-reveal"));
		for (int i = 0; i < 200 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
			context.waitTicks(2);
		}
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the Phoenix animation did not end");
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat stayed hidden after the Phoenix");
		// The pet drop line itself also plays the Phoenix.
		world.getServer().runCommand("tellraw @a [{\"text\":\"PET DROP! \",\"color\":\"gold\",\"bold\":true},"
				+ "{\"text\":\"Phoenix\",\"color\":\"red\",\"bold\":false}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("PhoenixAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "PET DROP! Phoenix did not play the Phoenix animation");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		// Without fullscreen the world stays faintly visible behind the phoenix.
		context.runOnClient(client -> {
			RngConfig.get().setFullscreen(AnimationKind.PHOENIX, false);
			client.player.connection.sendCommand("rngmation phoenix");
		});
		waitForPhase(context, "FLIGHT");
		context.waitTicks(34);
		checkNotBlack(context.takeScreenshot("rngdropfx-40-phoenix-windowed"));
		context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
		context.waitTicks(3);
		check("OUTRO".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "the skip key did not end the Phoenix");
		for (int i = 0; i < 40 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
			context.waitTicks(2);
		}
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the skipped Phoenix did not end");
		singularity(context, world, self);

		// 18. Fullscreen: the Crash, the banner and the cutscene on their own dark stage.
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.setFullscreen(AnimationKind.PHOENIX, true);
			config.setFullscreen(AnimationKind.CRASH, true);
			client.player.connection.sendCommand("rngmation crash power_vii 2");
		});
		waitForPhase(context, "FLIGHT");
		context.waitTicks(70);
		context.takeScreenshot("rngdropfx-41-crash-fullscreen");
		context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
		context.waitTicks(6);
		context.takeScreenshot("rngdropfx-42-crash-fullscreen-crashed");
		waitForPhase(context, "REVEAL");
		context.waitTicks(20);
		context.takeScreenshot("rngdropfx-43-crash-fullscreen-reveal");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig config = RngConfig.get();
			config.setFullscreen(AnimationKind.CRASH, false);
			config.setFullscreen(AnimationKind.BANNER, true);
			client.player.connection.sendCommand("rngfx test crazy_rare garden");
		});
		context.waitTicks(24);
		check("DropAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no banner for the fullscreen test");
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the banner hid the chat although its switch is off");
		context.takeScreenshot("rngdropfx-44-banner-fullscreen");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig config = RngConfig.get();
			config.setFullscreen(AnimationKind.BANNER, false);
			config.setFullscreen(AnimationKind.CUTSCENE, true);
			client.player.connection.sendCommand("rngfx test pray_rngesus dungeons");
		});
		context.waitTicks(40);
		check("Cutscene".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no cutscene for the fullscreen test");
		context.takeScreenshot("rngdropfx-45-cutscene-fullscreen");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().setFullscreen(AnimationKind.CUTSCENE, false);
		});
	}

	/** Part 3: the slot machine and the films of the bosses. */
	private static void areaScenes(ClientGameTestContext context, TestSingleplayerContext world) {
		String self = context.computeOnClient(client -> client.player.getName().getString());
		// 19. Area scenes, from real chat lines: dungeon loot spins the slot machine, a Voidgloom drop kills the boss,
		// Revenant drops meet the guillotine (head off for a great drop, green sauce for a small one).
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.slots = true;
			config.voidgloom = true;
			config.revenant = true;
			config.movieMode = false;
		});
		int scenesBefore = context.computeOnClient(client -> DropStats.sessionTotal());
		world.getServer().runCommand("tellraw @a [{\"text\":\"RARE REWARD! \",\"color\":\"gold\",\"bold\":true},"
				+ "{\"text\":\"" + self + " found a \",\"color\":\"aqua\",\"bold\":false},"
				+ "{\"text\":\"Necron's Handle\",\"color\":\"dark_purple\",\"bold\":false},"
				+ "{\"text\":\" in their Bedrock Chest!\",\"color\":\"aqua\",\"bold\":false}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == scenesBefore + 1, "the dungeon reward was not counted");
		check("SlotMachineAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
				"Necron's Handle did not spin the slot machine");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat was not hidden for the slots");
		waitForPhase(context, "SPIN");
		context.waitTicks(16);
		context.takeScreenshot("rngdropfx-46-slots-spin");
		context.waitTicks(20);
		context.takeScreenshot("rngdropfx-47-slots-two-stopped");
		waitForPhase(context, "WIN");
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-48-slots-win");
		waitForPhase(context, "REVEAL");
		context.waitTicks(30);
		context.takeScreenshot("rngdropfx-49-slots-reveal");
		for (int i = 0; i < 200 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
			context.waitTicks(2);
		}
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the slot machine did not end");

		// The film's shots are short; under software rendering a tick can take longer than a shot, so
		// the film runs at a third of its speed here. This is the classic one; the anime has a test of its own.
		context.runOnClient(client -> {
			RngConfig.get().durationMultiplier = 3.0F;
			RngConfig.get().voidgloomStyle = "CLASSIC";
		});
		world.getServer().runCommand("tellraw @a {\"text\":\"CRAZY RARE DROP!  \",\"color\":\"light_purple\",\"bold\":true,"
				+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Judgement Core\",\"color\":\"gold\",\"bold\":false},"
				+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false},{\"text\":\"(+245% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("VoidgloomAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
				"Judgement Core did not play the Voidgloom film");
		// The film's shots are short and a screenshot can take longer than one: wait for a shot or any after it.
		String[] film = {"IN", "OTS", "SPRINT", "HITS", "TELEPORT", "KILL", "EXPLODE", "BLACK", "REVEAL", "OUTRO"};
		waitForShot(context, film, "OTS");
		context.waitTicks(16);
		context.takeScreenshot("rngdropfx-50-voidgloom-over-the-shoulder");
		waitForShot(context, film, "SPRINT");
		context.waitTicks(4);
		context.takeScreenshot("rngdropfx-51-voidgloom-sprint");
		waitForShot(context, film, "HITS");
		context.waitTicks(9);
		context.takeScreenshot("rngdropfx-52-voidgloom-ferocity");
		waitForShot(context, film, "TELEPORT");
		context.waitTicks(4);
		context.takeScreenshot("rngdropfx-53-voidgloom-teleport");
		waitForShot(context, film, "KILL");
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-54-voidgloom-kill");
		waitForShot(context, film, "EXPLODE");
		context.waitTicks(4);
		context.takeScreenshot("rngdropfx-54b-voidgloom-explode");
		waitForPhase(context, "BLACK");
		context.waitTicks(2);
		checkBlack(context.takeScreenshot("rngdropfx-54b2-voidgloom-pause"));
		waitForShot(context, film, "REVEAL");
		// The light has not become the drop yet: the island must be there already.
		checkNotBlack(context.takeScreenshot("rngdropfx-54c-voidgloom-light"));
		context.waitTicks(36);
		context.takeScreenshot("rngdropfx-55-voidgloom-great-reveal");
		check(context.computeOnClient(client -> FilmStage.isWorking()), "the film stage failed and switched itself off");
		// The frame rate governor saw the slow frames and would leave costly parts out on automatic.
		check(context.computeOnClient(client -> FilmStage.autoLevel()) > 0, "the frame rate governor did not notice the slow frames");
		// The drop's price was asked for when the drop came in. It never waits for the internet: offline it
		// is still loading or has none, online it is known. Switched off, there is none.
		ItemPrices.Lookup price = context.computeOnClient(client -> ItemPrices.lookup("Judgement Core"));
		System.out.println("RNG Drop FX test: Judgement Core price " + price);
		check(price.state() != ItemPrices.State.OFF, "prices are off although they are switched on");
		context.runOnClient(client -> RngConfig.get().showPrices = false);
		check(context.computeOnClient(client -> ItemPrices.lookup("Judgement Core").state()) == ItemPrices.State.OFF,
				"the price switch did not turn prices off");
		context.runOnClient(client -> RngConfig.get().showPrices = true);
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.waitTicks(10);

		// An ordinary Voidgloom drop: the drop jumps out of the explosion.
		world.getServer().runCommand("tellraw @a {\"text\":\"CRAZY RARE DROP!  \",\"color\":\"light_purple\",\"bold\":true,"
				+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Sinful Dice\",\"color\":\"blue\",\"bold\":false},"
				+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false}]}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("VoidgloomAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
				"Sinful Dice did not play the Voidgloom film");
		// On automatic quality the film goes on at the level the governor chose.
		context.runOnClient(client -> RngConfig.get().filmQuality = "AUTO");
		for (int i = 0; i < 400 && !"REVEAL".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())); i++) {
			context.waitTick();
		}
		context.waitTicks(30);
		context.takeScreenshot("rngdropfx-55b-voidgloom-short-reveal");
		check(context.computeOnClient(client -> FilmStage.isWorking()), "the film stage failed on automatic quality");
		context.runOnClient(client -> RngConfig.get().filmQuality = "HIGH");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().durationMultiplier = 1.0F;
		});
		context.waitTicks(10);

		// The Revenant film runs at a third of its speed under software rendering, like the other films.
		context.runOnClient(client -> RngConfig.get().durationMultiplier = 3.0F);
		String[] guillotine = {"INTRO", "DROP", "CUT", "ROLL", "SPILL", "REVEAL", "OUTRO"};
		String[] stuck = {"INTRO", "DROP", "CLANG", "OOZE", "REVEAL", "OUTRO"};
		world.getServer().runCommand("tellraw @a {\"text\":\"CRAZY RARE DROP!  \",\"color\":\"light_purple\",\"bold\":true,"
				+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Warden Heart\",\"color\":\"gold\",\"bold\":false},"
				+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false},{\"text\":\"(+312% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("RevenantAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
				"Warden Heart did not play the guillotine");
		// Nobody pulls the rope: after half a second the blade falls by itself.
		waitForShot(context, guillotine, "INTRO");
		context.waitTicks(8);
		checkNotBlack(context.takeScreenshot("rngdropfx-56-revenant-intro"));
		waitForShot(context, guillotine, "CUT");
		context.waitTicks(6);
		checkNotBlack(context.takeScreenshot("rngdropfx-57-revenant-cut"));
		waitForShot(context, guillotine, "ROLL");
		context.waitTicks(10);
		checkNotBlack(context.takeScreenshot("rngdropfx-58-revenant-roll"));
		waitForShot(context, guillotine, "SPILL");
		context.waitTicks(8);
		checkNotBlack(context.takeScreenshot("rngdropfx-59-revenant-spill"));
		setsStay(context, "revenant_wide", "revenant_up", "revenant_cut", "revenant_low");
		waitForShot(context, guillotine, "REVEAL");
		context.waitTicks(20);
		checkNotBlack(context.takeScreenshot("rngdropfx-60-revenant-reveal"));
		context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
		context.waitTicks(3);
		check("OUTRO".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase())), "the skip key did not end the guillotine");
		for (int i = 0; i < 60 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
			context.waitTicks(2);
		}

		world.getServer().runCommand("tellraw @a {\"text\":\"VERY RARE DROP!  \",\"color\":\"blue\",\"bold\":true,"
				+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Undead Catalyst\",\"color\":\"blue\",\"bold\":false},"
				+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false},{\"text\":\"(+120% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("RevenantAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
				"Undead Catalyst did not play the guillotine");
		waitForShot(context, stuck, "CLANG");
		context.waitTicks(4);
		checkNotBlack(context.takeScreenshot("rngdropfx-61-revenant-clang"));
		waitForShot(context, stuck, "OOZE");
		context.waitTicks(18);
		checkNotBlack(context.takeScreenshot("rngdropfx-62-revenant-ooze"));
		waitForShot(context, stuck, "REVEAL");
		context.waitTicks(16);
		checkNotBlack(context.takeScreenshot("rngdropfx-63-revenant-poor-reveal"));
		setsStay(context, "revenant_wide", "revenant_up", "revenant_cut", "revenant_low");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().durationMultiplier = 1.0F;
		});
		context.waitTicks(10);

		// Per-drop switches: the Revenant section lists its drops with pictures, and a drop switched off
		// there gets the banner instead of the guillotine.
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(8);
		context.runOnClient(client -> menu(client).openTab("cutscenes"));
		context.waitTicks(4);
		context.getInput().typeChars("warden");
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-63b-menu-scene-drops");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(2);
		context.runOnClient(client -> {
			client.gui.screen().onClose();
			RngConfig.get().setSceneDrop(AnimationKind.REVENANT, "warden heart", false);
		});
		context.waitTicks(3);
		world.getServer().runCommand("tellraw @a {\"text\":\"CRAZY RARE DROP!  \",\"color\":\"light_purple\",\"bold\":true,"
				+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Warden Heart\",\"color\":\"gold\",\"bold\":false},"
				+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false}]}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		String kind = context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind());
		check(!"RevenantAnimation".equals(kind), "a switched-off drop still played the guillotine");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().sceneDrops.clear();
		});
		context.waitTicks(10);

		scathaKills(context, world);

		// The Scatha pet, from the real chat line (white: the Common pet, the only one the Scatha drops), is sniped part by part
		// and ends in a headshot. Like the Voidgloom film it runs at a third of its speed under software rendering.
		context.runOnClient(client -> RngConfig.get().durationMultiplier = 3.0F);
		world.getServer().runCommand("tellraw @a {\"text\":\"PET DROP! \",\"color\":\"gold\",\"bold\":true,"
				+ "\"extra\":[{\"text\":\"Scatha\",\"color\":\"white\",\"bold\":false},"
				+ "{\"text\":\" (+284% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("ScathaAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
				"the Scatha pet did not play the sniper shot");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.hidesChat()), "the chat was not hidden for the Scatha");
		String[] sniper = {"IN", "INTRO", "SCOPE", "SHOT1", "SHOT2", "SHOT3", "SHOT4", "AIM", "BULLET", "HEADSHOT", "REVEAL", "OUTRO"};
		waitForShot(context, sniper, "INTRO");
		context.waitTicks(24);
		checkNotBlack(context.takeScreenshot("rngdropfx-69-scatha-approach"));
		waitForShot(context, sniper, "SHOT2");
		context.waitTicks(14);
		checkNotBlack(context.takeScreenshot("rngdropfx-70-scatha-shot"));
		setsStay(context, "scatha_lair", "scatha_scope", "scatha_flight", "scatha_head");
		waitForShot(context, sniper, "AIM");
		context.waitTicks(12);
		checkNotBlack(context.takeScreenshot("rngdropfx-71-scatha-aim"));
		waitForShot(context, sniper, "BULLET");
		context.waitTicks(10);
		checkNotBlack(context.takeScreenshot("rngdropfx-72-scatha-bullet"));
		waitForShot(context, sniper, "HEADSHOT");
		context.waitTicks(10);
		checkNotBlack(context.takeScreenshot("rngdropfx-72b-scatha-headshot"));
		waitForShot(context, sniper, "REVEAL");
		context.waitTicks(18);
		checkNotBlack(context.takeScreenshot("rngdropfx-73-scatha-reveal"));
		setsStay(context, "scatha_lair", "scatha_scope", "scatha_flight", "scatha_head");
		check(context.computeOnClient(client -> FilmStage.isWorking()), "the film stage failed in the Scatha scene");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			client.player.connection.sendCommand("rngfx scatha");
		});
		context.waitTicks(3);
		check("ScathaAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "/rngfx scatha did nothing");
		waitForShot(context, sniper, "SHOT4");
		context.waitTicks(14);
		checkNotBlack(context.takeScreenshot("rngdropfx-74-scatha-command-shot"));
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().durationMultiplier = 1.0F;
		});
		context.waitTicks(10);

		// A Wiki Tiki drop climbs the Tiki tower: a Tiki Mask gets three rows high and misses at the top.
		world.getServer().runCommand("tellraw @a {\"text\":\"CRAZY RARE DROP!  \",\"color\":\"light_purple\",\"bold\":true,"
				+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Tiki Mask\",\"color\":\"gold\",\"bold\":false},"
				+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false},{\"text\":\"(+212% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("TikiAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
				"the Tiki Mask did not climb the Tiki tower");
		waitForPhase(context, "ROW1");
		context.waitTicks(8);
		checkNotBlack(context.takeScreenshot("rngdropfx-76-tiki-cursor"));
		waitForPhase(context, "ROW3");
		context.waitTicks(20);
		checkNotBlack(context.takeScreenshot("rngdropfx-77-tiki-climb"));
		waitForPhase(context, "ROW4");
		context.waitTicks(21);
		checkNotBlack(context.takeScreenshot("rngdropfx-78-tiki-top-miss"));
		waitForPhase(context, "REVEAL");
		context.waitTicks(30);
		checkNotBlack(context.takeScreenshot("rngdropfx-79-tiki-reveal"));
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			client.player.connection.sendCommand("rngfx tiki dye");
		});
		context.waitTicks(3);
		check("TikiAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "/rngfx tiki dye did nothing");
		waitForPhase(context, "FINALE");
		context.waitTicks(20);
		checkNotBlack(context.takeScreenshot("rngdropfx-80-tiki-perfect"));
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.waitTicks(10);

		// Fishing up a Wiki Tiki: the catch line counts as a rare spawn and asks for the Tiki Tiki
		// song. Without a resource pack that brings it, nothing plays, and nothing may fail.
		int beforeCatch = context.computeOnClient(client -> DropStats.sessionTotal());
		world.getServer().runCommand("tellraw @a {\"text\":\"The water bubbles and froths. A massive form emerges- you have disturbed the Wiki Tiki! "
				+ "You shall pay the price.\",\"color\":\"green\"}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == beforeCatch + 1, "the Wiki Tiki catch line was not detected");
		check(!context.computeOnClient(client -> TikiSong.available(client)), "a Tiki Tiki song was found although no pack brings one");
		tikiMusic(context);
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.waitTicks(10);
		rareMob(context, world);

		// Anti Downtime still wins: dungeon loot then only shows the banner.
		context.runOnClient(client -> {
			RngConfig.get().setCutsceneArea(DropCategory.DUNGEONS, RngConfig.AREA_ANTI_DOWNTIME);
			DropPipeline.play(RngCommands.slotsSample());
		});
		context.waitTicks(3);
		check("DropAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())),
				"Anti Downtime on Dungeons still spun the slot machine");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().cutsceneAreas.clear();
		});

		// The other way round: the slayer scenes windowed over the world, the slots on a dark stage.
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.setFullscreen(AnimationKind.VOIDGLOOM, false);
			client.player.connection.sendCommand("rngfx voidgloom");
		});
		waitForShot(context, new String[] {"IN", "OTS", "SPRINT", "HITS", "TELEPORT", "KILL", "EXPLODE", "BLACK", "REVEAL", "OUTRO"}, "HITS");
		context.waitTicks(6);
		context.takeScreenshot("rngdropfx-64-voidgloom-windowed");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig config = RngConfig.get();
			config.setFullscreen(AnimationKind.VOIDGLOOM, true);
			config.setFullscreen(AnimationKind.SLOTS, true);
			client.player.connection.sendCommand("rngmation slots");
		});
		waitForPhase(context, "WIN");
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-65-slots-fullscreen");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().setFullscreen(AnimationKind.SLOTS, false);
			client.player.connection.sendCommand("rngfx revenant poor");
		});
		context.waitTicks(3);
		check("RevenantAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "/rngfx revenant poor did nothing");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());

		// The menu: the new sections and their preview.
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(6);
		context.runOnClient(client -> menu(client).openTab("cutscenes"));
		context.waitTicks(6);
		context.getInput().typeChars("revenant");
		context.waitTicks(12);
		context.takeScreenshot("rngdropfx-66-menu-revenant");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(3);
		context.runOnClient(client -> menu(client).preview().playSlots(RngCommands.slotsSample(), 4));
		for (int i = 0; i < 200 && !"WIN".equals(context.computeOnClient(client -> menu(client).preview().phase())); i++) {
			context.waitTick();
		}
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-67-preview-slots");
		context.runOnClient(client -> menu(client).preview().playRevenant(RngCommands.revenantSample(false), 5, false));
		for (int i = 0; i < 200 && !"OOZE".equals(context.computeOnClient(client -> menu(client).preview().phase())); i++) {
			context.waitTick();
		}
		context.waitTicks(20);
		context.takeScreenshot("rngdropfx-68-preview-revenant");
		context.runOnClient(client -> menu(client).preview().playScatha(RngCommands.scathaSample(), 6));
		for (int i = 0; i < 300 && !"SHOT2".equals(context.computeOnClient(client -> menu(client).preview().phase())); i++) {
			context.waitTick();
		}
		context.waitTicks(12);
		context.takeScreenshot("rngdropfx-75-preview-scatha");
		context.runOnClient(client -> menu(client).preview().playTiki(RngCommands.tikiSample(2), 7));
		for (int i = 0; i < 300 && !"ROW3".equals(context.computeOnClient(client -> menu(client).preview().phase())); i++) {
			context.waitTick();
		}
		context.waitTicks(22);
		context.takeScreenshot("rngdropfx-81-preview-tiki");
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the scene preview played on the HUD");
		check(!context.computeOnClient(client -> menu(client).preview().hadError()), "a scene preview frame failed to render");
		context.runOnClient(client -> menu(client).preview().stop());
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(2);
		context.runOnClient(client -> {
			if (client.gui.screen() != null) {
				client.gui.screen().onClose();
			}
		});
		context.waitTicks(3);
	}

	/** However long a film takes, none of its sets may be taken off the graphics card while it runs. */
	private static void setsStay(ClientGameTestContext context, String... sets) {
		for (String set : sets) {
			check(context.computeOnClient(client -> dev.rngdropfx.ui.Atlas.plate(set).ready()), "the set " + set + " is gone in the middle of its film");
		}
	}

	/** A clip that was made smaller on the graphics card has its size, stands upright and is not black. */
	private static void clipShowsTheSkyAboveTheGround(java.nio.file.Path clip) {
		try (AviReader reader = AviReader.open(clip)) {
			check(reader.width() == 852 && reader.height() == 480, "the clip from the big window is " + reader.width() + "x" + reader.height());
			var picture = dev.rngdropfx.clips.JpegCodec.decode(reader.frame(reader.frameCount() / 2));
			int sky = blue(picture, 0.06F, 0.12F);
			int ground = blue(picture, 0.56F, 0.62F);
			check(sky > 120 && sky > ground + 50, "the clip does not show the sky above the ground: " + sky + " and " + ground);
			System.out.println("RNG Drop FX test: clip from 1280x720 " + reader.width() + "x" + reader.height() + ", sky " + sky + ", ground " + ground);
		} catch (java.io.IOException e) {
			throw new AssertionError("the clip cannot be read", e);
		}
	}

	/** How blue the rows of a picture are on average, from 0 to 255. */
	private static int blue(dev.rngdropfx.clips.JpegCodec.Decoded picture, float top, float bottom) {
		long sum = 0;
		int first = (int) (picture.height() * top) * picture.width();
		int last = (int) (picture.height() * bottom) * picture.width();
		for (int i = first; i < last; i++) {
			sum += picture.abgr()[i] >> 16 & 0xFF;
		}
		return (int) (sum / (last - first));
	}

	/** Part 4: clips, tools, the HUD, and the album. */
	private static void clipsToolsAndHud(ClientGameTestContext context, TestSingleplayerContext world) {
		if (!part(1)) {
			// As after part 1: a Nucleus run has been played.
			nucleusRun(world);
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(5);
			context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		}
		// 30. Clips for the trophy cabinet: the screen is recorded, a drop saves a clip with its animation,
		// the cabinet shows it and the player plays it. There is no microphone here: that must not stop it.
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.clips = true;
			config.clipMic = true;
			config.clipSecondsBefore = 3;
			config.clipHeight = 480;
			config.clipFps = 20;
			// The tier rule says no to a RARE Foul Flesh; the item's own switch says yes.
			config.clipMinTier = "RNGESUS_INCARNATE";
			config.clipItems.clear();
			config.setClipItem("Foul Flesh", true);
			config.setClipItem("Shredded Sinew", false);
		});
		for (int i = 0; i < 600 && context.computeOnClient(client -> ClipRecorder.INSTANCE.status().seconds()) <= 1.0F; i++) {
			context.waitTick();
		}
		check(context.computeOnClient(client -> ClipRecorder.INSTANCE.status().recording()), "clip recording did not start");
		check(context.computeOnClient(client -> ClipRecorder.INSTANCE.status().seconds()) > 1.0F,
				"the clip buffer holds no pictures: " + context.computeOnClient(client -> ClipRecorder.INSTANCE.status()));
		System.out.println("RNG Drop FX test: microphone " + context.computeOnClient(client -> ClipRecorder.INSTANCE.status().mic()));
		world.getServer().runCommand("tellraw @a [{\"text\":\"RARE DROP! \",\"color\":\"gold\",\"bold\":true},"
				+ "{\"text\":\"Foul Flesh \",\"color\":\"blue\",\"bold\":false},{\"text\":\"(+57% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]");
		world.getConnection().waitForClientboundPackets();
		Trophies.Trophy clipped = null;
		for (int i = 0; i < 1200 && clipped == null; i++) {
			context.waitTick();
			clipped = context.computeOnClient(client -> {
				Trophies.Trophy newest = Trophies.all().isEmpty() ? null : Trophies.all().get(0);
				return newest != null && newest.hasClip() && "Foul Flesh".equals(newest.item) ? newest : null;
			});
		}
		check(clipped != null, "the drop switched on by item got no clip");
		java.nio.file.Path clipFile = ClipRecorder.folder().resolve(clipped.clip);
		check(java.nio.file.Files.isRegularFile(clipFile), "the clip file is missing: " + clipFile);
		check(java.nio.file.Files.isRegularFile(ClipRecorder.folder().resolve(ClipRecorder.thumbnailName(clipped.clip))), "the clip has no card picture");
		try (AviReader reader = AviReader.open(clipFile)) {
			check(reader.fps() == 20, "the clip has " + reader.fps() + " FPS instead of 20");
			check(reader.height() <= 480 && reader.width() > reader.height(), "the clip is " + reader.width() + "x" + reader.height());
			check(reader.seconds() >= 4.0F && reader.seconds() < 60.0F, "the clip is " + reader.seconds() + " s long");
			check((reader.sampleRate() > 0) == clipped.clipMic, "the clip's sound track does not match its trophy");
			System.out.println("RNG Drop FX test: clip " + clipped.clip + " " + reader.width() + "x" + reader.height() + ", "
					+ reader.frameCount() + " frames, sound " + reader.sampleRate());
		} catch (java.io.IOException e) {
			throw new AssertionError("the clip cannot be read", e);
		}

		// An item switched off gets no clip, whatever its tier.
		context.runOnClient(client -> RngConfig.get().clipMinTier = "RARE");
		world.getServer().runCommand("tellraw @a [{\"text\":\"VERY RARE DROP! \",\"color\":\"dark_purple\",\"bold\":true},"
				+ "{\"text\":\"Shredded Sinew \",\"color\":\"gold\",\"bold\":false},{\"text\":\"(+180% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("Shredded Sinew".equals(context.computeOnClient(client -> Trophies.all().get(0).item)), "the Sinew drop is not in the cabinet");
		check(!context.computeOnClient(client -> ClipRecorder.INSTANCE.status().pending()), "an item switched off still started a clip");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());

		// The cabinet with the clip's card, and the player.
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx trophies"));
		context.waitTicks(40);
		check(context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "/rngfx trophies did not open the menu");
		context.takeScreenshot("rngdropfx-82-trophies");
		// Recording and the clip cards have their own page in the collection group.
		context.runOnClient(client -> menu(client).openTab("clips"));
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-82b-clips");
		context.getInput().setCursorPos(760, 420);
		context.getInput().scroll(-14);
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-83-trophies-recording");
		context.getInput().scroll(-14);
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-83b-trophies-items");
		Trophies.Trophy shown = clipped;
		context.runOnClient(client -> client.gui.setScreen(new ClipPlayerScreen(client.gui.screen(), shown)));
		context.waitTicks(40);
		context.takeScreenshot("rngdropfx-84-clip-player");
		context.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
		context.waitTicks(4);
		context.takeScreenshot("rngdropfx-85-clip-paused");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(4);
		check(context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "the player did not go back to the menu");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(4);

		// A clip saved by hand, from a window bigger than the clip: the graphics card makes its pictures smaller.
		int shrunkBefore = context.computeOnClient(client -> ClipRecorder.INSTANCE.status().shrunk());
		context.runOnClient(client -> RngConfig.get().clips = false);
		context.getInput().resizeWindow(1280, 720);
		context.waitTicks(5);
		context.runOnClient(client -> RngConfig.get().clips = true);
		for (int i = 0; i < 600 && context.computeOnClient(client -> ClipRecorder.INSTANCE.status().seconds()) <= 2.0F; i++) {
			context.waitTick();
		}
		check(context.computeOnClient(client -> ClipRecorder.INSTANCE.status().shrunk()) > shrunkBefore, "the graphics card made no picture smaller");
		int clipsBefore = context.computeOnClient(client -> Trophies.clipFiles().size());
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx clip"));
		for (int i = 0; i < 400 && context.computeOnClient(client -> Trophies.clipFiles().size()) == clipsBefore; i++) {
			context.waitTick();
		}
		check(context.computeOnClient(client -> Trophies.clipFiles().size()) == clipsBefore + 1, "/rngfx clip saved nothing");
		check(context.computeOnClient(client -> Trophies.all().get(0).manual), "the hand-saved clip is not marked as such");
		String byHand = context.computeOnClient(client -> Trophies.all().get(0).clip);
		clipShowsTheSkyAboveTheGround(ClipRecorder.folder().resolve(byHand));
		ClipCheck.run(context);
		// Then clips off: recording stops.
		context.runOnClient(client -> RngConfig.get().clips = false);
		context.waitTicks(5);
		check(!context.computeOnClient(client -> ClipRecorder.INSTANCE.status().recording()), "recording went on with clips off");
		context.getInput().resizeWindow(854, 480);
		context.waitTicks(5);

		// 31. The chat log writes drop-like lines down with what the mod made of them, never player chat.
		// A rune drop also gets its price: runes have their own tags and level filters on SkyCofl.
		context.runOnClient(client -> {
			RngConfig.get().chatLog = true;
			RngConfig.get().showPrices = true;
			dev.rngdropfx.detect.ChatLog.clear();
		});
		context.waitTicks(5);
		world.getServer().runCommand("tellraw @a [{\"text\":\"You found a \",\"color\":\"green\"},{\"text\":\"Mystery Widget\",\"color\":\"gold\"},"
				+ "{\"text\":\" in the chest!\",\"color\":\"green\"}]");
		world.getServer().runCommand("tellraw @a \"[MVP+] Steve: RARE DROP! Necron's Handle\"");
		world.getServer().runCommand("tellraw @a [{\"text\":\"RARE DROP! \",\"color\":\"gold\",\"bold\":true},"
				+ "{\"text\":\"Pestilence Rune I \",\"color\":\"blue\",\"bold\":false},{\"text\":\"(+120% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]");
		world.getConnection().waitForClientboundPackets();
		for (int i = 0; i < 300 && context.computeOnClient(client -> ItemPrices.lookup("Pestilence Rune I").state()) == ItemPrices.State.LOADING; i++) {
			context.waitTick();
		}
		ItemPrices.Lookup runePrice = context.computeOnClient(client -> ItemPrices.lookup("Pestilence Rune I"));
		System.out.println("RNG Drop FX test: Pestilence Rune I price " + runePrice);
		check(runePrice.state() != ItemPrices.State.OFF, "the rune has no price lookup");
		context.waitTicks(10);
		String log;
		try {
			log = java.nio.file.Files.readString(dev.rngdropfx.detect.ChatLog.file());
		} catch (java.io.IOException e) {
			throw new AssertionError("the chat log was not written", e);
		}
		System.out.println("RNG Drop FX test: chat log\n" + log);
		check(log.contains("not detected\n    You found a Mystery Widget in the chest!"), "the missed line is not in the chat log");
		check(log.matches("(?s).*\\d  detected  [A-Z_]+ [A-Z_]+ \"Pestilence Rune I\".*"), "the detected rune drop is not in the chat log");
		check(log.contains("/rngfx simulate &6&lRARE DROP! &9Pestilence Rune I"), "the chat log has no replay line with colours");
		check(!log.contains("Steve"), "player chat was written into the chat log");
		context.runOnClient(client -> {
			RngConfig.get().chatLog = false;
			AnimationManager.INSTANCE.clear();
		});

		// 31b. The report: what came in and what the mod reads from it, without the names of players.
		String report = context.computeOnClient(client -> {
			net.minecraft.world.entity.player.Inventory inventory = client.player.getInventory();
			net.minecraft.world.item.ItemStack before = inventory.getSelectedItem();
			inventory.setItem(inventory.getSelectedSlot(), MenuShots.hyperion());
			try {
				return dev.rngdropfx.detect.CheckReport.make(client);
			} catch (java.io.IOException e) {
				throw new AssertionError("the report was not written", e);
			} finally {
				inventory.setItem(inventory.getSelectedSlot(), before);
			}
		});
		System.out.println("RNG Drop FX test: report\n" + report);
		check(report.contains("Known as: HYPERION") && report.contains("Planner reads: {"), "the item in the hand is not in the report");
		check(report.contains("<- max: "), "the report does not name the maxed enchantments");
		check(report.contains("You found a Mystery Widget in the chest!"), "the missed line is not in the report");
		check(!report.contains(context.computeOnClient(client -> client.getUser().getName())), "the report has the player's name");
		check(java.nio.file.Files.isRegularFile(dev.rngdropfx.detect.CheckReport.file()), "the report has no file");

		// 32. Tools. Don Expresso: the event's chat lines drive the countdown and the warnings.
		world.getServer().runCommand("tellraw @a {\"text\":\"MITHRIL GOURMAND STARTED!\",\"color\":\"gold\",\"bold\":true}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		long left = context.computeOnClient(client -> dev.rngdropfx.tools.DonExpresso.INSTANCE.remaining(System.currentTimeMillis()));
		check(left > 590_000L && left <= 600_000L, "the Mithril Gourmand event did not start the ten minute countdown: " + left);
		world.getServer().runCommand("tellraw @a \"[MVP+] Steve: Don Expresso is leaving in 1 minute!\"");
		world.getServer().runCommand("tellraw @a [{\"text\":\"Don Expresso is leaving in 1 minute! \",\"color\":\"yellow\"},"
				+ "{\"text\":\"Make sure to feed him everything you have before he leaves!\",\"color\":\"yellow\"}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(10);
		left = context.computeOnClient(client -> dev.rngdropfx.tools.DonExpresso.INSTANCE.remaining(System.currentTimeMillis()));
		check(left > 40_000L && left <= 60_000L, "the one minute line did not set the countdown: " + left);
		context.takeScreenshot("rngdropfx-86-don-banner");
		world.getServer().runCommand("tellraw @a {\"text\":\"MITHRIL GOURMAND ENDED!\",\"color\":\"gold\",\"bold\":true}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(!context.computeOnClient(client -> dev.rngdropfx.tools.DonExpresso.INSTANCE.running(System.currentTimeMillis())),
				"the countdown went on after the event ended");

		// The Bazaar guard: a chest titled like the Bazaar with "Sell Sacks Now". The first real click is held
		// back and asks again; the second goes through.
		context.runOnClient(client -> {
			net.minecraft.world.SimpleContainer chest = new net.minecraft.world.SimpleContainer(27);
			net.minecraft.world.item.ItemStack sell = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CAULDRON);
			sell.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Sell Sacks Now"));
			chest.setItem(13, sell);
			net.minecraft.world.inventory.ChestMenu menu = net.minecraft.world.inventory.ChestMenu.threeRows(77, client.player.getInventory(), chest);
			client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.ContainerScreen(menu, client.player.getInventory(),
					Component.literal("Bazaar ➜ Mining")));
		});
		context.waitTicks(5);
		double[] sellPoint = context.computeOnClient(client -> {
			var screen = (net.minecraft.client.gui.screens.inventory.ContainerScreen) client.gui.screen();
			var position = (dev.rngdropfx.mixin.AbstractContainerScreenAccessor) screen;
			var slot = screen.getMenu().getSlot(13);
			double scale = client.getWindow().getGuiScale();
			return new double[] {(position.rngdropfx$leftPos() + slot.x + 8) * scale, (position.rngdropfx$topPos() + slot.y + 8) * scale};
		});
		context.getInput().setCursorPos(sellPoint[0], sellPoint[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		check(context.computeOnClient(client -> dev.rngdropfx.tools.BazaarGuard.armed()), "the first click on Sell Sacks Now was not held back");
		check(context.computeOnClient(client -> ((net.minecraft.client.gui.screens.inventory.ContainerScreen) client.gui.screen()).getMenu()
				.getCarried().isEmpty()), "the first click on Sell Sacks Now went through");
		context.takeScreenshot("rngdropfx-87-bazaar-confirm");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		check(!context.computeOnClient(client -> dev.rngdropfx.tools.BazaarGuard.armed()), "the second click on Sell Sacks Now was held back too");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(3);

		// Checklists on the tools page, and the item planner.
		context.runOnClient(client -> dev.rngdropfx.tools.Checklists.create(dev.rngdropfx.tools.Checklists.Template.NUCLEUS,
				key -> Component.translatable(key).getString()));
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).openTab("tools"));
		context.waitTicks(8);
		context.getInput().setCursorPos(760, 420);
		context.getInput().scroll(-16);
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-88-tools-checklist");
		MenuShots.planner(context, "rngdropfx-89-planner");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(3);
		MenuShots.forge(context, "rngdropfx-89-forge");
		context.waitTicks(3);

		// 33. Rare spawns are creatures, not items: a Golden Goblin shows its own head, not the area's icon.
		check(context.computeOnClient(client -> dev.rngdropfx.items.ItemImages.bestStack("Golden Goblin", net.minecraft.world.item.ItemStack.EMPTY)
				.is(net.minecraft.world.item.Items.PLAYER_HEAD)), "the Golden Goblin has no head");
		check(context.computeOnClient(client -> dev.rngdropfx.items.ItemImages.bestStack("Vanquisher", net.minecraft.world.item.ItemStack.EMPTY)
				.is(net.minecraft.world.item.Items.WITHER_SKELETON_SKULL)), "the Vanquisher has no skull");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		world.getServer().runCommand("tellraw @a [{\"text\":\"A \",\"color\":\"gold\"},{\"text\":\"Golden Goblin\",\"color\":\"gold\",\"bold\":true},"
				+ "{\"text\":\" has spawned!\",\"color\":\"gold\"}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(30);
		check("Golden Goblin".equals(context.computeOnClient(client -> Trophies.all().get(0).item)), "the Golden Goblin spawn was not detected");
		context.takeScreenshot("rngdropfx-90-goblin-banner");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());

		// 34. Profile codes: settings as a code, imported in the menu, and back with undo. A code never brings
		// recording along.
		String profileCode = context.computeOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.hudScale = 1.35F;
			config.donFirstWarning = 75;
			config.clips = true;
			String code = dev.rngdropfx.config.SettingsCode.export(config);
			config.hudScale = 1.0F;
			config.donFirstWarning = 105;
			config.clips = false;
			return code;
		});
		System.out.println("RNG Drop FX test: profile code " + profileCode);
		check(profileCode.startsWith("RNGFX1-"), "the profile code has no prefix");
		context.runOnClient(client -> {
			dev.rngdropfx.config.SettingsProfiles.save("Test profile", profileCode);
			client.player.connection.sendCommand("rngmation");
		});
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).openTab("profiles"));
		context.waitTicks(8);
		String expectedChanges = context.computeOnClient(client -> {
			dev.rngdropfx.config.SettingsCode.Decoded decoded = dev.rngdropfx.config.SettingsCode.decode(profileCode);
			return String.join(",", dev.rngdropfx.config.SettingsCode.differences(RngConfig.get(),
					dev.rngdropfx.config.SettingsCode.build(decoded.settings(), RngConfig.get())));
		});
		System.out.println("RNG Drop FX test: profile import changes " + expectedChanges);
		int changed = context.computeOnClient(client -> menu(client).importProfileCode(profileCode));
		check(changed == 2, "the profile code changed " + changed + " settings instead of 2: " + expectedChanges);
		check(context.computeOnClient(client -> RngConfig.get().hudScale) == 1.35F, "the imported HUD size is missing");
		check(context.computeOnClient(client -> RngConfig.get().donFirstWarning) == 75, "the imported Don warning is missing");
		check(!context.computeOnClient(client -> RngConfig.get().clips), "a profile code switched on clip recording");
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-91-profiles");
		check(context.computeOnClient(client -> dev.rngdropfx.config.SettingsCode.undo()), "undo found nothing to bring back");
		check(context.computeOnClient(client -> RngConfig.get().hudScale) == 1.0F, "undo did not bring back the HUD size");
		context.runOnClient(client -> {
			dev.rngdropfx.config.SettingsProfiles.delete("Test profile");
			client.gui.screen().onClose();
		});
		context.waitTicks(3);

		// 35. HUD: the whole inventory in a corner, FPS, ping and TPS, and the own hotbar whose frame slides
		// to the new slot. The ping comes from the server's answers, the TPS from its time updates.
		world.getServer().runCommand("item replace entity @p hotbar.0 with minecraft:diamond_sword");
		world.getServer().runCommand("item replace entity @p hotbar.1 with minecraft:diamond_pickaxe");
		world.getServer().runCommand("item replace entity @p hotbar.2 with minecraft:golden_apple 12");
		world.getServer().runCommand("item replace entity @p hotbar.6 with minecraft:ender_pearl 16");
		world.getServer().runCommand("item replace entity @p weapon.offhand with minecraft:shield");
		String[] stock = {"diamond_block 64", "gold_ingot 23", "emerald 7", "redstone 64", "lapis_lazuli 40", "bone 9", "string 31",
				"rotten_flesh 48", "ender_eye 3", "blaze_rod 15", "amethyst_shard 20", "iron_ingot 64", "cobblestone 64"};
		for (int i = 0; i < stock.length; i++) {
			world.getServer().runCommand("item replace entity @p inventory." + (i * 2) + " with minecraft:" + stock[i]);
		}
		world.getConnection().waitForClientboundPackets();
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.inventoryHud = true;
			config.statsHud = true;
			config.customHotbar = true;
			config.hotbarAnimation = true;
			client.player.getInventory().setSelectedSlot(0);
		});
		context.waitTicks(10);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(6));
		context.waitTicks(1);
		context.takeScreenshot("rngdropfx-92-hud-hotbar-sliding");
		for (int i = 0; i < 100 && context.computeOnClient(client -> dev.rngdropfx.hud.NetStats.ping(client) < 0
				|| Float.isNaN(dev.rngdropfx.hud.NetStats.tps())); i++) {
			context.waitTicks(2);
		}
		int ping = context.computeOnClient(client -> dev.rngdropfx.hud.NetStats.ping(client));
		float tps = context.computeOnClient(client -> dev.rngdropfx.hud.NetStats.tps());
		System.out.println("RNG Drop FX test: ping " + ping + " ms, " + tps + " TPS");
		check(ping >= 0 && ping < 5000, "no ping from the server's answers: " + ping);
		check(tps > 0.5F && tps <= 20.0F, "no tick rate from the server's time updates: " + tps);
		context.takeScreenshot("rngdropfx-93-hud");
		context.runOnClient(client -> RngConfig.get().customHotbar = false);
		context.waitTicks(2);
		context.takeScreenshot("rngdropfx-95-hud-vanilla-hotbar");
		context.runOnClient(client -> RngConfig.get().customHotbar = true);

		// 35b. The HUD editor: /rngfx hud opens it, a real mouse drags the inventory and the hotbar group (the
		// hearts and food come along), the mouse wheel makes the stats bar bigger, Esc saves and closes.
		context.runOnClient(client -> {
			dev.rngdropfx.hud.HudLayout.resetAll();
			client.player.connection.sendCommand("rngfx hud");
		});
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.gui.screen() instanceof dev.rngdropfx.hud.HudEditorScreen), "/rngfx hud did not open the HUD editor");
		context.takeScreenshot("rngdropfx-94-hud-editor");
		// The hotbar group to the top middle, then the inventory into its old place at the bottom middle.
		float[] hotbarBefore = editorBox(context, dev.rngdropfx.hud.HudPart.HOTBAR);
		int[] editorSize = context.computeOnClient(client -> new int[] {client.gui.screen().width, client.gui.screen().height});
		dragInEditorTo(context, dev.rngdropfx.hud.HudPart.HOTBAR, hotbarBefore[0], 30.0F);
		float[] hotbarAfter = editorBox(context, dev.rngdropfx.hud.HudPart.HOTBAR);
		check(hotbarAfter[1] < hotbarBefore[1] - 60.0F, "the hotbar did not follow the mouse");
		float[] inventoryBefore = editorBox(context, dev.rngdropfx.hud.HudPart.INVENTORY);
		dragInEditorTo(context, dev.rngdropfx.hud.HudPart.INVENTORY, (editorSize[0] - inventoryBefore[2]) / 2.0F,
				editorSize[1] - inventoryBefore[3] - 4.0F);
		float[] inventoryAfter = editorBox(context, dev.rngdropfx.hud.HudPart.INVENTORY);
		System.out.println("RNG Drop FX test: inventory dragged from " + inventoryBefore[0] + "," + inventoryBefore[1] + " to "
				+ inventoryAfter[0] + "," + inventoryAfter[1] + ", hotbar from " + hotbarBefore[1] + " to " + hotbarAfter[1]);
		float inventoryTargetX = (editorSize[0] - inventoryBefore[2]) / 2.0F;
		float inventoryTargetY = editorSize[1] - inventoryBefore[3] - 4.0F;
		check(Math.abs(inventoryAfter[0] - inventoryTargetX) < 8.0F && Math.abs(inventoryAfter[1] - inventoryTargetY) < 8.0F,
				"the inventory did not follow the mouse");
		check(context.computeOnClient(client -> dev.rngdropfx.hud.HudLayout.isMoved(dev.rngdropfx.hud.HudPart.INVENTORY)), "the inventory place was not kept");
		float[] stats = editorBox(context, dev.rngdropfx.hud.HudPart.STATS);
		double guiScale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		context.getInput().setCursorPos((stats[0] + 10) * guiScale, (stats[1] + 5) * guiScale);
		context.waitTicks(2);
		context.getInput().scroll(1.0);
		context.getInput().scroll(1.0);
		context.waitTicks(2);
		float statsScale = editorBox(context, dev.rngdropfx.hud.HudPart.STATS)[4];
		check(statsScale > 1.05F, "the mouse wheel did not make the stats bar bigger: " + statsScale);
		context.takeScreenshot("rngdropfx-94b-hud-editor-moved");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(4);
		check(context.computeOnClient(client -> client.gui.screen() == null), "Esc did not close the HUD editor");
		context.takeScreenshot("rngdropfx-94c-hud-moved");
		context.runOnClient(client -> dev.rngdropfx.hud.HudLayout.resetAll());
		check(!context.computeOnClient(client -> dev.rngdropfx.hud.HudLayout.isMoved(dev.rngdropfx.hud.HudPart.HOTBAR)), "reset left the hotbar moved");
		context.runOnClient(client -> RngConfig.get().customHotbar = true);
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).openTab("hud"));
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-96-menu-hud");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(3);

		// 36. Dyes and pets are heads, also when Hypixel's item list does not know them; the totem shows them,
		// and blocks, as turning 3D cubes.
		check(context.computeOnClient(client -> dev.rngdropfx.items.ItemImages.bestStack("Jade Dye", net.minecraft.world.item.ItemStack.EMPTY)
				.is(net.minecraft.world.item.Items.PLAYER_HEAD)), "the Jade Dye has no head");
		check(context.computeOnClient(client -> dev.rngdropfx.items.ItemImages.bestStack("[Lvl 1] Scatha", net.minecraft.world.item.ItemStack.EMPTY)
				.is(net.minecraft.world.item.Items.PLAYER_HEAD)), "the Scatha pet has no head");
		if (context.computeOnClient(client -> SkyblockItemIndex.state() == SkyblockItemIndex.State.READY)) {
			check(context.computeOnClient(client -> dev.rngdropfx.items.ItemImages.cube("Enchanted Diamond Block") != null),
					"the Enchanted Diamond Block is no cube");
		}
		for (int i = 0; i < 100 && context.computeOnClient(client -> dev.rngdropfx.items.ItemImages.cube("Jade Dye") == null); i++) {
			context.waitTicks(2);
		}
		boolean dyeSkin = context.computeOnClient(client -> dev.rngdropfx.items.ItemImages.cube("Jade Dye") != null);
		System.out.println("RNG Drop FX test: Jade Dye skin loaded " + dyeSkin);
		// A dye has its own animation: a light in the tier's colour gathers, a drop of paint falls and splashes,
		// the dye rises out of it as its head (paint orbiting and dripping) and its colour card slides in.
		context.runOnClient(client -> DropPipeline.playTest(new DropEvent(DropTier.PRAY_RNGESUS, DropCategory.MINING,
				"", "Jade Dye", 0xFFAA00, "+120% ✯ Magic Find", "Test")));
		context.waitTicks(2);
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentAnimationKind()) == dev.rngdropfx.config.AnimationKind.DYE,
				"the Jade Dye did not get the dye animation");
		context.waitTicks(9);
		context.takeScreenshot("rngdropfx-97-dye-gathering");
		context.waitTicks(7);
		context.takeScreenshot("rngdropfx-97b-dye-splash");
		// It flies in like a totem, spinning and swelling, then turns all the way round.
		context.waitTicks(6);
		context.takeScreenshot("rngdropfx-97d-dye-totem-flight");
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-97c-dye-landed");
		context.waitTicks(30);
		context.takeScreenshot("rngdropfx-98-dye-card");
		context.waitTicks(25);
		context.takeScreenshot("rngdropfx-98a-dye-turned");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		// The flask is the other look; an animated dye runs through all its colours.
		context.runOnClient(client -> RngConfig.get().dyeLook = "FLASK");
		context.runOnClient(client -> DropPipeline.playTest(new DropEvent(DropTier.CRAZY_RARE, DropCategory.GENERAL,
				"", "Aurora Dye", 0xFF55FF, "", "Test")));
		context.waitTicks(70);
		context.takeScreenshot("rngdropfx-98b-dye-flask-animated");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().dyeLook = "HEAD";
		});
		context.runOnClient(client -> DropPipeline.playTest(new DropEvent(DropTier.CRAZY_RARE, DropCategory.GENERAL,
				"", "Aurora Dye", 0xFF55FF, "", "Test")));
		context.waitTicks(70);
		context.takeScreenshot("rngdropfx-98d-dye-head-animated");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().dyeAnimation = false;
		});
		context.runOnClient(client -> DropPipeline.playTest(new DropEvent(DropTier.PRAY_RNGESUS, DropCategory.MINING,
				"", "Jade Dye", 0xFFAA00, "+120% ✯ Magic Find", "Test")));
		context.waitTicks(2);
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentAnimationKind()) != dev.rngdropfx.config.AnimationKind.DYE,
				"the dye animation played while switched off");
		context.waitTicks(40);
		context.takeScreenshot("rngdropfx-98c-totem-dye-in-scene");
		context.waitTicks(40);
		context.takeScreenshot("rngdropfx-98e-dye-in-scene-resting");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().dyeAnimation = true;
		});
		context.runOnClient(client -> DropPipeline.play(new DropEvent(DropTier.PRAY_RNGESUS, DropCategory.MINING,
				"", "Enchanted Diamond Block", 0x55FFFF, "", "Test")));
		context.waitTicks(82);
		context.takeScreenshot("rngdropfx-99-totem-block");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());

		// 37. Drop pools of December 2026: the Spirit Sceptre is crafted and never plays; a Plasma Nucleus is a
		// Tier V Wolf Slayer drop. Shards: off by default (the Shards tab is a book to look things up in); once the
		// category is on, a CHARM! line plays, and a shard below the chosen rarity does not.
		int beforePools = context.computeOnClient(client -> DropStats.sessionTotal());
		world.getServer().runCommand("tellraw @a [{\"text\":\"RARE REWARD! \",\"color\":\"gold\",\"bold\":true},"
				+ "{\"text\":\"Spirit Sceptre\",\"color\":\"gold\",\"bold\":false}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(5);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == beforePools, "the Spirit Sceptre played as a drop");
		context.runOnClient(client -> RngConfig.get().shardMinRarity = "COMMON");
		check(!context.computeOnClient(client -> RngConfig.get().isCategoryEnabled(dev.rngdropfx.detect.DropCategory.SHARDS)),
				"shard animations are on by default");
		world.getServer().runCommand("tellraw @a \"CHARM! You charmed the Grove and received 1 Grove Shard!\"");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(5);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == beforePools, "a shard played while the Shards category is off");
		context.runOnClient(client -> RngConfig.get().categories.put(dev.rngdropfx.detect.DropCategory.SHARDS.id(), true));
		world.getServer().runCommand("tellraw @a [{\"text\":\"CHARM!\",\"color\":\"aqua\",\"bold\":true},"
				+ "{\"text\":\" You charmed the \",\"color\":\"gray\",\"bold\":false},{\"text\":\"Grove\",\"color\":\"red\",\"bold\":false},"
				+ "{\"text\":\" and received \",\"color\":\"gray\",\"bold\":false},{\"text\":\"1 Grove Shard\",\"color\":\"white\",\"bold\":false},"
				+ "{\"text\":\"!\",\"color\":\"gray\",\"bold\":false}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(20);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == beforePools + 1, "the CHARM! line was not detected as a shard");
		check("Grove Shard".equals(context.computeOnClient(client -> Trophies.all().get(0).item)), "the shard is not the latest trophy");
		context.takeScreenshot("rngdropfx-99b-shard-charm");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.runOnClient(client -> RngConfig.get().shardMinRarity = "LEGENDARY");
		world.getServer().runCommand("tellraw @a \"CHARM! You charmed the Grove and received 1 Grove Shard!\"");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(5);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == beforePools + 1, "a common shard played below the chosen rarity");
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).openTab("shards"));
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-99c-menu-shards");
		// Look up the Combat shards that give Magic Find and open the first one: its effect and how to get it.
		int allShards = context.computeOnClient(client -> menu(client).shownShards());
		check(allShards == dev.rngdropfx.items.Shards.all().size(), "the shard book does not show every shard at first: " + allShards);
		String firstMagicFind = context.computeOnClient(client -> dev.rngdropfx.items.Shards.all().stream()
				.filter(s -> s.skill() == dev.rngdropfx.items.Shards.Skill.COMBAT && dev.rngdropfx.items.Shards.Filter.MAGIC_FIND.matches(s))
				.findFirst().orElseThrow().name());
		context.runOnClient(client -> menu(client).showShards("", dev.rngdropfx.items.Shards.Skill.COMBAT,
				dev.rngdropfx.items.Shards.Filter.MAGIC_FIND, null, firstMagicFind));
		int magicFind = context.computeOnClient(client -> menu(client).shownShards());
		check(magicFind > 0 && magicFind < allShards, "the Combat and Magic Find chips show " + magicFind + " shards");
		double[] content = context.computeOnClient(client -> new double[] {client.getWindow().getScreenWidth() * 0.6,
				client.getWindow().getScreenHeight() * 0.6});
		context.getInput().setCursorPos(content[0], content[1]);
		for (int i = 0; i < 8; i++) {
			context.getInput().scroll(-1.0);
			context.waitTicks(1);
		}
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-99d-menu-shard-lookup");
		context.runOnClient(client -> {
			menu(client).showShards("", null, null, null, null);
			RngConfig config = RngConfig.get();
			config.categories.put(dev.rngdropfx.detect.DropCategory.SHARDS.id(), false);
			config.shardMinRarity = "RARE";
			client.gui.screen().onClose();
		});
		context.waitTicks(3);

		// 38. No Fire: a burning player sees no flames (default), then the game's flames when set to normal.
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).setRemainingFireTicks(200));
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.isOnFire()), "the player does not burn");
		context.runOnClient(client -> RngConfig.get().fireOverlay = "OFF");
		context.waitTicks(2);
		context.takeScreenshot("rngdropfx-99e-no-fire");
		context.runOnClient(client -> RngConfig.get().fireOverlay = "LOW");
		context.waitTicks(2);
		context.takeScreenshot("rngdropfx-99f-low-fire");
		context.runOnClient(client -> RngConfig.get().fireOverlay = "NORMAL");
		context.waitTicks(2);
		context.takeScreenshot("rngdropfx-99g-normal-fire");
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).setRemainingFireTicks(0));
		world.getServer().runCommand("gamemode creative @a");
		context.runOnClient(client -> RngConfig.get().fireOverlay = "OFF");
		context.waitTicks(5);

		// 39. Command keys: in the Commands tab a new line waits for its key, a real F8 press takes it, the
		// command is typed, and F8 in the game sends it once.
		context.runOnClient(client -> {
			RngConfig.get().commandKeyList.clear();
			client.player.connection.sendCommand("rngmation");
		});
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).addCommandKey());
		context.waitTicks(4);
		check(context.computeOnClient(client -> menu(client).waitsForKey()), "a new command key does not wait for its key");
		context.getInput().pressKey(GLFW.GLFW_KEY_F8);
		context.waitTicks(3);
		check(context.computeOnClient(client -> RngConfig.get().commandKeyList.get(0).key) == GLFW.GLFW_KEY_F8, "the F8 press was not taken");
		context.getInput().typeChars("/rngfx stats");
		context.waitTicks(3);
		check("/rngfx stats".equals(context.computeOnClient(client -> RngConfig.get().commandKeyList.get(0).command)),
				"the command was not typed: " + context.computeOnClient(client -> RngConfig.get().commandKeyList.get(0).command));
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(4);
		double[] middle = context.computeOnClient(client -> new double[] {client.getWindow().getScreenWidth() * 0.6,
				client.getWindow().getScreenHeight() * 0.6});
		context.getInput().setCursorPos(middle[0], middle[1]);
		for (int i = 0; i < 6; i++) {
			context.getInput().scroll(-1.0);
			context.waitTicks(1);
		}
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-99h-menu-commands");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(5);
		int sentBefore = context.computeOnClient(client -> dev.rngdropfx.tools.CommandKeys.sentCount());
		context.getInput().holdKey(GLFW.GLFW_KEY_F8);
		context.waitTicks(6);
		context.getInput().releaseKey(GLFW.GLFW_KEY_F8);
		context.waitTicks(5);
		check(context.computeOnClient(client -> dev.rngdropfx.tools.CommandKeys.sentCount()) == sentBefore + 1,
				"F8 did not send its command exactly once");
		check("rngfx stats".equals(context.computeOnClient(client -> dev.rngdropfx.tools.CommandKeys.lastSent())), "F8 sent the wrong command");
		context.takeScreenshot("rngdropfx-99i-command-sent");
		context.runOnClient(client -> RngConfig.get().commandKeyList.clear());

		// 40. Shared settings: every save also lands in the shared folder (in the test: rngdropfx-shared in the
		// game folder), a newer shared copy is taken over when the settings are loaded, and with sharing off the
		// shared copy stays as it is.
		java.nio.file.Path sharedFile = context.computeOnClient(client -> dev.rngdropfx.config.SharedStore.dir().resolve("rngdropfx.json"));
		context.runOnClient(client -> {
			RngConfig.get().hudScale = 1.2F;
			RngConfig.save();
			dev.rngdropfx.config.BackgroundWriter.flush(5000L);
		});
		check(java.nio.file.Files.exists(sharedFile), "saving wrote no shared copy to " + sharedFile);
		check(sharedHudScale(sharedFile) == 1.2F, "the shared copy does not have the saved HUD size");
		context.runOnClient(client -> {
			// Another instance saved newer settings.
			com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(readFile(sharedFile)).getAsJsonObject();
			json.addProperty("hudScale", 1.45F);
			json.addProperty("savedAt", System.currentTimeMillis() + 60_000L);
			writeFile(sharedFile, json.toString());
			RngConfig.load();
		});
		check(context.computeOnClient(client -> RngConfig.get().hudScale) == 1.45F, "the newer shared settings were not taken over");
		check(context.computeOnClient(client -> dev.rngdropfx.config.SharedStore.lastRestore().origin())
				== dev.rngdropfx.config.SharedStore.Origin.SHARED, "the menu would not say where the settings came from");
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).openTab("profiles"));
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-99j-menu-shared");
		context.runOnClient(client -> {
			client.gui.screen().onClose();
			RngConfig.get().sharedSettings = false;
			RngConfig.get().hudScale = 0.9F;
			RngConfig.save();
			dev.rngdropfx.config.BackgroundWriter.flush(5000L);
		});
		check(sharedHudScale(sharedFile) == 1.45F, "with sharing off the shared copy was still written");
		context.runOnClient(client -> {
			RngConfig.get().sharedSettings = true;
			RngConfig.get().hudScale = 1.0F;
			RngConfig.save();
			dev.rngdropfx.config.BackgroundWriter.flush(5000L);
		});
		check(sharedHudScale(sharedFile) == 1.0F, "turning sharing on again did not write the shared copy");
		context.waitTicks(3);

		// 41. Sidebar: a SkyBlock-like scoreboard in the menu's look (place, purse, bits, objective with pictures and
		// coloured values, no red numbers), then the game's own sidebar with the setting off.
		world.getServer().runCommand("scoreboard objectives add sb dummy {\"text\":\"SKYBLOCK\",\"color\":\"yellow\",\"bold\":true}");
		world.getServer().runCommand("scoreboard objectives setdisplay sidebar sb");
		String[] sidebarLines = {
				"{\"text\":\"12/20/26 \",\"color\":\"gray\",\"extra\":[{\"text\":\"m12AB\",\"color\":\"dark_gray\"}]}",
				"{\"text\":\" \"}",
				"{\"text\":\" Late Winter 20th\",\"color\":\"white\"}",
				"{\"text\":\" 10:20pm \",\"color\":\"gray\",\"extra\":[{\"text\":\"☽\",\"color\":\"aqua\"}]}",
				"{\"text\":\" ⏣ \",\"color\":\"gray\",\"extra\":[{\"text\":\"Village\",\"color\":\"aqua\"}]}",
				"{\"text\":\"  \"}",
				"{\"text\":\"Purse: \",\"color\":\"white\",\"extra\":[{\"text\":\"12,345,678\",\"color\":\"gold\"}]}",
				"{\"text\":\"Bits: \",\"color\":\"white\",\"extra\":[{\"text\":\"4,280\",\"color\":\"aqua\"}]}",
				"{\"text\":\"   \"}",
				"{\"text\":\"Objective\",\"color\":\"white\"}",
				"{\"text\":\"Talk to the Elder\",\"color\":\"yellow\"}",
				"{\"text\":\"    \"}",
				"{\"text\":\"www.hypixel.net\",\"color\":\"yellow\"}"};
		for (int i = 0; i < sidebarLines.length; i++) {
			world.getServer().runCommand("scoreboard players set line" + i + " sb " + (sidebarLines.length - i));
			world.getServer().runCommand("scoreboard players display name line" + i + " sb " + sidebarLines[i]);
		}
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(10);
		java.util.List<String> sidebar = context.computeOnClient(client -> dev.rngdropfx.hud.SidebarHud.describe(client));
		System.out.println("RNG Drop FX test: sidebar " + sidebar);
		check(sidebar.size() == sidebarLines.length, "the sidebar has " + sidebar.size() + " lines");
		check(sidebar.contains("PURSE|Purse: 12,345,678") && sidebar.contains("LOCATION|⏣ Village") && sidebar.contains("TIME|10:20pm ☽"),
				"the sidebar lines were not recognised: " + sidebar);
		// The small test window has no room for both: the inventory goes for the picture.
		context.runOnClient(client -> RngConfig.get().inventoryHud = false);
		context.waitTicks(3);
		context.takeScreenshot("rngdropfx-99k-sidebar");
		context.runOnClient(client -> RngConfig.get().sidebarHud = false);
		context.waitTicks(3);
		context.takeScreenshot("rngdropfx-99l-sidebar-vanilla");
		context.runOnClient(client -> {
			RngConfig.get().sidebarHud = true;
			RngConfig.get().inventoryHud = true;
		});
		// One switch for the whole own UI: /rngfx ui off brings back the game's sidebar and hotbar, on brings it back.
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx ui off"));
		context.waitTicks(3);
		check(context.computeOnClient(client -> !RngConfig.get().customHud && !RngConfig.get().showSidebarHud()
				&& !RngConfig.get().showCustomHotbar() && RngConfig.get().sidebarHud), "/rngfx ui off did not switch the own UI off");
		context.takeScreenshot("rngdropfx-99m-own-ui-off");
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx ui"));
		context.waitTicks(3);
		check(context.computeOnClient(client -> RngConfig.get().customHud && RngConfig.get().showSidebarHud()), "/rngfx ui did not switch it on again");
		world.getServer().runCommand("scoreboard objectives remove sb");
		context.waitTicks(3);

		// 42. Performance tab: the mod's time per frame next to the game's, every part, a graph of the last
		// frames. A test drop plays first, so the animations show up among the parts.
		context.runOnClient(client -> {
			dev.rngdropfx.perf.ModProfiler.reset();
			client.player.connection.sendCommand("rngfx test");
		});
		context.waitTicks(30);
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).openTab("performance"));
		context.waitTicks(30);
		dev.rngdropfx.perf.ModProfiler.Report performance = context.computeOnClient(client -> dev.rngdropfx.perf.ModProfiler.report());
		System.out.println("RNG Drop FX test: performance " + performance);
		check(performance.fps() > 0.0 && performance.frameMs() > 0.0, "no frames were measured");
		check(performance.modMsPerFrame() > 0.0, "the mod's time per frame is zero");
		check(performance.parts().get(dev.rngdropfx.perf.ModProfiler.Part.MENU).active(), "the open menu was not measured");
		check(performance.parts().get(dev.rngdropfx.perf.ModProfiler.Part.ANIMATIONS).active(), "the test drop was not measured");
		check(performance.parts().get(dev.rngdropfx.perf.ModProfiler.Part.TICK).active(), "the work per tick was not measured");
		check(dev.rngdropfx.perf.ModProfiler.frames()[0].length > 20, "the graph has no frames");
		context.takeScreenshot("rngdropfx-99n-menu-performance");
		double[] perfMiddle = context.computeOnClient(client -> new double[] {client.getWindow().getScreenWidth() * 0.6,
				client.getWindow().getScreenHeight() * 0.6});
		context.getInput().setCursorPos(perfMiddle[0], perfMiddle[1]);
		for (int i = 0; i < 4; i++) {
			context.getInput().scroll(-1.0);
			context.waitTicks(1);
		}
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-99o-menu-performance-parts");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(3);

		// 43. A plain chest: the window opens in the tick after the server opens it, the mod adds no wait, and the
		// inventory panel steps aside while a container shows the inventory itself.
		world.getServer().runOnServer(server -> {
			net.minecraft.server.level.ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			net.minecraft.core.BlockPos pos = player.blockPosition().offset(2, 0, 0);
			server.overworld().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
			if (server.overworld().getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
				for (int i = 0; i < 27; i++) {
					chest.setItem(i, new net.minecraft.world.item.ItemStack(i % 2 == 0 ? net.minecraft.world.item.Items.DIAMOND
							: net.minecraft.world.item.Items.GOLD_INGOT, 1 + i));
				}
			}
		});
		context.waitTicks(3);
		context.runOnClient(client -> dev.rngdropfx.perf.ModProfiler.reset());
		long chestAsked = System.nanoTime();
		world.getServer().runOnServer(server -> {
			net.minecraft.server.level.ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			net.minecraft.core.BlockPos pos = player.blockPosition().offset(2, 0, 0);
			if (server.overworld().getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
				player.openMenu(chest);
			}
		});
		int chestTicks = 0;
		while (chestTicks < 40 && !context.computeOnClient(client ->
				client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)) {
			context.waitTicks(1);
			chestTicks++;
		}
		double chestMs = (System.nanoTime() - chestAsked) / 1.0E6;
		System.out.println("RNG Drop FX test: chest window after " + chestTicks + " ticks (" + Math.round(chestMs) + " ms)");
		check(chestTicks <= 3, "the chest window took " + chestTicks + " ticks to open");
		context.waitTicks(40);
		dev.rngdropfx.perf.ModProfiler.Report chestReport = context.computeOnClient(client -> dev.rngdropfx.perf.ModProfiler.report());
		System.out.println("RNG Drop FX test: performance with a chest open " + chestReport);
		// The panel's element still runs each frame, but returns at once: a few microseconds.
		check(chestReport.parts().get(dev.rngdropfx.perf.ModProfiler.Part.INVENTORY).msPerFrame() < 0.03,
				"the inventory panel was drawn under the chest window");
		check(chestReport.modMsPerFrame() < chestReport.frameMs() * 0.1, "the mod took more than a tenth of each frame with a chest open");
		context.takeScreenshot("rngdropfx-99p-chest-open");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(3);

		// 44. The sticker album: two Foul Flesh drops fill one place on the Revenant page and count up to ×2
		// instead of adding a second card; the Warden Heart fills the rarest place.
		context.runOnClient(client -> RngConfig.get().minTier = "RARE");
		for (String bonus : new String[] {"+101", "+117"}) {
			world.getServer().runCommand("tellraw @a [{\"text\":\"RARE DROP! \",\"color\":\"gold\",\"bold\":true},"
					+ "{\"text\":\"Foul Flesh\",\"color\":\"blue\",\"bold\":false},"
					+ "{\"text\":\" (" + bonus + "% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(8);
			context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		}
		context.runOnClient(client -> DropPipeline.play(RngCommands.revenantSample(true)));
		context.waitTicks(5);
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		java.util.List<dev.rngdropfx.stats.Album.Page> album = context.computeOnClient(client -> dev.rngdropfx.stats.Album.build(Trophies.all()));
		dev.rngdropfx.stats.Album.Page revenantPage = album.stream().filter(p -> p.category() == DropCategory.SLAYER_REVENANT).findFirst().orElseThrow();
		dev.rngdropfx.stats.Album.Found flesh = revenantPage.found().get("foulflesh");
		System.out.println("RNG Drop FX test: album Revenant " + revenantPage.collected() + "/" + revenantPage.total() + ", Foul Flesh "
				+ (flesh == null ? 0 : flesh.count()));
		check(flesh != null && flesh.count() >= 2, "the two Foul Flesh drops are not one sticker counted twice");
		check(revenantPage.collected() >= 2, "the Revenant page has fewer than two stickers");
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx trophies"));
		context.waitTicks(20);
		context.runOnClient(client -> menu(client).showAlbumPage(DropCategory.SLAYER_REVENANT));
		context.waitTicks(20);
		context.takeScreenshot("rngdropfx-99q-album-revenant");
		double[] albumMiddle = context.computeOnClient(client -> new double[] {client.getWindow().getScreenWidth() * 0.6,
				client.getWindow().getScreenHeight() * 0.6});
		context.getInput().setCursorPos(albumMiddle[0], albumMiddle[1]);
		for (int i = 0; i < 4; i++) {
			context.getInput().scroll(-1.0);
			context.waitTicks(1);
		}
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-99r-album-stickers");
		for (int i = 0; i < 3; i++) {
			context.getInput().scroll(-1.0);
			context.waitTicks(1);
		}
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-99s-album-page");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(3);

		// 44b. The Plinko test board with the Jade Dye jackpot: the board and the jackpot play, but nothing is
		// counted or put in the album. A sticker taken out of the album is gone, its clip would stay.
		int dropsBeforeBoard = context.computeOnClient(client -> DropStats.total());
		long dyesBeforeBoard = context.computeOnClient(client -> Trophies.all().stream().filter(t -> "Jade Dye".equals(t.item)).count());
		context.runOnClient(client -> DropPipeline.playPlinkoTest(dev.rngdropfx.nucleus.NucleusDemo.rewards("Jade Dye")));
		context.waitTicks(10);
		check("PlinkoAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "the test board did not play");
		for (int i = 0; i < 400 && context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind().equals("PlinkoAnimation")); i++) {
			context.waitTicks(2);
		}
		context.waitTicks(20);
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the test board's jackpot did not play");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		check(context.computeOnClient(client -> DropStats.total()) == dropsBeforeBoard, "the test board's jackpot was counted");
		check(context.computeOnClient(client -> Trophies.all().stream().filter(t -> "Jade Dye".equals(t.item)).count()) == dyesBeforeBoard,
				"the test board's Jade Dye went into the album");
		check(context.computeOnClient(client -> dev.rngdropfx.stats.Trophies.removeItem("foulflesh")) >= 2, "Foul Flesh could not be taken out");
		check(context.computeOnClient(client -> Trophies.all().stream().noneMatch(t -> !t.manual && "Foul Flesh".equals(t.item))),
				"Foul Flesh is still in the album");

		// 45. Your own name in a gradient: in the chat (rank included) and in the tab list; drops are still found.
		context.runOnClient(client -> {
			RngConfig config = RngConfig.get();
			config.nameLook.on = true;
			config.nameLook.colors = "#2B5BD7 #8FA8DA #F4F7FF";
			config.nameLook.effect = "PULSE";
			config.nameLook.motion = "WAVY";
			config.nameRank = "NAME";
		});
		String me = context.computeOnClient(client -> dev.rngdropfx.chat.NameStyle.ownName());
		world.getServer().runCommand("tellraw @a [{\"text\":\"[96] \",\"color\":\"yellow\"},{\"text\":\"[MVP\",\"color\":\"aqua\"},"
				+ "{\"text\":\"+\",\"color\":\"light_purple\"},{\"text\":\"] " + me + "\",\"color\":\"aqua\"},"
				+ "{\"text\":\": how do you make your name that way\",\"color\":\"white\"}]");
		world.getServer().runCommand("tellraw @a [{\"text\":\"[563] \",\"color\":\"gold\"},{\"text\":\"[MVP+] ZenithW0lf\",\"color\":\"aqua\"},"
				+ "{\"text\":\": like this\",\"color\":\"white\"}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(5);
		int[] nameColors = context.computeOnClient(client -> {
			Component styled = dev.rngdropfx.chat.NameStyle.style(Component.literal("[MVP+] " + me + ": hi").withColor(0x55FFFF));
			java.util.List<Integer> colors = new java.util.ArrayList<>();
			styled.visit((net.minecraft.network.chat.Style style, String text) -> {
				for (int i = 0; i < text.length(); i++) {
					colors.add(style.getColor() == null ? -1 : style.getColor().getValue());
				}
				return java.util.Optional.empty();
			}, net.minecraft.network.chat.Style.EMPTY);
			return new int[] {colors.get(0), colors.get(6 + me.length()), colors.get(colors.size() - 1)};
		});
		check(nameColors[0] != 0x55FFFF && nameColors[1] != nameColors[0], "the name was not coloured in a gradient");
		check(nameColors[2] == 0x55FFFF, "the message after the name changed its colour");
		check(context.computeOnClient(client -> dev.rngdropfx.chat.TextFx.letterOf(dev.rngdropfx.chat.TextFx.text("A",
				RngConfig.get().nameLook.look(), 0).getSiblings().getFirst().getStyle())) != null, "a letter lost the mark that lets it move");
		context.takeScreenshot("rngdropfx-99t-name-chat");
		// The game's font moves and colours the letters while it draws them.
		float[] moving = context.computeOnClient(client -> {
			dev.rngdropfx.chat.TextFx.Motion[] motions = {dev.rngdropfx.chat.TextFx.Motion.WAVY, dev.rngdropfx.chat.TextFx.Motion.NONE};
			float[] range = {Float.MAX_VALUE, -Float.MAX_VALUE, 0.0F, 0.0F};
			for (int i = 0; i < 2; i++) {
				int at = i * 2;
				float[] tops = {Float.MAX_VALUE, -Float.MAX_VALUE};
				client.font.prepareText(dev.rngdropfx.chat.TextFx.text("HHHHHHHHHHHH", new dev.rngdropfx.chat.TextLook(new int[] {0xFF0000},
						dev.rngdropfx.chat.TextFx.Effect.CHROMA, motions[i], 1.0F, false, false, false), 0)
						.getVisualOrderText(), 0.0F, 0.0F, 0xFFFFFFFF, false, false, 0).visit(new net.minecraft.client.gui.Font.GlyphVisitor() {
							@Override
							public void acceptRenderable(net.minecraft.client.gui.font.TextRenderable glyph) {
								tops[0] = Math.min(tops[0], glyph.top());
								tops[1] = Math.max(tops[1], glyph.top());
							}
						});
				range[at] = tops[0];
				range[at + 1] = tops[1];
			}
			return range;
		});
		check(moving[1] - moving[0] > 0.8F, "the letters of a wavy text stand in a line: the font is not reached");
		check(moving[3] - moving[2] < 0.01F, "letters without a motion moved");
		// Your own name above your head, seen from outside.
		context.runOnClient(client -> {
			RngConfig.get().ownNameTag = true;
			client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
		});
		context.waitTicks(5);
		context.takeScreenshot("rngdropfx-99t2-name-tag");
		context.runOnClient(client -> {
			RngConfig.get().ownNameTag = false;
			client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
		// The tab list only shows on a real server, so it is not pictured here.
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).openTab("name"));
		context.waitTicks(10);
		double[] designMiddle = context.computeOnClient(client -> new double[] {client.getWindow().getScreenWidth() * 0.6,
				client.getWindow().getScreenHeight() * 0.6});
		context.getInput().setCursorPos(designMiddle[0], designMiddle[1]);
		for (int i = 0; i < 9; i++) {
			context.getInput().scroll(-1.0);
			context.waitTicks(1);
		}
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-99v-menu-name-style");
		context.runOnClient(client -> {
			client.gui.screen().onClose();
			RngConfig.get().nameLook = new dev.rngdropfx.chat.LookSettings(false, "#2B5BD7 #8FA8DA #F4F7FF", dev.rngdropfx.chat.TextFx.Effect.NONE);
		});
		context.waitTicks(3);

	}

	private static long diamondFinds(ClientGameTestContext context, String id) {
		return context.computeOnClient(client -> {
			dev.rngdropfx.profit.ProfitSession.Item item = dev.rngdropfx.profit.ProfitTrackers.total(
					dev.rngdropfx.profit.TrackerId.of(dev.rngdropfx.profit.Gather.DIAMOND)).items.get(id);
			return item == null ? 0L : item.count;
		});
	}

	/** Opens a chest menu with one item in it. */
	private static void openMenu(ClientGameTestContext context, String title, int slot, net.minecraft.world.item.ItemStack stack) {
		context.runOnClient(client -> {
			net.minecraft.world.SimpleContainer chest = new net.minecraft.world.SimpleContainer(27);
			chest.setItem(slot, stack);
			client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.ContainerScreen(
					net.minecraft.world.inventory.ChestMenu.threeRows(77, client.player.getInventory(), chest), client.player.getInventory(), Component.literal(title)));
		});
		context.waitTicks(6);
	}

	private static net.minecraft.world.item.ItemStack button(String name, String... lore) {
		net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND);
		stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(name));
		List<Component> lines = new java.util.ArrayList<>();
		for (String line : lore) {
			lines.add(Component.literal(line));
		}
		stack.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(lines));
		return stack;
	}

	private static void clickMenu(ClientGameTestContext context, int slot) {
		context.runOnClient(client -> {
			var screen = (net.minecraft.client.gui.screens.inventory.ContainerScreen) client.gui.screen();
			dev.rngdropfx.profit.ProfitTrackers.onMenuClick(screen, screen.getMenu().getSlot(slot));
		});
	}

	private static void sackLine(ClientGameTestContext context, TestSingleplayerContext world, String items) {
		world.getServer().runCommand("tellraw @a [{\"text\":\"[Sacks] +1 items\",\"hover_event\":{\"action\":\"show_text\",\"value\":"
				+ "\"Added items:\\n  " + items + " (Mining Sack)\"}}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(4);
	}

	/** What comes out of menus into the sacks or the inventory: bought, crafted, moved. None of it was found. */
	private static void menusAreNoFinds(ClientGameTestContext context, TestSingleplayerContext world) {
		String give = "give @a minecraft:diamond[minecraft:item_name=\"Diamond\",minecraft:custom_data={id:\"DIAMOND\"}] ";
		context.runOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.digForTest("diamond_ore", 6));
		long raw = diamondFinds(context, "DIAMOND");
		long enchanted = diamondFinds(context, "ENCHANTED_DIAMOND");
		// A buy order shift-clicked into the sacks, with five mined besides.
		openMenu(context, "Your Bazaar Orders", 10, button("BUY Enchanted Diamond", "Filled: 640/640 100%!", "", "You have 640 items to claim!"));
		clickMenu(context, 10);
		context.runOnClient(client -> client.gui.setScreen(null));
		sackLine(context, world, "+645 Enchanted Diamond");
		check(diamondFinds(context, "ENCHANTED_DIAMOND") == enchanted + 5, "a claimed buy order counted as a find: " + enchanted + ", then "
				+ diamondFinds(context, "ENCHANTED_DIAMOND"));
		// A Supercraft whose result goes into the sacks.
		openMenu(context, "Enchanted Diamond Recipe", 23, button("Supercraft"));
		clickMenu(context, 23);
		world.getServer().runCommand("tellraw @a \"You Supercrafted Enchanted Diamond x7!\"");
		world.getConnection().waitForClientboundPackets();
		context.runOnClient(client -> client.gui.setScreen(null));
		sackLine(context, world, "+7 Enchanted Diamond");
		check(diamondFinds(context, "ENCHANTED_DIAMOND") == enchanted + 5, "a Supercraft counted as a find: " + diamondFinds(context, "ENCHANTED_DIAMOND"));
		// Finds put into a sack and back to the menu before: the sack line tells of them again.
		waitMillis(context, 2_500L);
		world.getServer().runCommand(give + 40);
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 2_000L);
		check(diamondFinds(context, "DIAMOND") == raw + 40, "mined diamonds were not counted: " + raw + ", then " + diamondFinds(context, "DIAMOND"));
		openMenu(context, "Mining Sack", 10, button("Insert inventory"));
		world.getServer().runCommand("clear @a minecraft:diamond[minecraft:custom_data={id:\"DIAMOND\"}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(6);
		openMenu(context, "SkyBlock Menu", 10, button("Your Skills"));
		context.runOnClient(client -> client.gui.setScreen(null));
		sackLine(context, world, "+40 Diamond");
		check(diamondFinds(context, "DIAMOND") == raw + 40, "what was put into a sack counted twice: " + diamondFinds(context, "DIAMOND"));
		// Thrown out of the own inventory and picked up again.
		waitMillis(context, 2_500L);
		context.runOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.digForTest("diamond_ore", 6));
		world.getServer().runCommand(give + 20);
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 2_000L);
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(6);
		world.getServer().runCommand("clear @a minecraft:diamond[minecraft:custom_data={id:\"DIAMOND\"}]");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(6);
		context.runOnClient(client -> client.gui.setScreen(null));
		waitMillis(context, 3_500L);
		world.getServer().runCommand(give + 20);
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 2_000L);
		check(diamondFinds(context, "DIAMOND") == raw + 60, "what was thrown out and picked up again counted twice: " + raw + ", then "
				+ diamondFinds(context, "DIAMOND"));
		// Two things of one name are one line.
		check(context.computeOnClient(client -> dev.rngdropfx.items.SkyblockItemIndex.size() == 0
				|| dev.rngdropfx.items.SkyblockItemIndex.find("Cactus").id().equals("CACTUS")), "Cactus is taken for the builder's decoration");
	}

	/** Part 6: the profit trackers. */
	private static void profit(ClientGameTestContext context, TestSingleplayerContext world) {
		// 46. A Nucleus run first, for its tracker.
		nucleusRun(world);
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 2000L);
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.waitTicks(20);
		// Your own tracker counts items picked up into the inventory (with Hypixel's item ID)
		// and items that go into the sacks; finishing it asks for a name, and it is saved under that name.
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx profit start Gametest"));
		context.waitTicks(10);
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.customRunning()), "/rngfx profit start did not start the tracker");
		world.getServer().runCommand("give @a minecraft:coal[minecraft:custom_data={id:\"ENCHANTED_COAL\"}] 32");
		world.getServer().runCommand("give @a minecraft:diamond[minecraft:custom_data={id:\"JUDGEMENT_CORE\"}] 1");
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 2000L);
		check(context.computeOnClient(client -> {
			dev.rngdropfx.profit.ProfitSession.Item coal = dev.rngdropfx.profit.ProfitTrackers.custom().items.get("ENCHANTED_COAL");
			return coal != null && coal.count == 32;
		}), "picked-up items were not counted: " + context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.custom().items.keySet()));
		long beforeSacks = context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.custom().itemCount());
		world.getServer().runCommand("tellraw @a {\"text\":\"[Sacks] +1,280 items.\",\"color\":\"gold\",\"hover_event\":{\"action\":\"show_text\","
				+ "\"value\":\"Added items:\\n  +1,280 Enchanted Coal (Mining Sack)\"}}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(4);
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.custom().itemCount()) == beforeSacks + 1280,
				"the sack line was not counted: before " + beforeSacks + ", then "
						+ context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.custom().items.entrySet().stream()
								.map(entry -> entry.getValue().count + " " + entry.getKey()).toList()));
		// Items moved in a menu do not count: clearing and refilling while the inventory screen is open.
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(6);
		world.getServer().runCommand("give @a minecraft:coal[minecraft:custom_data={id:\"ENCHANTED_COAL\"}] 5");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(6);
		context.runOnClient(client -> client.gui.setScreen(null));
		waitMillis(context, 2500L);
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.custom().itemCount()) == beforeSacks + 1280,
				"items that came in while a menu was open were counted");
		waitMillis(context, 1500L);
		context.takeScreenshot("rngdropfx-99w-profit-hud-own");
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx profit finish"));
		context.waitTicks(16);
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.pending() != null), "finishing did not ask for a name");
		check(context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "finishing did not open the menu for the name");
		context.takeScreenshot("rngdropfx-99x-profit-save-prompt");
		int savedBefore = context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.saved().size());
		context.runOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.savePending("Gametest Lauf"));
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.saved().size()) == savedBefore + 1, "the tracker was not saved");
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.saved().get(0).name).equals("Gametest Lauf"),
				"the tracker lost its name");
		context.runOnClient(client -> menu(client).openTab("profit_saved"));
		context.waitTicks(12);
		context.takeScreenshot("rngdropfx-99y-profit-saved");
		// Every run is an entry of the Nucleus tracker, and nothing else is.
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.total(dev.rngdropfx.profit.TrackerId.NUCLEUS).runs) >= 1,
				"the Nucleus run was not counted");
		context.runOnClient(client -> {
			client.gui.screen().onClose();
			dev.rngdropfx.profit.ProfitTrackers.setAreaForTest(dev.rngdropfx.profit.ProfitArea.DEEP_CAVERNS);
		});
		waitMillis(context, 1500L);
		// The result of the run stays on the screen for ten seconds; then what you do goes first.
		waitMillis(context, 8000L);
		// Being in a place shows nothing; starting to mine diamonds does.
		context.runOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.digForTest("diamond_ore", 6));
		world.getServer().runCommand("give @a minecraft:diamond[minecraft:item_name=\"Enchanted Diamond\",minecraft:custom_data={id:\"ENCHANTED_DIAMOND\"}] 12");
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 2000L);
		check(context.computeOnClient(client -> {
			dev.rngdropfx.profit.ProfitTrackers.Shown profitShown = dev.rngdropfx.profit.ProfitTrackers.shown();
			return profitShown != null && dev.rngdropfx.profit.TrackerId.of(dev.rngdropfx.profit.Gather.DIAMOND).equals(profitShown.tracker())
					&& profitShown.session().items.containsKey("ENCHANTED_DIAMOND");
		}), "mining diamonds did not bring up the diamond tracker: " + context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.report()));
		context.takeScreenshot("rngdropfx-99z-profit-hud-diamond");
		// What /gfs brings is no profit.
		long diamonds = context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.shown().session().itemCount());
		context.runOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.onCommand("gfs ENCHANTED_DIAMOND 64"));
		world.getServer().runCommand("give @a minecraft:diamond[minecraft:item_name=\"Enchanted Diamond\",minecraft:custom_data={id:\"ENCHANTED_DIAMOND\"}] 64");
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 2000L);
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.shown().session().itemCount()) == diamonds, "items out of the sacks were counted");
		// The compactor in the sacks: 320 diamonds become two enchanted ones, which count once.
		waitMillis(context, 4000L);
		long before = context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.shown().session().itemCount());
		world.getServer().runCommand("tellraw @a [{\"text\":\"[Sacks] +400 items\",\"hover_event\":{\"action\":\"show_text\",\"value\":"
				+ "\"Added items:\\n  +400 Diamond (Mining Sack)\"}}]");
		world.getServer().runCommand("tellraw @a [{\"text\":\"[Sacks] \"},{\"text\":\"+2 items\",\"hover_event\":{\"action\":\"show_text\",\"value\":"
				+ "\"Added items:\\n  +2 Enchanted Diamond (Mining Sack)\"}},{\"text\":\", \"},{\"text\":\"-320 items\",\"hover_event\":{\"action\":\"show_text\",\"value\":"
				+ "\"Removed items:\\n  -320 Diamond (Mining Sack)\"}},{\"text\":\". (Last 30s.)\"}]");
		// A drill put into the inventory is no find, not even one forged a moment ago.
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:prismarine_shard[minecraft:item_name=\"Titanium Drill DR-X655\","
				+ "minecraft:custom_data={id:\"TITANIUM_DRILL_4\",uuid:\"0f0e0d0c-0b0a-4908-8706-050403020100\",timestamp:" + System.currentTimeMillis() + "L},"
				+ "minecraft:lore=[\"Mining Speed: +1,600\",\"\",\"Ability: Mining Speed Boost  RIGHT CLICK\",\"Grants +300% Mining Speed for\",\"20s.\",\"Cooldown: 120s\"]]");
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 2000L);
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.shown().session().itemCount()) == before + 82,
				"compacted items or the drill were counted: " + before + ", then " + context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.shown()
						.session().items.entrySet().stream().map(entry -> entry.getValue().count + " " + entry.getKey()).toList()));
		menusAreNoFinds(context, world);
		// The pickaxe ability's bar comes with the first blocks, not before.
		check(context.computeOnClient(client -> dev.rngdropfx.tools.PickaxeAbility.INSTANCE.shown() == null), "the ability bar shows without mining");
		context.runOnClient(client -> {
			dev.rngdropfx.profit.ProfitTrackers.digForTest("diamond_ore", 6);
			dev.rngdropfx.tools.PickaxeAbility.INSTANCE.digForTest();
		});
		context.waitTicks(10);
		check(context.computeOnClient(client -> dev.rngdropfx.tools.PickaxeAbility.INSTANCE.shown() != null
				&& dev.rngdropfx.tools.PickaxeAbility.INSTANCE.shown().ready()), "the ability bar is not ready: "
						+ context.computeOnClient(client -> dev.rngdropfx.tools.PickaxeAbility.INSTANCE.report()));
		context.takeScreenshot("rngdropfx-99z1a-pickaxe-ready");
		world.getServer().runCommand("tellraw @a \"You used your Mining Speed Boost Pickaxe Ability!\"");
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 1500L);
		check(context.computeOnClient(client -> dev.rngdropfx.tools.PickaxeAbility.INSTANCE.shown().active()), "the ability does not run");
		context.takeScreenshot("rngdropfx-99z1b-pickaxe-active");
		world.getServer().runCommand("tellraw @a \"Your Mining Speed Boost has expired!\"");
		world.getServer().runCommand("tellraw @a \"Your pickaxe ability is on cooldown for 48s.\"");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(6);
		context.takeScreenshot("rngdropfx-99z1c-pickaxe-loading");
		context.runOnClient(client -> client.gui.setScreen(new dev.rngdropfx.hud.HudEditorScreen(null)));
		context.waitTicks(6);
		context.takeScreenshot("rngdropfx-99z1d-pickaxe-editor");
		context.runOnClient(client -> client.gui.setScreen(null));
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:air");
		// The Rift, with its own currency; first until what comes in counts again.
		waitMillis(context, 4000L);
		context.runOnClient(client -> {
			dev.rngdropfx.profit.ProfitTrackers.setAreaForTest(dev.rngdropfx.profit.ProfitArea.RIFT);
			dev.rngdropfx.profit.ProfitTrackers.digForTest("dead_bush", 6);
		});
		world.getServer().runCommand("give @a minecraft:lapis_lazuli[minecraft:custom_data={id:\"TIMITE\"}] 5");
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 2000L);
		check(context.computeOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.shown().session().items.containsKey("TIMITE")), "the Rift's tracker did not show up");
		context.takeScreenshot("rngdropfx-99z2-profit-hud-rift");
		context.runOnClient(client -> {
			dev.rngdropfx.profit.ProfitTrackers.setAreaForTest(null);
			ProfitSamples.book();
			client.gui.setScreen(new RngMenuScreen(null));
			menu(client).openTab("profit_stats");
		});
		context.waitTicks(20);
		context.takeScreenshot("rngdropfx-99z3-profit-stats");
		double[] statsMiddle = context.computeOnClient(client -> new double[] {client.getWindow().getScreenWidth() * 0.6,
				client.getWindow().getScreenHeight() * 0.6});
		context.getInput().setCursorPos(statsMiddle[0], statsMiddle[1]);
		for (int page = 4; page <= 5; page++) {
			for (int i = 0; i < 5; i++) {
				context.getInput().scroll(-1.0);
				context.waitTicks(1);
			}
			context.waitTicks(12);
			context.takeScreenshot("rngdropfx-99z" + page + "-profit-stats-more");
		}
		context.runOnClient(client -> menu(client).openTab("profit_areas"));
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-99z6-profit-trackers");
		// The runs of the Nucleus, one by one.
		context.getInput().setCursorPos(640.0, 497.0);
		context.waitTicks(3);
		context.getInput().pressMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		for (int i = 0; i < 6; i++) {
			context.getInput().scroll(-1.0);
			context.waitTicks(1);
		}
		context.waitTicks(12);
		context.takeScreenshot("rngdropfx-99z7-profit-nucleus-runs");
		context.runOnClient(client -> client.gui.screen().onClose());
		waitMillis(context, 1500L);
		// Only the run's result may still stand there, for its minute.
		check(context.computeOnClient(client -> {
			dev.rngdropfx.profit.ProfitTrackers.Shown left = dev.rngdropfx.profit.ProfitTrackers.shown();
			return left == null || dev.rngdropfx.profit.TrackerId.NUCLEUS.equals(left.tracker());
		}), "a tracker stayed on the screen without an action");
		context.runOnClient(client -> dev.rngdropfx.profit.ProfitTrackers.setAreaForTest(null));
	}

	/** Waits this long by the clock: the test's ticks can be shorter than a twentieth of a second, the trackers go by the time. */
	private static void waitMillis(ClientGameTestContext context, long millis) {
		long end = System.currentTimeMillis() + millis;
		while (System.currentTimeMillis() < end) {
			context.waitTicks(2);
		}
	}

	private static final String WORM = "tellraw @a {\"text\":\"You hear the sound of something approaching...\",\"color\":\"gray\",\"italic\":true}";

	private static void worm(ClientGameTestContext context, TestSingleplayerContext world, String full, String hurt) {
		world.getServer().runCommand(WORM);
		world.getServer().runCommand("execute at @p run summon minecraft:armor_stand ~4 ~ ~4 {Tags:[\"worm\"],Invisible:1b,NoGravity:1b,CustomNameVisible:1b,"
				+ "CustomName:\"" + full + "\"}");
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 1_500L);
		world.getServer().runCommand("data merge entity @e[type=minecraft:armor_stand,tag=worm,limit=1] {CustomName:\"" + hurt + "\"}");
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 1_000L);
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.isPlaying()), "an animation plays while the worm is alive");
		world.getServer().runCommand("kill @e[type=minecraft:armor_stand,tag=worm]");
		world.getConnection().waitForClientboundPackets();
	}

	/** Every Scatha you kill gets the short missed shot, a Stoneworm nothing; and a pet without a line in the chat is found. */
	private static void scathaKills(ClientGameTestContext context, TestSingleplayerContext world) {
		worm(context, world, "[Lv175] Stoneworm 5/5❤", "[Lv175] Stoneworm 1/5❤");
		waitMillis(context, 4_000L);
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.isPlaying()), "a Stoneworm played an animation");
		int before = context.computeOnClient(client -> DropStats.sessionTotal());
		context.runOnClient(client -> RngConfig.get().durationMultiplier = 3.0F);
		worm(context, world, "[Lv181] Scatha 10/10❤", "[Lv181] Scatha 1/10❤");
		for (long end = System.currentTimeMillis() + 10_000L; System.currentTimeMillis() < end
				&& !context.computeOnClient(client -> AnimationManager.INSTANCE.isPlaying()); ) {
			context.waitTicks(2);
		}
		check("ScathaAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no missed shot for the killed Scatha");
		String[] parts = {"AIM", "BULLET", "HEADSHOT", "OUTRO"};
		waitForShot(context, parts, "AIM");
		context.waitTicks(20);
		checkNotBlack(context.takeScreenshot("rngdropfx-68a-scatha-kill-aim"));
		waitForShot(context, parts, "BULLET");
		context.waitTicks(10);
		checkNotBlack(context.takeScreenshot("rngdropfx-68b-scatha-kill-bullet"));
		waitForShot(context, parts, "HEADSHOT");
		for (int i = 0; i < 5; i++) {
			context.waitTicks(i == 0 ? 3 : 9);
			checkNotBlack(context.takeScreenshot("rngdropfx-68c-scatha-kill-missed-" + i));
		}
		for (int i = 0; i < 300 && context.computeOnClient(client -> AnimationManager.INSTANCE.isPlaying()); i++) {
			context.waitTicks(2);
		}
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.isPlaying()), "the missed shot did not end");
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == before, "a killed Scatha was counted as a drop");

		// The key changes the size of all films, also of the one that plays.
		context.runOnClient(client -> AnimationManager.INSTANCE.triggerScathaKill());
		waitForShot(context, parts, "AIM");
		boolean big = context.computeOnClient(client -> RngConfig.get().isFullscreen(AnimationKind.SCATHA));
		for (int press = 0; press < 2; press++) {
			context.getInput().pressKey(GLFW.GLFW_KEY_F9);
			context.waitTicks(6);
			boolean now = press == 1 ? big : !big;
			check(context.computeOnClient(client -> RngConfig.get().isFullscreen(AnimationKind.SCATHA) == now
					&& RngConfig.get().isFullscreen(AnimationKind.CRASH) == now && !RngConfig.get().isFullscreen(AnimationKind.BANNER)),
					"the key did not change the size of the films");
			context.takeScreenshot("rngdropfx-68d-film-size-" + (now ? "big" : "small"));
		}
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().fullscreen.clear();
		});

		// A pet nobody told of, in the Crystal Hollows; one that the chat told of plays once.
		world.getServer().runCommand("scoreboard objectives add hollows dummy \"SKYBLOCK\"");
		world.getServer().runCommand("scoreboard objectives setdisplay sidebar hollows");
		world.getServer().runCommand("scoreboard players set place hollows 1");
		world.getServer().runCommand("scoreboard players display name place hollows \"Crystal Hollows\"");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(4);
		// Outside of Hypixel the mod does not look at the sidebar by itself.
		context.runOnClient(dev.rngdropfx.detect.AreaDetector::update);
		// Whatever is there on arrival is no drop.
		waitMillis(context, 2_500L);
		check(context.computeOnClient(client -> dev.rngdropfx.detect.AreaDetector.area()) == DropCategory.MINING, "the Crystal Hollows were not found in the sidebar");
		giveScatha(world, 1);
		waitMillis(context, 4_000L);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 1, "a pet without a line in the chat was not found");
		check("ScathaAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "a pet without a line in the chat played nothing");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		// The same pet told in two ways within five seconds is one drop, so the next one comes later.
		waitMillis(context, 6_000L);
		giveScatha(world, 2);
		context.waitTicks(4);
		world.getServer().runCommand("tellraw @a {\"text\":\"PET DROP! \",\"color\":\"gold\",\"bold\":true,\"extra\":[{\"text\":\"Scatha\",\"color\":\"white\",\"bold\":false}]}");
		waitMillis(context, 4_000L);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 2, "a pet that the chat told of was counted twice");
		waitMillis(context, 2_000L);
		world.getServer().runCommand("clear @a minecraft:player_head");
		world.getServer().runCommand("scoreboard objectives remove hollows");
		context.runOnClient(client -> {
			dev.rngdropfx.detect.AreaDetector.reset();
			AnimationManager.INSTANCE.clear();
			RngConfig.get().durationMultiplier = 1.0F;
		});
		context.waitTicks(30);
	}

	private static void giveScatha(TestSingleplayerContext world, int number) {
		world.getServer().runCommand("give @a minecraft:player_head[minecraft:custom_name={\"text\":\"[Lvl 1] \",\"color\":\"gray\",\"italic\":false,"
				+ "\"extra\":[{\"text\":\"Scatha\",\"color\":\"white\"}]},minecraft:custom_data={id:\"PET\",uuid:\"scatha-" + number + "\"}]");
		world.getConnection().waitForClientboundPackets();
	}

	private static final String DRAGON_PET_DROP = "tellraw @a {\"text\":\"PET DROP! \",\"color\":\"gold\",\"bold\":true,"
			+ "\"extra\":[{\"text\":\"Ender Dragon\",\"color\":\"gold\",\"bold\":false},"
			+ "{\"text\":\" (+312% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}";

	/** A Titanoboa on the hook: its cutscene leaves you alone until the boa is dead. */
	private static void rareMob(ClientGameTestContext context, TestSingleplayerContext world) {
		// What somebody else in the lobby fishes up is not yours.
		int others = context.computeOnClient(client -> DropStats.sessionTotal());
		world.getServer().runCommand("tellraw @a {\"text\":\"WOAH! [MVP+] Some_Fisher summoned a Reindrake from the depths!\",\"color\":\"aqua\"}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == others, "the Reindrake of somebody else was counted");
		String line = "tellraw @a {\"text\":\"A massive Titanoboa surfaces. Its body stretches as far as the eye can see.\",\"color\":\"red\",\"bold\":true}";
		int before = context.computeOnClient(client -> DropStats.sessionTotal());
		world.getServer().runCommand(line);
		world.getServer().runCommand("execute at @p run summon minecraft:armor_stand ~4 ~ ~4 {Tags:[\"boa\"],Invisible:1b,NoGravity:1b,CustomNameVisible:1b,"
				+ "CustomName:\"[Lv176] Titanoboa 20/20❤\"}");
		world.getConnection().waitForClientboundPackets();
		waitMillis(context, 4_000L);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 1, "the Titanoboa was not counted");
		check(!context.computeOnClient(client -> AnimationManager.INSTANCE.isPlaying()), "an animation plays while the Titanoboa is still alive");
		context.takeScreenshot("rngdropfx-81a-titanoboa-alive");
		world.getServer().runCommand("data merge entity @e[type=minecraft:armor_stand,tag=boa,limit=1] {CustomName:\"[Lv176] Titanoboa 0/20❤\"}");
		world.getServer().runCommand("kill @e[type=minecraft:armor_stand,tag=boa]");
		for (long end = System.currentTimeMillis() + 10_000L; System.currentTimeMillis() < end
				&& !context.computeOnClient(client -> AnimationManager.INSTANCE.isPlaying()); ) {
			context.waitTicks(2);
		}
		check("Cutscene".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "no cutscene after the Titanoboa died");
		context.waitTicks(30);
		context.takeScreenshot("rngdropfx-81b-titanoboa-dead");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.waitTicks(10);
	}

	/** The long Phoenix film: off until its switch is on, then your drop plays it from the flight to the pet. */
	private static void singularity(ClientGameTestContext context, TestSingleplayerContext world, String self) {
		context.runOnClient(client -> {
			check(!new RngConfig().phoenixSingularity, "the long Phoenix film is on before anybody chose it");
			RngConfig.get().setFullscreen(AnimationKind.PHOENIX, true);
			RngConfig.get().phoenixSingularity = true;
		});
		world.getServer().runCommand(phoenixLine(self));
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		check("PhoenixRebirth".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "the switch did not choose the long Phoenix film");
		// First the picture turns black and stays so until the phoenix has cried and its wings come near.
		waitForPhase(context, "WINGS");
		checkBlack(context.takeScreenshot("rngdropfx-40a-singularity-dark"));
		waitForPhase(context, "FLIGHT");
		context.waitTicks(29);
		checkNotBlack(context.takeScreenshot("rngdropfx-40b-singularity-flight"), IN_BLACK_SPACE);
		waitForPhase(context, "BIRTH");
		context.waitTicks(30);
		checkNotBlack(context.takeScreenshot("rngdropfx-40c-singularity-birth"), IN_BLACK_SPACE);
		waitForPhase(context, "FEED");
		context.waitTicks(40);
		checkNotBlack(context.takeScreenshot("rngdropfx-40d-singularity-feed"), IN_BLACK_SPACE);
		waitForPhase(context, "COLLAPSE");
		// Before it is only a point of light.
		context.waitTicks(8);
		checkNotBlack(context.takeScreenshot("rngdropfx-40e-singularity-collapse"), IN_BLACK_SPACE);
		waitForPhase(context, "NOVA");
		context.waitTicks(10);
		checkNotBlack(context.takeScreenshot("rngdropfx-40f-singularity-nova"));
		waitForPhase(context, "REBIRTH");
		context.waitTicks(40);
		checkNotBlack(context.takeScreenshot("rngdropfx-40g-singularity-rebirth"), IN_BLACK_SPACE);
		waitForPhase(context, "REVEAL");
		context.waitTicks(36);
		checkNotBlack(context.takeScreenshot("rngdropfx-40h-singularity-reveal"), IN_BLACK_SPACE);
		for (int i = 0; i < 200 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
			context.waitTicks(2);
		}
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the long Phoenix film did not end");
		// Its test command plays the film it names; the skip key ends it.
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation phoenix flight"));
		context.waitTicks(4);
		check("PhoenixAnimation".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "the command did not play the flight");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().phoenixSingularity = false;
			client.player.connection.sendCommand("rngmation phoenix singularity");
		});
		waitForPhase(context, "FLIGHT");
		check("PhoenixRebirth".equals(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind())), "the command did not play the long film");
		context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
		// It fades out where it is, long before its end. The key may take a moment on a computer that is busy.
		for (int i = 0; i < 40 && !context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(); i++) {
			context.waitTicks(2);
		}
		check(context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind()).isEmpty(), "the skip key did not end the long Phoenix film");
	}

	/** The mod speaks the language its button says, whatever the game speaks; and every area has a page. */
	private static void languageAndAreas(ClientGameTestContext context) {
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(6);
		context.runOnClient(client -> menu(client).openTab("general"));
		context.waitTicks(8);
		context.takeScreenshot("rngdropfx-33b-menu-language");
		// The mod's own pointer is part of every screen's picture, and gone with its command.
		context.getInput().setCursorPos(640, 300);
		context.waitTicks(3);
		check(context.computeOnClient(client -> dev.rngdropfx.ui.OwnCursor.isDrawn()), "the mod does not draw its mouse pointer");
		context.takeScreenshot("rngdropfx-33d-own-cursor");
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx cursor off"));
		context.waitTicks(3);
		check(!context.computeOnClient(client -> dev.rngdropfx.ui.OwnCursor.isDrawn()), "the mouse pointer is still drawn after it was switched off");
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx cursor on"));
		context.waitTicks(3);
		check(context.computeOnClient(client -> dev.rngdropfx.ui.OwnCursor.isDrawn()), "the mouse pointer did not come back");
		String[][] expected = {{"GERMAN", "Angeln"}, {"ENGLISH", "Fishing"}, {"GAME", "Fishing"}};
		for (String[] language : expected) {
			context.runOnClient(client -> {
				RngConfig.get().language = language[0];
				String text = Component.translatable("rngdropfx.menu.tab.fishing").getString();
				check(language[1].equals(text), "in " + language[0] + " the fishing page is called " + text);
				check("Options".equals(Component.translatable("menu.options").getString().replace("...", "")), "the language of the game changed too");
			});
		}
		for (String area : List.of("sven", "inferno", "riftstalker", "kuudra", "crimson_isle", "zealots", "diana", "fishing", "trophy_fishing", "mining",
				"garden", "rift", "pets")) {
			context.runOnClient(client -> menu(client).openTab(area));
			context.waitTicks(2);
			check(context.computeOnClient(client -> menu(client).tabVisible(area)), "the page " + area + " is not in the sidebar");
		}
		context.runOnClient(client -> menu(client).openTab("diana"));
		context.waitTicks(12);
		context.takeScreenshot("rngdropfx-33c-menu-area-planned");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(3);
		check(!context.computeOnClient(client -> dev.rngdropfx.ui.OwnCursor.isDrawn()), "the mouse pointer is drawn while playing");
	}

	private static String phoenixLine(String name) {
		return "tellraw @a [{\"text\":\"Wow! \",\"color\":\"light_purple\",\"bold\":true},"
				+ "{\"text\":\"" + name + "\",\"color\":\"aqua\",\"bold\":false},"
				+ "{\"text\":\" found a \",\"color\":\"light_purple\",\"bold\":false},"
				+ "{\"text\":\"Phoenix\",\"color\":\"red\",\"bold\":false},"
				+ "{\"text\":\" pet!\",\"color\":\"light_purple\",\"bold\":false}]";
	}

	private static String readFile(java.nio.file.Path file) {
		try {
			return java.nio.file.Files.readString(file, java.nio.charset.StandardCharsets.UTF_8);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static void writeFile(java.nio.file.Path file, String text) {
		try {
			java.nio.file.Files.writeString(file, text, java.nio.charset.StandardCharsets.UTF_8);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	/** The HUD size written in a shared settings file. */
	private static float sharedHudScale(java.nio.file.Path file) {
		return com.google.gson.JsonParser.parseString(readFile(file)).getAsJsonObject().get("hudScale").getAsFloat();
	}

	/** Place of a HUD part in the open HUD editor: x, y, width, height, scale (GUI pixels). */
	private static float[] editorBox(ClientGameTestContext context, dev.rngdropfx.hud.HudPart part) {
		return context.computeOnClient(client -> {
			if (!(client.gui.screen() instanceof dev.rngdropfx.hud.HudEditorScreen editor)) {
				throw new AssertionError("the HUD editor is not open");
			}
			dev.rngdropfx.hud.HudLayout.Box box = editor.box(part);
			return new float[] {box.x(), box.y(), box.width(), box.height(), box.scale()};
		});
	}

	/** Drags a HUD part in the editor with the real mouse so its top left corner goes to (x, y) in GUI pixels. */
	private static void dragInEditorTo(ClientGameTestContext context, dev.rngdropfx.hud.HudPart part, float x, float y) {
		float[] box = editorBox(context, part);
		double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		dragInEditor(context, part, (x - box[0]) * scale, (y - box[1]) * scale);
	}

	/** Drags a HUD part in the editor with the real mouse, by (dx, dy) window pixels, in a few steps. */
	private static void dragInEditor(ClientGameTestContext context, dev.rngdropfx.hud.HudPart part, double dx, double dy) {
		float[] box = editorBox(context, part);
		double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		context.getInput().setCursorPos((box[0] + box[2] / 2.0) * scale, (box[1] + box[3] / 2.0) * scale);
		context.waitTicks(2);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(1);
		for (int step = 0; step < 6; step++) {
			context.getInput().moveCursor(dx / 6.0, dy / 6.0);
			context.waitTicks(1);
		}
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	/** Moves the real mouse to one switch of a row with two switches and clicks it. */
	private static void clickSwitch(ClientGameTestContext context, String title, int index) {
		double[] point = context.computeOnClient(client -> {
			int[] gui = menu(client).locateSwitch(title, index);
			if (gui == null) {
				return null;
			}
			double scale = client.getWindow().getGuiScale();
			return new double[] {(gui[0] + 0.5) * scale, (gui[1] + 0.5) * scale};
		});
		check(point != null, "switch not visible: " + title);
		context.getInput().setCursorPos(point[0], point[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	/** Waits until the running film reaches this shot or any later one of {@code order}. */
	private static void waitForShot(ClientGameTestContext context, String[] order, String shot) {
		int target = java.util.Arrays.asList(order).indexOf(shot);
		for (int i = 0; i < 400; i++) {
			String phase = context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase());
			if (java.util.Arrays.asList(order).indexOf(phase) >= target) {
				return;
			}
			context.waitTick();
		}
		throw new AssertionError("the film never reached " + shot + " (it is at \"" + context.computeOnClient(client -> AnimationManager.INSTANCE.currentPhase()) + "\")");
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

	/** Moves the real mouse to a sidebar group's header and clicks it. */
	private static void clickCategory(ClientGameTestContext context, String name) {
		double[] point = context.computeOnClient(client -> {
			int[] gui = menu(client).locateCategory(name);
			if (gui == null) {
				return null;
			}
			double scale = client.getWindow().getGuiScale();
			return new double[] {(gui[0] + 0.5) * scale, (gui[1] + 0.5) * scale};
		});
		check(point != null, "sidebar group not visible: " + name);
		context.getInput().setCursorPos(point[0], point[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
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

	/** The Tiki tower plays the mod's own music; a resource pack with a song replaces it, one with a wrong file does not. */
	private static void tikiMusic(ClientGameTestContext context) {
		byte[] own = context.computeOnClient(client -> {
			try (InputStream in = client.getResourceManager().open(Identifier.fromNamespaceAndPath("rngdropfx", "sounds/tiki_lagoon.ogg"))) {
				return in.readAllBytes();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		});
		int[] samples = new int[1];
		try (JOrbisAudioStream stream = new JOrbisAudioStream(new ByteArrayInputStream(own))) {
			check(stream.getFormat().getChannels() == 2, "the music is not in stereo");
			while (stream.readChunk(sample -> samples[0]++)) {
				// Counts the samples of the whole piece.
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		check(samples[0] > 2 * 44100 * 35, "the game reads only " + samples[0] + " samples of the music");
		playTiki(context, TikiSong.Source.OWN);

		Path pack = context.computeOnClient(client -> client.getResourcePackDirectory()).resolve("tiki-song");
		Path song = pack.resolve("assets/rngdropfx/sounds/tiki_tiki.ogg");
		try {
			Files.createDirectories(song.getParent());
			Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\": {\"description\": \"Tiki Tiki\", \"min_format\": 88, \"max_format\": 88}}");
			Files.write(song, own);
			usePack(context, true);
			playTiki(context, TikiSong.Source.FILE);
			context.runOnClient(client -> RngConfig.get().tikiSong = false);
			playTiki(context, TikiSong.Source.OWN);
			context.runOnClient(client -> RngConfig.get().tikiSong = true);
			Files.writeString(song, "ID3 an mp3 that was only renamed");
			playTiki(context, TikiSong.Source.BROKEN);
			usePack(context, false);
			playTiki(context, TikiSong.Source.OWN);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void playTiki(ClientGameTestContext context, TikiSong.Source expected) {
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			client.player.connection.sendCommand("rngfx tiki dye");
		});
		waitForPhase(context, "ROW1");
		TikiSong.Source playing = context.computeOnClient(client -> TikiSong.nowPlaying());
		check(playing == expected, "the tower plays " + playing + " instead of " + expected);
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		context.waitTicks(4);
	}

	/** Switches the test's resource pack on or off and waits until the game has read everything again. */
	private static void usePack(ClientGameTestContext context, boolean on) {
		CompletableFuture<Void> done = context.computeOnClient(client -> {
			client.getResourcePackRepository().reload();
			if (on) {
				check(client.getResourcePackRepository().addPack("file/tiki-song"), "the game does not know the test's resource pack");
			} else {
				client.getResourcePackRepository().removePack("file/tiki-song");
			}
			return client.reloadResourcePacks();
		});
		for (int i = 0; i < 600 && !done.isDone(); i++) {
			context.waitTick();
		}
		check(done.isDone(), "the resource packs did not load");
		context.waitTicks(40);
	}

	/**
	 * The mod looks at its films as the player sees them. Here a green veil lies over a film on purpose. One that comes
	 * from the film's shaders is gone at once, because the film is then drawn plainly. One that comes from somewhere else
	 * is told apart, and the films keep their look.
	 */
	private static void filmColours(ClientGameTestContext context) {
		float[] right = playUntil(context, false, false, FilmColours.RIGHT);
		check(right[0] < 1.15F, "a film is " + right[0] + " times as green as its scene");
		check(Math.abs(right[1] - 1.0F) < 0.08F, "a grey of the film is " + right[1] + " times as green on the screen");
		context.waitTicks(20);
		checkNotGreen(context.takeScreenshot("rngdropfx-101-film-colours"));

		playUntil(context, true, false, FilmColours.TINTED);
		check(context.computeOnClient(client -> !RngConfig.get().filmFault.isEmpty()), "the green films were not written down for the next start");
		// Now it looks at the film that is drawn plainly.
		context.waitTicks(60);
		check(context.computeOnClient(client -> FilmStage.colours()) == FilmColours.TINTED, "the films got their shaders back though they are green");
		checkNotGreen(context.takeScreenshot("rngdropfx-102-film-drawn-plainly"));

		playUntil(context, false, true, FilmColours.VEILED);
		check(context.computeOnClient(client -> RngConfig.get().filmFault.isEmpty()), "the films were blamed for a veil that is not theirs");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			GreenVeil.onScreen = false;
			FilmStage.tryAgain();
		});
		context.waitTicks(4);
		check(context.computeOnClient(client -> FilmStage.isWorking()), "the film stage failed while its colours were checked");
	}

	/** Plays a film, with a green veil or without, until the mod has made up its mind about the colours. */
	private static float[] playUntil(ClientGameTestContext context, boolean veilInFilm, boolean veilOnScreen, FilmColours expected) {
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().filmLook = true;
			RngConfig.get().filmQuality = "HIGH";
			RngConfig.get().setFullscreen(AnimationKind.SCATHA, true);
			GreenVeil.inFilm = veilInFilm;
			GreenVeil.onScreen = veilOnScreen;
			FilmStage.tryAgain();
			AnimationManager.INSTANCE.triggerScatha(RngCommands.scathaSample(), 1);
		});
		for (int i = 0; i < 200; i++) {
			context.waitTicks(1);
			if (context.computeOnClient(client -> FilmStage.colours() == expected && !Float.isNaN(FilmStage.lastCheck()[1]))) {
				return context.computeOnClient(client -> FilmStage.lastCheck());
			}
		}
		throw new AssertionError("the check of the colours says " + context.computeOnClient(client -> String.join("; ", FilmStage.report())) + ", not " + expected);
	}

	/** The Scatha's cave is violet: green lies between red and blue in it, never above them. */
	private static void checkNotGreen(Path screenshot) {
		long red = 0L;
		long green = 0L;
		long blue = 0L;
		try (InputStream in = Files.newInputStream(screenshot); NativeImage image = NativeImage.read(in)) {
			for (int y = 0; y < image.getHeight(); y += 4) {
				for (int x = 0; x < image.getWidth(); x += 4) {
					int color = image.getPixel(x, y);
					red += color >> 16 & 255;
					green += color >> 8 & 255;
					blue += color & 255;
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		check(green * 2L < red + blue, "a green veil over " + screenshot.getFileName());
	}

	/** The pause between the kill of the Voidgloom and its drop: nothing at all on the whole screen. */
	private static void checkBlack(Path screenshot) {
		try (InputStream in = Files.newInputStream(screenshot); NativeImage image = NativeImage.read(in)) {
			for (int y = 0; y < image.getHeight(); y += 4) {
				for (int x = 0; x < image.getWidth(); x += 4) {
					check((image.getPixel(x, y) & 0xF8F8F8) == 0, "the pause in " + screenshot.getFileName() + " is not black at " + x + ", " + y);
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** The Phoenix film plays in black space on purpose: there only the bird, the embers and the ring give light. */
	private static final int IN_BLACK_SPACE = 5;

	/** A film may be dark, but never a black picture: a fifth of what lies between its bars must show something. */
	private static void checkNotBlack(Path screenshot) {
		checkNotBlack(screenshot, 20);
	}

	/** @param percent how much of the picture must show something */
	private static void checkNotBlack(Path screenshot, int percent) {
		int seen = 0;
		int all = 0;
		try (InputStream in = Files.newInputStream(screenshot); NativeImage image = NativeImage.read(in)) {
			for (int y = image.getHeight() / 7; y < image.getHeight() * 6 / 7; y += 3) {
				for (int x = 0; x < image.getWidth(); x += 3) {
					int color = image.getPixel(x, y);
					all++;
					if ((color >> 16 & 255) * 3 + (color >> 8 & 255) * 6 + (color & 255) > 240) {
						seen++;
					}
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		check(seen * 100L >= (long) percent * all, "a black picture: " + screenshot.getFileName() + " (" + 100 * seen / Math.max(1, all) + "% of it shows something)");
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
