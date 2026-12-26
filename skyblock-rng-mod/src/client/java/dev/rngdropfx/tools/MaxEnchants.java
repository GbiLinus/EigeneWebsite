package dev.rngdropfx.tools;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.chat.NameStyle;
import dev.rngdropfx.compat.IconographicEnchants;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.items.ItemData;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.ui.Theme;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Enchantments at their highest level stand out in item tooltips: in a moving rainbow, in a colour of your
 * own, or in that colour with a light running over it. Only names with their level ("Critical VII") change;
 * lower levels and everything else in the tooltip stay as the server sent them.
 */
public final class MaxEnchants {
	/** How maxed enchantments look. */
	public enum Mode {
		OFF, RAINBOW, COLOR, SHINE;

		public String translationKey() {
			return "rngdropfx.max_enchants." + name().toLowerCase(Locale.ROOT);
		}

		public static Mode parse(String name) {
			for (Mode mode : values()) {
				if (mode.name().equalsIgnoreCase(name == null ? "" : name.trim())) {
					return mode;
				}
			}
			return RAINBOW;
		}
	}

	/** A level on its own: "VII" or "7", not part of a word or a bigger number. */
	private static final Pattern LEVEL = Pattern.compile("(?<=\\s)([IVX]+|\\d{1,2})(?![\\w%.]|,\\d)");
	private static final int MAX_NAME_WORDS = 5;

	/** What was found in a line, by item type and text: a tooltip is made anew for every frame. */
	private static final Map<String, List<int[]>> FOUND = new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, List<int[]>> eldest) {
			return size() > 400;
		}
	};

	private MaxEnchants() {
	}

	/** Call once at start-up. Runs after other mods' tooltip changes, so it sees the final lines. */
	public static void install() {
		Identifier late = Identifier.fromNamespaceAndPath("rngdropfx", "max_enchants");
		ItemTooltipCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, late);
		ItemTooltipCallback.EVENT.register(late, (stack, context, type, lines) -> color(stack, lines));
	}

	private static void color(ItemStack stack, List<Component> lines) {
		IconographicEnchants.begin();
		RngConfig config = RngConfig.get();
		if (Mode.parse(config.maxEnchants) == Mode.OFF || lines.size() < 2) {
			return;
		}
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		if (custom == null || custom.isEmpty()) {
			return;
		}
		CompoundTag tag = ItemData.read(custom);
		if (tag.getCompoundOrEmpty("enchantments").isEmpty()) {
			return;
		}
		SkyblockItem item = SkyblockItemIndex.byId(tag.getStringOr("id", ""));
		String type = item == null ? null : Enchants.typeOf(item.category());
		float time = seconds();
		for (int i = 1; i < lines.size(); i++) {
			lines.set(i, color(lines.get(i), type, i, time, config));
		}
	}

	/** The enchantment of a book as a title, coloured if it is maxed and maxed ones are. */
	public static Component colorTitle(Component title) {
		RngConfig config = RngConfig.get();
		return Mode.parse(config.maxEnchants) == Mode.OFF ? title : color(title, null, 0, seconds(), config);
	}

	/** One line of a tooltip with its maxed enchantments coloured; the same line if there are none. */
	public static Component color(Component line, String type, int index, float time, RngConfig config) {
		List<int[]> ranges = found(line.getString(), type, config.maxEnchantsUltimate);
		if (ranges.isEmpty()) {
			return line;
		}
		Mode mode = Mode.parse(config.maxEnchants);
		int own = Theme.parseHex(config.maxEnchantsColor).orElse(0xFFC83D);
		float moved = time * Math.max(0.0F, Math.min(4.0F, config.maxEnchantsSpeed));
		return NameStyle.recolor(line, ranges, (at, range) -> letter(mode, own, at, index, moved), config.maxEnchantsBold);
	}

	/** The colour of the letter at this place of the tooltip. */
	public static int letter(Mode mode, int own, int at, int line, float moved) {
		return switch (mode) {
			case RAINBOW -> {
				float hue = (at * 0.022F + line * 0.07F - moved * 0.22F) % 1.0F;
				hue = hue < 0.0F ? hue + 1.0F : hue;
				// Paler around blue, so it is not mistaken for the plain blue of every other enchantment.
				float blue = Math.max(0.0F, 1.0F - Math.abs(hue - 0.65F) / 0.12F);
				yield Theme.hsv(hue, 0.62F - 0.30F * blue, 1.0F);
			}
			case SHINE -> {
				// A soft light every 34 letters, slanted from line to line.
				float place = (at + line * 3.0F - moved * 16.0F) % 34.0F;
				float distance = Math.abs((place < 0.0F ? place + 34.0F : place) - 17.0F);
				float light = Math.max(0.0F, 1.0F - distance / 4.5F);
				yield Theme.mix(own, 0xFFFFFF, light * light * 0.85F);
			}
			default -> own;
		};
	}

	/** The mod's clock for the moving colours. */
	public static float seconds() {
		return System.nanoTime() / 1_000_000 % 1_000_000L / 1000.0F;
	}

	private static List<int[]> found(String text, String type, boolean ultimates) {
		if (text.length() < 3) {
			return List.of();
		}
		String key = (type == null ? "" : type) + (ultimates ? '+' : '-') + text;
		synchronized (FOUND) {
			return FOUND.computeIfAbsent(key, k -> List.copyOf(ranges(text, type, ultimates)));
		}
	}

	/** The maxed enchantments a line shows, with their levels; {@code type} may be null. */
	public static List<String> maxed(String text, String type) {
		return ranges(text, type, true).stream().map(range -> text.substring(range[0], range[1])).toList();
	}

	/** Where maxed enchantments stand in this text, each as {start of the name, end of the level}. */
	static List<int[]> ranges(String text, String type, boolean ultimates) {
		List<int[]> ranges = new ArrayList<>();
		Matcher matcher = LEVEL.matcher(text);
		int from = 0;
		while (matcher.find()) {
			String shown = matcher.group(1);
			int level = Character.isDigit(shown.charAt(0)) ? Integer.parseInt(shown) : Enchants.level(shown);
			int end = matcher.start() - 1;
			int start = level <= 0 ? -1 : nameBefore(text, from, end);
			if (start >= 0) {
				String name = text.substring(start, end);
				if (level >= Enchants.maxLevel(name, type) && (ultimates || !Enchants.isUltimate(name))) {
					ranges.add(new int[] {start, matcher.end()});
				}
				from = matcher.end();
			}
		}
		return ranges;
	}

	/** The start of the longest enchantment name that ends at {@code end}, or -1. */
	private static int nameBefore(String text, int from, int end) {
		int best = -1;
		int start = end;
		for (int words = 0; words < MAX_NAME_WORDS && start > from; words++) {
			start = text.lastIndexOf(' ', start - 1);
			int begin = Math.max(from, start + 1);
			if (begin < end && Enchants.maxLevel(text.substring(begin, end), null) > 0) {
				best = begin;
			}
			if (start < from) {
				break;
			}
		}
		return best;
	}
}
