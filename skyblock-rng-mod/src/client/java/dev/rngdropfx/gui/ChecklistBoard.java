package dev.rngdropfx.gui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.rngdropfx.tools.Checklists;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The upgrade checklists: buttons to start a list from a template (drill, Nucleus run, weapon, armour or
 * empty), then each list as a card with its progress, its steps to tick off and a line to add a step.
 * Clicking the title renames a list; the arrow folds it.
 */
final class ChecklistBoard extends Rows.Row {
	private static final int TOP = 26;
	private static final int HEADER = 20;
	private static final int STEP = 13;
	private static final int ADD = 16;
	private static final int GAP = 6;

	private final TextInput input;
	private String editingId;
	private boolean renaming;
	private RngMenuScreen owner;
	private final Map<String, Float> hovers = new HashMap<>();
	private long deleteArmedAt;
	private String deleteArmedId;
	private int inputTextLeft;

	// Layout of the last frame, for clicks.
	private final int[] templateX = new int[Checklists.Template.values().length];
	private final int[] templateWidth = new int[Checklists.Template.values().length];

	ChecklistBoard(String title) {
		super(title, "");
		this.input = new TextInput(80, codePoint -> codePoint >= 32 && codePoint != 127, text -> {
		});
		this.input.onSubmit = this::submit;
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	@Override
	String searchText() {
		StringBuilder text = new StringBuilder(super.searchText()).append(" checklist checkliste upgrade drill bohrer nucleus waffe weapon armor rüstung");
		for (Checklists.Checklist list : Checklists.all()) {
			text.append(' ').append(list.title.toLowerCase(java.util.Locale.ROOT));
		}
		return text.toString();
	}

	@Override
	TextInput input() {
		return input;
	}

	private static int cardHeight(Checklists.Checklist list) {
		return list.collapsed ? HEADER : HEADER + list.steps.size() * STEP + ADD + 4;
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		int height = TOP;
		List<Checklists.Checklist> lists = Checklists.all();
		if (lists.isEmpty()) {
			return height + 24;
		}
		for (Checklists.Checklist list : lists) {
			height += cardHeight(list) + GAP;
		}
		return height + 2;
	}

	private static ItemStack icon(String template) {
		return new ItemStack(switch (template == null ? "" : template) {
			case "drill" -> Items.DIAMOND_PICKAXE;
			case "nucleus" -> Items.AMETHYST_CLUSTER;
			case "weapon" -> Items.DIAMOND_SWORD;
			case "armor" -> Items.DIAMOND_CHESTPLATE;
			default -> Items.WRITABLE_BOOK;
		});
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		owner = ui;
		Font font = ui.font();
		// The template buttons.
		String label = tr("rngdropfx.checklist.new");
		UiDraw.text(graphics, font, label, x + Rows.PAD_X, y + 9, Theme.argb(1.0F, Theme.TEXT_SUB));
		int buttonX = x + Rows.PAD_X + font.width(label) + 8;
		Checklists.Template[] templates = Checklists.Template.values();
		for (int i = 0; i < templates.length; i++) {
			String name = tr("rngdropfx.checklist.template." + templates[i].id());
			templateWidth[i] = font.width(name) + 14;
			templateX[i] = buttonX;
			boolean over = hovered && mouseX >= buttonX && mouseX < buttonX + templateWidth[i] && mouseY >= y + 5 && mouseY < y + 19;
			float hover = UiDraw.approach(hovers.getOrDefault("template" + i, 0.0F), over ? 1.0F : 0.0F, ui.dt(), 16.0F);
			hovers.put("template" + i, hover);
			Rows.drawButton(graphics, font, ui.palette(), buttonX, y + 5, templateWidth[i], 14, name, false, hover);
			buttonX += templateWidth[i] + 4;
		}

		List<Checklists.Checklist> lists = Checklists.all();
		int top = y + TOP;
		if (lists.isEmpty()) {
			UiDraw.text(graphics, font, tr("rngdropfx.checklist.empty"), x + Rows.PAD_X, top + 6, Theme.argb(1.0F, Theme.TEXT_MUTED));
		}
		boolean inputShown = false;
		for (Checklists.Checklist list : lists) {
			int height = cardHeight(list);
			int left = x + 4;
			int right = x + w - 4;
			UiDraw.roundRect(graphics, left, top, right, top + height, 5, Theme.argb(1.0F, Theme.TILE));
			// Header: fold arrow, icon, title, progress, reset and delete.
			int done = list.doneCount();
			int total = list.steps.size();
			boolean complete = total > 0 && done == total;
			String arrow = list.collapsed ? "▸" : "▾";
			UiDraw.text(graphics, font, arrow, left + 6, top + 6, Theme.argb(1.0F, Theme.TEXT_MUTED));
			graphics.item(icon(list.template), left + 16, top + 2);
			String progress = done + "/" + total;
			int deleteX = right - 16;
			int resetX = deleteX - 16;
			int progressRight = resetX - 6;
			int barWidth = 50;
			int barLeft = progressRight - barWidth;
			int progressX = barLeft - 6 - font.width(progress);
			boolean editingTitle = renaming && list.id.equals(editingId) && input.isFocused();
			if (editingTitle) {
				input.x = left + 36;
				input.y = top + 2;
				input.width = Math.max(60, progressX - left - 44);
				input.height = 16;
				inputTextLeft = input.render(graphics, font, ui.palette(), ui.dt(), true, list.title, "", false, false);
				inputShown = true;
			} else {
				String title = UiDraw.ellipsize(font, list.title, Math.max(20, progressX - left - 44));
				UiDraw.text(graphics, font, title, left + 36, top + 6, Theme.argb(1.0F, complete ? Theme.SUCCESS : Theme.TEXT));
			}
			UiDraw.text(graphics, font, progress, progressX, top + 6, Theme.argb(1.0F, complete ? Theme.SUCCESS : Theme.TEXT_MUTED));
			UiDraw.roundRect(graphics, barLeft, top + 8, barLeft + barWidth, top + 11, 1, Theme.argb(1.0F, Theme.LINE_STRONG));
			if (total > 0 && done > 0) {
				UiDraw.roundRect(graphics, barLeft, top + 8, barLeft + Math.max(3, barWidth * done / total), top + 11, 1,
						Theme.argb(1.0F, complete ? Theme.SUCCESS : ui.palette().accent()));
			}
			boolean overReset = hovered && mouseX >= resetX && mouseX < resetX + 14 && mouseY >= top + 3 && mouseY < top + 17;
			boolean overDelete = hovered && mouseX >= deleteX && mouseX < deleteX + 14 && mouseY >= top + 3 && mouseY < top + 17;
			resetIcon(graphics, resetX + 7.0F, top + 10.0F, Theme.argb(1.0F, overReset ? Theme.TEXT : Theme.TEXT_FAINT));
			boolean armed = list.id.equals(deleteArmedId) && System.currentTimeMillis() - deleteArmedAt < 3000L;
			UiDraw.text(graphics, font, "✕", deleteX + 3, top + 6, Theme.argb(1.0F, armed ? Theme.DANGER : overDelete ? Theme.TEXT : Theme.TEXT_FAINT));
			if (overReset) {
				ui.tooltip(Component.translatable("rngdropfx.checklist.reset"), mouseX, mouseY);
			} else if (overDelete) {
				ui.tooltip(Component.translatable(armed ? "rngdropfx.checklist.delete_confirm" : "rngdropfx.checklist.delete"), mouseX, mouseY);
			}
			if (!list.collapsed) {
				int stepTop = top + HEADER;
				for (int i = 0; i < list.steps.size(); i++) {
					Checklists.Step step = list.steps.get(i);
					int rowY = stepTop + i * STEP;
					boolean over = hovered && mouseX >= left && mouseX < right && mouseY >= rowY && mouseY < rowY + STEP;
					if (over) {
						Paint.fill(graphics, left + 2, rowY, right - 2, rowY + STEP, Theme.argb(0.6F, Theme.HOVER));
					}
					int box = left + 10;
					UiDraw.roundRect(graphics, box, rowY + 2, box + 9, rowY + 11, 2,
							Theme.argb(1.0F, step.done ? ui.palette().accent() : Theme.LINE_STRONG));
					if (step.done) {
						UiDraw.text(graphics, font, "✔", box + 1, rowY + 2, 0xFFFFFFFF);
					}
					int textWidth = right - box - 34;
					String text = UiDraw.ellipsize(font, step.text, textWidth);
					int color = step.done ? Theme.TEXT_FAINT : Theme.TEXT_SUB;
					UiDraw.text(graphics, font, text, box + 15, rowY + 3, Theme.argb(1.0F, color));
					if (step.done) {
						Paint.fill(graphics, box + 15, rowY + 6, box + 15 + font.width(text), rowY + 7, Theme.argb(0.7F, Theme.TEXT_FAINT));
					}
					if (over) {
						UiDraw.text(graphics, font, "×", right - 14, rowY + 2, Theme.argb(1.0F, mouseX >= right - 18 ? Theme.DANGER : Theme.TEXT_FAINT));
					}
				}
				int addY = stepTop + list.steps.size() * STEP + 1;
				if (!renaming && list.id.equals(editingId) && input.isFocused()) {
					input.x = left + 8;
					input.y = addY;
					input.width = right - left - 16;
					input.height = 15;
					inputTextLeft = input.render(graphics, font, ui.palette(), ui.dt(), true, tr("rngdropfx.checklist.add_placeholder"), "+ ", false,
							false);
					inputShown = true;
				} else {
					boolean overAdd = hovered && mouseX >= left && mouseX < right && mouseY >= addY && mouseY < addY + ADD;
					UiDraw.text(graphics, font, tr("rngdropfx.checklist.add"), left + 10, addY + 4,
							Theme.argb(1.0F, overAdd ? ui.palette().accent() : Theme.TEXT_FAINT));
				}
			}
			top += height + GAP;
		}
		if (!inputShown && input.isFocused()) {
			ui.focus(null);
		}
	}

	/** A ring with a gap and an arrow head: "start again". */
	private static void resetIcon(GuiGraphicsExtractor graphics, float cx, float cy, int argb) {
		UiDraw.circle(graphics, cx, cy, 4.5F, argb);
		UiDraw.circle(graphics, cx, cy, 3.0F, Theme.argb(1.0F, Theme.TILE));
		int x = Math.round(cx);
		int y = Math.round(cy);
		// The gap at the top right, and the arrow head pointing into it.
		Paint.fill(graphics, x + 1, y - 5, x + 5, y, Theme.argb(1.0F, Theme.TILE));
		Paint.fill(graphics, x + 1, y - 5, x + 2, y - 2, argb);
		Paint.fill(graphics, x, y - 4, x + 4, y - 3, argb);
	}

	private void submit() {
		String value = input.value();
		input.setValue("");
		if (editingId == null) {
			return;
		}
		if (renaming) {
			Checklists.rename(editingId, value);
			editingId = null;
			renaming = false;
			return;
		}
		if (Checklists.addStep(editingId, value) && owner != null) {
			// Stay in the line, to add the next step right away.
			owner.focus(input);
		}
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		owner = ui;
		if (input.isFocused() && input.contains(mouseX, mouseY)) {
			input.click(ui.font(), mouseX, inputTextLeft);
			return true;
		}
		for (int i = 0; i < templateX.length; i++) {
			if (mouseX >= templateX[i] && mouseX < templateX[i] + templateWidth[i] && mouseY >= y + 5 && mouseY < y + 19) {
				Checklists.Template template = Checklists.Template.values()[i];
				Checklists.Checklist list = Checklists.create(template, ChecklistBoard::tr);
				ui.clickSound(1.1F);
				if (list != null && template == Checklists.Template.EMPTY) {
					startEditing(ui, list.id, true, list.title);
				}
				return true;
			}
		}
		int top = y + TOP;
		int left = x + 4;
		int right = x + w - 4;
		for (Checklists.Checklist list : Checklists.all()) {
			int height = cardHeight(list);
			if (mouseY >= top && mouseY < top + height) {
				if (mouseY < top + HEADER) {
					int deleteX = right - 16;
					int resetX = deleteX - 16;
					if (mouseX >= deleteX && mouseX < deleteX + 14) {
						long now = System.currentTimeMillis();
						if (list.id.equals(deleteArmedId) && now - deleteArmedAt < 3000L) {
							Checklists.delete(list.id);
							deleteArmedId = null;
							ui.clickSound(0.7F);
						} else {
							deleteArmedId = list.id;
							deleteArmedAt = now;
							ui.clickSound(0.9F);
						}
						return true;
					}
					if (mouseX >= resetX && mouseX < resetX + 14) {
						Checklists.reset(list.id);
						ui.clickSound(0.9F);
						return true;
					}
					if (mouseX < left + 34) {
						Checklists.setCollapsed(list.id, !list.collapsed);
						ui.clickSound(1.0F);
						return true;
					}
					startEditing(ui, list.id, true, list.title);
					return true;
				}
				int index = (int) ((mouseY - top - HEADER) / STEP);
				if (index >= 0 && index < list.steps.size()) {
					if (mouseX >= right - 18) {
						Checklists.removeStep(list.id, index);
						ui.clickSound(0.8F);
					} else {
						boolean wasDone = list.steps.get(index).done;
						Checklists.toggle(list.id, index);
						ui.clickSound(wasDone ? 0.9F : 1.2F);
					}
					return true;
				}
				startEditing(ui, list.id, false, "");
				return true;
			}
			top += height + GAP;
		}
		return false;
	}

	private void startEditing(RngMenuScreen ui, String id, boolean rename, String text) {
		// A click back into the same line keeps what was typed.
		boolean same = id.equals(editingId) && rename == renaming && !input.value().isEmpty();
		editingId = id;
		renaming = rename;
		if (!same) {
			input.setValue(text);
		}
		ui.focus(input);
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
