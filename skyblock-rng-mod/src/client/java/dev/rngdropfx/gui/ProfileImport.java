package dev.rngdropfx.gui;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.SettingsCode;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Imports a profile code: paste it, see whether it is valid and how many settings it changes, then take it
 * over. The settings from before can be brought back.
 */
final class ProfileImport extends Rows.Row {
	private final TextInput input;
	private RngConfig candidate;
	private int changes;
	private String error;
	private String done;
	private int textLeft;
	private float pasteHover;
	private float applyHover;
	private float undoHover;
	private int pasteX;
	private int pasteWidth;
	private int applyX;
	private int applyWidth;
	private int undoX;
	private int undoY;
	private int undoWidth;
	private final Rows.Paragraph status = new Rows.Paragraph();
	private int statusColor;
	private int statusHeight;
	private final Rows.Paragraph undoHint = new Rows.Paragraph();
	private RngMenuScreen owner;

	ProfileImport(String title) {
		super(title, "");
		this.input = new TextInput(8000, codePoint -> codePoint > 32 && codePoint != 127, text -> check());
		this.input.onSubmit = this::apply;
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	@Override
	String searchText() {
		return (super.searchText() + " profile profil code import importieren share teilen").toLowerCase(java.util.Locale.ROOT);
	}

	@Override
	TextInput input() {
		return input;
	}

	private void check() {
		done = null;
		String value = input.value();
		if (value.isBlank()) {
			candidate = null;
			error = null;
			return;
		}
		SettingsCode.Decoded decoded = SettingsCode.decode(value);
		if (!decoded.ok()) {
			candidate = null;
			error = decoded.error();
			return;
		}
		candidate = SettingsCode.build(decoded.settings(), RngConfig.get());
		error = candidate == null ? "rngdropfx.profile.error.broken" : null;
		changes = candidate == null ? 0 : SettingsCode.changes(RngConfig.get(), candidate);
	}

	/** Takes over the checked code. */
	private void apply() {
		if (candidate == null) {
			return;
		}
		SettingsCode.apply(candidate);
		done = tr("rngdropfx.profile.applied", changes);
		candidate = null;
		input.setValue("");
		if (owner != null) {
			owner.clickSound(1.2F);
		}
	}

	private boolean hasUndo() {
		return SettingsCode.canUndo();
	}

	/** What the code in the field is, or what became of it. */
	private Rows.Status status() {
		if (done != null) {
			return new Rows.Status(Theme.SUCCESS, done);
		}
		if (error != null) {
			return new Rows.Status(Theme.DANGER, tr(error));
		}
		if (candidate != null) {
			return new Rows.Status(Theme.SUCCESS, changes == 0 ? tr("rngdropfx.profile.same") : tr("rngdropfx.profile.valid", changes));
		}
		return new Rows.Status(Theme.TEXT_MUTED, tr("rngdropfx.profile.hint"));
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		Font font = ui.font();
		int room = width - Rows.PAD_X * 2;
		applyWidth = done == null && error == null && candidate != null && changes > 0 ? Rows.buttonWidth(font, tr("rngdropfx.profile.apply")) : 0;
		Rows.Status now = status();
		statusColor = now.color();
		statusHeight = status.set(font, now.text(), room - 12 - (applyWidth > 0 ? applyWidth + 8 : 0));
		undoWidth = hasUndo() ? Rows.buttonWidth(font, tr("rngdropfx.profile.undo")) : 0;
		int height = 40 + statusHeight;
		return undoWidth == 0 ? height : height + Math.max(22, undoHint.set(font, tr("rngdropfx.profile.undo_hint"), room - undoWidth - 8) + 10);
	}

	@Override
	String problem(RngMenuScreen ui, int width) {
		height(ui, width);
		undoHint.set(ui.font(), tr("rngdropfx.profile.undo_hint"), width - Rows.PAD_X * 2 - Rows.buttonWidth(ui.font(), tr("rngdropfx.profile.undo")) - 8);
		return status.problem() != null ? status.problem() : undoHint.problem();
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		owner = ui;
		Font font = ui.font();
		String paste = tr("rngdropfx.profile.paste");
		pasteWidth = Rows.buttonWidth(font, paste);
		pasteX = x + w - Rows.PAD_X - pasteWidth;
		input.x = x + Rows.PAD_X;
		input.y = y + 6;
		input.width = pasteX - 6 - input.x;
		input.height = 16;
		textLeft = input.render(graphics, font, ui.palette(), ui.dt(), hovered && input.contains(mouseX, mouseY), tr("rngdropfx.profile.placeholder"),
				"", error != null, false);
		pasteHover = UiDraw.approach(pasteHover, hovered && inside(mouseX, mouseY, pasteX, y + 6, pasteWidth) ? 1.0F : 0.0F, ui.dt(), 16.0F);
		Rows.drawButton(graphics, font, ui.palette(), pasteX, y + 6, pasteWidth, 16, paste, false, pasteHover);

		int lineY = y + 30;
		if (applyWidth > 0) {
			applyX = x + w - Rows.PAD_X - applyWidth;
			applyHover = UiDraw.approach(applyHover, hovered && inside(mouseX, mouseY, applyX, lineY - 4, applyWidth) ? 1.0F : 0.0F, ui.dt(), 16.0F);
			Rows.drawButton(graphics, font, ui.palette(), applyX, lineY - 4, applyWidth, 16, tr("rngdropfx.profile.apply"), true, applyHover);
		}
		UiDraw.circle(graphics, x + Rows.PAD_X + 3.0F, lineY + 4.0F, 2.5F, Theme.argb(1.0F, statusColor));
		status.draw(graphics, font, x + Rows.PAD_X + 10, lineY, Theme.argb(1.0F, Theme.TEXT_SUB));

		if (undoWidth > 0) {
			undoX = x + w - Rows.PAD_X - undoWidth;
			undoY = y + 42 + statusHeight;
			undoHint.draw(graphics, font, x + Rows.PAD_X, undoY + 4, Theme.argb(1.0F, Theme.TEXT_MUTED));
			undoHover = UiDraw.approach(undoHover, hovered && inside(mouseX, mouseY, undoX, undoY, undoWidth) ? 1.0F : 0.0F, ui.dt(), 16.0F);
			Rows.drawButton(graphics, font, ui.palette(), undoX, undoY, undoWidth, 16, tr("rngdropfx.profile.undo"), false, undoHover);
		}
	}

	private static boolean inside(double mouseX, double mouseY, int left, int top, int width) {
		return mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + 16;
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		owner = ui;
		if (input.contains(mouseX, mouseY)) {
			input.click(ui.font(), mouseX, textLeft);
			ui.focus(input);
			return true;
		}
		if (inside(mouseX, mouseY, pasteX, y + 6, pasteWidth)) {
			input.setValue(Minecraft.getInstance().keyboardHandler.getClipboard().trim());
			check();
			ui.clickSound(1.0F);
			return true;
		}
		if (applyWidth > 0 && inside(mouseX, mouseY, applyX, y + 26, applyWidth)) {
			apply();
			return true;
		}
		if (undoWidth > 0 && inside(mouseX, mouseY, undoX, undoY, undoWidth)) {
			if (SettingsCode.undo()) {
				done = tr("rngdropfx.profile.undone");
				ui.clickSound(0.9F);
			}
			return true;
		}
		return false;
	}

	/** Pastes a code and takes it over; used by the automated client test. */
	int importCode(String code) {
		input.setValue(code);
		check();
		int count = candidate == null ? -1 : changes;
		apply();
		return count;
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		return input.contains(mouseX, mouseY) || inside(mouseX, mouseY, pasteX, y + 6, pasteWidth)
				|| (applyWidth > 0 && inside(mouseX, mouseY, applyX, y + 26, applyWidth))
				|| (undoWidth > 0 && inside(mouseX, mouseY, undoX, undoY, undoWidth));
	}

	@Override
	boolean highlights() {
		return false;
	}
}
