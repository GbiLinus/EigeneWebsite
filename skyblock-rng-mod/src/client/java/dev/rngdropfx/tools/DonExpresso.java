package dev.rngdropfx.tools;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * A timer for the Mithril Gourmand event in the Dwarven Mines, so Don Expresso does not leave unnoticed.
 * The event lasts ten minutes; once the lobby has brought enough Tasty Mithril, Don leaves after one more
 * minute. The timer follows Hypixel's chat lines and shows a banner at two chosen moments before the end,
 * with the key that sends {@code /tptodonexpresso}. It never sends anything by itself: Hypixel does not
 * allow mods to act for the player.
 */
public final class DonExpresso {
	public static final DonExpresso INSTANCE = new DonExpresso();

	/** How long the event lasts when the lobby does not finish it early. */
	static final long EVENT_MILLIS = 10L * 60L * 1000L;
	/** How long a warning banner stays. */
	static final long BANNER_MILLIS = 6000L;
	private static final Pattern LEAVING = Pattern.compile("Don Expresso is leaving in (\\d+) (minute|minutes|second|seconds)!",
			Pattern.CASE_INSENSITIVE);
	private static final String STARTED = "MITHRIL GOURMAND STARTED!";
	private static final String ENDED = "MITHRIL GOURMAND ENDED!";
	private static final String ANNOUNCED = "The Mithril Gourmand event starts in 20 seconds!";

	private long endMillis;
	private boolean firstShown;
	private boolean secondShown;
	private long bannerUntil;

	DonExpresso() {
	}

	/** Whether the event runs, as far as the chat said. */
	public boolean running(long now) {
		return endMillis > 0L && now < endMillis + 3000L;
	}

	/** Milliseconds until Don Expresso leaves; 0 when the event is not running. */
	public long remaining(long now) {
		return endMillis > 0L ? Math.max(0L, endMillis - now) : 0L;
	}

	/**
	 * Reads a chat line. Player chat ("Name: ...") never counts.
	 *
	 * @return true if the line was about the event
	 */
	public boolean onChat(String text, long now) {
		if (text == null || text.isEmpty()) {
			return false;
		}
		String upper = text.toUpperCase(Locale.ROOT);
		int at = upper.indexOf(STARTED);
		if (at >= 0 && noColonBefore(text, at)) {
			setEnd(now + EVENT_MILLIS);
			return true;
		}
		at = upper.indexOf(ENDED);
		if (at >= 0 && noColonBefore(text, at)) {
			endMillis = 0L;
			bannerUntil = 0L;
			return true;
		}
		Matcher matcher = LEAVING.matcher(text);
		if (matcher.find() && noColonBefore(text, matcher.start())) {
			long amount = Long.parseLong(matcher.group(1));
			long millis = matcher.group(2).toLowerCase(Locale.ROOT).startsWith("minute") ? amount * 60_000L : amount * 1000L;
			setEnd(now + millis);
			return true;
		}
		return text.contains(ANNOUNCED) && noColonBefore(text, text.indexOf(ANNOUNCED));
	}

	private static boolean noColonBefore(String text, int index) {
		int colon = text.indexOf(':');
		return colon < 0 || colon > index;
	}

	private void setEnd(long end) {
		// A clearly later end (a new event) lets both warnings show again; Hypixel's own countdown lines only correct it.
		if (endMillis == 0L || end > endMillis + 5000L) {
			firstShown = false;
			secondShown = false;
		}
		endMillis = end;
	}

	/**
	 * Decides whether a warning is due now.
	 *
	 * @return true if a banner starts now
	 */
	boolean checkWarnings(long now, int firstSeconds, int secondSeconds) {
		if (endMillis == 0L) {
			return false;
		}
		long remaining = endMillis - now;
		if (remaining <= 0L) {
			if (now > endMillis + 5000L) {
				endMillis = 0L;
			}
			return false;
		}
		boolean due = false;
		if (!firstShown && firstSeconds > 0 && remaining <= firstSeconds * 1000L) {
			firstShown = true;
			due = true;
		}
		if (!secondShown && secondSeconds > 0 && remaining <= secondSeconds * 1000L) {
			secondShown = true;
			// The first warning is not shown on top of the second one.
			firstShown = true;
			due = true;
		}
		if (due) {
			bannerUntil = now + BANNER_MILLIS;
		}
		return due;
	}

	/** Called every client tick. */
	public void tick(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		long now = System.currentTimeMillis();
		if (!config.donTimer) {
			return;
		}
		if (checkWarnings(now, config.donFirstWarningValue(), config.donSecondWarningValue()) && config.sounds) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2F, 0.9F));
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8F, 0.7F));
		}
	}

	/** Shows the banner of a warning, as if Don left in this many seconds; for the test button in the menu. */
	public void preview(int seconds) {
		long now = System.currentTimeMillis();
		endMillis = now + seconds * 1000L;
		firstShown = true;
		secondShown = true;
		bannerUntil = now + BANNER_MILLIS;
	}

	/** "1:45" */
	static String clock(long millis) {
		long seconds = (millis + 999L) / 1000L;
		return String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
	}

	// ----- Drawing -----

	/** HUD layer: the countdown in the corner and the warning banner. */
	public void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		RngConfig config = RngConfig.get();
		long now = System.currentTimeMillis();
		if (!config.donTimer || endMillis == 0L) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		Font font = minecraft.font;
		long remaining = remaining(now);
		int width = graphics.guiWidth();
		if (config.donCountdown && remaining > 0L && !dev.rngdropfx.hud.HudEditorScreen.isOpen()) {
			drawCountdown(graphics, minecraft, remaining);
		}
		if (now < bannerUntil) {
			drawBanner(graphics, font, width, remaining, now);
		}
	}

	/** The small countdown, where the HUD editor put it, in the menu's colours. The editor draws it as a preview too. */
	public static void drawCountdown(GuiGraphicsExtractor graphics, Minecraft minecraft, long remaining) {
		Font font = minecraft.font;
		String text = Component.translatable("rngdropfx.don.countdown", clock(remaining)).getString();
		int w = font.width(text) + 16;
		dev.rngdropfx.hud.HudLayout.Box box = dev.rngdropfx.hud.HudLayout.box(dev.rngdropfx.hud.HudPart.DON_TIMER, minecraft,
				graphics.guiWidth(), graphics.guiHeight());
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		dev.rngdropfx.hud.HudStyle.panel(graphics, 0, 0, w, 14, 7);
		UiDraw.circle(graphics, 8.0F, 7.0F, 2.5F, Theme.argb(1.0F, remaining < 30_000L ? Theme.DANGER : 0xF2C94C));
		UiDraw.text(graphics, font, text, 13, 3, Theme.argb(1.0F, Theme.TEXT));
		graphics.pose().popMatrix();
	}

	/** Width of the countdown before scaling, with a typical time. */
	public static int countdownWidth(Font font) {
		return font.width(Component.translatable("rngdropfx.don.countdown", "10:00").getString()) + 16;
	}

	private void drawBanner(GuiGraphicsExtractor graphics, Font font, int width, long remaining, long now) {
		float age = (BANNER_MILLIS - (bannerUntil - now)) / 1000.0F;
		float in = Math.min(1.0F, age / 0.25F);
		float out = Math.min(1.0F, (bannerUntil - now) / 400.0F);
		float alpha = Math.min(in, out);
		float pulse = 0.5F + 0.5F * (float) Math.sin(age * Math.PI * 2.0 * 1.5);
		String title = Component.translatable("rngdropfx.don.banner", clock(remaining)).getString();
		String key = dev.rngdropfx.RngDropFxClient.donKeyName();
		String hint = key.isEmpty() ? Component.translatable("rngdropfx.don.hint_command").getString()
				: Component.translatable("rngdropfx.don.hint_key", key).getString();
		int titleWidth = Math.round(font.width(title) * 1.5F);
		int panelWidth = Math.max(titleWidth, font.width(hint)) + 36;
		int left = (width - panelWidth) / 2;
		int top = 34 - Math.round((1.0F - in) * 12.0F);
		int danger = remaining < 30_000L ? Theme.DANGER : 0xF2C94C;
		UiDraw.roundRect(graphics, left - 2, top - 2, left + panelWidth + 2, top + 44, 10, Theme.argb(0.35F * alpha * pulse, danger));
		UiDraw.roundRect(graphics, left, top, left + panelWidth, top + 42, 9, Theme.argb(0.9F * alpha, Theme.BG));
		Paint.fill(graphics, left + 9, top + 1, left + panelWidth - 9, top + 2, Theme.argb(0.8F * alpha, danger));
		graphics.pose().pushMatrix();
		graphics.pose().translate(width / 2.0F, top + 7.0F);
		graphics.pose().scale(1.5F, 1.5F);
		UiDraw.text(graphics, font, title, -font.width(title) / 2, 0, Theme.argb(alpha, danger));
		graphics.pose().popMatrix();
		UiDraw.text(graphics, font, hint, (width - font.width(hint)) / 2, top + 27, Theme.argb(alpha, Theme.TEXT_SUB));
	}

	/** Forgets the event, e.g. when leaving the server. */
	public void reset() {
		endMillis = 0L;
		bannerUntil = 0L;
	}
}
