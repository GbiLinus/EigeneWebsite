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

	private static boolean tickErrorLogged;
	private static boolean chatErrorLogged;
	private static boolean openMenu;
	private static String openMenuTab;
	private static KeyMapping skipKey;
	private static KeyMapping clipKey;

	@Override
	public void onInitializeClient() {
		for (String problem : RngConfig.load()) {
			LOGGER.warn(problem);
		}
		DropStats.load();
		dev.rngdropfx.stats.Trophies.load();
		// Item list for the item pictures; loads from the cache or downloads in the background.
		SkyblockItemIndex.start();

		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) {
				return;
			}
			try {
				DropPipeline.onGameMessage(message);
			} catch (RuntimeException e) {
				if (!chatErrorLogged) {
					chatErrorLogged = true;
					LOGGER.error("Could not check a chat message for drops", e);
				}
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(RngDropFxClient::onTick);

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "drop_animation"), AnimationManager.INSTANCE::render);
		MovieHud.install();

		// Skips the running animation; a MovieMode film fades out quickly. Can be changed under Controls.
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		skipKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.skip", GLFW.GLFW_KEY_BACKSPACE, category));
		// Saves the last seconds as a clip in the trophy cabinet; not bound until the player picks a key.
		clipKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rngdropfx.save_clip", GLFW.GLFW_KEY_UNKNOWN, category));

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> RngCommands.register(dispatcher));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			AnimationManager.INSTANCE.clear();
			AreaDetector.reset();
			NucleusLoot.reset();
			SummoningEyes.INSTANCE.reset();
		});

		LOGGER.info("RNG Drop FX ready");
	}

	/**
	 * Opens the settings menu on the next tick. Opening it right away from a chat command would not
	 * work: the chat screen closes itself after the command ran.
	 */
	public static void openMenuNextTick() {
		openMenuNextTick(null);
	}

	/** Like {@link #openMenuNextTick()}, on a given tab, e.g. "trophies". */
	public static void openMenuNextTick(String tab) {
		openMenu = true;
		openMenuTab = tab;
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
			minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.translatable("rngdropfx.clips.off"), false);
		}
	}

	private static void onTick(Minecraft minecraft) {
		if (openMenu) {
			openMenu = false;
			RngMenuScreen menu = new RngMenuScreen(minecraft.gui.screen());
			if (openMenuTab != null) {
				menu.openTab(openMenuTab);
				openMenuTab = null;
			}
			minecraft.gui.setScreen(menu);
		}
		try {
			while (skipKey != null && skipKey.consumeClick()) {
				AnimationManager.INSTANCE.skipCurrent();
			}
			while (clipKey != null && clipKey.consumeClick()) {
				saveClip(minecraft);
			}
			dev.rngdropfx.clips.ClipRecorder.INSTANCE.tick(minecraft);
			DropPipeline.tick();
			if (minecraft.level != null && DropPipeline.isOnHypixel()) {
				AreaDetector.tick(minecraft);
			}
			AnimationManager.INSTANCE.tick(minecraft);
		} catch (RuntimeException e) {
			if (!tickErrorLogged) {
				tickErrorLogged = true;
				LOGGER.error("Drop effects failed and were stopped", e);
			}
			AnimationManager.INSTANCE.clear();
		}
	}
}
