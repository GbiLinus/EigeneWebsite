package dev.rngdropfx;

import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.rngdropfx.command.RngCommands;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.AreaDetector;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.nucleus.NucleusLoot;
import dev.rngdropfx.stats.DropStats;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Entry point: wires chat, ticks, HUD and commands together. */
public final class RngDropFxClient implements ClientModInitializer {
	public static final String MOD_ID = "rngdropfx";
	public static final Logger LOGGER = LoggerFactory.getLogger("RNG Drop FX");

	private static boolean openMenu;
	private static boolean openHudEditor;
	/** When version 4.4 came out (2026-12-20, 16:34 UTC): the ones before put test drops into the album. */
	private static final long ALBUM_COUNTED_TESTS_UNTIL = 1_797_784_446_000L;
	private static KeyMapping hudEditorKey;
	private static KeyMapping hudToggleKey;
	private static KeyMapping waypointKey;
	private static KeyMapping waypointNextKey;
	private static KeyMapping waypointToggleKey;
	private static KeyMapping fullscreenKey;
	private static String openMenuTab;
	private static KeyMapping skipKey;
	private static KeyMapping clipKey;
	private static KeyMapping donKey;
	private static KeyMapping menuKey;

	@Override
	public void onInitializeClient() {
		for (String problem : RngConfig.load()) {
			LOGGER.warn(problem);
		}
		// The big lists and the classes load in the background now, so the first drop does not wait for them.
		dev.rngdropfx.perf.WarmUp.start();
		// Statistics and trophies are written in the background; the last of them before the game closes.
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING
				.register(client -> {
					Guard.run("profit at the end", dev.rngdropfx.profit.ProfitTrackers::close);
					dev.rngdropfx.clips.ClipRecorder.INSTANCE.finishWriting(5000L);
					dev.rngdropfx.config.BackgroundWriter.flush(5000L);
				});
		DropStats.load();
		dev.rngdropfx.profit.ProfitTrackers.load();
		dev.rngdropfx.stats.Trophies.load();
		cleanAlbumOnce();
		dev.rngdropfx.clips.ClipRecorder.INSTANCE.start();
		// Item list for the item pictures; loads from the cache or downloads in the background.
		SkyblockItemIndex.start();

		// Drops are found in the line as the server sent it, before any mod (this one included) changes it for the chat. And
		// before any mod hides it: once one says no, nobody after it is asked, and many hide the Summoning Eye lines.
		Identifier first = Identifier.fromNamespaceAndPath(MOD_ID, "first");
		ClientReceiveMessageEvents.ALLOW_GAME.addPhaseOrdering(first, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
		ClientReceiveMessageEvents.ALLOW_GAME.register(first, (message, overlay) -> {
			if (overlay) {
				Guard.run("profit from the action bar", () -> dev.rngdropfx.profit.ProfitTrackers.onActionBar(message));
				return true;
			}
			long measured = dev.rngdropfx.perf.ModProfiler.start();
			// Each on its own: whatever goes wrong in one of them, a drop is still found.
			Guard.run("drops from the chat", () -> DropPipeline.onGameMessage(message));
			Guard.run("profit from the chat", () -> dev.rngdropfx.profit.ProfitTrackers.onChat(message));
			Guard.run("Don Expresso from the chat",
					() -> dev.rngdropfx.tools.DonExpresso.INSTANCE.onChat(message.getString().trim(), System.currentTimeMillis()));
			Guard.run("pickaxe ability from the chat", () -> {
				String plain = net.minecraft.ChatFormatting.stripFormatting(message.getString());
				dev.rngdropfx.tools.PickaxeAbility.INSTANCE.onChat(plain == null ? "" : plain.trim(), System.currentTimeMillis());
			});
			dev.rngdropfx.perf.ModProfiler.end(dev.rngdropfx.perf.ModProfiler.Part.CHAT, measured);
			return true;
		});
		// Your own name in its colours, and the players who use the mod too; only the chat shown to you changes.
		ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> overlay ? message : dev.rngdropfx.users.ModUsers.chat(message));

		// For the profit trackers: what you fight, and items you take out of the sacks by command, which are no profit.
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide()) {
				Guard.run("profit from a hit", () -> dev.rngdropfx.profit.ProfitTrackers.onHit(entity));
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
		net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.COMMAND.register(
				command -> Guard.run("profit from a command", () -> dev.rngdropfx.profit.ProfitTrackers.onCommand(command)));

		ClientTickEvents.END_CLIENT_TICK.register(RngDropFxClient::measuredTick);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_LOAD.register((entity, level) ->
				Guard.run("loot on the ground", () -> dev.rngdropfx.loot.LootBoxes.INSTANCE.loaded(entity)));

		// The inventory and the stats bar first, so the drop animations draw over them.
		// Every part is measured for the Performance tab.
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "inventory"),
				dev.rngdropfx.perf.ModProfiler.measured(dev.rngdropfx.perf.ModProfiler.Part.INVENTORY, dev.rngdropfx.hud.InventoryHud::render));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "stats"),
				dev.rngdropfx.perf.ModProfiler.measured(dev.rngdropfx.perf.ModProfiler.Part.STATS, dev.rngdropfx.hud.StatsHud::render));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "profit"),
				dev.rngdropfx.perf.ModProfiler.measured(dev.rngdropfx.perf.ModProfiler.Part.PROFIT, dev.rngdropfx.hud.ProfitHud::render));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "pickaxe"),
				dev.rngdropfx.perf.ModProfiler.measured(dev.rngdropfx.perf.ModProfiler.Part.PICKAXE, dev.rngdropfx.hud.PickaxeHud::render));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "plan"),
				dev.rngdropfx.perf.ModProfiler.measured(dev.rngdropfx.perf.ModProfiler.Part.PLAN, dev.rngdropfx.hud.PlanHud::render));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "drop_animation"),
				dev.rngdropfx.perf.ModProfiler.measured(dev.rngdropfx.perf.ModProfiler.Part.ANIMATIONS, AnimationManager.INSTANCE::render));
		MovieHud.install();
		// After MovieMode's wrapper, so a film hides this hotbar too.
		dev.rngdropfx.hud.CustomHotbar.install();
		// Outermost: moves the hotbar and the bars above it where the HUD editor put them.
		dev.rngdropfx.hud.HudLayout.install();
		dev.rngdropfx.hud.SidebarHud.install();
		dev.rngdropfx.tools.MaxEnchants.install();
		dev.rngdropfx.waypoints.WaypointRenderer.install();
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> lines.replaceAll(dev.rngdropfx.chat.NameStyle::styleElsewhere));

		// Skips the running animation; a MovieMode film fades out quickly. Can be changed under Controls.
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		skipKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.skip", GLFW.GLFW_KEY_BACKSPACE, category));
		// Saves the last seconds as a clip in the trophy cabinet; not bound until the player picks a key.
		clipKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.save_clip", GLFW.GLFW_KEY_UNKNOWN, category));
		// Opens this mod's menu from the game; can be changed under Controls.
		menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.open_menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category));
		// Sends /tptodonexpresso once per press; never by itself.
		donKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.don_teleport", GLFW.GLFW_KEY_UNKNOWN, category));
		// Opens the HUD editor; not bound until the player picks a key.
		hudEditorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.hud_editor", GLFW.GLFW_KEY_UNKNOWN, category));
		// Switches the whole own HUD on or off; no key by default.
		hudToggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.hud_toggle", GLFW.GLFW_KEY_UNKNOWN, category));
		// Films on the whole screen or in a small window; works while one plays.
		fullscreenKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.fullscreen", GLFW.GLFW_KEY_F9, category));
		// Waypoints: a new point, the next point of the route, all of them on or off; not bound until the player picks keys.
		waypointKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.waypoint", GLFW.GLFW_KEY_UNKNOWN, category));
		waypointNextKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.waypoint_next", GLFW.GLFW_KEY_UNKNOWN, category));
		waypointToggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.waypoint_toggle", GLFW.GLFW_KEY_UNKNOWN, category));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "don_expresso"),
				dev.rngdropfx.perf.ModProfiler.measured(dev.rngdropfx.perf.ModProfiler.Part.DON, dev.rngdropfx.tools.DonExpresso.INSTANCE::render));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "forge"),
				dev.rngdropfx.perf.ModProfiler.measured(dev.rngdropfx.perf.ModProfiler.Part.FORGE, dev.rngdropfx.hud.ForgeHud::render));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "forge_plan"),
				dev.rngdropfx.perf.ModProfiler.measured(dev.rngdropfx.perf.ModProfiler.Part.PLAN, dev.rngdropfx.hud.ForgePlanHud::render));
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (RngConfig.get().menuButton && (screen instanceof net.minecraft.client.gui.screens.PauseScreen
					|| screen instanceof net.minecraft.client.gui.screens.options.OptionsScreen)) {
				addMenuButton(client, screen);
			}
			if (screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> container) {
				net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, delta) -> {
					dev.rngdropfx.mixin.AbstractContainerScreenAccessor position = (dev.rngdropfx.mixin.AbstractContainerScreenAccessor) container;
					dev.rngdropfx.tools.BazaarGuard.render(shown, graphics, position.rngdropfx$leftPos(), position.rngdropfx$topPos());
				});
			}
		});

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> RngCommands.register(dispatcher));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			AnimationManager.INSTANCE.clear();
			AreaDetector.reset();
			NucleusLoot.reset();
			DropPipeline.reset();
			dev.rngdropfx.profit.ProfitTrackers.resetSeen();
			dev.rngdropfx.tools.PickaxeAbility.INSTANCE.reset();
			SummoningEyes.INSTANCE.reset();
			dev.rngdropfx.tools.DonExpresso.INSTANCE.reset();
			dev.rngdropfx.hud.NetStats.reset();
			dev.rngdropfx.waypoints.WaypointGuide.INSTANCE.reset();
		});
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> dev.rngdropfx.hud.NetStats.reset());

		LOGGER.info("RNG Drop FX ready");
	}

	/**
	 * Opens the settings menu on the next tick. Opening it right away from a chat command would not
	 * work: the chat screen closes itself after the command ran.
	 */
	public static void openMenuNextTick() {
		openMenuNextTick(null);
	}

	/** Opens the HUD editor on the next tick (from a chat command, like the menu). */
	public static void openHudEditorNextTick() {
		openHudEditor = true;
	}

	/** Like {@link #openMenuNextTick()}, on a given tab, e.g. "trophies". */
	public static void openMenuNextTick(String tab) {
		openMenu = true;
		openMenuTab = tab;
	}

	/** The button at the top left of the pause menu and the options that opens this mod's menu. */
	private static void addMenuButton(Minecraft client, net.minecraft.client.gui.screens.Screen screen) {
		net.minecraft.network.chat.Component label = net.minecraft.network.chat.Component.translatable("rngdropfx.menu.button");
		int width = Math.max(80, client.font.width(label) + 16);
		net.minecraft.client.gui.components.Button button = net.minecraft.client.gui.components.Button.builder(label,
				pressed -> client.gui.setScreen(new RngMenuScreen(screen)))
				.bounds(4, 4, width, 20)
				.tooltip(net.minecraft.client.gui.components.Tooltip.create(
						net.minecraft.network.chat.Component.translatable("rngdropfx.menu.button.tip", menuKeyName())))
				.build();
		net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(button);
	}

	/** Name of the key that opens the menu, e.g. "Right Shift"; "/rngmation" if it is not bound. */
	public static String menuKeyName() {
		if (menuKey == null || menuKey.isUnbound()) {
			return "/rngmation";
		}
		return menuKey.getTranslatedKeyMessage().getString();
	}

	/** Name of the key that teleports to Don Expresso; empty if it is not bound. */
	public static String donKeyName() {
		if (donKey == null || donKey.isUnbound()) {
			return "";
		}
		return donKey.getTranslatedKeyMessage().getString();
	}

	/** Name of the key that opens the HUD editor; empty if it is not bound. */
	public static String hudEditorKeyName() {
		if (hudEditorKey == null || hudEditorKey.isUnbound()) {
			return "";
		}
		return hudEditorKey.getTranslatedKeyMessage().getString();
	}

	/**
	 * Once, when updating to 4.4: older versions put the jackpot of the Plinko test board (the Jade Dye) in the
	 * album as if it had dropped. Its finds go (a clip stays as one saved by hand).
	 */
	private static void cleanAlbumOnce() {
		RngConfig config = RngConfig.get();
		if (config.albumTestsCleaned) {
			return;
		}
		// Only finds from before that version: a Jade Dye found since is a real one, even if this mark got lost.
		int removed = dev.rngdropfx.stats.Trophies.removeItem(dev.rngdropfx.items.ItemNames.key("Jade Dye"), ALBUM_COUNTED_TESTS_UNTIL);
		if (removed > 0) {
			LOGGER.info("Took {} test drop(s) of the Jade Dye out of the album", removed);
		}
		config.albumTestsCleaned = true;
		RngConfig.save();
	}

	/** Name of the key that switches the own HUD on or off; empty if it is not bound. */
	public static String hudToggleKeyName() {
		if (hudToggleKey == null || hudToggleKey.isUnbound()) {
			return "";
		}
		return hudToggleKey.getTranslatedKeyMessage().getString();
	}

	/** Name of the key that puts a waypoint; empty if it is not bound. */
	public static String waypointKeyName() {
		return waypointKey == null || waypointKey.isUnbound() ? "" : waypointKey.getTranslatedKeyMessage().getString();
	}

	/** Name of the key that changes the size of the films; empty if it is not bound. */
	public static String fullscreenKeyName() {
		return fullscreenKey == null || fullscreenKey.isUnbound() ? "" : fullscreenKey.getTranslatedKeyMessage().getString();
	}

	/** Switches the whole own HUD on or off and saves; with {@code say}, it says so above the hotbar. */
	public static void toggleCustomHud(Minecraft minecraft, boolean say) {
		RngConfig config = RngConfig.get();
		config.customHud = !config.customHud;
		RngConfig.save();
		if (say) {
			minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.translatable(
					config.customHud ? "rngdropfx.hud.custom_on" : "rngdropfx.hud.custom_off"), false);
		}
	}

	/** Name of the key that skips an animation, e.g. "Backspace"; empty if it is not bound. */
	public static String skipKeyName() {
		if (skipKey == null || skipKey.isUnbound()) {
			return "";
		}
		return skipKey.getTranslatedKeyMessage().getString();
	}

	/** Saves the last seconds as a clip and says so in the action bar. */
	public static void saveClip(Minecraft minecraft) {
		boolean saved = dev.rngdropfx.clips.ClipRecorder.INSTANCE.saveNow(minecraft,
				net.minecraft.network.chat.Component.translatable("rngdropfx.clips.manual").getString());
		if (!saved) {
			minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.translatable(RngConfig.get().clips ? "rngdropfx.clips.starting" : "rngdropfx.clips.off"), false);
		}
	}

	/** The mod's work each tick, measured for the Performance tab. */
	private static void measuredTick(Minecraft minecraft) {
		long start = dev.rngdropfx.perf.ModProfiler.start();
		try {
			onTick(minecraft);
		} finally {
			dev.rngdropfx.perf.ModProfiler.end(dev.rngdropfx.perf.ModProfiler.Part.TICK, start);
		}
	}

	private static void onTick(Minecraft minecraft) {
		dev.rngdropfx.ui.Atlas.tick();
		if (openHudEditor) {
			openHudEditor = false;
			minecraft.gui.setScreen(new dev.rngdropfx.hud.HudEditorScreen(minecraft.gui.screen()));
		}
		if (openMenu) {
			openMenu = false;
			RngMenuScreen menu = new RngMenuScreen(minecraft.gui.screen());
			if (openMenuTab != null) {
				menu.openTab(openMenuTab);
				openMenuTab = null;
			}
			minecraft.gui.setScreen(menu);
		}
		Guard.run("keys", () -> keys(minecraft));
		Guard.run("Don Expresso", () -> dev.rngdropfx.tools.DonExpresso.INSTANCE.tick(minecraft));
		Guard.run("Forge", () -> dev.rngdropfx.forge.ForgeState.tick(minecraft));
		Guard.run("Forge reminder", () -> dev.rngdropfx.forge.ForgeReminder.INSTANCE.tick(minecraft));
		Guard.run("waypoints", () -> dev.rngdropfx.waypoints.WaypointGuide.INSTANCE.tick(minecraft));
		if (minecraft.player != null && minecraft.player.tickCount % 20 == 0) {
			Guard.run("players with the mod", () -> dev.rngdropfx.users.UserSync.INSTANCE.tick(minecraft));
		}
		Guard.run("command keys", () -> dev.rngdropfx.tools.CommandKeys.tick(minecraft));
		Guard.run("item plans", () -> dev.rngdropfx.tools.ItemPlans.tick(minecraft));
		Guard.run("clips", () -> dev.rngdropfx.clips.ClipRecorder.INSTANCE.tick(minecraft));
		Guard.run("ping", () -> {
			RngConfig settings = RngConfig.get();
			dev.rngdropfx.hud.NetStats.tick(minecraft, settings.showStatsHud() && settings.statsPing);
		});
		Guard.run("drops", DropPipeline::tick);
		if (minecraft.level != null && DropPipeline.isOnHypixel()) {
			Guard.run("area", () -> AreaDetector.tick(minecraft));
		}
		Guard.run("profit", () -> dev.rngdropfx.profit.ProfitTrackers.tick(minecraft));
		Guard.run("pickaxe ability", () -> dev.rngdropfx.tools.PickaxeAbility.INSTANCE.tick(minecraft));
		Guard.run("item list", SkyblockItemIndex::tick);
		if (!Guard.run("animations", () -> AnimationManager.INSTANCE.tick(minecraft))) {
			AnimationManager.INSTANCE.clear();
		}
	}

	private static void keys(Minecraft minecraft) {
		while (skipKey != null && skipKey.consumeClick()) {
			AnimationManager.INSTANCE.skipCurrent();
		}
		while (clipKey != null && clipKey.consumeClick()) {
			saveClip(minecraft);
		}
		while (menuKey != null && menuKey.consumeClick()) {
			if (minecraft.gui.screen() == null) {
				minecraft.gui.setScreen(new RngMenuScreen(null));
			}
		}
		while (hudEditorKey != null && hudEditorKey.consumeClick()) {
			if (minecraft.gui.screen() == null) {
				minecraft.gui.setScreen(new dev.rngdropfx.hud.HudEditorScreen(null));
			}
		}
		while (hudToggleKey != null && hudToggleKey.consumeClick()) {
			toggleCustomHud(minecraft, true);
		}
		while (fullscreenKey != null && fullscreenKey.consumeClick()) {
			boolean big = dev.rngdropfx.fx.AnimationManager.INSTANCE.toggleFullscreen();
			minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.translatable(
					big ? "rngdropfx.hud.films_big" : "rngdropfx.hud.films_small"), false);
		}
		while (waypointKey != null && waypointKey.consumeClick()) {
			minecraft.gui.hud.setOverlayMessage(dev.rngdropfx.waypoints.WaypointGuide.INSTANCE.put(minecraft, ""), false);
		}
		while (waypointNextKey != null && waypointNextKey.consumeClick()) {
			minecraft.gui.hud.setOverlayMessage(dev.rngdropfx.waypoints.WaypointGuide.INSTANCE.step(1), false);
		}
		while (waypointToggleKey != null && waypointToggleKey.consumeClick()) {
			RngConfig config = RngConfig.get();
			config.waypoints = !config.waypoints;
			RngConfig.save();
			minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.translatable(
					config.waypoints ? "rngdropfx.waypoints.say.on" : "rngdropfx.waypoints.say.off"), false);
		}
		while (donKey != null && donKey.consumeClick()) {
			if (minecraft.player != null) {
				minecraft.player.connection.sendCommand("tptodonexpresso");
			}
		}
	}
}
