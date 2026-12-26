package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.detect.ItemDatabase;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.ItemNames;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.stats.Trophies;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * A clip switch per item: first a row of icons to pick the list (your own drops, then the known RNG
 * drops of each area), then a switch per item. A dim switch follows "Clip from tier"; clicking it makes
 * it the item's own choice, right-clicking hands it back to the tier rule.
 */
final class ClipItemGrid extends Rows.Row {
	private static final int CELL_HEIGHT = 26;
	private static final int ICON = 20;
	private static final int LABEL = 14;

	/** One item of a list, with the tier it usually drops at. */
	record Item(String name, DropTier tier) {
	}

	/** One list to pick: its icon, name and items. */
	record Group(ItemStack icon, String label, Supplier<List<Item>> items) {
	}

	private final List<Group> groups;
	private int selected;
	private final float[] groupHover;
	private final Map<String, Float> hovers = new HashMap<>();
	private final Map<String, Float> anims = new HashMap<>();

	ClipItemGrid(String title) {
		super(title, "");
		this.groups = groups();
		this.groupHover = new float[groups.size()];
	}

	private static List<Group> groups() {
		List<Group> groups = new ArrayList<>();
		groups.add(new Group(Stacks.of(Items.TOTEM_OF_UNDYING), Component.translatable("rngdropfx.menu.clip_items.yours").getString(),
				ClipItemGrid::yourDrops));
		for (DropCategory category : DropCategory.values()) {
			List<Item> items = new ArrayList<>();
			for (ItemDatabase.Entry entry : ItemDatabase.inCategory(category)) {
				String label = entry.label();
				if (label != null) {
					items.add(new Item(label, entry.minTier()));
				}
			}
			if (!items.isEmpty()) {
				List<Item> fixed = List.copyOf(items);
				groups.add(new Group(category.icon(), Component.translatable(category.translationKey()).getString(), () -> fixed));
			}
		}
		return groups;
	}

	/** The items the player has dropped, each once with the highest tier it came with, newest first. */
	private static List<Item> yourDrops() {
		Map<String, Item> byKey = new LinkedHashMap<>();
		for (Trophies.Trophy trophy : Trophies.all()) {
			if (trophy.manual || trophy.item == null || trophy.item.isBlank()) {
				continue;
			}
			String key = ItemNames.key(trophy.item);
			DropTier tier = DropTier.parse(trophy.tier, DropTier.RARE);
			Item known = byKey.get(key);
			if (known == null) {
				if (byKey.size() < 90) {
					byKey.put(key, new Item(trophy.item, tier));
				}
			} else if (tier.atLeast(known.tier()) && tier != known.tier()) {
				byKey.put(key, new Item(known.name(), tier));
			}
		}
		return new ArrayList<>(byKey.values());
	}

	private List<Item> items() {
		return groups.get(selected).items().get();
	}

	@Override
	String searchText() {
		StringBuilder text = new StringBuilder(super.searchText()).append(" clip clips");
		for (Group group : groups) {
			text.append(' ').append(group.label().toLowerCase(Locale.ROOT));
			if (group.icon().is(Items.TOTEM_OF_UNDYING)) {
				continue;
			}
			for (Item item : group.items().get()) {
				text.append(' ').append(item.name().toLowerCase(Locale.ROOT));
			}
		}
		return text.toString();
	}

	private int iconsPerRow(int width) {
		return Math.max(1, (width - 16) / (ICON + 2));
	}

	private int headerHeight(int width) {
		int rows = (groups.size() + iconsPerRow(width) - 1) / iconsPerRow(width);
		return 4 + rows * (ICON + 2) + LABEL;
	}

	private static int columns(int width) {
		return width >= 430 ? 3 : 2;
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		int count = items().size();
		int rows = count == 0 ? 1 : (count + columns(width) - 1) / columns(width);
		return headerHeight(width) + rows * CELL_HEIGHT + 6;
	}

	private int groupAt(double mouseX, double mouseY) {
		int perRow = iconsPerRow(w);
		int column = (int) Math.floor((mouseX - x - 8) / (ICON + 2));
		int row = (int) Math.floor((mouseY - y - 4) / (ICON + 2));
		if (column < 0 || column >= perRow || row < 0) {
			return -1;
		}
		int index = row * perRow + column;
		return index < groups.size() && mouseY < y + headerHeight(w) - LABEL ? index : -1;
	}

	private int cellAt(double mouseX, double mouseY) {
		int top = y + headerHeight(w);
		int columns = columns(w);
		int cellWidth = (w - 8) / columns;
		int column = (int) Math.floor((mouseX - x - 4) / cellWidth);
		int row = (int) Math.floor((mouseY - top) / CELL_HEIGHT);
		if (column < 0 || column >= columns || row < 0 || mouseY < top) {
			return -1;
		}
		int index = row * columns + column;
		return index < items().size() ? index : -1;
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		Font font = ui.font();
		RngConfig config = RngConfig.get();
		int perRow = iconsPerRow(w);
		int underGroup = hovered ? groupAt(mouseX, mouseY) : -1;
		for (int i = 0; i < groups.size(); i++) {
			int iconX = x + 8 + (i % perRow) * (ICON + 2);
			int iconY = y + 4 + (i / perRow) * (ICON + 2);
			groupHover[i] = UiDraw.approach(groupHover[i], underGroup == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
			if (i == selected) {
				UiDraw.roundRect(graphics, iconX, iconY, iconX + ICON, iconY + ICON, 4, Theme.argb(0.85F, ui.palette().accent()));
			} else if (groupHover[i] > 0.01F) {
				UiDraw.roundRect(graphics, iconX, iconY, iconX + ICON, iconY + ICON, 4, Theme.argb(0.8F * groupHover[i], Theme.HOVER));
			}
			graphics.item(groups.get(i).icon(), iconX + 2, iconY + 2);
		}
		if (underGroup >= 0) {
			ui.tooltip(Component.literal(groups.get(underGroup).label()), mouseX, mouseY);
		}
		List<Item> items = items();
		int labelY = y + headerHeight(w) - LABEL + 2;
		String label = groups.get(selected).label() + "  ·  "
				+ Component.translatable("rngdropfx.menu.clip_items.count", items.size()).getString();
		UiDraw.text(graphics, font, UiDraw.ellipsize(font, label, w - 16), x + 8, labelY, Theme.argb(1.0F, Theme.TEXT_SUB));

		int top = y + headerHeight(w);
		if (items.isEmpty()) {
			UiDraw.text(graphics, font, Component.translatable("rngdropfx.menu.clip_items.empty").getString(), x + 8, top + 8,
					Theme.argb(1.0F, Theme.TEXT_MUTED));
			return;
		}
		int columns = columns(w);
		int cellWidth = (w - 8) / columns;
		int under = hovered ? cellAt(mouseX, mouseY) : -1;
		ItemStack fallback = groups.get(selected).icon();
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			String key = ItemNames.key(item.name());
			int cellX = x + 4 + (i % columns) * cellWidth;
			int cellY = top + (i / columns) * CELL_HEIGHT;
			float hover = UiDraw.approach(hovers.getOrDefault(key, 0.0F), under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
			hovers.put(key, hover);
			Boolean choice = config.clipItemChoice(item.name());
			boolean on = choice != null ? choice : item.tier().atLeast(config.clipMinTierValue());
			float anim = UiDraw.approach(anims.getOrDefault(key, on ? 1.0F : 0.0F), on ? 1.0F : 0.0F, ui.dt(), 18.0F);
			anims.put(key, anim);
			if (hover > 0.01F) {
				UiDraw.roundRect(graphics, cellX + 1, cellY + 1, cellX + cellWidth - 1, cellY + CELL_HEIGHT - 1, 4, Theme.argb(0.7F * hover, Theme.HOVER));
			}
			Paint.fill(graphics, cellX + 4, cellY + 8, cellX + 6, cellY + CELL_HEIGHT - 8, Theme.argb(0.4F + 0.6F * anim, item.tier().color()));
			ItemImages.draw(graphics, item.name(), fallback, cellX + 17.0F, cellY + 13.0F, 16.0F);
			int nameColor = Theme.mix(Theme.TEXT_FAINT, Theme.mix(Theme.TEXT_SUB, Theme.TEXT, hover), 0.35F + 0.65F * anim);
			int nameWidth = cellWidth - 9 - 20 - 26 - 4;
			String shownName = UiDraw.ellipsize(font, item.name(), nameWidth);
			UiDraw.text(graphics, font, shownName, cellX + 30, cellY + 9, Theme.argb(1.0F, nameColor));
			int switchX = cellX + cellWidth - 26;
			Rows.drawSwitch(graphics, ui.palette(), switchX, cellY + 8, 20, 10, anim, hover * 0.6F);
			if (choice == null) {
				// Dim: the tier rule decides, not the player.
				UiDraw.roundRect(graphics, switchX - 2, cellY + 6, switchX + 22, cellY + 20, 6, Theme.argb(0.5F, Theme.PANEL));
			}
			if (under == i) {
				String tip = Component.translatable(choice == null ? "rngdropfx.menu.clip_items.auto" : "rngdropfx.menu.clip_items.own",
						item.name()).getString();
				ui.tooltip(Component.literal(tip), mouseX, mouseY);
			}
		}
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		int group = groupAt(mouseX, mouseY);
		if (group >= 0) {
			if (group != selected) {
				selected = group;
				ui.clickSound(1.0F);
			}
			return true;
		}
		int index = cellAt(mouseX, mouseY);
		if (index < 0) {
			return false;
		}
		Item item = items().get(index);
		RngConfig config = RngConfig.get();
		if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			config.setClipItem(item.name(), null);
			ui.clickSound(0.8F);
		} else {
			boolean next = !config.clipFor(item.name(), item.tier());
			config.setClipItem(item.name(), next);
			ui.clickSound(next ? 1.15F : 0.9F);
		}
		ui.changed();
		return true;
	}

	/** Switches every item of the shown list on or off. */
	void setAllShown(boolean on) {
		RngConfig config = RngConfig.get();
		for (Item item : items()) {
			config.setClipItem(item.name(), on);
		}
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		return groupAt(mouseX, mouseY) >= 0 || cellAt(mouseX, mouseY) >= 0;
	}

	@Override
	boolean highlights() {
		return false;
	}
}
