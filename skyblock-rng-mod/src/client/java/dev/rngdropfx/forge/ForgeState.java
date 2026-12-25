package dev.rngdropfx.forge;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.BackgroundWriter;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.SharedStore;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * What the player is forging: read from the Forge's own menu whenever it is open, and from the tab list if its
 * Forge widget is switched on. The end of every process is kept in {@code config/rngdropfx-forge.json}, for each
 * SkyBlock profile on its own, so the reminder also works on another island and after a restart. Nothing is
 * clicked or sent.
 */
public final class ForgeState {
	/** The Forge has at most this many slots. */
	public static final int SLOTS = 7;
	private static final int FIRST_MENU_SLOT = 10;
	private static final String TITLE = "The Forge";
	private static final String HOTM_TITLE = "Heart of the Mountain";
	/** After the menu was read, the tab list can lag behind for this long. */
	static final long TAB_LAG_MS = 20_000L;
	/** The server's own times are refreshed every few seconds only. */
	private static final long SLACK_MS = 5_000L;

	/** What a slot of the Forge shows. */
	enum Kind {
		EMPTY, LOCKED, RUNNING, READY
	}

	/**
	 * One slot as the game shows it.
	 *
	 * @param remaining the time shown, in milliseconds
	 * @param step      the smallest unit shown ("5h 23m": a minute), so the real time is up to this much longer
	 */
	record Read(Kind kind, String item, long remaining, long step) {
		static final Read EMPTY = new Read(Kind.EMPTY, "", 0L, 0L);
		static final Read LOCKED = new Read(Kind.LOCKED, "", 0L, 0L);

		static Read ready(String item) {
			return new Read(Kind.READY, item, 0L, 0L);
		}
	}

	/** One process: what is forged in which slot, from when to when, and whether the player was reminded. */
	public static final class Process {
		public int slot;
		public String item = "";
		public long start;
		public long end;
		boolean reminded;
		long remindedAt;

		public boolean ready(long now) {
			return now >= end;
		}

		public long remaining(long now) {
			return Math.max(0L, end - now);
		}

		/** From 0 to 1. */
		public float progress(long now) {
			return end <= start || now >= end ? 1.0F : Math.max(0.0F, (now - start) / (float) (end - start));
		}
	}

	/** One SkyBlock profile's Forge. */
	static final class Profile {
		/** How many slots are unlocked; 0 while unknown. */
		int slots;
		long seenAt;
		List<Process> processes = new ArrayList<>();
	}

	private static final class Data {
		/** When the file was last saved; the newer of two copies wins at the start (see {@link SharedStore}). */
		long savedAt;
		/** Account → the SkyBlock profile it played last. */
		Map<String, String> lastProfile = new LinkedHashMap<>();
		/** Account and profile, "uuid/Strawberry". */
		Map<String, Profile> profiles = new LinkedHashMap<>();
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final Pattern TIME = Pattern.compile("(\\d+)\\s*(d|h|m|s)[a-z]*", Pattern.CASE_INSENSITIVE);
	private static final Pattern TAB_HEAD = Pattern.compile("^forges?:?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern TAB_SLOT = Pattern.compile("^(\\d)\\)\\s*(.+)$");
	private static final Pattern TAB_PROFILE = Pattern.compile("^Profile:\\s*([\\p{L} ]+?)(?:\\s*[^\\p{L} ].*)?$");
	private static final Pattern REMAINING = Pattern.compile("time (?:remaining|left):\\s*(.+)", Pattern.CASE_INSENSITIVE);
	private static final Pattern DONE = Pattern.compile("ready|complete|finished|done", Pattern.CASE_INSENSITIVE);
	private static final Pattern EMPTY_SLOT = Pattern.compile("^slot #?\\d+$", Pattern.CASE_INSENSITIVE);
	private static final Pattern TIER = Pattern.compile("^Tier (\\d+)$");
	private static final Pattern LEVEL = Pattern.compile("^Level (\\d+)");

	private static Data data;
	private static String account = "";
	private static long menuReadAt;
	private static int ticks;
	/** Where the state is stored; tests point it elsewhere. */
	static Path file;

	private ForgeState() {
	}

	// ----- Reading the game's texts -----

	/**
	 * "1d 6h", "5h 23m 10s", "45s": the time in milliseconds and its smallest unit; null if the text is no time.
	 */
	public static long[] time(String text) {
		Matcher matcher = TIME.matcher(text);
		long total = 0L;
		long step = 0L;
		while (matcher.find()) {
			step = switch (matcher.group(2).toLowerCase(Locale.ROOT)) {
				case "d" -> 86_400_000L;
				case "h" -> 3_600_000L;
				case "m" -> 60_000L;
				default -> 1_000L;
			};
			total += Long.parseLong(matcher.group(1)) * step;
		}
		return step == 0L ? null : new long[] {total, step};
	}

	/** One name for an item however it is written: the menu shows "[Lvl 1] Mole", the tab list "Mole". */
	private static String item(String name) {
		ForgeRecipes.Recipe recipe = ForgeRecipes.find(name);
		return recipe == null ? ForgeRecipes.plain(name) : recipe.name();
	}

	private static Read running(String item, String time) {
		if (DONE.matcher(time).find()) {
			return Read.ready(item);
		}
		long[] parsed = time(time);
		return parsed == null ? null : new Read(Kind.RUNNING, item, parsed[0], parsed[1]);
	}

	/** One slot of the Forge's menu from its item's name and lore; null if it says nothing about a slot. */
	static Read menuSlot(String name, List<String> lore) {
		String item = item(name);
		for (String line : lore) {
			Matcher matcher = REMAINING.matcher(line);
			if (matcher.find()) {
				return running(item, matcher.group(1));
			}
		}
		if (!EMPTY_SLOT.matcher(item).matches()) {
			return null;
		}
		String text = String.join(" ", lore).toLowerCase(Locale.ROOT);
		return text.contains("click to select") || text.contains("view and start") ? Read.EMPTY : Read.LOCKED;
	}

	/**
	 * The Forge widget of the tab list: slot number → what it shows. Null if the widget is not there. The tab list has
	 * columns, so the widget can go on in the next one, below its "Info" heading.
	 */
	static Map<Integer, Read> tab(List<String> lines) {
		Map<Integer, Read> slots = null;
		for (String line : lines) {
			String text = line.trim();
			if (slots == null) {
				if (TAB_HEAD.matcher(text).matches()) {
					slots = new TreeMap<>();
				}
				continue;
			}
			if (text.isEmpty() || text.equalsIgnoreCase("Info")) {
				continue;
			}
			Matcher matcher = TAB_SLOT.matcher(text);
			if (!matcher.matches()) {
				break;
			}
			Read read = tabSlot(matcher.group(2).trim());
			if (read != null) {
				slots.put(Integer.parseInt(matcher.group(1)), read);
			}
		}
		return slots;
	}

	private static Read tabSlot(String text) {
		if (text.equalsIgnoreCase("EMPTY")) {
			return Read.EMPTY;
		}
		if (text.equalsIgnoreCase("LOCKED")) {
			return Read.LOCKED;
		}
		int colon = text.lastIndexOf(':');
		return colon <= 0 ? null : running(item(text.substring(0, colon)), text.substring(colon + 1).trim());
	}

	/** The SkyBlock profile's name in the tab list, or null. */
	static String tabProfile(List<String> lines) {
		for (String line : lines) {
			Matcher matcher = TAB_PROFILE.matcher(line.trim());
			if (matcher.matches()) {
				return matcher.group(1).trim();
			}
		}
		return null;
	}

	// ----- Taking it over -----

	/** Called about once a second with the lines of the tab list, from top to bottom. */
	public static void onTab(List<String> lines) {
		account = accountId();
		onTab(lines, System.currentTimeMillis());
	}

	static void onTab(List<String> lines, long now) {
		ensureLoaded();
		String profile = tabProfile(lines);
		if (profile != null && !profile.equals(data.lastProfile.get(account))) {
			Profile nameless = data.profiles.remove(account + "/");
			if (nameless != null) {
				// Read before the tab list told the profile's name.
				data.profiles.putIfAbsent(account + "/" + profile, nameless);
			}
			data.lastProfile.put(account, profile);
			save(now);
		}
		if (now - menuReadAt < TAB_LAG_MS) {
			return;
		}
		Map<Integer, Read> slots = tab(lines);
		if (slots != null && !slots.isEmpty()) {
			apply(slots, now, false);
		}
	}

	/** Takes over what the game shows. In the menu the player sees for themselves what is finished and needs no reminder. */
	static void apply(Map<Integer, Read> reads, long now, boolean menu) {
		ensureLoaded();
		if (menu) {
			menuReadAt = now;
		}
		Profile profile = data.profiles.computeIfAbsent(key(), key -> new Profile());
		boolean changed = false;
		int unlocked = 0;
		for (Map.Entry<Integer, Read> entry : reads.entrySet()) {
			Read read = entry.getValue();
			if (read.kind() != Kind.LOCKED) {
				unlocked++;
			}
			changed |= apply(profile, entry.getKey(), read, now, menu);
		}
		if (reads.size() == SLOTS && profile.slots != unlocked) {
			profile.slots = unlocked;
			changed = true;
		} else if (unlocked > profile.slots) {
			profile.slots = unlocked;
			changed = true;
		}
		if (changed) {
			profile.seenAt = now;
			profile.processes.sort(Comparator.comparingInt(process -> process.slot));
			save(now);
		}
	}

	private static boolean apply(Profile profile, int slot, Read read, long now, boolean menu) {
		Process known = null;
		for (Process process : profile.processes) {
			if (process.slot == slot) {
				known = process;
			}
		}
		if (read.kind() == Kind.EMPTY || read.kind() == Kind.LOCKED) {
			return known != null && profile.processes.remove(known);
		}
		boolean ready = read.kind() == Kind.READY;
		// The game cuts the time off after its smallest unit: on average half of one is missing.
		long end = ready ? now : now + read.remaining() + (read.step() > 1_000L ? read.step() / 2L : 0L);
		boolean fresh = known == null || !known.item.equals(read.item()) || !ready && known.ready(now) && end > now + read.step() + SLACK_MS;
		if (fresh) {
			profile.processes.remove(known);
			known = new Process();
			known.slot = slot;
			known.item = read.item();
			known.end = end;
			known.start = start(read.item(), now, end);
			known.reminded = ready && menu;
			known.remindedAt = now;
			profile.processes.add(known);
			return true;
		}
		boolean changed = false;
		if (ready ? known.end > now : Math.abs(known.end - end) > read.step() + SLACK_MS) {
			known.end = end;
			changed = true;
		}
		if (ready && menu && !known.reminded) {
			known.reminded = true;
			known.remindedAt = now;
			changed = true;
		}
		return changed;
	}

	/** When a process began: its end minus how long the recipe takes, but not later than now. */
	private static long start(String item, long now, long end) {
		ForgeRecipes.Recipe recipe = ForgeRecipes.find(item);
		return recipe == null ? now : Math.min(now, end - ForgeProfit.millis(recipe, ForgeProfit.Settings.current()));
	}

	// ----- What the mod shows -----

	private static String accountId() {
		return Minecraft.getInstance().getUser().getProfileId().toString();
	}

	private static String key() {
		return account + "/" + data.lastProfile.getOrDefault(account, "");
	}

	/** What the player forges on the profile they play, by slot. */
	public static List<Process> processes() {
		ensureLoaded();
		Profile profile = data.profiles.get(key());
		return profile == null ? List.of() : List.copyOf(profile.processes);
	}

	/** How many forge slots the player has; 0 while unknown. */
	public static int unlocked() {
		ensureLoaded();
		Profile profile = data.profiles.get(key());
		return profile == null ? 0 : profile.slots;
	}

	/** Whether the Forge was ever read on this profile. */
	public static boolean known() {
		ensureLoaded();
		return data.profiles.containsKey(key());
	}

	/** The running or finished process that ends first; null if there is none. */
	public static Process next() {
		Process next = null;
		for (Process process : processes()) {
			if (next == null || process.end < next.end) {
				next = process;
			}
		}
		return next;
	}

	/** One finished process to be reminded of, and the profile it is on if that is not the current one. */
	record Due(Process process, String otherProfile) {
	}

	/** Every process of this account that finished and was not reminded of yet, or not for {@code again} ms; marks them as reminded. */
	static List<Due> due(long now, long again) {
		ensureLoaded();
		List<Due> due = new ArrayList<>();
		String current = key();
		for (Map.Entry<String, Profile> entry : data.profiles.entrySet()) {
			if (!entry.getKey().startsWith(account + "/")) {
				continue;
			}
			for (Process process : entry.getValue().processes) {
				if (process.ready(now) && (!process.reminded || again > 0L && now - process.remindedAt >= again)) {
					process.reminded = true;
					process.remindedAt = now;
					due.add(new Due(process, entry.getKey().equals(current) ? "" : entry.getKey().substring(account.length() + 1)));
				}
			}
		}
		if (!due.isEmpty()) {
			save(now);
		}
		return due;
	}

	// ----- Reading the open menu -----

	/** Called every client tick: reads the Forge's menu and the Heart of the Mountain while they are open. */
	public static void tick(Minecraft minecraft) {
		if (++ticks % 5 != 0 || minecraft.player == null) {
			return;
		}
		account = accountId();
		if (minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen) {
			String title = screen.getTitle().getString().replaceAll("§.", "").trim();
			if (title.equals(TITLE)) {
				readMenu(screen.getMenu().slots, System.currentTimeMillis());
			} else if (title.equals(HOTM_TITLE)) {
				readHotm(screen.getMenu().slots);
			}
		}
	}

	/** For the automated client test and the tick: reads the seven slots of the Forge's menu. */
	static void readMenu(List<Slot> slots, long now) {
		Map<Integer, Read> reads = new TreeMap<>();
		for (int i = 0; i < SLOTS && FIRST_MENU_SLOT + i < slots.size(); i++) {
			ItemStack stack = slots.get(FIRST_MENU_SLOT + i).getItem();
			Read read = stack.isEmpty() ? null : menuSlot(stack.getHoverName().getString(), lore(stack));
			if (read != null) {
				reads.put(i + 1, read);
			}
		}
		if (!reads.isEmpty()) {
			apply(reads, now, true);
		}
	}

	private static List<String> lore(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) {
			return List.of();
		}
		List<String> lines = new ArrayList<>();
		for (Component line : lore.lines()) {
			lines.add(line.getString().replaceAll("§.", "").trim());
		}
		return lines;
	}

	private static void readHotm(List<Slot> slots) {
		int tier = 0;
		int quick = -1;
		for (int i = 0; i < Math.min(54, slots.size()); i++) {
			ItemStack stack = slots.get(i).getItem();
			if (stack.isEmpty()) {
				continue;
			}
			String name = ForgeRecipes.plain(stack.getHoverName().getString());
			tier = Math.max(tier, hotmTier(name, lore(stack)));
			if (name.equals("Quick Forge")) {
				quick = quickForge(lore(stack));
			}
		}
		RngConfig config = RngConfig.get();
		// The menu scrolls: a lower part shows lower tiers, and Quick Forge is not always in view.
		if (tier > config.forgeHotmValue() || quick >= 0 && quick != config.forgeQuickValue()) {
			config.forgeHotm = Math.max(tier, config.forgeHotmValue());
			config.forgeQuick = quick >= 0 ? quick : config.forgeQuickValue();
			RngConfig.save();
		}
	}

	/** The tier an item of the Heart of the Mountain stands for if it is unlocked, else 0. */
	static int hotmTier(String name, List<String> lore) {
		Matcher matcher = TIER.matcher(name);
		return matcher.matches() && lore.stream().anyMatch(line -> line.equals("UNLOCKED")) ? Integer.parseInt(matcher.group(1)) : 0;
	}

	/** The level of Quick Forge from its lore; 0 if it is not unlocked or switched off. */
	static int quickForge(List<String> lore) {
		int level = 0;
		boolean enabled = false;
		for (String line : lore) {
			Matcher matcher = LEVEL.matcher(line);
			if (matcher.find()) {
				level = Integer.parseInt(matcher.group(1));
			}
			enabled |= line.equals("ENABLED");
		}
		return enabled ? level : 0;
	}

	// ----- Saving -----

	private static Path path() {
		return file != null ? file : FabricLoader.getInstance().getConfigDir().resolve("rngdropfx-forge.json");
	}

	private static boolean sharing() {
		RngConfig config = RngConfig.get();
		return config == null || config.sharedSettings;
	}

	private static void ensureLoaded() {
		if (data != null) {
			return;
		}
		data = new Data();
		Path path = path();
		if (file == null) {
			SharedStore.restore(path, sharing(), false, java.util.Set.of());
		}
		if (!Files.exists(path)) {
			return;
		}
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			Data read = GSON.fromJson(reader, Data.class);
			if (read != null && read.profiles != null) {
				read.lastProfile = read.lastProfile == null ? new LinkedHashMap<>() : read.lastProfile;
				read.profiles.values().removeIf(profile -> profile == null || profile.processes == null);
				for (Profile profile : read.profiles.values()) {
					profile.processes.removeIf(process -> process == null || process.item == null);
				}
				data = read;
			}
		} catch (IOException | JsonParseException e) {
			RngDropFxClient.LOGGER.error("Could not read {}, the Forge starts empty", path, e);
		}
	}

	private static void save(long now) {
		data.savedAt = now;
		Path path = path();
		if (file != null) {
			try {
				Files.writeString(path, GSON.toJson(data), StandardCharsets.UTF_8);
			} catch (IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			return;
		}
		String text = GSON.toJson(data);
		boolean share = sharing();
		BackgroundWriter.run(() -> {
			BackgroundWriter.writeNow(path, text);
			SharedStore.mirror(path, share);
		});
	}

	/** Forgets what is in memory, so the next access reads the file again; for tests. */
	static void reload(Path from, String accountId) {
		file = from;
		data = null;
		menuReadAt = 0L;
		account = accountId;
	}

	/** For the automated client test and the preview pictures: shows these processes, each {item, minutes left, minutes in total}. */
	public static void show(int slots, Object[][] processes) {
		ensureLoaded();
		long now = System.currentTimeMillis();
		Profile profile = new Profile();
		profile.slots = slots;
		profile.seenAt = now;
		for (Object[] entry : processes) {
			Process process = new Process();
			process.slot = (Integer) entry[0];
			process.item = (String) entry[1];
			process.end = now + ((Number) entry[2]).longValue() * 1000L;
			process.start = process.end - ((Number) entry[3]).longValue() * 1000L;
			process.reminded = process.end <= now;
			process.remindedAt = now;
			profile.processes.add(process);
		}
		data.profiles.put(key(), profile);
	}
}
