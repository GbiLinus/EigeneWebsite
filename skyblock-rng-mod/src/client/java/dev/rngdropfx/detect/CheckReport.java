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
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.profit.ProfitArea;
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
 * hand, the last sack line and the last lines that look like drops. The player makes it with {@code /rngfx report} and
 * can send it when something is not recognised. Nothing is sent by itself, and the names of players are taken out.
 */
public final class CheckReport {
	private static final int KEPT = 30;
	private static final String FILE_NAME = "report.txt";
	/** A player in the tab list, "[215] [MVP+] Name", or in the sidebar of a dungeon, "[M] Name 12,000". */
	private static final Pattern TAB_PLAYER = Pattern.compile("(\\[(?:\\d+|[MABHT])]\\s+(?:\\[[^\\]]+]\\s+)?)\\w{3,16}");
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
		LINES.addLast(ChatLog.entry(LocalDateTime.now(), outcome, text, ChatLog.legacy(message), event));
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
		ProfitArea profit = ProfitArea.of(AreaDetector.areaText());
		parts.put("General", List.of("RNG Drop FX " + version + ", " + LocalDateTime.now().withNano(0), "On Hypixel: " + DropPipeline.isOnHypixel()));
		parts.put("Place", List.of("Tab list: " + AreaDetector.areaText().replace('\n', ' '), "Drop area: " + AreaDetector.area(),
				"Slayer: " + AreaDetector.slayer(), "Profit area: " + profit, "Purse: " + AreaDetector.purse()));
		parts.put("Sidebar as sent", AreaDetector.sidebarLines(minecraft));
		parts.put("Tab list as sent", AreaDetector.tabLines(minecraft).stream().filter(line -> line.contains(":")).toList());
		parts.put("Item in the hand", held(minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem()));
		synchronized (CheckReport.class) {
			parts.put("Last sack line", sackLine.isEmpty() ? List.of() : List.of(sackLine, "Tooltip as sent:", sackTooltip, "Read from it: "
					+ SackMessage.parseTooltip(sackTooltip)));
			parts.put("Last lines that look like drops", List.copyOf(LINES));
		}
		return layout(parts);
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
		if (tag.contains("uuid")) {
			tag.putString("uuid", "(hidden)");
		}
		lines.add("Data: " + tag);
		return lines;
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

	/** Takes the names of players out of a text, where they stand as words of their own. */
	static String hideNames(String text, Collection<String> names) {
		String hidden = TAB_PLAYER.matcher(text).replaceAll(match -> Matcher.quoteReplacement(match.group(1) + "(player)"));
		List<String> words = names.stream().filter(name -> name != null && name.matches("\\w{3,16}")).distinct().map(Pattern::quote).toList();
		if (words.isEmpty()) {
			return hidden;
		}
		return Pattern.compile("(?<!\\w)(?:" + String.join("|", words) + ")(?!\\w)").matcher(hidden).replaceAll("(player)");
	}
}
