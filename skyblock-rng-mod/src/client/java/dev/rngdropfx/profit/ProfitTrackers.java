package dev.rngdropfx.profit;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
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
import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.BackgroundWriter;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.SharedStore;
import dev.rngdropfx.detect.AreaDetector;
import dev.rngdropfx.detect.CheckReport;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.items.ItemData;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * The profit trackers as the game sees them. This class watches the game, tells {@link ProfitBook} what you do and
 * what came in, and takes care of the files; whose income it is and when it is booked is decided there.
 *
 * <p>What you do is told by the block you work on, the cast rod, the mobs you hit and the skill experience over the
 * hotbar. What came in is found in the inventory while no menu is open, in the sack line's tooltip, in the purse, in
 * the loot bundle of a Crystal Nucleus run and in the reward chests you open.
 *
 * <p>So that nothing false is counted, some of it is left out: what changes while a menu is open or just closed
 * (chests, trades, the Bazaar, the bank), what comes from your own sacks or the stash, your own gear (drills, items made
 * longer ago than ten minutes or seen in a menu before), everything in the first seconds of another world, and jumps of the purse that
 * no action makes. What was left out for such a reason is listed on the statistics page.
 *
 * <p>Files: {@code config/rngdropfx-profit.json} with a copy of the day before, a copy in the shared folder, and the
 * journal in {@code config/rngdropfx-profit/}; see {@link ProfitData} and {@link ProfitJournal}.
 */
public final class ProfitTrackers {
	static final String FILE_NAME = "rngdropfx-profit.json";
	static final String JOURNAL_FOLDER = "rngdropfx-profit";
	public static final String CUSTOM = "CUSTOM";
	/** What comes in waits this long before it is booked: a line that says where it came from may be a moment late. */
	private static final long WAIT_MS = 1_000L;
	/** After a menu closes or the sacks were asked for something, what comes in is not counted for so long. */
	private static final long MENU_HOLD_MS = 1_500L;
	/** What changed at once may reach two looks at the inventory. */
	private static final long TOGETHER_MS = 300L;
	/** After a sack's menu what leaves the inventory still went there for so long, for the server answers late. */
	private static final long SACK_MENU_MS = 1_200L;
	/** On your island, menus whose items go straight to the sacks when you take them. */
	private static final Pattern STORAGE = Pattern.compile(".*\\bMinion\\b.*|.*\\bStorage\\b.*|(?:Large |Double |Trapped )?Chest");
	private static final Pattern PAID = Pattern.compile("^(?:You claimed .+ auction!?|You purchased .+ for .+ coins!?|You collected .+ coins from selling .+|Trade completed with .+)$");
	private static final long COMMAND_HOLD_MS = 5_000L;
	private static final long WORLD_HOLD_MS = 4_000L;
	/** More than this at once is no income from playing. */
	private static final long PURSE_JUMP = 5_000_000L;
	private static final long MOTES_JUMP = 200_000L;
	private static final long MIRROR_MS = 5L * 60_000L;
	private static final Pattern PET_TYPE = Pattern.compile("\"type\"\\s*:\\s*\"(\\w+)\"");
	private static final Pattern PET_TIER = Pattern.compile("\"tier\"\\s*:\\s*\"(\\w+)\"");
	private static final Pattern SKILL = Pattern.compile("\\+[\\d,.]+ (Mining|Farming|Foraging|Fishing|Combat) \\(");
	private static final Pattern CRYSTAL = Pattern.compile("^\\W*You placed the .+ Crystal!.*");
	private static final Pattern OUT_OF_SACKS = Pattern.compile("(?i)^Moved [\\d,]+x? .+ from your sacks.*");
	private static final Pattern OUT_OF_STASH = Pattern.compile("(?i)^(?:From stash:|You (?:picked up|claimed) .+ from your .*stash).*");
	private static final Set<String> TAKING_COMMANDS = Set.of("gfs", "getfromsacks", "pickupstash", "ps");
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	/** What the HUD shows: a tracker's title, which it is (null for your own), the session and whether its clock runs. */
	public record Shown(String title, TrackerId tracker, ProfitSession session, boolean running, boolean custom, String extra) {
	}

	/** Something the inventory gained or lost, waiting to be booked. */
	private record Move(String key, String name, int delta, long at) {
	}

	private static ProfitBook book;
	private static ProfitJournal journal;
	private static final InventoryDiff DIFF = new InventoryDiff();
	private static final Scan SCAN = new Scan();
	private static final Deque<Move> MOVES = new ArrayDeque<>();
	private static final PurseWatch PURSE = new PurseWatch(PURSE_JUMP);
	private static final PurseWatch MOTES = new PurseWatch(MOTES_JUMP);
	/** Where the tests say you are; null: from the tab list. */
	private static ProfitArea testPlace;
	private static int ticks;
	private static long lastSecondAt;
	private static long lastSaveAt;
	private static long lastMirrorAt;
	private static boolean dirty;
	private static Object level;
	/** Until when items that come in are not counted. */
	private static long holdUntil;
	/** Until when the purses are not counted. */
	private static long purseHoldUntil;
	/** The menu that is open, the title it had, and what the inventory held before. */
	private static AbstractContainerScreen<?> menu;
	private static String menuTitle = "";
	/** What the hands held at the last look in a menu; null while none is open and none just closed. */
	private static Map<String, Integer> menuCounts;
	/** What was in the menu itself at the last look, on your island; null elsewhere. */
	private static Map<String, Integer> storageCounts;
	private static long sackMenuAt;
	private static long menuClickAt;
	/** What the inventory held before your own inventory screen was opened: what is gone afterwards was thrown out. */
	private static Map<String, Integer> beforeOwn;
	private static Map<String, Integer> lastCounts = Map.of();
	/** The state of the item list the running sessions were filed by. */
	private static int filedBy = -1;
	/** The reward chest you clicked to open, and when; it counts once its menu has closed. */
	private static RewardChest clickedChest;
	private static AbstractContainerScreen<?> clickedIn;
	private static long clickedAt;
	private static long chestClosedAt;
	/** What was in the purse when the chest was clicked; -1 if the sidebar did not say. */
	private static long clickedPurse;
	/** Where the player last stood, and since when they have not moved from it. */
	private static double anchorX;
	private static double anchorZ;
	private static long lastMoveAt;
	private static long lastHitAt;

	/**
	 * A Crystal Nucleus run that just ended, for the Plinko board.
	 *
	 * @param number which run of this session it was, counted from 1
	 * @param costs  what it used up, by item ID
	 * @param session the runs done in a row, this one among them, or null if the tracker is off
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

	/** Names the items of bundles and chests by the item list. */
	private static final ProfitBook.KeyFinder KEYS = new ProfitBook.KeyFinder() {
		@Override
		public String key(RewardChest.Loot loot) {
			return loot.id().isEmpty() ? keyFor(loot.name()) : loot.id();
		}

		@Override
		public String id(RewardChest.Loot loot) {
			return loot.id().isEmpty() ? idFor(loot.name()) : loot.id();
		}
	};

	// ----- Files -----

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	private static Path backup(Path path) {
		return path.resolveSibling("rngdropfx-profit.bak.json");
	}

	public static synchronized void load() {
		Path path = path();
		Path folder = path.resolveSibling(JOURNAL_FOLDER);
		boolean shared = RngConfig.get().sharedSettings;
		if (!Files.isRegularFile(path)) {
			// A new instance: what another one knows is taken over.
			SharedStore.restore(path, shared, false, Set.of());
		}
		open(path, shared ? SharedStore.dir().resolve(FILE_NAME) : null, new ProfitJournal(folder), System.currentTimeMillis());
	}

	/** Reads the files and puts together what they know. */
	static synchronized void open(Path path, Path shared, ProfitJournal from, long now) {
		journal = from;
		boolean existed = Files.isRegularFile(path);
		ProfitData own = read(path);
		ProfitData other = shared == null ? null : read(shared);
		ProfitData data = own;
		long since = 0L;
		if (other != null && (own == null || other.savedAt > own.savedAt)) {
			data = other;
			if (own != null) {
				if (data.areas == null) {
					data.areas = own.areas;
				}
				keepSaved(ProfitData.repair(own).saved, data);
			}
		}
		if (data == null) {
			data = read(backup(path));
			if (data != null || existed) {
				RngDropFxClient.LOGGER.warn("The profit file could not be read; it is put together from the backup and the journal");
			}
			if (existed) {
				try {
					Files.copy(path, path.resolveSibling(FILE_NAME + ".broken"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException e) {
					RngDropFxClient.LOGGER.warn("Could not keep the broken profit file", e);
				}
			}
		}
		if (data != null) {
			// A day more than needed: what is booked already is known by its number.
			since = Math.max(1L, Math.min(data.savedAt, own == null ? data.savedAt : own.savedAt) - 24L * 60L * 60_000L);
		}
		data = ProfitData.repair(data);
		int found = ProfitJournal.replay(data, journal.read(since));
		if (found > 0) {
			RngDropFxClient.LOGGER.info("{} profit sessions came back from the journal", found);
		}
		if (data.areas != null) {
			if (existed) {
				try {
					// The file as 5.5 left it stays, should anyone want to go back.
					Files.copy(path, path.resolveSibling("rngdropfx-profit.v1.json"));
				} catch (IOException e) {
					RngDropFxClient.LOGGER.debug("The old profit file is kept already", e);
				}
			}
			for (ProfitSession session : data.takeOverAreas()) {
				journal.booked(session, now);
			}
			dirty = true;
		}
		int corrected = data.dropDrills((before, after) -> {
			journal.deleted(before, now);
			if (!after.isEmpty()) {
				journal.booked(after, now);
			}
		});
		if (corrected > 0) {
			RngDropFxClient.LOGGER.info("Took drills out of {} profit sessions: they were put into the inventory, not found", corrected);
			dirty = true;
		}
		data.version = ProfitData.VERSION;
		book = new ProfitBook(data, ItemPrices::quote, session -> journal.booked(session, System.currentTimeMillis()));
		moveOldSwitches();
	}

	private static void keepSaved(List<ProfitSession> saved, ProfitData data) {
		if (data.saved == null) {
			data.saved = new ArrayList<>();
		}
		for (ProfitSession session : saved) {
			boolean known = data.saved.stream().anyMatch(each -> each != null && each.startedAt == session.startedAt && session.name.equals(each.name));
			if (!known) {
				data.saved.add(session);
			}
		}
	}

	private static ProfitData read(Path path) {
		if (path == null || !Files.isRegularFile(path)) {
			return null;
		}
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			return GSON.fromJson(reader, ProfitData.class);
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not read the profit trackers in {}", path, e);
			return null;
		}
	}

	/** Until 5.5 places were switched off, now trackers are. */
	private static void moveOldSwitches() {
		List<String> off = RngConfig.get().profitAreasOff;
		if (off == null) {
			return;
		}
		off.replaceAll(id -> {
			ProfitArea place = ProfitArea.parse(id);
			if (place == null || TrackerId.parse(id) != null) {
				return id;
			}
			if (place == ProfitArea.DUNGEONS) {
				return TrackerId.DUNGEON.key();
			}
			return new TrackerId(place.isSlayer() ? Activity.SLAYER : Activity.OTHER, place.id()).key();
		});
	}

	private static ProfitBook book() {
		if (book == null) {
			load();
		}
		return book;
	}

	/** Writes the file now (in the background). */
	public static synchronized void save() {
		if (book == null) {
			return;
		}
		dirty = false;
		long now = System.currentTimeMillis();
		Path path = path();
		if (lastSaveAt == 0L || !ProfitData.day(lastSaveAt).equals(ProfitData.day(now))) {
			// The first of the day: what the last day left is kept as the backup.
			BackgroundWriter.run(() -> {
				if (Files.isRegularFile(path) && read(path) != null) {
					Files.copy(path, backup(path), StandardCopyOption.REPLACE_EXISTING);
				}
			});
		}
		lastSaveAt = now;
		book.data.savedAt = now;
		// Hundreds of sessions are slow to turn into text: from a copy, on the writer's thread.
		ProfitData copy = book.data.snapshot();
		BackgroundWriter.write(path, () -> GSON.toJson(copy));
	}

	/** Saves when the game closes, in the shared folder too. */
	public static void close() {
		save();
		if (RngConfig.get().sharedSettings) {
			BackgroundWriter.flush(3_000L);
			SharedStore.mirror(path(), true);
		}
	}

	// ----- Every tick -----

	private static boolean active() {
		RngConfig config = RngConfig.get();
		return config.enabled && config.profitTracker && (!config.onlyOnHypixel || DropPipeline.isOnHypixel());
	}

	/** Called every client tick. */
	public static void tick(Minecraft minecraft) {
		long now = System.currentTimeMillis();
		if (minecraft.player == null || !active()) {
			forgetHands();
			lastSecondAt = 0L;
			return;
		}
		ProfitBook book = book();
		ticks++;
		if (minecraft.level != level) {
			// Another world: the inventory and the sidebar are sent anew, nothing in them just came in.
			level = minecraft.level;
			forgetHands();
			book.worldChanged();
			hold(WORLD_HOLD_MS, now);
			purseHoldUntil = Math.max(purseHoldUntil, now + WORLD_HOLD_MS);
		}
		noticeMove(minecraft.player.getX(), minecraft.player.getZ(), now);
		watchHands(minecraft, book, now);
		if (ticks % 4 == 0) {
			confirmChest(minecraft, book, now);
			checkInventory(minecraft, book, now);
			bookMoves(book, now);
		}
		if (ticks % 20 == 2) {
			second(minecraft, book, now);
		}
		if (dirty && now - lastSaveAt > 15_000L) {
			save();
		}
		if (now - lastMirrorAt > MIRROR_MS) {
			if (lastMirrorAt != 0L && RngConfig.get().sharedSettings) {
				Path path = path();
				BackgroundWriter.run(() -> SharedStore.mirror(path, true));
			}
			lastMirrorAt = now;
		}
	}

	private static void second(Minecraft minecraft, ProfitBook book, long now) {
		ProfitArea place = testPlace != null ? testPlace : ProfitArea.of(AreaDetector.areaText());
		DropCategory quest = AreaDetector.slayer();
		book.setOff(Set.copyOf(RngConfig.get().profitAreasOff));
		book.at(place, quest == null ? null : ProfitArea.ofSlayer(quest.name()), now);
		if (place != null) {
			// So the prices are there when a session ends or a bundle comes.
			ItemPrices.warmUp();
		}
		if (minecraft.player.fishing != null && holdsRod(minecraft.player.getMainHandItem())) {
			book.fish(now);
		}
		if (filedBy != SkyblockItemIndex.version()) {
			filedBy = SkyblockItemIndex.version();
			dirty |= book.rekey(ProfitTrackers::keyFor);
		}
		checkPurses(book, now);
		book.questShown(AreaDetector.slayerTier(), PURSE, MOTES, now);
		long elapsed = lastSecondAt == 0L ? 0L : now - lastSecondAt;
		lastSecondAt = now;
		book.second(now - lastMoveAt < 10_000L, elapsed, now);
		dirty |= book.takeChanged();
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

	/** The block you work on while the attack key is held. */
	private static void watchHands(Minecraft minecraft, ProfitBook book, long now) {
		if (minecraft.gui.screen() != null || !minecraft.options.keyAttack.isDown() || !(minecraft.hitResult instanceof BlockHitResult hit)
				|| hit.getType() != HitResult.Type.BLOCK || minecraft.level == null) {
			return;
		}
		String block = BuiltInRegistries.BLOCK.getKey(minecraft.level.getBlockState(hit.getBlockPos()).getBlock()).getPath();
		book.dig(block, hit.getBlockPos().asLong(), now);
	}

	/** Whether this is a rod to fish with: grappling hooks and whips throw a hook too. */
	private static boolean holdsRod(ItemStack stack) {
		SkyblockItem item = SkyblockItemIndex.byId(skyblockId(stack));
		return item == null || item.category().equals("FISHING_ROD");
	}

	/** Called when you hit something. */
	public static void onHit(Entity entity) {
		long now = System.currentTimeMillis();
		if (book == null || !active() || !(entity instanceof LivingEntity) || entity instanceof Player player && isPerson(player) || entity instanceof ArmorStand
				|| now - lastHitAt < 900L) {
			return;
		}
		lastHitAt = now;
		book.fight(1, now);
	}

	/** Many mobs of Hypixel are players without an account; those of real players have a version 4 number. */
	private static boolean isPerson(Player player) {
		return player.getUUID().version() == 4;
	}

	/**
	 * What the inventory's slots held at the last look. An item's SkyBlock ID sits in its data, which is copied
	 * whole to be read; so it is read only when a slot holds other data than before. Your own gear is left out, see
	 * {@link OwnGear}.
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
					String id = custom == null || GEAR.isOwn(ItemData.read(custom), System.currentTimeMillis()) ? "" : skyblockId(stack);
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

	private static final OwnGear GEAR = new OwnGear();
	/** The data of the items in the open menu, as they were looked at last, and their IDs. */
	private static CustomData[] menuData = new CustomData[0];
	private static String[] menuIds = new String[0];

	/** Notes the gear that lies in the open menu: when it comes into the inventory, it is yours and no find. */
	private static void lookIntoMenu(AbstractContainerScreen<?> screen) {
		List<Slot> slots = screen.getMenu().slots;
		if (menuData.length != slots.size()) {
			menuData = new CustomData[slots.size()];
			menuIds = new String[slots.size()];
			java.util.Arrays.fill(menuIds, "");
		}
		for (int i = 0; i < menuData.length; i++) {
			CustomData custom = slots.get(i).getItem().get(DataComponents.CUSTOM_DATA);
			if (custom != menuData[i]) {
				menuData[i] = custom;
				menuIds[i] = "";
				if (custom != null) {
					CompoundTag tag = ItemData.read(custom);
					GEAR.seenInMenu(tag);
					menuIds[i] = marketId(tag);
				}
			}
		}
	}

	/** What lies in the open menu besides the inventory, by ID. */
	private static Map<String, Integer> inMenu(AbstractContainerScreen<?> screen) {
		Map<String, Integer> counts = new HashMap<>();
		List<Slot> slots = screen.getMenu().slots;
		for (int i = 0; i < slots.size(); i++) {
			if (!menuIds[i].isEmpty() && !(slots.get(i).container instanceof Inventory)) {
				counts.merge(menuIds[i], slots.get(i).getItem().getCount(), Integer::sum);
			}
		}
		return counts;
	}

	/**
	 * Follows what moves while a menu is open or just closed. None of it is a find, but the sacks may report it later:
	 * what you put into them, and what you took out of a minion or chest that never reached the inventory.
	 */
	private static void followMenu(ProfitBook book, Inventory inventory, AbstractContainerScreen<?> screen, long now) {
		SCAN.changed(inventory);
		Map<String, Integer> hands = counts();
		if (screen != null) {
			ItemStack carried = screen.getMenu().getCarried();
			CustomData custom = carried.isEmpty() ? null : carried.get(DataComponents.CUSTOM_DATA);
			if (custom != null) {
				CompoundTag tag = ItemData.read(custom);
				// Gear never goes into sacks.
				if (tag.getStringOr("uuid", "").isEmpty() && !tag.getStringOr("id", "").isEmpty()) {
					hands.merge(skyblockId(carried), carried.getCount(), Integer::sum);
				}
			}
			if (menuTitle.contains("Sack")) {
				sackMenuAt = now;
			}
		}
		Map<String, Integer> storage = screen != null && book.place() == ProfitArea.PRIVATE_ISLAND && STORAGE.matcher(menuTitle).matches() ? inMenu(screen) : null;
		if (storage != null && storageCounts != null && now - menuClickAt < 2_000L) {
			storageCounts.forEach((key, count) -> {
				int gone = count - storage.getOrDefault(key, 0);
				if (gone > 0) {
					book.foreign.toSacks(key, gone, Foreign.COLLECTED, now);
				}
			});
		}
		storageCounts = storage;
		Set<String> keys = new java.util.HashSet<>(hands.keySet());
		keys.addAll(menuCounts.keySet());
		for (String key : keys) {
			int delta = hands.getOrDefault(key, 0) - menuCounts.getOrDefault(key, 0);
			if (delta > 0) {
				book.foreign.arrivedInMenu(key, delta, now);
			} else if (delta < 0 && now - sackMenuAt < SACK_MENU_MS) {
				book.movedInMenu(key, -delta, now);
			}
		}
		menuCounts = hands;
	}

	/** From now on, and for this long, what comes in is not counted; neither is what just came and is not booked yet. */
	private static void hold(long ms, long now) {
		holdUntil = Math.max(holdUntil, now + ms);
	}

	private static void holdForeign(String what, long now) {
		hold(COMMAND_HOLD_MS, now);
		for (Move move : MOVES) {
			if (move.delta() > 0) {
				book().data.skip(move.name(), move.delta(), what, now);
			}
		}
		MOVES.removeIf(move -> move.delta() > 0);
	}

	private static Map<String, Integer> counts() {
		Map<String, Integer> counts = new HashMap<>();
		for (int slot = 0; slot < SCAN.size; slot++) {
			String id = SCAN.ids[slot];
			if (!id.isEmpty() && !id.equals("SKYBLOCK_MENU")) {
				counts.merge(id, SCAN.counts[slot], Integer::sum);
			}
		}
		return counts;
	}

	private static void checkInventory(Minecraft minecraft, ProfitBook book, long now) {
		Inventory inventory = minecraft.player.getInventory();
		if (minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen) {
			// Items moved in a menu (chests, the Bazaar, crafting, the player's own inventory) are no profit.
			boolean own = screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen;
			if (menu == null && menuCounts == null) {
				menuCounts = lastCounts;
				beforeOwn = own ? lastCounts : null;
			} else if (!own) {
				beforeOwn = null;
			}
			if (menu != screen) {
				menu = screen;
				menuTitle = plain(screen.getTitle().getString());
				storageCounts = null;
			}
			lookIntoMenu(screen);
			followMenu(book, inventory, screen, now);
			DIFF.reset();
			return;
		}
		if (menu != null) {
			hold(MENU_HOLD_MS, now);
			purseHoldUntil = Math.max(purseHoldUntil, now + 3_000L);
			menu = null;
			DIFF.reset();
		}
		boolean changed = false;
		if (menuCounts != null) {
			changed = true;
			followMenu(book, inventory, null, now);
			if (now >= holdUntil) {
				menuCounts = null;
				Map<String, Integer> before = beforeOwn;
				beforeOwn = null;
				Map<String, Integer> after = counts();
				// Something new in exchange was crafted from it, and does not come back.
				if (before != null && after.entrySet().stream().allMatch(entry -> entry.getValue() <= before.getOrDefault(entry.getKey(), 0))) {
					before.forEach((key, count) -> {
						int gone = count - after.getOrDefault(key, 0);
						if (gone > 0) {
							book.thrownOut(key, gone, now);
						}
					});
				}
			}
		}
		if (!SCAN.changed(inventory) && !changed && DIFF.started() && now >= holdUntil) {
			return;
		}
		Map<String, Integer> counts = counts();
		if (now < holdUntil) {
			DIFF.rebase(counts);
			lastCounts = counts;
			return;
		}
		lastCounts = counts;
		for (InventoryDiff.Change change : DIFF.update(counts)) {
			String name = change.delta() > 0 ? SCAN.name(inventory, change.key()) : nameOf(change.key());
			MOVES.addLast(new Move(change.key(), name, change.delta(), now));
		}
	}

	private static String nameOf(String key) {
		SkyblockItem item = SkyblockItemIndex.byId(key);
		return item == null ? key : item.name();
	}

	/**
	 * Whether the reward chest you clicked was opened: its menu closed soon after the click, nobody said it could not be
	 * paid, and what it costs is gone from the purse, where the sidebar shows one.
	 */
	private static void confirmChest(Minecraft minecraft, ProfitBook book, long now) {
		if (clickedChest == null) {
			return;
		}
		if (chestClosedAt == 0L) {
			if (now - clickedAt > 4_000L) {
				clickedChest = null;
				clickedIn = null;
			} else if (minecraft.gui.screen() != clickedIn) {
				chestClosedAt = now;
			}
			return;
		}
		if (now - chestClosedAt < 1_500L) {
			return;
		}
		boolean unpaid = clickedChest.coins() > 0L && clickedPurse >= 0L && AreaDetector.purse() >= clickedPurse;
		if (unpaid && now - chestClosedAt < 5_000L) {
			return;
		}
		if (!unpaid) {
			book.chest(clickedChest, KEYS, now);
			dirty = true;
		}
		clickedChest = null;
		clickedIn = null;
	}

	private static void bookMoves(ProfitBook book, long now) {
		while (!MOVES.isEmpty() && now - MOVES.peekFirst().at() >= WAIT_MS) {
			// What happened at once: first what came in, then what left for it, the highest tier first.
			long at = MOVES.peekFirst().at();
			List<Move> together = new ArrayList<>();
			while (!MOVES.isEmpty() && MOVES.peekFirst().at() - at <= TOGETHER_MS) {
				together.add(MOVES.pollFirst());
			}
			together.sort(Comparator.comparing((Move move) -> move.delta() < 0).thenComparing(move -> -Compactor.tier(move.key())));
			for (Move move : together) {
				if (move.delta() > 0) {
					// An item without an ID of its own (a rune) is priced by its name.
					book.gain(move.key(), move.key().equals(ItemNames.key(move.name())) ? "" : move.key(), move.name(), move.delta(), false, now);
				} else {
					book.loss(move.key(), move.name(), -move.delta(), now);
				}
			}
		}
	}

	private static void checkPurses(ProfitBook book, long now) {
		boolean blocked = menu != null || now < purseHoldUntil;
		long coins = PURSE.look(AreaDetector.purse(), blocked, now);
		if (coins > 0L) {
			book.coins(coins, now);
		}
		book.data.skip("Coins", PURSE.takeSkipped(), "jump", now);
		long motes = MOTES.look(AreaDetector.motes(), blocked, now);
		if (motes > 0L) {
			book.motes(motes, now);
		}
		book.data.skip("Motes", MOTES.takeSkipped(), "jump", now);
	}

	private static void forgetHands() {
		DIFF.reset();
		MOVES.clear();
		PURSE.reset();
		MOTES.reset();
		menu = null;
		menuCounts = null;
		storageCounts = null;
		beforeOwn = null;
		lastCounts = Map.of();
		clickedChest = null;
		clickedIn = null;
	}

	/**
	 * The SkyBlock ID Hypixel puts on an item ("ENCHANTED_COAL"), or an empty string. Some kinds of item share one ID;
	 * those get what they are sold by: a book with one enchantment its Bazaar ID, a pet its kind and rarity.
	 */
	static String skyblockId(ItemStack stack) {
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		String id = custom == null || custom.isEmpty() ? "" : marketId(ItemData.read(custom));
		// Every rune has the same ID; the sacks and the prices know them by their names.
		return id.equals("RUNE") || id.equals("UNIQUE_RUNE") ? ItemNames.key(stack.getHoverName().getString()) : id;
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

	/** The ID to ask the price of a named item by, or an empty string if only its name is known. */
	private static String idFor(String name) {
		String book = ItemPrices.bookId(name);
		if (book != null) {
			return book;
		}
		SkyblockItem item = SkyblockItemIndex.find(name);
		return item == null || item.id() == null || item.id().equals("ENCHANTED_BOOK") ? "" : item.id();
	}

	// ----- Chat, commands and menus -----

	/** Called for every line over the hotbar: skill experience says what you do. */
	public static void onActionBar(Component message) {
		if (book == null || !active()) {
			return;
		}
		String skill = skillOf(plain(message.getString()));
		if (skill != null) {
			book.skill(skill, System.currentTimeMillis());
		}
	}

	/** The skill of a line like "+12.5 Mining (1,234/5,000)", or null. */
	static String skillOf(String line) {
		Matcher matcher = SKILL.matcher(line);
		return matcher.find() ? matcher.group(1) : null;
	}

	/** Called for every command you send: items you take out of your sacks or the stash are no profit. */
	public static void onCommand(String command) {
		if (book != null && TAKING_COMMANDS.contains(command.trim().split(" ")[0].toLowerCase(Locale.ROOT))) {
			holdForeign("sacks", System.currentTimeMillis());
		}
	}

	/** Called for every chat line from the server. */
	public static void onChat(Component message) {
		if (!active()) {
			return;
		}
		ProfitBook book = book();
		long now = System.currentTimeMillis();
		String text = plain(message.getString()).trim();
		if (OUT_OF_SACKS.matcher(text).matches() || OUT_OF_STASH.matcher(text).matches()) {
			holdForeign("sacks", now);
			Foreign.Told stash = Foreign.read(text);
			if (stash != null) {
				// What the inventory has no room for, or what sacks take, goes there.
				book.foreign.told(keyFor(stash.name()), stash.count(), stash.why(), now);
			}
			return;
		}
		if (CRYSTAL.matcher(text).matches()) {
			book.crystal(now);
		} else if (text.startsWith("SLAYER QUEST STARTED!")) {
			book.questBegun(now);
		} else if (text.startsWith("NICE! SLAYER BOSS SLAIN!")) {
			book.questDone(true, now);
		} else if (text.startsWith("SLAYER QUEST COMPLETE!")) {
			book.questDone(false, now);
		} else if (text.startsWith("You have successfully transferred your items from this stash to your sacks")) {
			book.foreign.stashToSacks(now);
		} else if (clickedChest != null && now - clickedAt < 5_000L && isRefusal(text)) {
			clickedChest = null;
		}
		Foreign.Told told = Foreign.read(text);
		if (told != null) {
			book.foreign.told(keyFor(told.name()), told.count(), told.why(), now);
		} else if (PAID.matcher(text).matches()) {
			// From an auction or a trade: it comes now, if it is not there yet.
			hold(2_000L, now);
			purseHoldUntil = Math.max(purseHoldUntil, now + 3_000L);
		}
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
		Set<SackMessage.Change> changes = new LinkedHashSet<>();
		tooltips.forEach(tooltip -> changes.addAll(SackMessage.parseTooltip(tooltip)));
		book.sacks(changes.stream().map(change -> new ProfitBook.SackChange(keyFor(change.name()), idFor(change.name()), change.name(), change.count())).toList(), now);
	}

	/** A text as it stands there, only without colour codes. */
	private static String plain(String text) {
		String plain = net.minecraft.ChatFormatting.stripFormatting(text);
		return plain == null ? "" : plain.trim();
	}

	/** Whether a line says that a chest could not be opened. */
	static boolean isRefusal(String line) {
		String lower = line.toLowerCase(Locale.ROOT);
		return lower.contains("don't have enough") || lower.contains("not enough coins") || lower.contains("cannot afford") || lower.contains("can't afford")
				|| lower.contains("already opened") || lower.contains("already claimed") || lower.contains("don't have the");
	}

	/** Notes what a click in a menu brings without a find: a buy order that is claimed, a Supercraft. */
	private static void noteClick(AbstractContainerScreen<?> screen, Slot slot, String title) {
		if (!active() || slot.container instanceof Inventory || screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) {
			return;
		}
		long now = System.currentTimeMillis();
		ProfitBook book = book();
		menuClickAt = now;
		book.menuClicked(now);
		if (!slot.hasItem()) {
			return;
		}
		String name = plain(slot.getItem().getHoverName().getString());
		if (title.contains("Bazaar Orders")) {
			Foreign.Told claimed = Foreign.order(name, lore(slot.getItem()));
			if (claimed != null) {
				book.foreign.clicked(keyFor(claimed.name()), claimed.count(), claimed.why(), now);
			}
		} else if (name.toLowerCase(Locale.ROOT).contains("supercraft")) {
			Set<String> results = new LinkedHashSet<>();
			if (title.endsWith(" Recipe")) {
				results.add(keyFor(title.substring(0, title.length() - " Recipe".length())));
			}
			// Where a recipe page shows what comes out.
			List<Slot> slots = screen.getMenu().slots;
			if (slots.size() > 25 && !(slots.get(25).container instanceof Inventory)) {
				results.add(skyblockId(slots.get(25).getItem()));
			}
			results.remove("");
			results.forEach(key -> book.foreign.open(key, Foreign.CRAFTED, now));
		}
	}

	/** Called for every click in a menu that is sent to the server: opening a reward chest, claiming, crafting. */
	public static void onMenuClick(AbstractContainerScreen<?> screen, Slot slot) {
		String title = plain(screen.getTitle().getString());
		noteClick(screen, slot, title);
		if (!RewardChest.isTitle(title) || !active() || !slot.hasItem() || slot.container instanceof Inventory
				|| !RewardChest.isButton(slot.getItem().getHoverName().getString())) {
			return;
		}
		List<RewardChest.Loot> loot = new ArrayList<>();
		for (Slot each : screen.getMenu().slots) {
			if (each == slot || each.container instanceof Inventory || !each.hasItem()) {
				continue;
			}
			ItemStack stack = each.getItem();
			String name = plain(stack.getHoverName().getString());
			String id = skyblockId(stack);
			// The glass around it and the buttons have no ID; essence may have none either.
			if (!name.isEmpty() && (!id.isEmpty() || name.contains("Essence"))) {
				String book = id.equals("ENCHANTED_BOOK") ? bookIn(stack) : null;
				loot.add(RewardChest.loot(book != null ? book : id, name, stack.getCount()));
			}
		}
		clickedChest = RewardChest.of(title, loot, lore(slot.getItem()));
		clickedIn = screen;
		clickedPurse = AreaDetector.purse();
		clickedAt = System.currentTimeMillis();
		chestClosedAt = 0L;
	}

	/** The Bazaar ID of the book a menu shows without its data, from the line that names the enchantment. */
	private static String bookIn(ItemStack stack) {
		for (String line : lore(stack)) {
			String id = ItemPrices.bookId(line.trim());
			if (id != null) {
				return id;
			}
		}
		return null;
	}

	private static List<String> lore(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		return lore == null ? List.of() : lore.lines().stream().map(line -> plain(line.getString())).toList();
	}

	/**
	 * A Crystal Nucleus run ended with this loot bundle: one run more for the Nucleus tracker, and your own.
	 *
	 * @return the run, or null if the trackers are off
	 */
	public static Run onNucleusRun(List<NucleusReward> rewards) {
		if (!active() || rewards.isEmpty()) {
			return null;
		}
		long now = System.currentTimeMillis();
		ProfitBook book = book();
		List<RewardChest.Loot> loot = new ArrayList<>();
		int books = 0;
		for (NucleusReward reward : rewards) {
			if (keyFor(reward.name()).equals("ENCHANTED_BOOK")) {
				// The line does not say which book it is: it counts when it is picked up.
				books += reward.count();
			} else {
				loot.add(new RewardChest.Loot("", reward.name(), reward.count()));
			}
		}
		ProfitSession run = book.nucleusRun(loot, books, KEYS, name -> !ItemPrices.neverSold(name), now);
		save();
		if (run == null) {
			return new Run(0, Map.of(), null);
		}
		ProfitSession row = book.runsInARow(now);
		return new Run(row.runs, run.costs, row);
	}

	// ----- Your own tracker -----

	private static ProfitData data() {
		return book().data;
	}

	public static ProfitSession custom() {
		return data().custom;
	}

	public static boolean customRunning() {
		return data().custom != null && data().customRunning;
	}

	/** Starts your own tracker, or lets a paused one go on. */
	public static void start(String name) {
		ProfitData data = data();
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
		ProfitData data = data();
		if (data.custom == null) {
			return;
		}
		ProfitSession session = data.custom;
		session.endedAt = System.currentTimeMillis();
		ProfitValues.freeze(session, RngConfig.get().profitInstaSell);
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
		ProfitData data = data();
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
		ProfitData data = data();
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

	// ----- Every tracker -----

	public static boolean enabled(TrackerId tracker) {
		List<String> off = RngConfig.get().profitAreasOff;
		return off == null || !off.contains(tracker.key()) && !off.contains(tracker.activity().name());
	}

	public static void setEnabled(TrackerId tracker, boolean enabled) {
		List<String> off = RngConfig.get().profitAreasOff;
		off.remove(tracker.key());
		if (!enabled) {
			off.add(tracker.key());
		}
	}

	/** Every tracker that counted something, the last used first, with all it counted. */
	public static Map<TrackerId, ProfitSession> totals() {
		return book().totals();
	}

	/** Everything a tracker counted. */
	public static ProfitSession total(TrackerId tracker) {
		return book().total(tracker);
	}

	/** A tracker's latest sessions, the newest first, with those that still run; for the Nucleus its runs. */
	public static List<ProfitSession> sessions(TrackerId tracker) {
		List<ProfitSession> sessions = new ArrayList<>();
		for (ProfitSession session : book().unbooked()) {
			if (session.tracker.equals(tracker.key()) && !session.isEmpty()) {
				sessions.add(session);
			}
		}
		sessions.sort((a, b) -> Long.compare(b.startedAt, a.startedAt));
		ProfitData.Record record = data().trackers.get(tracker.key());
		if (record != null) {
			sessions.addAll(record.history);
		}
		return sessions;
	}

	/** Whether a tracker counts right now. */
	public static boolean isActive(TrackerId tracker) {
		return tracker.equals(book().detector.current(ActivityDetector.IDLE_MS, System.currentTimeMillis()));
	}

	/** Ends a tracker's running sessions now. */
	public static void endSession(TrackerId tracker) {
		ProfitBook book = book();
		for (ProfitSession session : new ArrayList<>(book.data.open.values())) {
			if (session.tracker.equals(tracker.key())) {
				book.end(session);
			}
		}
		book.settle(System.currentTimeMillis());
		save();
	}

	/** Forgets everything a tracker counted, in the statistics too. */
	public static void reset(TrackerId tracker) {
		data().forget(tracker.key());
		journal.reset(tracker.key(), System.currentTimeMillis());
		save();
	}

	/** Takes one session out, everywhere. */
	public static void delete(ProfitSession session) {
		ProfitData data = data();
		if (data.unbook(session)) {
			journal.deleted(session, System.currentTimeMillis());
		} else {
			data.open.values().remove(session);
			data.settling.remove(session);
		}
		save();
	}

	// ----- Statistics -----

	private static ProfitStats.Result stats;
	private static long statsAt;

	/** The statistics of a period, worked out anew at most once a second. */
	public static ProfitStats.Result stats(ProfitStats.Period period) {
		long now = System.currentTimeMillis();
		if (stats == null || stats.period() != period || now - statsAt > 1_000L) {
			ProfitBook book = book();
			stats = ProfitStats.of(book.data, book.unbooked().stream().map(book::priced).toList(), period, LocalDate.now());
			statsAt = now;
		}
		return stats;
	}

	/** What was not counted lately, the newest first: when, what, how much and why ("sacks", "jump"). */
	public record Left(long at, String what, long amount, String why) {
	}

	public static List<Left> leftOut() {
		return data().skipped.stream().map(entry -> new Left(entry.at, entry.what, entry.amount, entry.why)).toList();
	}

	// ----- On the screen -----

	private static Shown lastShown;
	private static long shownAt;

	/**
	 * The tracker the HUD shows: your own while it exists, else that of what you do right now. Null for none. Worked out
	 * four times a second.
	 */
	public static Shown shown() {
		if (!active()) {
			return null;
		}
		long now = System.currentTimeMillis();
		if (now - shownAt > 250L) {
			shownAt = now;
			lastShown = findShown(now);
		}
		return lastShown;
	}

	private static Shown findShown(long now) {
		ProfitBook book = book();
		ProfitData data = book.data;
		if (data.custom != null) {
			return new Shown(data.custom.name, null, data.custom, data.customRunning, true, "");
		}
		RngConfig config = RngConfig.get();
		TrackerId tracker = book.shown(config.profitHideAfter * 1000L, now);
		if (tracker == null && !config.profitOnlyActive) {
			tracker = book.lastHere();
		}
		if (tracker == null) {
			return null;
		}
		ProfitSession session = book.showing(tracker, now);
		if (session == null) {
			return null;
		}
		boolean nucleus = tracker.equals(TrackerId.NUCLEUS);
		boolean running = nucleus ? data.run != null && now - data.run.lastActionAt < 5_000L : book.detector.recent(tracker, 10_000L, now);
		String extra = "";
		if (nucleus && data.run != null) {
			extra = Component.translatable("rngdropfx.profit.run_now", session.runs + 1, data.crystals, ProfitTable.duration(data.run.activeMs)).getString();
			long costs = ProfitValues.cost(data.run.costs);
			if (costs > 0L) {
				extra += "  ·  " + Component.translatable("rngdropfx.profit.costs_total", ProfitTable.coins(-costs)).getString();
			}
		}
		return new Shown("", tracker, session, running, false, extra);
	}

	// ----- For the report and the tests -----

	/** What the trackers think you do, for the check report. */
	public static List<String> report() {
		ProfitBook book = book();
		long now = System.currentTimeMillis();
		TrackerId current = book.detector.current(ActivityDetector.IDLE_MS, now);
		return List.of("Place: " + book.place(), "Doing: " + (current == null ? "nothing" : current.key()), "Purse: " + AreaDetector.purse() + ", Motes: "
				+ AreaDetector.motes(), "Slayer: " + AreaDetector.slayer() + " tier " + AreaDetector.slayerTier(), "Running sessions: " + book.data.open.keySet(),
				"Nucleus run: " + (book.data.run == null ? "none" : book.data.crystals + " crystals, " + book.data.run.costs.keySet()),
				"Left out: " + leftOut().stream().limit(8).map(left -> left.amount() + " " + left.what() + " (" + left.why() + ")").toList());
	}

	/** For the tests: sets where you are without the tab list; null goes back to it. */
	public static void setAreaForTest(ProfitArea here) {
		testPlace = here;
		book().at(here, null, System.currentTimeMillis());
		shownAt = 0L;
	}

	/** For the tests: you work on {@code count} blocks of this kind. */
	public static void digForTest(String block, int count) {
		long now = System.currentTimeMillis();
		for (int i = 0; i < count; i++) {
			book().dig(block, i, now);
		}
		shownAt = 0L;
	}

	/** For the tests: books a made-up past, {@code daysAgo} days back. */
	public static void bookForTest(ProfitSession session) {
		data().book(session);
		stats = null;
	}

	/** Forgets what is in the hands and purses, e.g. after leaving the server. */
	public static void resetSeen() {
		forgetHands();
		level = null;
		if (book != null) {
			book.worldChanged();
		}
	}
}
