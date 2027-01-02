package dev.rngdropfx.detect;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.fx.FilmStage;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.profit.SackMessage;
import dev.rngdropfx.tools.Enchants;
import dev.rngdropfx.tools.HeldItem;
import dev.rngdropfx.tools.MaxEnchants;
import dev.rngdropfx.tools.MaxPlan;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/**
 * What Hypixel sends and what the mod makes of it, side by side in one text: the area, the sidebar, the item in the
 * hand, the last sack line and the last lines that look like drops. Then what the films are drawn with: the graphics
 * card, the resource packs and the other mods. The player makes it with {@code /rngfx report} and can send it when
 * something is not recognised or looks wrong. Nothing is sent by itself, and the names of players are taken out.
 */
public final class CheckReport {
	private static final int KEPT = 30;
	private static final String FILE_NAME = "report.txt";
	/** A player in the tab list, "[215] [MVP+] Name", or in the sidebar of a dungeon, "[M] Name 12,000". */
	private static final Pattern TAB_PLAYER = Pattern.compile("(\\[(?:\\d+|[MABHT])]\\s+(?:\\[[^\\]]+]\\s+)?)\\w{3,16}");
	/** A colour code as the report writes it, "&d". */
	private static final String CODE = "&[0-9a-fk-orA-FK-OR]";
	private static final String CODES = "(?:" + CODE + ")*";
	/** A player with a rank, wherever they are: "[MVP+] Name", also with colour codes in between. */
	private static final Pattern RANKED = Pattern.compile(
			"(\\[" + CODES + "(?:VIP|MVP|YOUTUBE|ADMIN|GM|MOD|HELPER|OWNER)(?:" + CODE + "|\\+)*]" + CODES + "\\s+" + CODES + ")\\w{3,16}");
	/** The two sides of a gift or a trade on an item: "From: Name". */
	private static final Pattern SIDE = Pattern.compile(
			"((?<![A-Za-z])(?:From|To|Owner|Seller|Buyer|Bidder|Recipient)" + CODES + ":" + CODES + "\\s*" + CODES + ")\\w{3,16}(?![\\w ]*\\w)");
	/** The number of an item or a player, with or without dashes. */
	private static final Pattern NUMBER = Pattern.compile("(?i)(?<![0-9a-f])[0-9a-f]{8}(-?)[0-9a-f]{4}\\1[0-9a-f]{4}\\1[0-9a-f]{4}\\1[0-9a-f]{12}(?![0-9a-f])");
	/** The item data the mod reads. Of everything else only the name goes into the report, never the value. */
	private static final Set<String> READ = Set.of("id", "modifier", "enchantments", "gems", "runes", "attributes", "upgrade_level", "dungeon_item_level",
			"dungeon_item", "hot_potato_count", "rarity_upgrades", "art_of_war_count", "artOfPeaceApplied", "farming_for_dummies_count",
			"levelable_overclocks", "bookworm_books", "polarvoid", "wet_book_count", "wood_singularity_count", "mana_disintegrator_count",
			"jalapeno_count", "divan_powder_coating", "tuned_transmission", "ethermerge", "talisman_enrichment", "drill_part_engine",
			"drill_part_fuel_tank", "drill_part_upgrade_module", "power_ability_scroll", "ability_scroll", "line", "hook", "sinker");
	private static final Deque<String> LINES = new ArrayDeque<>();
	private static String sackLine = "";
	private static String sackTooltip = "";

	private CheckReport() {
	}

	public static Path file() {
		return FabricLoader.getInstance().getGameDir().resolve("rngdropfx").resolve(FILE_NAME);
	}

	/** Remembers a line that looks like a drop, only in memory. */
	public static synchronized void heard(ChatLog.Outcome outcome, Component message, String text, DropEvent event) {
		if (event == null && !ChatLog.isCandidate(text)) {
			return;
		}
		// Now, not when the report is made: whoever is in the line may have left by then.
		LINES.addLast(hideNames(ChatLog.entry(LocalDateTime.now(), outcome, text, ChatLog.legacy(message), event), names(Minecraft.getInstance())));
		if (LINES.size() > KEPT) {
			LINES.removeFirst();
		}
	}

	/** Remembers the last sack line and its tooltip, only in memory. */
	public static synchronized void sacks(String line, Collection<String> tooltips) {
		sackLine = line;
		sackTooltip = String.join("\n", tooltips);
	}

	/** Makes the report, writes it to {@link #file()} and puts it on the clipboard. */
	public static String make(Minecraft minecraft) throws IOException {
		String text = hideNames(compose(minecraft), names(minecraft));
		Path path = file();
		Files.createDirectories(path.getParent());
		Files.writeString(path, text, StandardCharsets.UTF_8);
		minecraft.keyboardHandler.setClipboard(text);
		return text;
	}

	private static String compose(Minecraft minecraft) {
		Map<String, List<String>> parts = new LinkedHashMap<>();
		AreaDetector.update(minecraft);
		String version = FabricLoader.getInstance().getModContainer(RngDropFxClient.MOD_ID).map(mod -> mod.getMetadata().getVersion().getFriendlyString())
				.orElse("?");
		parts.put("General", List.of("RNG Drop FX " + version + ", " + LocalDateTime.now().withNano(0), "On Hypixel: " + DropPipeline.isOnHypixel()));
		parts.put("Place", List.of("Tab list: " + AreaDetector.areaText().replace('\n', ' '), "Drop area: " + AreaDetector.area()));
		parts.put("Profit trackers", ProfitTrackers.report());
		parts.put("Mining", dev.rngdropfx.tools.PickaxeAbility.INSTANCE.report());
		parts.put("Sidebar as sent", AreaDetector.sidebarLines(minecraft));
		parts.put("Tab list as sent", AreaDetector.tabLines(minecraft).stream().filter(line -> line.contains(":")).toList());
		parts.put("Item in the hand", held(minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem()));
		synchronized (CheckReport.class) {
			parts.put("Last sack line", sackLine.isEmpty() ? List.of() : List.of(sackLine, "Tooltip as sent:", sackTooltip, "Read from it: "
					+ SackMessage.parseTooltip(sackTooltip)));
			parts.put("Last lines that look like drops", List.copyOf(LINES));
		}
		parts.put("Last rare mob", DropPipeline.killReport());
		parts.put("Last dragon", DragonLootWatch.INSTANCE.report(System.currentTimeMillis()));
		parts.put("Loot on the ground", dev.rngdropfx.loot.LootBoxes.INSTANCE.report());
		List<String> pets = new ArrayList<>(PetWatch.INSTANCE.report());
		dev.rngdropfx.config.RngConfig config = dev.rngdropfx.config.RngConfig.get();
		pets.add("Mod on: " + config.enabled + ", pets on: " + config.isCategoryEnabled(DropCategory.PETS) + ", Scatha film: " + config.scatha
				+ ", for every kill: " + config.scathaKill + ", Anti Downtime for pets: " + config.isAntiDowntime(DropCategory.PETS) + ", for mining: "
				+ config.isAntiDowntime(DropCategory.MINING) + ", from tier: " + config.minTierValue() + ", ignored: " + config.ignoredItems);
		parts.put("Last pets", pets);
		parts.put("Films", FilmStage.report());
		// The files a mod brings along count as a pack too; those are in the list of mods.
		String packs = minecraft.getResourcePackRepository().getSelectedIds().stream().filter(id -> !FabricLoader.getInstance().isModLoaded(id))
				.collect(Collectors.joining(", "));
		parts.put("Picture", List.of("Window: " + minecraft.getWindow().getWidth() + "x" + minecraft.getWindow().getHeight() + (minecraft.getWindow().isFullscreen()
				? " on the whole screen" : "") + ", GUI scale: " + minecraft.getWindow().getGuiScale(), "Resource packs: " + packs));
		parts.put("Mods", List.of(mods()));
		return layout(parts);
	}

	/** Every mod with its version, without the parts that Fabric API and others bring along inside of them. */
	private static String mods() {
		return FabricLoader.getInstance().getAllMods().stream().filter(mod -> mod.getContainingMod().isEmpty())
				.map(mod -> mod.getMetadata().getId() + " " + mod.getMetadata().getVersion().getFriendlyString()).sorted().collect(Collectors.joining(", "));
	}

	/** What the item says and what the planner and the enchantment colours read from it. */
	static List<String> held(ItemStack stack) {
		List<String> lines = new ArrayList<>();
		CustomData custom = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
		if (custom == null || custom.isEmpty()) {
			return lines;
		}
		CompoundTag tag = custom.copyTag();
		SkyblockItem item = SkyblockItemIndex.byId(tag.getStringOr("id", ""));
		String type = item == null ? null : Enchants.typeOf(item.category());
		lines.add("Name: " + ChatLog.legacy(stack.getHoverName()));
		lines.add("Known as: " + (item == null ? "unknown" : item.id() + " (" + item.category() + ")"));
		if (item != null && MaxPlan.covers(item)) {
			HeldItem.State state = HeldItem.read(tag, item);
			lines.add("Planner reads: " + new TreeMap<>(state.have()) + " " + new TreeMap<>(state.choices()));
		} else {
			lines.add("Planner reads: nothing, there is no plan for it");
		}
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore != null) {
			for (Component line : lore.lines()) {
				List<String> maxed = MaxEnchants.maxed(line.getString(), type);
				lines.add("| " + ChatLog.legacy(line) + (maxed.isEmpty() ? "" : "   <- max: " + String.join(", ", maxed)));
			}
		}
		lines.addAll(data(tag));
		return lines;
	}

	/** The item's data as far as the mod reads it, and the names of the rest: that may hold numbers of players and items. */
	static List<String> data(CompoundTag tag) {
		CompoundTag read = new CompoundTag();
		List<String> rest = new ArrayList<>();
		for (String key : new TreeSet<>(tag.keySet())) {
			if (READ.contains(key)) {
				read.put(key, tag.get(key).copy());
			} else {
				rest.add(key);
			}
		}
		return rest.isEmpty() ? List.of("Data: " + read) : List.of("Data: " + read, "More data, values left out: " + String.join(", ", rest));
	}

	static String layout(Map<String, List<String>> parts) {
		StringBuilder out = new StringBuilder();
		for (Map.Entry<String, List<String>> part : parts.entrySet()) {
			out.append("== ").append(part.getKey()).append(" ==\n");
			if (part.getValue().isEmpty()) {
				out.append("(nothing)\n");
			}
			for (String line : part.getValue()) {
				out.append(line.stripTrailing()).append('\n');
			}
			out.append('\n');
		}
		return out.toString();
	}

	private static List<String> names(Minecraft minecraft) {
		List<String> names = new ArrayList<>();
		names.add(minecraft.getUser().getName());
		ClientPacketListener connection = minecraft.getConnection();
		if (connection != null) {
			for (PlayerInfo info : connection.getOnlinePlayers()) {
				names.add(info.getProfile().name());
			}
		}
		return names;
	}

	/** Takes the names of players out of a text, where they stand as words of their own, and the numbers of players and items. */
	static String hideNames(String text, Collection<String> names) {
		String hidden = NUMBER.matcher(text).replaceAll("(hidden)");
		for (Pattern player : List.of(TAB_PLAYER, RANKED, SIDE)) {
			hidden = player.matcher(hidden).replaceAll(match -> Matcher.quoteReplacement(match.group(1) + "(player)"));
		}
		List<String> words = names.stream().filter(name -> name != null && name.matches("\\w{3,16}")).distinct().map(Pattern::quote).toList();
		if (words.isEmpty()) {
			return hidden;
		}
		// The letter of a colour code before the name does not belong to it.
		return Pattern.compile("(?:(?<!\\w)|(?<=" + CODE + "))(?:" + String.join("|", words) + ")(?!\\w)").matcher(hidden).replaceAll("(player)");
	}
}
