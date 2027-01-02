package dev.rngdropfx.tools;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.chat.TextFx;
import dev.rngdropfx.chat.TextLook;
import dev.rngdropfx.compat.IconographicEnchants;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.items.ItemData;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Enchantments at their highest level stand out in item tooltips, and those one level below it in a second look: each
 * with colours, an effect and a motion of its own (see {@link TextFx}). Only names with their level ("Critical VII")
 * change; lower levels and everything else in the tooltip stay as the server sent them.
 */
public final class MaxEnchants {
	/** A level on its own: "VII" or "7", not part of a word or a bigger number. */
	private static final Pattern LEVEL = Pattern.compile("(?<=\\s)([IVX]+|\\d{1,2})(?![\\w%.]|,\\d)");
	private static final int MAX_NAME_WORDS = 5;

	/** An enchantment in a line, from the start of its name to the end of its level. */
	record Found(int start, int end, boolean max) {
	}

	/** What was found in a line, by item type and text: a tooltip is made anew for every frame. */
	private static final Map<String, List<Found>> FOUND = recent(400);

	/** A line and what was made of it. The letters move on their own, so it holds until the line or a look changes. */
	private record Painted(Component line, TextLook max, TextLook near, int index, Component result) {
	}

	private static final Map<String, Painted> PAINTED = recent(200);

	private static <T> Map<String, T> recent(int most) {
		return new LinkedHashMap<>(64, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, T> eldest) {
				return size() > most;
			}
		};
	}

	private MaxEnchants() {
	}

	/** Call once at start-up. Runs after other mods' tooltip changes, so it sees the final lines. */
	public static void install() {
		Identifier late = Identifier.fromNamespaceAndPath("rngdropfx", "max_enchants");
		ItemTooltipCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, late);
		ItemTooltipCallback.EVENT.register(late, (stack, context, type, lines) -> color(stack, lines));
	}

	/** Whether any enchantment is to look different. */
	public static boolean on(RngConfig config) {
		return config.maxLook.on || config.nearLook.on;
	}

	private static void color(ItemStack stack, List<Component> lines) {
		RngConfig config = RngConfig.get();
		IconographicEnchants.begin(null);
		if (!on(config) || lines.size() < 2) {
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
		IconographicEnchants.begin(type);
		for (int i = 1; i < lines.size(); i++) {
			lines.set(i, color(lines.get(i), type, i, config));
		}
	}

	/** The enchantment of a book as a title, in its look if it has one. */
	public static Component colorTitle(Component title) {
		RngConfig config = RngConfig.get();
		return on(config) ? color(title, null, 0, config) : title;
	}

	/** One line of a tooltip with its enchantments in their looks; the same line if there are none. */
	public static Component color(Component line, String type, int index, RngConfig config) {
		String text = line.getString();
		if (text.length() < 3) {
			return line;
		}
		TextLook max = config.maxLook.on ? config.maxLook.look() : null;
		TextLook near = config.nearLook.on ? config.nearLook.look() : null;
		String key = (type == null ? "" : type) + (config.maxEnchantsUltimate ? '+' : '-') + text;
		synchronized (FOUND) {
			List<Found> found = FOUND.computeIfAbsent(key, k -> List.copyOf(find(text, type, config.maxEnchantsUltimate)));
			if (found.isEmpty()) {
				return line;
			}
			Painted known = PAINTED.get(key);
			if (known != null && known.line == line && known.max == max && known.near == near && known.index == index) {
				return known.result;
			}
			List<TextFx.Span> spans = new ArrayList<>();
			for (Found enchant : found) {
				TextLook look = enchant.max ? max : near;
				if (look != null) {
					spans.add(new TextFx.Span(enchant.start, enchant.end, look, enchant.start + index * 3));
				}
			}
			Component result = TextFx.apply(line, spans);
			PAINTED.put(key, new Painted(line, max, near, index, result));
			return result;
		}
	}

	/** The maxed enchantments a line shows, with their levels; {@code type} may be null. */
	public static List<String> maxed(String text, String type) {
		return shown(text, type, true);
	}

	/** The enchantments a line shows at their highest level, or those one level below it. */
	static List<String> shown(String text, String type, boolean max) {
		return find(text, type, true).stream().filter(found -> found.max == max).map(found -> text.substring(found.start, found.end)).toList();
	}

	/** The enchantments at their highest level or one below it. */
	static List<Found> find(String text, String type, boolean ultimates) {
		List<Found> found = new ArrayList<>();
		Matcher matcher = LEVEL.matcher(text);
		int from = 0;
		while (matcher.find()) {
			String shown = matcher.group(1);
			int level = Character.isDigit(shown.charAt(0)) ? Integer.parseInt(shown) : Enchants.level(shown);
			int end = matcher.start() - 1;
			int start = level <= 0 ? -1 : nameBefore(text, from, end);
			if (start >= 0) {
				String name = text.substring(start, end);
				int highest = Enchants.maxLevel(name, type);
				if (level >= highest - 1 && (ultimates || !Enchants.isUltimate(name))) {
					found.add(new Found(start, matcher.end(), level >= highest));
				}
				from = matcher.end();
			}
		}
		return found;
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
