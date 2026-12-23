package dev.rngdropfx.profit;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.rngdropfx.detect.CheckReport;
import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.BackgroundWriter;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.AreaDetector;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.items.ItemNames;
import dev.rngdropfx.items.ItemPrices;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.nucleus.NucleusDemo;
import dev.rngdropfx.nucleus.NucleusReward;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The profit trackers. Every area and every slayer quest has one, which counts by itself while you are there
 * and is saved without asking: its current session, every finished session and the total. A session ends when
 * you have been away for ten minutes. Crystal Nucleus runs count in the Crystal Hollows tracker with their
 * loot bundles. Then there is your own tracker: you start, pause and finish it, and save it under a name.
 *
 * <p>What came in is found three ways: items picked up into the inventory while no menu is open (moving items
 * in a menu is not profit), items that went straight into the sacks (from the tooltip of the sack line), and
 * the loot bundle of a Crystal Nucleus run. Coins count when the purse grows without a menu open. What a run
 * used up of what you brought along counts against it (see {@link RunCosts}).
 */
public final class ProfitTrackers {
	static final String FILE_NAME = "rngdropfx-profit.json";
	public static final String CUSTOM = "CUSTOM";
	/** An area tracker stops its clock after this long without anything coming in. */
	static final long IDLE_MS = 180_000L;
	/** Away from an area this long, and its session ends and is put in its history. */
	static final long SESSION_GAP_MS = 10L * 60_000L;
	/** Items of a loot bundle picked up within this time are not counted a second time. */
	static final long EXPECT_MS = 5L * 60_000L;
	static final int MAX_HISTORY = 100;
	private static final Pattern PET_TYPE = Pattern.compile("\"type\"\\s*:\\s*\"(\\w+)\"");
	private static final Pattern PET_TIER = Pattern.compile("\"tier\"\\s*:\\s*\"(\\w+)\"");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** One area's tracker: the session that runs now (null if none), the total of the finished ones and their list. */
	public static final class AreaRecord {
		public ProfitSession session;
		public ProfitSession total = new ProfitSession();
		public List<ProfitSession> history = new ArrayList<>();
		public long lastSeen;
	}

	static final class Data {
		Map<String, AreaRecord> areas = new LinkedHashMap<>();
		ProfitSession custom;
		boolean customRunning;
		ProfitSession pendingSave;
		List<ProfitSession> saved = new ArrayList<>();
	}

	/** What the HUD shows: a tracker's title, its area (null for your own), the session and whether its clock runs. */
	public record Shown(String title, ProfitArea area, ProfitSession session, boolean running, boolean custom) {
	}

	private static Data data;
	private static final InventoryDiff DIFF = new InventoryDiff();
	private static final Scan SCAN = new Scan();
	private static final Map<ProfitSession, SessionLedger> LEDGERS = new IdentityHashMap<>();
	/** Items of loot bundles not picked up yet, by key, and when they came. */
	private static final Map<String, Long> EXPECTED = new HashMap<>();
	private static final Map<String, Long> EXPECTED_AT = new HashMap<>();
	private static ProfitArea area;
	private static ProfitArea slayer;
	/** Where the tests say you are; null: from the tab list. */
	private static ProfitArea testArea;
	private static long lastTickAt;
	private static int ticks;
	private static boolean dirty;
	private static long lastSaveAt;
	private static boolean containerWasOpen;
	private static long containerClosedAt;
	private static long lastPurse = -1L;
	private static final RunCosts COSTS = new RunCosts();
	/** Whether you are in the Crystal Hollows, with their tracker on or off. */
	private static boolean inHollows;
	/** Where the player last stood, and since when they have not moved from it. */
	private static double anchorX;
	private static double anchorZ;
	private static long lastMoveAt;

	/**
	 * A Crystal Nucleus run that just ended, for the Plinko board.
	 *
	 * @param number which run of this session it was, counted from 1
	 * @param costs  what it used up, by item ID
	 * @param session the session it was booked on, or null if the tracker is off
	 */
	public record Run(int number, Map<String, ProfitSession.Item> costs, ProfitSession session) {
		/** A made-up first run for the test boards, that bought everything it needed. */
		public static Run sample() {
			Map<String, ProfitSession.Item> costs = new LinkedHashMap<>();
			NucleusDemo.costs().forEach((id, name) -> {
				ProfitSession.Item item = new ProfitSession.Item(name, id);
				item.count = 1;
				costs.put(id, item);
			});
			return new Run(0, costs, null);
		}
	}

	private ProfitTrackers() {
	}

	// ----- Saving -----

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	public static synchronized void load() {
		Data read = null;
		Path path = path();
		if (Files.isRegularFile(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				read = GSON.fromJson(reader, Data.class);
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.warn("Could not read the profit trackers; starting fresh", e);
			}
		}
		data = repair(read);
	}

	static Data repair(Data read) {
		Data fixed = read == null ? new Data() : read;
		if (fixed.areas == null) {
			fixed.areas = new LinkedHashMap<>();
		}
		fixed.areas.entrySet().removeIf(entry -> ProfitArea.parse(entry.getKey()) == null || entry.getValue() == null);
		for (AreaRecord record : fixed.areas.values()) {
			if (record.total == null) {
				record.total = new ProfitSession();
			}
			record.total.repair();
			if (record.session != null) {
				record.session.repair();
			}
			if (record.history == null) {
				record.history = new ArrayList<>();
			}
			record.history.removeIf(session -> session == null);
			record.history.forEach(ProfitSession::repair);
		}
		if (fixed.saved == null) {
			fixed.saved = new ArrayList<>();
		}
		fixed.saved.removeIf(session -> session == null);
		fixed.saved.forEach(ProfitSession::repair);
		if (fixed.custom != null) {
			fixed.custom.repair();
		} else {
			fixed.customRunning = false;
		}
		if (fixed.pendingSave != null) {
			fixed.pendingSave.repair();
		}
		return fixed;
	}

	private static Data data() {
		if (data == null) {
			load();
		}
		return data;
	}

	/** Writes the file now (in the background). */
	public static synchronized void save() {
		if (data == null) {
			return;
		}
		dirty = false;
		lastSaveAt = System.currentTimeMillis();
		// Hundreds of sessions are slow to turn into text: from a copy, on the writer's thread.
		Data copy = snapshot(data);
		BackgroundWriter.write(path(), () -> GSON.toJson(copy));
	}

	/** A copy of everything that still changes. Finished sessions do not, so those are shared. */
	static Data snapshot(Data data) {
		Data copy = new Data();
		for (Map.Entry<String, AreaRecord> entry : data.areas.entrySet()) {
			AreaRecord from = entry.getValue();
			AreaRecord to = new AreaRecord();
			to.session = from.session == null ? null : from.session.copy();
			to.total = from.total.copy();
			to.history = new ArrayList<>(from.history);
			to.lastSeen = from.lastSeen;
			copy.areas.put(entry.getKey(), to);
		}
		copy.custom = data.custom == null ? null : data.custom.copy();
		copy.customRunning = data.customRunning;
		copy.pendingSave = data.pendingSave == null ? null : data.pendingSave.copy();
		copy.saved = new ArrayList<>(data.saved);
		return copy;
	}

	private static void changed() {
		dirty = true;
	}

	// ----- Every tick -----

	private static boolean active() {
		RngConfig config = RngConfig.get();
		return config.enabled && config.profitTracker && (!config.onlyOnHypixel || DropPipeline.isOnHypixel());
	}

	/** Called every client tick. */
	public static void tick(Minecraft minecraft) {
		long now = System.currentTimeMillis();
		long elapsed = lastTickAt == 0L ? 0L : Math.min(1000L, Math.max(0L, now - lastTickAt));
		lastTickAt = now;
		if (minecraft.player == null || !active()) {
			DIFF.reset();
			lastPurse = -1L;
			return;
		}
		Data data = data();
		ticks++;
		if (ticks % 20 == 1) {
			updateAreas(data, now);
		}
		noticeMove(minecraft.player.getX(), minecraft.player.getZ(), now);
		countTime(data, now, elapsed);
		if (ticks % 4 == 0) {
			checkInventory(minecraft, now);
		}
		if (ticks % 20 == 2) {
			checkPurse(minecraft, now);
		}
		if (dirty && now - lastSaveAt > 15_000L) {
			save();
		}
	}

	/** Notes when the player last went anywhere. */
	private static void noticeMove(double x, double z, long now) {
		double dx = x - anchorX;
		double dz = z - anchorZ;
		if (dx * dx + dz * dz > 4.0) {
			anchorX = x;
			anchorZ = z;
			lastMoveAt = now;
		}
	}

	/**
	 * Whether an area's clock runs. It starts with the first thing that came in and stops while nothing does. Where
	 * runs count, the way to the five crystals belongs to the run, so there it runs from arriving, as long as you
	 * move.
	 */
	static boolean clockRuns(ProfitArea here, ProfitSession session, long lastMoveAt, long now) {
		if (here.countsRuns() && now - lastMoveAt < IDLE_MS) {
			return true;
		}
		return !session.isEmpty() && now - session.lastGainAt < IDLE_MS;
	}

	/** Finds where you are, opens the sessions of the area and the slayer quest you are in, and ends old ones. */
	private static void updateAreas(Data data, long now) {
		area = testArea != null ? testArea : ProfitArea.of(AreaDetector.areaText());
		inHollows = area == ProfitArea.CRYSTAL_HOLLOWS;
		if (inHollows) {
			// So the prices are there when the loot bundle comes.
			ItemPrices.warmUp();
		}
		DropCategory quest = AreaDetector.slayer();
		slayer = quest == null ? null : ProfitArea.ofSlayer(quest.name());
		if (area != null && !areaEnabled(area)) {
			area = null;
		}
		if (slayer != null && !areaEnabled(slayer)) {
			slayer = null;
		}
		for (Map.Entry<String, AreaRecord> entry : data.areas.entrySet()) {
			ProfitArea known = ProfitArea.parse(entry.getKey());
			AreaRecord record = entry.getValue();
			if (known != area && known != slayer && record.session != null && now - record.lastSeen > SESSION_GAP_MS) {
				closeSession(record, record.lastSeen);
			}
		}
		for (ProfitArea here : new ProfitArea[] {area, slayer}) {
			if (here == null) {
				continue;
			}
			AreaRecord record = data.areas.computeIfAbsent(here.id(), id -> new AreaRecord());
			record.lastSeen = now;
			if (record.session == null) {
				record.session = new ProfitSession(here.id(), "", now);
			}
		}
	}

	/** Ends an area's session: it goes into the history with today's prices, and into the total. */
	private static void closeSession(AreaRecord record, long endedAt) {
		ProfitSession session = record.session;
		record.session = null;
		LEDGERS.remove(session);
		if (session == null || session.isEmpty()) {
			return;
		}
		session.endedAt = Math.max(session.startedAt, endedAt);
		ProfitValues.freeze(session, RngConfig.get().profitInstaSell);
		record.history.add(0, session);
		while (record.history.size() > MAX_HISTORY) {
			record.history.remove(record.history.size() - 1);
		}
		record.total.merge(session);
		changed();
	}

	private static void countTime(Data data, long now, long elapsed) {
		if (elapsed <= 0L) {
			return;
		}
		if (data.custom != null && data.customRunning) {
			data.custom.activeMs += elapsed;
			changed();
		}
		for (ProfitArea here : new ProfitArea[] {area, slayer}) {
			AreaRecord record = here == null ? null : data.areas.get(here.id());
			if (record != null && record.session != null && clockRuns(here, record.session, lastMoveAt, now)) {
				record.session.activeMs += elapsed;
			}
		}
	}

	/** The sessions that count what comes in now. */
	private static List<ProfitSession> counting() {
		Data data = data();
		List<ProfitSession> sessions = new ArrayList<>(3);
		if (data.custom != null && data.customRunning) {
			sessions.add(data.custom);
		}
		for (ProfitArea here : new ProfitArea[] {area, slayer}) {
			AreaRecord record = here == null ? null : data.areas.get(here.id());
			if (record != null && record.session != null) {
				sessions.add(record.session);
			}
		}
		return sessions;
	}

	/**
	 * What the inventory's slots held at the last look. An item's SkyBlock ID sits in its data, which is copied
	 * whole to be read; so it is read only when a slot holds other data than before.
	 */
	private static final class Scan {
		private int size;
		private CustomData[] data = new CustomData[0];
		private String[] ids = new String[0];
		private int[] counts = new int[0];

		/** Looks at every slot; false if nothing is different. */
		boolean changed(Inventory inventory) {
			boolean changed = false;
			if (size != inventory.getContainerSize()) {
				size = inventory.getContainerSize();
				data = new CustomData[size];
				ids = new String[size];
				java.util.Arrays.fill(ids, "");
				counts = new int[size];
				changed = true;
			}
			for (int slot = 0; slot < size; slot++) {
				ItemStack stack = inventory.getItem(slot);
				CustomData custom = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
				int count = custom == null ? 0 : stack.getCount();
				if (custom != data[slot]) {
					data[slot] = custom;
					String id = custom == null ? "" : skyblockId(stack);
					changed |= !id.equals(ids[slot]);
					ids[slot] = id;
				}
				if (count != counts[slot]) {
					counts[slot] = count;
					changed = true;
				}
			}
			return changed;
		}

		/** The name of the item with this ID, from the first slot that holds one. */
		String name(Inventory inventory, String id) {
			for (int slot = 0; slot < size; slot++) {
				if (ids[slot].equals(id)) {
					return ItemNames.clean(inventory.getItem(slot).getHoverName().getString());
				}
			}
			return id;
		}
	}

	private static void checkInventory(Minecraft minecraft, long now) {
		if (minecraft.gui.screen() instanceof AbstractContainerScreen<?>) {
			// Items moved in a menu (chests, the Bazaar, crafting, the player's own inventory) are no profit.
			containerWasOpen = true;
			DIFF.reset();
			return;
		}
		if (containerWasOpen) {
			containerWasOpen = false;
			containerClosedAt = now;
			DIFF.reset();
		}
		Inventory inventory = minecraft.player.getInventory();
		if (!SCAN.changed(inventory) && DIFF.started()) {
			return;
		}
		Map<String, Integer> counts = new HashMap<>();
		for (int slot = 0; slot < SCAN.size; slot++) {
			String id = SCAN.ids[slot];
			if (!id.isEmpty() && !id.equals("SKYBLOCK_MENU")) {
				counts.merge(id, SCAN.counts[slot], Integer::sum);
			}
		}
		for (InventoryDiff.Change change : DIFF.update(counts)) {
			String name = change.delta() > 0 ? SCAN.name(inventory, change.key()) : change.key();
			if (change.delta() > 0) {
				gain(change.key(), change.key(), name, change.delta(), now);
			} else {
				boolean cost = inHollows && RunCosts.isCost(change.key());
				long used = 0L;
				for (ProfitSession session : counting()) {
					SkyblockItem item = cost ? SkyblockItemIndex.byId(change.key()) : null;
					used = ledger(session).loss(session, change.key(), item == null ? change.key() : item.name(), -change.delta(), cost, now);
				}
				if (cost) {
					// The area's own session counts last: what it did not have, the run used up.
					COSTS.spend(change.key(), change.key(), used);
				}
				changed();
			}
		}
	}

	private static void checkPurse(Minecraft minecraft, long now) {
		long purse = AreaDetector.purse();
		boolean menu = minecraft.gui.screen() instanceof AbstractContainerScreen<?> || now - containerClosedAt < 3000L;
		if (purse >= 0 && lastPurse >= 0 && purse > lastPurse && !menu) {
			long coins = purse - lastPurse;
			for (ProfitSession session : counting()) {
				session.addCoins(coins, now);
			}
			changed();
		}
		lastPurse = purse;
	}

	/**
	 * The SkyBlock ID Hypixel puts on an item ("ENCHANTED_COAL"), or an empty string. Some kinds of item share one ID;
	 * those get what they are sold by: a book with one enchantment its Bazaar ID, a pet its kind and rarity.
	 */
	static String skyblockId(ItemStack stack) {
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		return custom == null || custom.isEmpty() ? "" : marketId(custom.copyTag());
	}

	static String marketId(CompoundTag tag) {
		String id = tag.getStringOr("id", "");
		if (id.equals("ENCHANTED_BOOK")) {
			CompoundTag enchants = tag.getCompoundOrEmpty("enchantments");
			if (enchants.keySet().size() == 1) {
				String enchantment = enchants.keySet().iterator().next();
				return "ENCHANTMENT_" + enchantment.toUpperCase(Locale.ROOT) + "_" + enchants.getIntOr(enchantment, 1);
			}
		} else if (id.equals("PET")) {
			Matcher type = PET_TYPE.matcher(tag.getStringOr("petInfo", ""));
			Matcher tier = PET_TIER.matcher(tag.getStringOr("petInfo", ""));
			if (type.find() && tier.find()) {
				return "PET_" + type.group(1) + ":" + tier.group(1);
			}
		}
		return id;
	}

	private static SessionLedger ledger(ProfitSession session) {
		return LEDGERS.computeIfAbsent(session, s -> new SessionLedger());
	}

	/** Books items that came in on every tracker that counts now, unless they are a loot bundle's, already counted. */
	private static void gain(String key, String id, String name, long count, long now) {
		long left = takeExpected(key, count, now);
		if (left <= 0) {
			return;
		}
		long back = 0L;
		for (ProfitSession session : counting()) {
			back = ledger(session).gain(session, key, id, name, left, now);
		}
		COSTS.refund(key, back);
		changed();
	}

	private static long takeExpected(String key, long count, long now) {
		EXPECTED_AT.entrySet().removeIf(entry -> {
			if (now - entry.getValue() > EXPECT_MS) {
				EXPECTED.remove(entry.getKey());
				return true;
			}
			return false;
		});
		Long waiting = EXPECTED.get(key);
		if (waiting == null) {
			return count;
		}
		long taken = Math.min(waiting, count);
		if (waiting - taken > 0) {
			EXPECTED.put(key, waiting - taken);
		} else {
			EXPECTED.remove(key);
			EXPECTED_AT.remove(key);
		}
		return count - taken;
	}

	/** The key an item is filed under: its SkyBlock ID if the item list knows the name, else the name's key. */
	static String keyFor(String name) {
		String book = ItemPrices.bookId(name);
		if (book != null) {
			return book;
		}
		SkyblockItem item = SkyblockItemIndex.find(name);
		if (item != null && item.id() != null && !item.id().isEmpty()) {
			return item.id();
		}
		return ItemNames.key(name);
	}

	// ----- Chat -----

	/** Called for every chat line from the server: the sack line's items. */
	public static void onChat(Component message) {
		if (!active()) {
			return;
		}
		String text = message.getString();
		if (!SackMessage.isSackLine(text)) {
			return;
		}
		Set<String> tooltips = new LinkedHashSet<>();
		message.visit((style, part) -> {
			HoverEvent hover = style.getHoverEvent();
			if (hover instanceof HoverEvent.ShowText show) {
				tooltips.add(show.value().getString());
			}
			return java.util.Optional.empty();
		}, Style.EMPTY);
		CheckReport.sacks(text, tooltips);
		long now = System.currentTimeMillis();
		for (String tooltip : tooltips) {
			for (SackMessage.Added added : SackMessage.parseTooltip(tooltip)) {
				String key = keyFor(added.name());
				gain(key, idFor(added.name()), added.name(), added.count(), now);
			}
		}
	}

	/** The ID to ask the price of a named item by, or an empty string if only its name is known. */
	private static String idFor(String name) {
		String book = ItemPrices.bookId(name);
		if (book != null) {
			return book;
		}
		SkyblockItem item = SkyblockItemIndex.find(name);
		return item == null || item.id() == null || item.id().equals("ENCHANTED_BOOK") ? "" : item.id();
	}

	/**
	 * A Crystal Nucleus run ended with this loot bundle: one run more for the Crystal Hollows, and your own tracker.
	 *
	 * @return the run, or null if the trackers are off
	 */
	public static Run onNucleusRun(List<NucleusReward> rewards) {
		if (!active() || rewards.isEmpty()) {
			return null;
		}
		long now = System.currentTimeMillis();
		Data data = data();
		List<ProfitSession> sessions = new ArrayList<>();
		if (areaEnabled(ProfitArea.CRYSTAL_HOLLOWS)) {
			AreaRecord record = data.areas.computeIfAbsent(ProfitArea.CRYSTAL_HOLLOWS.id(), id -> new AreaRecord());
			if (record.session == null) {
				record.session = new ProfitSession(ProfitArea.CRYSTAL_HOLLOWS.id(), "", now);
			}
			record.lastSeen = now;
			sessions.add(record.session);
		}
		if (data.custom != null && data.customRunning) {
			sessions.add(data.custom);
		}
		for (ProfitSession session : sessions) {
			session.addRun(now);
		}
		for (NucleusReward reward : rewards) {
			String key = keyFor(reward.name());
			if (key.equals("ENCHANTED_BOOK")) {
				// The line does not say which book it is: it counts when it is picked up.
				continue;
			}
			for (ProfitSession session : sessions) {
				session.add(key, idFor(reward.name()), reward.name(), reward.count(), now);
			}
			if (!ItemPrices.neverSold(reward.name())) {
				// When the bundle is picked up, its items must not count again.
				EXPECTED.merge(key, (long) reward.count(), Long::sum);
				EXPECTED_AT.put(key, now);
			}
		}
		changed();
		save();
		ProfitSession session = sessions.isEmpty() ? null : sessions.get(0);
		return new Run(session == null ? 0 : session.runs, COSTS.takeRun(), session);
	}

	// ----- Your own tracker -----

	public static ProfitSession custom() {
		return data().custom;
	}

	public static boolean customRunning() {
		return data().custom != null && data().customRunning;
	}

	/** Starts your own tracker, or lets a paused one go on. */
	public static void start(String name) {
		Data data = data();
		if (data.custom == null) {
			data.custom = new ProfitSession(CUSTOM, name == null ? "" : name.trim(), System.currentTimeMillis());
		} else if (name != null && !name.isBlank()) {
			data.custom.name = name.trim();
		}
		data.customRunning = true;
		save();
	}

	public static void pause() {
		data().customRunning = false;
		save();
	}

	/** Ends your own tracker; it waits for a name to be saved under, or to be thrown away. */
	public static void finish() {
		Data data = data();
		if (data.custom == null) {
			return;
		}
		ProfitSession session = data.custom;
		session.endedAt = System.currentTimeMillis();
		ProfitValues.freeze(session, RngConfig.get().profitInstaSell);
		LEDGERS.remove(session);
		data.custom = null;
		data.customRunning = false;
		data.pendingSave = session;
		save();
	}

	/** The finished tracker that waits for a name, or null. */
	public static ProfitSession pending() {
		return data().pendingSave;
	}

	/** Saves the finished tracker under this name (a blank name gets the date and time). */
	public static ProfitSession savePending(String name) {
		Data data = data();
		ProfitSession session = data.pendingSave;
		if (session == null) {
			return null;
		}
		session.name = name == null || name.isBlank() ? defaultName(session.startedAt) : name.trim();
		data.saved.add(0, session);
		data.pendingSave = null;
		save();
		return session;
	}

	public static void discardPending() {
		data().pendingSave = null;
		save();
	}

	/** Throws your own tracker away without saving it. */
	public static void resetCustom() {
		Data data = data();
		LEDGERS.remove(data.custom);
		data.custom = null;
		data.customRunning = false;
		save();
	}

	static String defaultName(long time) {
		return "Tracker " + new SimpleDateFormat("dd.MM. HH:mm").format(new Date(time));
	}

	public static List<ProfitSession> saved() {
		return data().saved;
	}

	public static void deleteSaved(ProfitSession session) {
		if (data().saved.remove(session)) {
			save();
		}
	}

	// ----- Areas -----

	public static boolean areaEnabled(ProfitArea area) {
		List<String> off = RngConfig.get().profitAreasOff;
		return off == null || !off.contains(area.id());
	}

	/** An area's tracker, or null if it never counted anything. */
	public static AreaRecord record(ProfitArea area) {
		return data().areas.get(area.id());
	}

	/** An area's total: the finished sessions and the one that runs now. */
	public static ProfitSession total(ProfitArea area) {
		AreaRecord record = record(area);
		ProfitSession total = new ProfitSession(area.id(), "", 0L);
		if (record != null) {
			total.merge(record.total);
			if (record.session != null) {
				total.merge(record.session);
			}
		}
		return total;
	}

	/** Ends an area's session now; it goes into the history. */
	public static void endSession(ProfitArea area) {
		AreaRecord record = record(area);
		if (record != null && record.session != null) {
			closeSession(record, System.currentTimeMillis());
			if (area == ProfitTrackers.area || area == slayer) {
				record.session = new ProfitSession(area.id(), "", System.currentTimeMillis());
			}
			save();
		}
	}

	/** Forgets everything an area's tracker counted. */
	public static void resetArea(ProfitArea area) {
		AreaRecord record = data().areas.remove(area.id());
		if (record != null) {
			LEDGERS.remove(record.session);
			save();
		}
	}

	public static void deleteHistory(ProfitArea area, ProfitSession session) {
		AreaRecord record = record(area);
		if (record != null && record.history.remove(session)) {
			save();
		}
	}

	public static ProfitArea currentArea() {
		return area;
	}

	public static ProfitArea currentSlayer() {
		return slayer;
	}

	/**
	 * The tracker the HUD shows: your own while it exists, else the slayer quest's once it counted something,
	 * else the area's you are in. Null for none.
	 */
	public static Shown shown() {
		if (!active()) {
			return null;
		}
		Data data = data();
		if (data.custom != null) {
			return new Shown(data.custom.name, null, data.custom, data.customRunning, true);
		}
		if (slayer != null) {
			AreaRecord record = data.areas.get(slayer.id());
			if (record != null && record.session != null && !record.session.isEmpty()) {
				return new Shown("", slayer, record.session, System.currentTimeMillis() - record.session.lastGainAt < IDLE_MS, false);
			}
		}
		if (area != null) {
			AreaRecord record = data.areas.get(area.id());
			if (record != null && record.session != null) {
				boolean running = clockRuns(area, record.session, lastMoveAt, System.currentTimeMillis());
				return new Shown("", area, record.session, running, false);
			}
		}
		return null;
	}

	/** For the tests: sets where you are without the tab list. */
	public static void setAreaForTest(ProfitArea here) {
		testArea = here;
		area = here;
		inHollows = here == ProfitArea.CRYSTAL_HOLLOWS;
		long now = System.currentTimeMillis();
		if (here != null) {
			AreaRecord record = data().areas.computeIfAbsent(here.id(), id -> new AreaRecord());
			record.lastSeen = now;
			if (record.session == null) {
				record.session = new ProfitSession(here.id(), "", now);
			}
		}
	}

	/** Forgets the expected bundle items and the inventory's last state, e.g. after a world change. */
	public static void resetSeen() {
		DIFF.reset();
		lastPurse = -1L;
		Iterator<Map.Entry<String, Long>> iterator = EXPECTED.entrySet().iterator();
		while (iterator.hasNext()) {
			iterator.next();
			iterator.remove();
		}
		EXPECTED_AT.clear();
	}
}
