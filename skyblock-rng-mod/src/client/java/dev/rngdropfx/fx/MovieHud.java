package dev.rngdropfx.fx;

import java.util.List;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Hides the game's own HUD (hotbar, hearts, crosshair, scoreboard, action bar, chat ...) while
 * a MovieMode film runs, so the picture looks like a film. The player list (Tab) and the
 * subtitles stay, and the chat shows as usual when the chat window is open.
 *
 * <p>The chat alone also hides while an animation with "hide chat" plays, so its drop line does
 * not give the drop away.
 */
public final class MovieHud {
	private static final List<Identifier> HIDDEN = List.of(
			VanillaHudElements.MISC_OVERLAYS,
			VanillaHudElements.CROSSHAIR,
			VanillaHudElements.HOTBAR,
			VanillaHudElements.ARMOR_BAR,
			VanillaHudElements.HEALTH_BAR,
			VanillaHudElements.FOOD_BAR,
			VanillaHudElements.AIR_BAR,
			VanillaHudElements.MOUNT_HEALTH,
			VanillaHudElements.INFO_BAR,
			VanillaHudElements.EXPERIENCE_LEVEL,
			VanillaHudElements.HELD_ITEM_TOOLTIP,
			VanillaHudElements.MOB_EFFECTS,
			VanillaHudElements.BOSS_BAR,
			VanillaHudElements.SCOREBOARD,
			VanillaHudElements.OVERLAY_MESSAGE,
			VanillaHudElements.TITLE_AND_SUBTITLE);

	private static boolean hidden;

	private MovieHud() {
	}

	/** Wraps the game's HUD elements once at start-up; they skip drawing while a film hides them. */
	public static void install() {
		for (Identifier id : HIDDEN) {
			HudElementRegistry.replaceElement(id, original -> (graphics, deltaTracker) -> {
				if (!hidden) {
					original.extractRenderState(graphics, deltaTracker);
				}
			});
		}
		HudElementRegistry.replaceElement(VanillaHudElements.CHAT, original -> (graphics, deltaTracker) -> {
			boolean hide = hidden || AnimationManager.INSTANCE.hidesChat();
			if (!hide || Minecraft.getInstance().gui.screen() != null) {
				original.extractRenderState(graphics, deltaTracker);
			}
		});
	}

	static void setHidden(boolean value) {
		hidden = value;
	}

	public static boolean isHidden() {
		return hidden;
	}
}
