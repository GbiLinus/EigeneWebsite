package dev.rngdropfx.forge;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.ui.Lines;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Reminds of finished forges: a banner with the item and a sound, wherever the player is. It waits while a drop
 * animation plays, so neither covers the other, and tells what finished while the game was closed after the
 * next start. Collecting stays with the player: nothing is sent to the server.
 */
public final class ForgeReminder {
	public static final ForgeReminder INSTANCE = new ForgeReminder();
	/** The colour of glowing iron. */
	public static final int COLOR = 0xFF7A2E;
	static final long BANNER_MILLIS = 7000L;

	private static ItemStack fallback;
	private int ticks;
	private String item = "";
	private String title = "";
	private String hint = "";
	private long bannerUntil;

	private ForgeReminder() {
	}

	/** What stands for an item while its picture is not loaded. */
	public static ItemStack fallback() {
		if (fallback == null) {
			fallback = Stacks.of(Items.LAVA_BUCKET);
		}
		return fallback;
	}

	/** Called every client tick; looks for finished forges twice a second. */
	public void tick(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		if (++ticks % 10 != 0 || !config.forgeReminder || minecraft.player == null || busy()) {
			return;
		}
		long now = System.currentTimeMillis();
		if (now < bannerUntil) {
			return;
		}
		List<ForgeState.Due> due = ForgeState.due(now, config.forgeRemindAgainValue() * 60_000L);
		if (!due.isEmpty()) {
			show(due, now);
		}
	}

	private static boolean busy() {
		return AnimationManager.INSTANCE.playsScene() || MovieHud.isHidden();
	}

	private void show(List<ForgeState.Due> due, long now) {
		List<String> names = new ArrayList<>();
		Set<String> profiles = new LinkedHashSet<>();
		for (ForgeState.Due entry : due) {
			names.add(entry.process().item);
			if (!entry.otherProfile().isEmpty()) {
				profiles.add(entry.otherProfile());
			}
		}
		item = names.get(0);
		title = names.size() == 1 ? Component.translatable("rngdropfx.forge.banner.one", item).getString()
				: Component.translatable("rngdropfx.forge.banner.many", names.size()).getString();
		if (!profiles.isEmpty()) {
			hint = Component.translatable("rngdropfx.forge.banner.profile", String.join(", ", profiles)).getString();
		} else if (names.size() > 1) {
			hint = String.join(" · ", new LinkedHashSet<>(names));
		} else {
			hint = Component.translatable("rngdropfx.forge.banner.hint").getString();
		}
		bannerUntil = now + BANNER_MILLIS;
		if (RngConfig.get().sounds) {
			Minecraft minecraft = Minecraft.getInstance();
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ANVIL_USE, 1.25F, 0.35F));
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.4F, 0.9F));
		}
	}

	/** Shows the banner for an example; for the test button. */
	public void preview() {
		ForgeState.Process process = new ForgeState.Process();
		process.item = "Refined Titanium";
		show(List.of(new ForgeState.Due(process, "")), System.currentTimeMillis());
	}

	/** Whether the banner is on the screen; for the automated client test. */
	public boolean showing() {
		return System.currentTimeMillis() < bannerUntil;
	}

	/** Draws the banner at the top of the screen. */
	public void render(GuiGraphicsExtractor graphics, Font font) {
		long now = System.currentTimeMillis();
		if (now >= bannerUntil || busy()) {
			return;
		}
		int width = graphics.guiWidth();
		float age = (BANNER_MILLIS - (bannerUntil - now)) / 1000.0F;
		float in = UiDraw.easeOut(Math.min(1.0F, age / 0.3F));
		float alpha = Math.min(in, Math.min(1.0F, (bannerUntil - now) / 400.0F));
		float pulse = 0.5F + 0.5F * (float) Math.sin(age * Math.PI * 2.0);
		float scale = Math.min(1.5F, (width - 70) / (float) Math.max(1, font.width(title)));
		List<String> below = Lines.wrap(font::width, hint, Math.min(300, width - 70), 3);
		int text = Math.round(font.width(title) * scale);
		for (String line : below) {
			text = Math.max(text, font.width(line));
		}
		int panel = text + 56;
		int height = 32 + 10 * below.size();
		int left = (width - panel) / 2;
		int top = 34 - Math.round((1.0F - in) * 12.0F);
		UiDraw.roundRect(graphics, left - 2, top - 2, left + panel + 2, top + height + 2, 10, Theme.argb(0.35F * alpha * pulse, COLOR));
		UiDraw.roundRect(graphics, left, top, left + panel, top + height, 9, Theme.argb(0.92F * alpha, Theme.BG));
		Paint.fill(graphics, left + 9, top + 1, left + panel - 9, top + 2, Theme.argb(0.85F * alpha, COLOR));
		if (alpha > 0.5F) {
			ItemImages.draw(graphics, item, fallback(), left + 22.0F, top + height / 2.0F, 24.0F);
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(left + 42.0F, top + 8.0F);
		graphics.pose().scale(scale, scale);
		UiDraw.text(graphics, font, title, 0, 0, Theme.argb(alpha, Theme.mix(COLOR, 0xFFFFFF, 0.25F)));
		graphics.pose().popMatrix();
		for (int i = 0; i < below.size(); i++) {
			UiDraw.text(graphics, font, below.get(i), left + 42, top + 27 + 10 * i, Theme.argb(alpha, Theme.TEXT_SUB));
		}
	}

	// ----- Times as text -----

	/** "1d 4h", "3h 12m", "12:34". */
	public static String left(long millis) {
		long seconds = (millis + 999L) / 1000L;
		long hours = seconds / 3600L;
		if (hours >= 24L) {
			return hours / 24L + "d " + hours % 24L + "h";
		}
		if (hours > 0L) {
			return hours + "h " + seconds / 60L % 60L + "m";
		}
		return String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
	}

	/** How long a recipe takes: "6h", "1d 6h", "21m", "30s"; only what is not zero. */
	public static String length(long millis) {
		long seconds = Math.round(millis / 1000.0);
		long[] amounts = {seconds / 86_400L, seconds / 3600L % 24L, seconds / 60L % 60L, seconds % 60L};
		String units = "dhms";
		StringBuilder text = new StringBuilder();
		int shown = 0;
		for (int i = 0; i < amounts.length && shown < 2; i++) {
			if (amounts[i] > 0L) {
				text.append(text.isEmpty() ? "" : " ").append(amounts[i]).append(units.charAt(i));
				shown++;
			} else if (shown > 0) {
				break;
			}
		}
		return text.isEmpty() ? "0s" : text.toString();
	}

	/** When something ends, on the player's clock: "18:32", from tomorrow on with the day. */
	public static String clock(long at, long now, Locale locale) {
		DateFormat time = DateFormat.getTimeInstance(DateFormat.SHORT, locale);
		java.time.ZoneId zone = java.time.ZoneId.systemDefault();
		java.time.LocalDate day = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
		java.time.LocalDate today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
		String clock = time.format(new Date(at));
		return day.equals(today) ? clock : day.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, locale) + " " + clock;
	}
}
