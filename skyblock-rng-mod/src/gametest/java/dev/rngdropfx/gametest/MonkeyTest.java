package dev.rngdropfx.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.forge.ForgeState;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.hud.HudEditorScreen;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.tools.DonExpresso;
import dev.rngdropfx.tools.PickaxeAbility;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Looks for mistakes nobody thought of: clicks, drags, scrolls and types at random on every page of the menu and in the
 * HUD editor, in windows of several sizes, and feeds the chat, the action bar and the tab list with mangled lines. Runs
 * only with {@code -Drngdropfx.monkey=<seed>}; {@code -Drngdropfx.monkey.steps} says how long,
 * {@code -Drngdropfx.monkey.lines} names a file with more lines.
 */
public final class MonkeyTest implements FabricClientGameTest {
	private static final String[] LINES = {
		"RARE DROP! (Judgement Core) (+215% ✯ Magic Find)", "PRAY TO RNGESUS DROP! (Warden Heart) (+300% ✯ Magic Find!)", "CRAZY RARE DROP! Beheaded Horror",
		"PET DROP! Scatha (+120% ✯ Magic Find)", "[NPC] Don Expresso: hello", "Don Expresso is leaving in 5 minutes!", "MITHRIL GOURMAND STARTED!",
		"You used your Pickobulus Pickaxe Ability!", "Mining Speed Boost is now available!", "Your pickaxe ability is on cooldown for 57s.",
		"[Sacks] +1,280 items, -64 items. (Last 30s.)", "☯ Steve placed a Summoning Eye! (3/8)", "You placed a Summoning Eye! Brace yourselves! (8/8)",
		"SUPERIOR DRAGON DOWN!", "The Superior Dragon has spawned!", "CRYSTAL NUCLEUS LOOT BUNDLE", "  Jade Dye", "  Gemstone Powder x12,345", "✦ You placed the Jade Crystal!",
		"SLAYER QUEST COMPLETE!", "SLAYER QUEST FAILED!", "SLAYER QUEST STARTED!", "GOOD CATCH! You caught 12,000 Coins!", "WOW! Steve found a Jade Dye!",
		"You hear the sound of something approaching...", "TROPHY FISH! You caught a Golden Fish DIAMOND.", "+45.2 Mining (12,345,678/0)", "12,345/12,345❤     812❈ Defense     2,000/2,000✎ Mana",
		"Forges:", "1) Refined Diamond: 3h 12m", "2) Titanium Drill DR-X655: Ready!", "3) EMPTY", "4) LOCKED", "Profile: Mango ♲", "Area: Dwarven Mines", "Pickaxe Ability:",
		"Pickobulus: 43s", "Info"};
	private static final String[] BITS = {"", " ", "§", "§k", "§x§1", "(", ")", "[", "]", "+", "-", "%", ":", "!", "x", "99999999999999999999999", "-1", "0", "1,,,", "½", "✯", "\uD83D\uDE00", "\n",
		"\\", "$1", "NaN", "İ", "ß", "XX", "Shard", "Dye", "Rune III", "(Lvl 100)", "[Lvl 1]", "d", "s", "/"};
	private static final int[] KEYS = {GLFW.GLFW_KEY_TAB, GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_BACKSPACE,
		GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_HOME, GLFW.GLFW_KEY_END, GLFW.GLFW_KEY_PAGE_DOWN, GLFW.GLFW_KEY_PAGE_UP, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_X,
		GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_ESCAPE};
	private static final String TEXT = "abcde 0123,.-#äß%&()[]ÄÖ+\"'/";
	private static final int[][] WINDOWS = {{1280, 720, 2}, {854, 480, 2}, {640, 480, 2}, {1280, 720, 3}, {1280, 720, 1}, {320, 240, 1}, {1000, 300, 2}};

	private Random random;
	private long clicks;

	@Override
	public void runTest(ClientGameTestContext context) {
		String seed = System.getProperty("rngdropfx.monkey", "");
		if (seed.isBlank()) {
			return;
		}
		random = new Random(Long.parseLong(seed));
		int steps = Integer.getInteger("rngdropfx.monkey.steps", 1500);
		List<String> lines = new ArrayList<>(List.of(LINES));
		String file = System.getProperty("rngdropfx.monkey.lines", "");
		if (!file.isBlank()) {
			try {
				lines.addAll(Files.readAllLines(Path.of(file)));
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		}
		context.runOnClient(client -> RngConfig.get().onlyOnHypixel = false);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			brokenFilm(context);
			// Only what fails from here on is a mistake.
			List<String> onPurpose = context.computeOnClient(client -> dev.rngdropfx.Guard.failures());
			context.runOnClient(client -> chat(lines, 6000));
			List<String> tabs = RngMenuScreen.tabNames();
			for (int step = 0; step < steps; step++) {
				if (step % (steps / WINDOWS.length + 1) == 0) {
					int[] window = WINDOWS[step / (steps / WINDOWS.length + 1)];
					context.runOnClient(client -> client.options.guiScale().set(window[2]));
					context.getInput().resizeWindow(window[0], window[1]);
					context.waitTicks(3);
				}
				int now = step;
				context.runOnClient(client -> {
					RngConfig.get().onlyOnHypixel = false;
					if (now % 60 == 0) {
						client.gui.setScreen(null);
						AnimationManager.INSTANCE.clear();
					}
					if (client.gui.screen() == null) {
						if (now / 60 % 6 == 5) {
							client.gui.setScreen(new HudEditorScreen(null));
						} else {
							RngMenuScreen menu = new RngMenuScreen(null);
							client.gui.setScreen(menu);
							menu.openTab(tabs.get(random.nextInt(tabs.size())));
						}
					}
					for (int i = 0; i < 4 && client.gui.screen() != null; i++) {
						act(client, client.gui.screen());
					}
					chat(lines, 1);
				});
				context.waitTick();
			}
			context.runOnClient(client -> client.gui.setScreen(null));
			context.waitTicks(5);
			List<String> failed = new ArrayList<>(context.computeOnClient(client -> dev.rngdropfx.Guard.failures()));
			failed.removeAll(onPurpose);
			System.out.println("MONKEY seed " + seed + ": " + steps + " steps, " + clicks + " actions, failed parts: " + failed);
			if (!failed.isEmpty()) {
				throw new AssertionError("The monkey broke: " + failed);
			}
		}
	}

	/** A film that breaks while it is drawn: the game goes on, and the drop is shown as a banner. */
	private static void brokenFilm(ClientGameTestContext context) {
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().revenant = true;
			DropPipeline.playTest(new DropEvent(DropTier.CRAZY_RARE, DropCategory.SLAYER_REVENANT, "CRAZY RARE DROP!", "Beheaded Horror", 0xFFAA00, "", ""));
		});
		context.waitTicks(3);
		context.runOnClient(client -> {
			try {
				java.lang.reflect.Field current = AnimationManager.class.getDeclaredField("current");
				current.setAccessible(true);
				Object film = current.get(AnimationManager.INSTANCE);
				if (film == null) {
					throw new AssertionError("The drop plays nothing");
				}
				Object broken = java.lang.reflect.Proxy.newProxyInstance(AnimationManager.class.getClassLoader(), new Class<?>[] {current.getType()},
						(proxy, method, args) -> {
							if (method.getName().equals("render")) {
								throw new IllegalStateException("on purpose, for the test");
							}
							method.setAccessible(true);
							return method.invoke(film, args);
						});
				current.set(AnimationManager.INSTANCE, broken);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		context.waitTicks(20);
		context.takeScreenshot("rngdropfx-broken-film");
		String shown = context.computeOnClient(client -> {
			try {
				java.lang.reflect.Field current = AnimationManager.class.getDeclaredField("current");
				current.setAccessible(true);
				return String.valueOf(current.get(AnimationManager.INSTANCE));
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		System.out.println("MONKEY after a broken film: " + shown + ", failed parts " + dev.rngdropfx.Guard.failures());
		if (!shown.contains("DropAnimation")) {
			throw new AssertionError("A film that breaks must be followed by the banner, not by " + shown);
		}
	}

	/** One thing done to a screen. */
	private void act(Minecraft client, Screen screen) {
		clicks++;
		double x = random.nextInt(Math.max(1, screen.width));
		double y = random.nextInt(Math.max(1, screen.height));
		int button = random.nextInt(4) == 0 ? GLFW.GLFW_MOUSE_BUTTON_RIGHT : GLFW.GLFW_MOUSE_BUTTON_LEFT;
		int modifiers = random.nextInt(5) == 0 ? GLFW.GLFW_MOD_SHIFT : 0;
		MouseButtonEvent event = new MouseButtonEvent(x, y, new MouseButtonInfo(button, modifiers));
		switch (random.nextInt(10)) {
			case 0, 1, 2, 3 -> {
				screen.mouseClicked(event, false);
				screen.mouseReleased(event);
			}
			case 4 -> {
				screen.mouseClicked(event, false);
				for (int i = 0; i < 4; i++) {
					double dx = random.nextInt(200) - 100;
					double dy = random.nextInt(200) - 100;
					screen.mouseDragged(new MouseButtonEvent(x + dx, y + dy, event.buttonInfo()), dx, dy);
				}
				screen.mouseReleased(event);
			}
			case 5, 6 -> screen.mouseScrolled(x, y, 0.0, random.nextInt(11) - 5);
			case 7 -> screen.keyPressed(new KeyEvent(KEYS[random.nextInt(KEYS.length)], 0, random.nextInt(4) == 0 ? GLFW.GLFW_MOD_CONTROL : modifiers));
			default -> {
				for (int i = random.nextInt(5); i >= 0; i--) {
					screen.charTyped(new CharacterEvent(TEXT.charAt(random.nextInt(TEXT.length()))));
				}
			}
		}
	}

	/** Mangled lines for everything that reads the game's texts. An exception ends the test with its line. */
	private void chat(List<String> lines, int count) {
		for (int i = 0; i < count; i++) {
			String line = mangle(lines);
			long start = System.nanoTime();
			try {
				Component text = Component.literal(line);
				long now = System.currentTimeMillis();
				DropPipeline.onGameMessage(text);
				ProfitTrackers.onChat(text);
				ProfitTrackers.onActionBar(text);
				DonExpresso.INSTANCE.onChat(line, now);
				PickaxeAbility.INSTANCE.onChat(line, now);
				List<String> tab = new ArrayList<>();
				for (int k = random.nextInt(8); k >= 0; k--) {
					tab.add(mangle(lines));
				}
				ForgeState.onTab(tab);
				PickaxeAbility.INSTANCE.onTab(tab);
			} catch (RuntimeException e) {
				throw new AssertionError("Broke on the line \"" + line + "\"", e);
			}
			long took = (System.nanoTime() - start) / 1_000_000L;
			if (took > 50L && i > 500) {
				System.out.println("MONKEY slow line, " + took + " ms: " + line);
			}
			if (i % 50 == 0) {
				AnimationManager.INSTANCE.clear();
			}
		}
	}

	private String mangle(List<String> lines) {
		StringBuilder line = new StringBuilder(lines.get(random.nextInt(lines.size())));
		for (int i = random.nextInt(4); i > 0; i--) {
			int at = random.nextInt(line.length() + 1);
			switch (random.nextInt(5)) {
				case 0 -> line.insert(at, BITS[random.nextInt(BITS.length)]);
				case 1 -> line.setLength(at);
				case 2 -> line.append(lines.get(random.nextInt(lines.size())));
				case 3 -> line.delete(at, Math.min(line.length(), at + random.nextInt(6)));
				default -> line.insert(at, BITS[random.nextInt(BITS.length)].repeat(1 + random.nextInt(40)));
			}
		}
		return line.toString();
	}
}
