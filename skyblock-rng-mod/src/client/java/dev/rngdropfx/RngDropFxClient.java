package dev.rngdropfx;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.rngdropfx.command.RngCommands;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.AreaDetector;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.stats.DropStats;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Entry point: wires chat, ticks, HUD and commands together. */
public final class RngDropFxClient implements ClientModInitializer {
	public static final String MOD_ID = "rngdropfx";
	public static final Logger LOGGER = LoggerFactory.getLogger("RNG Drop FX");

	private static boolean tickErrorLogged;
	private static boolean chatErrorLogged;

	@Override
	public void onInitializeClient() {
		for (String problem : RngConfig.load()) {
			LOGGER.warn(problem);
		}
		DropStats.load();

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

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> RngCommands.register(dispatcher));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			AnimationManager.INSTANCE.clear();
			AreaDetector.reset();
		});

		LOGGER.info("RNG Drop FX ready");
	}

	private static void onTick(Minecraft minecraft) {
		try {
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
