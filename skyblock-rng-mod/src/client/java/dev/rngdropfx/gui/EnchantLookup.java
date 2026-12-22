package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.tools.Enchants;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Looks up the highest enchantments of an item: type a name ("Hyperion", "Divan's Drill") or an item type
 * ("sword", "drill"), pick a suggestion, and the row lists every enchantment the item can have at its
 * maximum level, the groups of which only one fits, and the ultimate enchantments.
 */
final class EnchantLookup extends Rows.Row {
	private static final int INPUT = 26;
	private static final int SUGGESTION = 15;
	private static final int LINE = 11;
	private static final int ULTIMATE = 0xFF6CE0;

	/** A suggestion: an item, or an item type on its own. */
	private record Suggestion(SkyblockItem item, String type) {
	}

	private final TextInput input;
	private List<Suggestion> suggestions = List.of();
	private SkyblockItem item;
	private String type;
	private Enchants.Sheet sheet;
	private int textLeft;
	private int hovered = -1;

	EnchantLookup(String title) {
		super(title, "");
		this.input = new TextInput(40, codePoint -> codePoint >= 32 && codePoint != 127, this::search);
		this.input.onSubmit = () -> {
			if (!suggestions.isEmpty()) {
				choose(suggestions.get(0));
			}
		};
	}

	@Override
	String searchText() {
		return (super.searchText() + " enchant enchantment verzauberung max maxed").toLowerCase(Locale.ROOT);
	}

	@Override
	TextInput input() {
		return input;
	}

	private void search(String query) {
		List<Suggestion> found = new ArrayList<>();
		String lower = query.trim().toLowerCase(Locale.ROOT);
		if (!lower.isEmpty()) {
			for (String candidate : Enchants.types()) {
				String name = typeName(candidate).toLowerCase(Locale.ROOT);
				if (candidate.toLowerCase(Locale.ROOT).startsWith(lower) || name.startsWith(lower)) {
					found.add(new Suggestion(null, candidate));
				}
			}
			for (SkyblockItem candidate : SkyblockItemIndex.search(query, 6, entry -> Enchants.typeOf(entry.category()) != null)) {
				found.add(new Suggestion(candidate, Enchants.typeOf(candidate.category())));
			}
		}
		suggestions = found.size() > 7 ? found.subList(0, 7) : found;
	}

	private void choose(Suggestion suggestion) {
		item = suggestion.item();
		type = suggestion.type();
		sheet = Enchants.sheet(type);
		input.setValue("");
		suggestions = List.of();
	}

	/** "FISHING_ROD" in the player's language. */
	static String typeName(String type) {
		String key = "rngdropfx.enchants.type." + type.toLowerCase(Locale.ROOT);
		String name = Component.translatable(key).getString();
		return name.equals(key) ? type.replace('_', ' ') : name;
	}

	private static int columns(int width) {
		return width >= 430 ? 3 : 2;
	}

	private static int rows(int count, int columns) {
		return (count + columns - 1) / columns;
	}

	private int resultHeight(int width) {
		if (sheet == null) {
			return 16;
		}
		int columns = columns(width);
		int height = 30 + 12 + rows(sheet.single().size(), columns) * LINE;
		if (!sheet.choices().isEmpty()) {
			height += 6 + 12 + sheet.choices().size() * LINE;
		}
		if (!sheet.ultimates().isEmpty()) {
			height += 6 + 12 + rows(sheet.ultimates().size(), columns) * LINE;
		}
		return height + 6;
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		return INPUT + suggestions.size() * SUGGESTION + resultHeight(width);
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean over) {
		Font font = ui.font();
		input.x = x + Rows.PAD_X;
		input.y = y + 5;
		input.width = w - Rows.PAD_X * 2;
		input.height = 16;
		textLeft = input.render(graphics, font, ui.palette(), ui.dt(), over && input.contains(mouseX, mouseY),
				Component.translatable("rngdropfx.enchants.placeholder").getString(), "", false, true);

		int top = y + INPUT;
		hovered = -1;
		for (int i = 0; i < suggestions.size(); i++) {
			Suggestion suggestion = suggestions.get(i);
			int rowY = top + i * SUGGESTION;
			boolean hover = over && mouseY >= rowY && mouseY < rowY + SUGGESTION && mouseX >= x && mouseX < x + w;
			if (hover) {
				hovered = i;
				UiDraw.roundRect(graphics, x + 6, rowY, x + w - 6, rowY + SUGGESTION - 1, 3, Theme.argb(0.8F, Theme.HOVER));
			}
			String name = suggestion.item() != null ? suggestion.item().name() : typeName(suggestion.type());
			if (suggestion.item() != null) {
				ItemImages.draw(graphics, name, new ItemStack(Items.ENCHANTED_BOOK), x + 18.0F, rowY + 7.0F, 12.0F);
			} else {
				graphics.item(new ItemStack(Items.ENCHANTED_BOOK), x + 10, rowY - 1);
			}
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, name, w - 140), x + 30, rowY + 3, Theme.argb(1.0F, Theme.TEXT));
			String typeLabel = typeName(suggestion.type());
			UiDraw.text(graphics, font, typeLabel, x + w - 12 - font.width(typeLabel), rowY + 3, Theme.argb(1.0F, Theme.TEXT_FAINT));
		}
		top += suggestions.size() * SUGGESTION;

		if (sheet == null) {
			UiDraw.text(graphics, font, Component.translatable("rngdropfx.enchants.hint").getString(), x + Rows.PAD_X, top + 3,
					Theme.argb(1.0F, Theme.TEXT_MUTED));
			return;
		}
		// The item or type.
		String heading = item != null ? item.name() : typeName(type);
		if (item != null) {
			ItemImages.draw(graphics, item.name(), new ItemStack(Items.ENCHANTED_BOOK), x + 20.0F, top + 13.0F, 20.0F);
		} else {
			graphics.item(new ItemStack(Items.ENCHANTED_BOOK), x + 12, top + 5);
		}
		UiDraw.text(graphics, font, heading, x + 36, top + 5, Theme.argb(1.0F, Theme.TEXT));
		String sub = typeName(type) + (item != null && !item.tier().isEmpty() ? "  ·  " + item.tier() : "");
		UiDraw.text(graphics, font, sub, x + 36, top + 16, Theme.argb(1.0F, Theme.TEXT_MUTED));
		top += 30;
		int columns = columns(w);
		int column = (w - Rows.PAD_X * 2) / columns;
		top = section(graphics, font, Component.translatable("rngdropfx.enchants.all").getString(), top);
		top = grid(graphics, font, sheet.single(), top, columns, column, Theme.TEXT_SUB, mouseX, mouseY, ui);
		if (!sheet.choices().isEmpty()) {
			top = section(graphics, font, Component.translatable("rngdropfx.enchants.choose").getString(), top + 6);
			for (List<Enchants.Enchant> choice : sheet.choices()) {
				StringBuilder line = new StringBuilder();
				for (Enchants.Enchant enchant : choice) {
					if (line.length() > 0) {
						line.append("  /  ");
					}
					line.append(enchant.name()).append(' ').append(enchant.roman());
				}
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, line.toString(), w - Rows.PAD_X * 2), x + Rows.PAD_X, top,
						Theme.argb(1.0F, Theme.TEXT_SUB));
				top += LINE;
			}
		}
		if (!sheet.ultimates().isEmpty()) {
			top = section(graphics, font, Component.translatable("rngdropfx.enchants.ultimate").getString(), top + 6);
			grid(graphics, font, sheet.ultimates(), top, columns, column, ULTIMATE, mouseX, mouseY, ui);
		}
	}

	private int section(GuiGraphicsExtractor graphics, Font font, String label, int top) {
		UiDraw.text(graphics, font, label, x + Rows.PAD_X, top, Theme.argb(1.0F, Theme.TEXT_MUTED));
		Paint.fill(graphics, x + Rows.PAD_X + font.width(label) + 6, top + 4, x + w - Rows.PAD_X, top + 5, Theme.argb(1.0F, Theme.LINE));
		return top + 12;
	}

	private int grid(GuiGraphicsExtractor graphics, Font font, List<Enchants.Enchant> enchants, int top, int columns, int column, int color,
			int mouseX, int mouseY, RngMenuScreen ui) {
		for (int i = 0; i < enchants.size(); i++) {
			Enchants.Enchant enchant = enchants.get(i);
			int cellX = x + Rows.PAD_X + (i % columns) * column;
			int cellY = top + (i / columns) * LINE;
			String name = enchant.name() + " ";
			String level = enchant.roman();
			String shown = UiDraw.ellipsize(font, name, column - font.width(level) - 10);
			UiDraw.text(graphics, font, shown, cellX, cellY, Theme.argb(1.0F, color));
			UiDraw.text(graphics, font, level, cellX + font.width(shown), cellY, Theme.argb(1.0F, 0xF2C94C));
			if (!enchant.note().isEmpty()) {
				UiDraw.text(graphics, font, "*", cellX + font.width(shown) + font.width(level) + 1, cellY, Theme.argb(1.0F, Theme.INFO));
				if (mouseX >= cellX && mouseX < cellX + column && mouseY >= cellY && mouseY < cellY + LINE) {
					ui.tooltip(Component.translatable("rngdropfx.enchants.note." + enchant.note()), mouseX, mouseY);
				}
			}
		}
		return top + rows(enchants.size(), columns) * LINE;
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		if (input.contains(mouseX, mouseY)) {
			input.click(ui.font(), mouseX, textLeft);
			ui.focus(input);
			return true;
		}
		int top = y + INPUT;
		if (mouseY >= top && mouseY < top + suggestions.size() * SUGGESTION) {
			int index = (int) ((mouseY - top) / SUGGESTION);
			if (index >= 0 && index < suggestions.size()) {
				choose(suggestions.get(index));
				ui.clickSound(1.1F);
				return true;
			}
		}
		return false;
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		return input.contains(mouseX, mouseY) || (mouseY >= y + INPUT && mouseY < y + INPUT + suggestions.size() * SUGGESTION);
	}

	@Override
	boolean highlights() {
		return false;
	}

	/** Picks an item by name; used by the automated client test. */
	void lookUp(String name) {
		search(name);
		if (!suggestions.isEmpty()) {
			for (Suggestion suggestion : suggestions) {
				if (suggestion.item() != null && suggestion.item().name().equalsIgnoreCase(name)) {
					choose(suggestion);
					return;
				}
			}
			choose(suggestions.get(0));
		}
	}

	/** What is shown, for the automated client test. */
	Enchants.Sheet sheet() {
		return sheet;
	}
}
