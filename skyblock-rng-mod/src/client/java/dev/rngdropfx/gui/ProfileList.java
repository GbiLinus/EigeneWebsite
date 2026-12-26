package dev.rngdropfx.gui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.SettingsCode;
import dev.rngdropfx.config.SettingsProfiles;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Saved profiles: the current settings saved under a name, and a line per profile to load it, copy its code
 * or delete it (with a second click).
 */
final class ProfileList extends Rows.Row {
	private static final int TOP = 28;
	private static final int LINE = 20;

	private final TextInput name;
	private final Map<String, Float> hovers = new HashMap<>();
	private int textLeft;
	private int saveX;
	private int saveWidth;
	private String message;
	private long messageAt;
	private String deleteArmed;
	private long deleteArmedAt;
	private RngMenuScreen owner;

	ProfileList(String title) {
		super(title, "");
		this.name = new TextInput(32, codePoint -> codePoint >= 32 && codePoint != 127, text -> {
		});
		this.name.onSubmit = this::saveCurrent;
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	@Override
	String searchText() {
		StringBuilder text = new StringBuilder(super.searchText()).append(" profile profil save speichern");
		for (SettingsProfiles.Profile profile : SettingsProfiles.all()) {
			text.append(' ').append(profile.name.toLowerCase(java.util.Locale.ROOT));
		}
		return text.toString();
	}

	@Override
	TextInput input() {
		return name;
	}

	private void saveCurrent() {
		String title = name.value().trim();
		if (title.isEmpty()) {
			return;
		}
		boolean saved = SettingsProfiles.save(title, SettingsCode.export(RngConfig.get()));
		message = saved ? tr("rngdropfx.profile.saved", title) : tr("rngdropfx.profile.too_many", SettingsProfiles.MAX);
		messageAt = System.currentTimeMillis();
		if (saved) {
			name.setValue("");
		}
		if (owner != null) {
			owner.clickSound(saved ? 1.2F : 0.8F);
		}
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		int count = SettingsProfiles.all().size();
		return TOP + Math.max(1, count) * LINE + 6;
	}

	private String[] buttonLabels() {
		return new String[] {tr("rngdropfx.profile.load"), tr("rngdropfx.profile.copy"), "✕"};
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		owner = ui;
		Font font = ui.font();
		String save = tr("rngdropfx.profile.save");
		saveWidth = Rows.buttonWidth(font, save);
		saveX = x + w - Rows.PAD_X - saveWidth;
		name.x = x + Rows.PAD_X;
		name.y = y + 6;
		name.width = saveX - 6 - name.x;
		name.height = 16;
		textLeft = name.render(graphics, font, ui.palette(), ui.dt(), hovered && name.contains(mouseX, mouseY), tr("rngdropfx.profile.name"), "", false,
				false);
		float hover = UiDraw.approach(hovers.getOrDefault("save", 0.0F), hovered && inside(mouseX, mouseY, saveX, y + 6, saveWidth) ? 1.0F : 0.0F,
				ui.dt(), 16.0F);
		hovers.put("save", hover);
		Rows.drawButton(graphics, font, ui.palette(), saveX, y + 6, saveWidth, 16, save, true, hover);

		List<SettingsProfiles.Profile> profiles = SettingsProfiles.all();
		int top = y + TOP;
		if (profiles.isEmpty()) {
			UiDraw.text(graphics, font, tr("rngdropfx.profile.none"), x + Rows.PAD_X, top + 5, Theme.argb(1.0F, Theme.TEXT_MUTED));
		}
		String[] labels = buttonLabels();
		for (int i = 0; i < profiles.size(); i++) {
			SettingsProfiles.Profile profile = profiles.get(i);
			int rowY = top + i * LINE;
			if (i > 0) {
				Paint.fill(graphics, x + Rows.PAD_X, rowY, x + w - Rows.PAD_X, rowY + 1, Theme.argb(1.0F, Theme.LINE));
			}
			int right = x + w - Rows.PAD_X;
			for (int b = labels.length - 1; b >= 0; b--) {
				int width = b == 2 ? 16 : Rows.buttonWidth(font, labels[b]);
				right -= width;
				String key = profile.name + "#" + b;
				boolean over = hovered && inside(mouseX, mouseY, right, rowY + 2, width);
				float buttonHover = UiDraw.approach(hovers.getOrDefault(key, 0.0F), over ? 1.0F : 0.0F, ui.dt(), 16.0F);
				hovers.put(key, buttonHover);
				boolean armed = b == 2 && profile.name.equals(deleteArmed) && System.currentTimeMillis() - deleteArmedAt < 3000L;
				Rows.drawButton(graphics, font, ui.palette(), right, rowY + 2, width, 16, labels[b], armed, buttonHover);
				if (over && b == 2) {
					ui.tooltip(Component.translatable(armed ? "rngdropfx.profile.delete_confirm" : "rngdropfx.profile.delete"), mouseX, mouseY);
				}
				right -= 4;
			}
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, profile.name, right - x - Rows.PAD_X - 80), x + Rows.PAD_X, rowY + 6,
					Theme.argb(1.0F, Theme.TEXT));
			String date = TrophyShelf.shortDate(profile.savedAt);
			UiDraw.text(graphics, font, date, right - 6 - font.width(date), rowY + 6, Theme.argb(1.0F, Theme.TEXT_FAINT));
		}
		if (message != null && System.currentTimeMillis() - messageAt < 3000L) {
			ui.tooltip(Component.literal(message), saveX, y + 6);
		}
	}

	private static boolean inside(double mouseX, double mouseY, int left, int top, int width) {
		return mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + 16;
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		owner = ui;
		if (name.contains(mouseX, mouseY)) {
			name.click(ui.font(), mouseX, textLeft);
			ui.focus(name);
			return true;
		}
		if (inside(mouseX, mouseY, saveX, y + 6, saveWidth)) {
			saveCurrent();
			return true;
		}
		List<SettingsProfiles.Profile> profiles = SettingsProfiles.all();
		String[] labels = buttonLabels();
		for (int i = 0; i < profiles.size(); i++) {
			SettingsProfiles.Profile profile = profiles.get(i);
			int rowY = y + TOP + i * LINE;
			int right = x + w - Rows.PAD_X;
			for (int b = labels.length - 1; b >= 0; b--) {
				int width = b == 2 ? 16 : Rows.buttonWidth(ui.font(), labels[b]);
				right -= width;
				if (inside(mouseX, mouseY, right, rowY + 2, width)) {
					press(ui, profile, b);
					return true;
				}
				right -= 4;
			}
		}
		return false;
	}

	private void press(RngMenuScreen ui, SettingsProfiles.Profile profile, int button) {
		switch (button) {
			case 0 -> {
				SettingsCode.Decoded decoded = SettingsCode.decode(profile.code);
				RngConfig settings = decoded.ok() ? SettingsCode.build(decoded.settings(), RngConfig.get()) : null;
				if (settings != null) {
					SettingsCode.apply(settings);
					message = tr("rngdropfx.profile.loaded", profile.name);
				} else {
					message = tr("rngdropfx.profile.error.broken");
				}
				messageAt = System.currentTimeMillis();
				ui.clickSound(1.2F);
			}
			case 1 -> {
				Minecraft.getInstance().keyboardHandler.setClipboard(profile.code);
				message = tr("rngdropfx.profile.copied");
				messageAt = System.currentTimeMillis();
				ui.clickSound(1.1F);
			}
			default -> {
				long now = System.currentTimeMillis();
				if (profile.name.equals(deleteArmed) && now - deleteArmedAt < 3000L) {
					SettingsProfiles.delete(profile.name);
					deleteArmed = null;
					ui.clickSound(0.7F);
				} else {
					deleteArmed = profile.name;
					deleteArmedAt = now;
					ui.clickSound(0.9F);
				}
			}
		}
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		return mouseY >= y && mouseY < y + h;
	}

	@Override
	boolean highlights() {
		return false;
	}
}
