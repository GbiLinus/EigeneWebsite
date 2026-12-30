package dev.rngdropfx.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.lwjgl.glfw.GLFW;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.tools.DonExpresso;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * The HUD editor: every HUD part (hotbar with its bars, inventory, stats bar, Don Expresso countdown,
 * drop banner) shows where it is, and the mouse moves it anywhere. Drag to move, the mouse wheel over a
 * part to resize it, right click to put it back. Parts snap to the screen's edges and centre lines and
 * to each other's edges; Shift moves them freely. Arrow keys nudge the part last touched by one pixel
 * (with Shift by ten). Esc or "Done" saves and goes back. The toolbar finds the free space by itself and
 * can be dragged out of the way.
 */
public final class HudEditorScreen extends Screen {
	/** Drawing order, back to front: the big banner first, so the frames of the others stay on top. */
	private static final HudPart[] ORDER = {HudPart.BANNER, HudPart.SIDEBAR, HudPart.HOTBAR, HudPart.INVENTORY, HudPart.STATS, HudPart.DON_TIMER, HudPart.PROFIT,
			HudPart.PICKAXE, HudPart.PLAN, HudPart.FORGE, HudPart.FORGE_PLAN};
	private static final int TOOLBAR_WIDTH = 250;
	private static final int TOOLBAR_HEIGHT = 66;
	private static final int BUTTON_HEIGHT = 16;

	private final Screen parent;
	private HudPart dragging;
	private HudPart selected;
	private float grabX;
	private float grabY;
	private final List<Float> guidesX = new ArrayList<>();
	private final List<Float> guidesY = new ArrayList<>();
	private int toolbarX;
	private int toolbarY;
	private boolean toolbarPlaced;
	/** The player dragged the toolbar: it stays where they put it. */
	private boolean toolbarMoved;
	private boolean draggingToolbar;

	public HudEditorScreen(Screen parent) {
		super(Component.translatable("rngdropfx.hud.editor.title"));
		this.parent = parent;
	}

	/** True while the editor is open; the HUD parts then show even where they would hide. */
	public static boolean isOpen() {
		return Minecraft.getInstance().gui.screen() instanceof HudEditorScreen;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void removed() {
		// However it is left: the game closes screens by itself too, on a kick for example.
		RngConfig.save();
		super.removed();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	// ----- Drawing -----

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		// Only a light veil and a fine grid in the accent colour: the HUD stays visible underneath.
		Paint.fill(graphics, 0, 0, width, height, Theme.argb(0.30F, Theme.BG_DEEP));
		int grid = Theme.argb(0.06F, Theme.accent());
		for (int x = 20; x < width; x += 20) {
			Paint.fill(graphics, x, 0, x + 1, height, grid);
		}
		for (int y = 20; y < height; y += 20) {
			Paint.fill(graphics, 0, y, width, y + 1, grid);
		}
		int center = Theme.argb(0.14F, Theme.accent());
		Paint.fill(graphics, width / 2, 0, width / 2 + 1, height, center);
		Paint.fill(graphics, 0, height / 2, width, height / 2 + 1, center);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		RngConfig config = RngConfig.get();
		HudPart hovered = dragging != null ? dragging : partAt(mouseX, mouseY);
		for (HudPart part : ORDER) {
			HudLayout.Box box = box(part);
			boolean live = minecraft.player != null && part.enabled(config);
			if (!part.enabled(config) || (minecraft.player == null && part != HudPart.DON_TIMER && part != HudPart.BANNER)) {
				drawPlaceholder(graphics, part, box, part.enabled(config));
			} else if (part == HudPart.DON_TIMER) {
				DonExpresso.drawCountdown(graphics, minecraft, 105_000L);
			} else if (part == HudPart.BANNER) {
				drawBannerPreview(graphics, box);
			}
			drawFrame(graphics, part, box, part == hovered, part == selected, live || part == HudPart.DON_TIMER || part == HudPart.BANNER);
		}
		int accent = Theme.accent();
		for (float x : guidesX) {
			Paint.fill(graphics, Math.round(x), 0, Math.round(x) + 1, height, Theme.argb(0.85F, accent));
		}
		for (float y : guidesY) {
			Paint.fill(graphics, 0, Math.round(y), width, Math.round(y) + 1, Theme.argb(0.85F, accent));
		}
		drawToolbar(graphics, mouseX, mouseY);
	}

	private void drawPlaceholder(GuiGraphicsExtractor graphics, HudPart part, HudLayout.Box box, boolean enabled) {
		int x1 = Math.round(box.x());
		int y1 = Math.round(box.y());
		int x2 = Math.round(box.right());
		int y2 = Math.round(box.bottom());
		UiDraw.roundRect(graphics, x1, y1, x2, y2, 5, Theme.argb(enabled ? 0.85F : 0.45F, Theme.PANEL));
		UiDraw.roundBorder(graphics, x1, y1, x2, y2, 5, Theme.argb(0.8F, Theme.LINE_STRONG));
		String name = I18n.get(part.translationKey());
		if (!enabled) {
			name = I18n.get("rngdropfx.hud.editor.off", name);
		}
		name = UiDraw.ellipsize(font, name, Math.max(10, x2 - x1 - 8));
		UiDraw.text(graphics, font, name, (x1 + x2 - font.width(name)) / 2, (y1 + y2 - 8) / 2, Theme.argb(1.0F, Theme.TEXT_MUTED));
	}

	/** A see-through stand-in for the drop banner at its place and size, so it hides nothing behind it. */
	private void drawBannerPreview(GuiGraphicsExtractor graphics, HudLayout.Box box) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		int w = HudLayout.BANNER_WIDTH;
		int h = HudLayout.BANNER_HEIGHT;
		int accent = Theme.accent();
		UiDraw.roundRect(graphics, 0, 0, w, h, 7, Theme.argb(0.30F, Theme.PANEL));
		Paint.fillGradient(graphics, 1, 2, w - 1, h / 2, Theme.argb(0.12F, 0xFFAA00), Theme.argb(0.0F, 0xFFAA00));
		UiDraw.roundBorder(graphics, 0, 0, w, h, 7, Theme.argb(0.55F, Theme.LINE_STRONG));
		UiDraw.accentLine(graphics, 8, w - 8, 0, 0.6F, accent);
		String headline = I18n.get("rngdropfx.hud.editor.banner_title");
		graphics.pose().pushMatrix();
		graphics.pose().translate(w / 2.0F, 18.0F);
		graphics.pose().scale(1.6F, 1.6F);
		UiDraw.text(graphics, font, headline, -font.width(headline) / 2, 0, Theme.argb(0.55F, 0xFFAA00));
		graphics.pose().popMatrix();
		String item = I18n.get("rngdropfx.hud.editor.banner_item");
		UiDraw.text(graphics, font, item, (w - font.width(item)) / 2, 50, Theme.argb(0.6F, Theme.palette().text()));
		String sub = I18n.get("rngdropfx.hud.editor.banner_sub");
		UiDraw.text(graphics, font, sub, (w - font.width(sub)) / 2, 66, Theme.argb(0.6F, Theme.TEXT_MUTED));
		graphics.pose().popMatrix();
	}

	private void drawFrame(GuiGraphicsExtractor graphics, HudPart part, HudLayout.Box box, boolean hovered, boolean selected, boolean live) {
		int accent = Theme.colourful() ? part.color() : Theme.accent();
		int x1 = Math.round(box.x()) - 2;
		int y1 = Math.round(box.y()) - 2;
		int x2 = Math.round(box.right()) + 2;
		int y2 = Math.round(box.bottom()) + 2;
		if (hovered || selected) {
			UiDraw.roundRect(graphics, x1, y1, x2, y2, 5, Theme.argb(0.10F, accent));
		}
		UiDraw.roundBorder(graphics, x1, y1, x2, y2, 5, Theme.argb(hovered || selected ? 1.0F : 0.45F, accent));
		// Name and size in a small tag above the part (below it at the top of the screen).
		String tag = I18n.get(part.translationKey()) + "  " + String.format(Locale.ROOT, "%.2f×", box.scale());
		int tagWidth = font.width(tag) + 10;
		int tagX = Math.max(1, Math.min(width - tagWidth - 1, x1));
		int tagY = y1 >= 14 ? y1 - 13 : y2 + 2;
		UiDraw.roundRect(graphics, tagX, tagY, tagX + tagWidth, tagY + 12, 4,
				Theme.argb(0.95F, hovered || selected ? Theme.derive(accent).strong() : Theme.mix(Theme.PANEL, accent, Theme.colourful() ? 0.18F : 0.0F)));
		UiDraw.roundBorder(graphics, tagX, tagY, tagX + tagWidth, tagY + 12, 4, Theme.argb(1.0F, hovered || selected ? accent : Theme.LINE_STRONG));
		UiDraw.text(graphics, font, tag, tagX + 5, tagY + 2, Theme.argb(live ? 1.0F : 0.6F, Theme.TEXT));
	}

	private void drawToolbar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (!toolbarMoved && (!toolbarPlaced || dragging == null)) {
			placeToolbar();
		}
		int x = toolbarX;
		int y = toolbarY;
		HudStyle.panel(graphics, x, y, x + toolbarWidth(), y + TOOLBAR_HEIGHT, 8);
		Theme.Palette palette = Theme.palette();
		UiDraw.text(graphics, font, I18n.get("rngdropfx.hud.editor.title"), x + 10, y + 7, Theme.argb(1.0F, Theme.TEXT));
		String hint = UiDraw.ellipsize(font, I18n.get("rngdropfx.hud.editor.hint"), toolbarWidth() - 20);
		UiDraw.text(graphics, font, hint, x + 10, y + 20, Theme.argb(1.0F, Theme.TEXT_MUTED));
		String hint2 = UiDraw.ellipsize(font, I18n.get("rngdropfx.hud.editor.hint2"), toolbarWidth() - 20);
		UiDraw.text(graphics, font, hint2, x + 10, y + 31, Theme.argb(1.0F, Theme.TEXT_MUTED));
		drawButton(graphics, resetButton(), I18n.get("rngdropfx.hud.editor.reset_all"), false, mouseX, mouseY, palette);
		drawButton(graphics, doneButton(), I18n.get("rngdropfx.hud.editor.done"), true, mouseX, mouseY, palette);
	}

	private void drawButton(GuiGraphicsExtractor graphics, int[] r, String label, boolean primary, int mouseX, int mouseY, Theme.Palette palette) {
		boolean hover = mouseX >= r[0] && mouseX < r[2] && mouseY >= r[1] && mouseY < r[3];
		int fill = primary ? palette.strong() : Theme.TILE;
		if (hover) {
			fill = Theme.mix(fill, 0xFFFFFF, 0.12F);
		}
		UiDraw.roundRect(graphics, r[0], r[1], r[2], r[3], 4, Theme.argb(1.0F, fill));
		UiDraw.roundBorder(graphics, r[0], r[1], r[2], r[3], 4, Theme.argb(1.0F, primary ? palette.accent() : Theme.LINE_STRONG));
		UiDraw.text(graphics, font, label, (r[0] + r[2] - font.width(label)) / 2, r[1] + 4, Theme.argb(1.0F, Theme.TEXT));
	}

	private int[] resetButton() {
		int y = toolbarY + TOOLBAR_HEIGHT - BUTTON_HEIGHT - 6;
		return new int[] {toolbarX + 10, y, toolbarX + toolbarWidth() / 2 - 4, y + BUTTON_HEIGHT};
	}

	private int[] doneButton() {
		int y = toolbarY + TOOLBAR_HEIGHT - BUTTON_HEIGHT - 6;
		return new int[] {toolbarX + toolbarWidth() / 2 + 4, y, toolbarX + toolbarWidth() - 10, y + BUTTON_HEIGHT};
	}

	private int toolbarWidth() {
		return Math.max(120, Math.min(TOOLBAR_WIDTH, width - 8));
	}

	/**
	 * The toolbar goes where it covers the least of the HUD parts, as near the middle of the screen as
	 * that allows. Once the player drags it, it stays where they put it.
	 */
	private void placeToolbar() {
		int w = toolbarWidth();
		List<HudLayout.Box> boxes = new ArrayList<>();
		List<Float> weights = new ArrayList<>();
		for (HudPart part : ORDER) {
			boxes.add(box(part));
			// The banner is only a see-through outline here: covering it matters little.
			weights.add(part == HudPart.BANNER ? 0.15F : 1.0F);
		}
		float bestScore = Float.MAX_VALUE;
		for (int y = 4; y <= Math.max(4, height - TOOLBAR_HEIGHT - 4); y += 6) {
			for (int x = 4; x <= Math.max(4, width - w - 4); x += 6) {
				float covered = 0.0F;
				for (int i = 0; i < boxes.size(); i++) {
					HudLayout.Box box = boxes.get(i);
					// The part with its frame and the name tag above it.
					float ix = Math.min(x + w, box.right() + 4) - Math.max(x, box.x() - 4);
					float iy = Math.min(y + TOOLBAR_HEIGHT, box.bottom() + 4) - Math.max(y, box.y() - 16);
					if (ix > 0.0F && iy > 0.0F) {
						covered += ix * iy * weights.get(i);
					}
				}
				float away = Math.abs(x + w / 2.0F - width / 2.0F) + Math.abs(y + TOOLBAR_HEIGHT / 2.0F - height / 2.0F);
				float score = covered + away * 0.5F;
				if (score < bestScore) {
					bestScore = score;
					toolbarX = x;
					toolbarY = y;
				}
			}
		}
		toolbarPlaced = true;
	}

	private boolean inToolbar(double mouseX, double mouseY) {
		return mouseX >= toolbarX && mouseX < toolbarX + toolbarWidth() && mouseY >= toolbarY && mouseY < toolbarY + TOOLBAR_HEIGHT;
	}

	// ----- Input -----

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			if (inside(resetButton(), mouseX, mouseY)) {
				HudLayout.resetAll();
				toolbarPlaced = false;
				return true;
			}
			if (inside(doneButton(), mouseX, mouseY)) {
				onClose();
				return true;
			}
			if (inToolbar(mouseX, mouseY)) {
				// Grab the toolbar itself, to move it out of the way.
				draggingToolbar = true;
				grabX = (float) mouseX - toolbarX;
				grabY = (float) mouseY - toolbarY;
				return true;
			}
		}
		HudPart part = inToolbar(mouseX, mouseY) ? null : partAt(mouseX, mouseY);
		if (part == null) {
			selected = null;
			return super.mouseClicked(event, doubleClick);
		}
		selected = part;
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			HudLayout.reset(part);
			return true;
		}
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			HudLayout.Box box = box(part);
			dragging = part;
			grabX = (float) mouseX - box.x();
			grabY = (float) mouseY - box.y();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (draggingToolbar) {
			toolbarX = Math.max(0, Math.min(width - toolbarWidth(), Math.round((float) event.x() - grabX)));
			toolbarY = Math.max(0, Math.min(height - TOOLBAR_HEIGHT, Math.round((float) event.y() - grabY)));
			toolbarMoved = true;
			return true;
		}
		if (dragging == null) {
			return super.mouseDragged(event, dragX, dragY);
		}
		dragTo(dragging, (float) event.x() - grabX, (float) event.y() - grabY, (event.modifiers() & GLFW.GLFW_MOD_SHIFT) == 0);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (draggingToolbar) {
			draggingToolbar = false;
			return true;
		}
		if (dragging != null) {
			dragging = null;
			guidesX.clear();
			guidesY.clear();
			toolbarPlaced = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		HudPart part = partAt(mouseX, mouseY);
		if (part == null || scrollY == 0.0) {
			return false;
		}
		selected = part;
		HudLayout.resize(part, minecraft, box(part).scale() + (scrollY > 0.0 ? 0.05F : -0.05F), width, height);
		toolbarPlaced = false;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (selected != null) {
			int step = (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? 10 : 1;
			int dx = key == GLFW.GLFW_KEY_LEFT ? -step : key == GLFW.GLFW_KEY_RIGHT ? step : 0;
			int dy = key == GLFW.GLFW_KEY_UP ? -step : key == GLFW.GLFW_KEY_DOWN ? step : 0;
			if (dx != 0 || dy != 0) {
				HudLayout.Box box = box(selected);
				HudLayout.move(selected, minecraft, box.x() + dx, box.y() + dy, width, height);
				return true;
			}
			if (key == GLFW.GLFW_KEY_R) {
				HudLayout.reset(selected);
				return true;
			}
		}
		return super.keyPressed(event);
	}

	/** Moves a part to (x, y), snapped to edges, centre lines and other parts unless {@code snap} is false. */
	public void dragTo(HudPart part, float x, float y, boolean snap) {
		guidesX.clear();
		guidesY.clear();
		HudLayout.Box box = box(part);
		if (snap) {
			List<float[]> othersX = new ArrayList<>();
			List<float[]> othersY = new ArrayList<>();
			for (HudPart other : ORDER) {
				if (other != part) {
					HudLayout.Box b = box(other);
					othersX.add(new float[] {b.x(), b.right()});
					othersY.add(new float[] {b.y(), b.bottom()});
				}
			}
			float[] sx = HudLayout.snap(x, box.width(), width, othersX);
			float[] sy = HudLayout.snap(y, box.height(), height, othersY);
			x = sx[0];
			y = sy[0];
			if (!Float.isNaN(sx[1])) {
				guidesX.add(sx[1]);
			}
			if (!Float.isNaN(sy[1])) {
				guidesY.add(sy[1]);
			}
		}
		HudLayout.move(part, minecraft, x, y, width, height);
	}

	/** The part under the mouse; where parts overlap, the smallest, so a part on top of a big one can still be grabbed. */
	private HudPart partAt(double mouseX, double mouseY) {
		HudPart found = null;
		float smallest = Float.MAX_VALUE;
		for (HudPart part : ORDER) {
			HudLayout.Box box = box(part);
			float area = box.width() * box.height();
			if (box.contains(mouseX, mouseY) && area < smallest) {
				smallest = area;
				found = part;
			}
		}
		return found;
	}

	/** Where a part is now; used by the automated client test too. */
	public HudLayout.Box box(HudPart part) {
		return HudLayout.box(part, minecraft, width, height);
	}

	private static boolean inside(int[] r, double x, double y) {
		return x >= r[0] && x < r[2] && y >= r[1] && y < r[3];
	}
}
