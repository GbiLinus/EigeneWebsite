package dev.rngdropfx;

import java.util.Locale;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropDetector;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.StyledText;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.stats.DropStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/** Chat line in, animation out. */
public final class DropPipeline {
	/** Hypixel sometimes sends the same line twice within a moment; only the first one counts. */
	private static final long DUPLICATE_WINDOW_NANOS = 400_000_000L;

	private static String lastText = "";
	private static long lastNanos;

	private DropPipeline() {
	}

	/** Called for every server chat line (not for the action bar). */
	public static void onGameMessage(Component message) {
		RngConfig config = RngConfig.get();
		if (!config.enabled) {
			return;
		}
		if (config.onlyOnHypixel && !isOnHypixel()) {
			return;
		}
		StyledText styled = StyledText.of(message);
		DropEvent event = DropDetector.detect(styled);
		if (event == null) {
			return;
		}
		long now = System.nanoTime();
		if (styled.text().equals(lastText) && now - lastNanos < DUPLICATE_WINDOW_NANOS) {
			return;
		}
		lastText = styled.text();
		lastNanos = now;
		play(event);
	}

	/**
	 * Runs a line through the detector without the Hypixel and on/off checks. Used by
	 * {@code /rngfx simulate}.
	 *
	 * @return the detected event, or {@code null}
	 */
	public static DropEvent simulate(Component message) {
		DropEvent event = DropDetector.detect(StyledText.of(message));
		if (event != null) {
			play(event);
		}
		return event;
	}

	/** Counts the drop and starts its animation. */
	public static void play(DropEvent event) {
		int number = DropStats.record(event);
		AnimationManager.INSTANCE.trigger(event, number);
	}

	public static boolean isOnHypixel() {
		ServerData server = Minecraft.getInstance().getCurrentServer();
		if (server == null || server.ip == null) {
			return false;
		}
		String ip = server.ip.toLowerCase(Locale.ROOT);
		return ip.contains("hypixel.net") || ip.contains("hypixel.io");
	}
}
