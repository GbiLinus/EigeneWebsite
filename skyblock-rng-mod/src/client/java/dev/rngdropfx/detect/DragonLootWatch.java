package dev.rngdropfx.detect;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Finds the loot of an Ender Dragon as it is picked up. Since 20 April 2022 no chat line tells what you got from a dragon,
 * so the chat only says that there is a fight and when it is over ({@link SummoningEyes}); the drop itself is the dragon
 * item that is new in your inventory after that. What comes out of a chest, the auction house or any other menu is not.
 */
public final class DragonLootWatch {
	public static final DragonLootWatch INSTANCE = new DragonLootWatch();

	/** Ticks between two looks. */
	private static final int LOOK_EVERY = 3;
	/** The server moves the items a moment after a menu is closed. */
	private static final long MENU_HOLD_MILLIS = 1_500L;
	private static final int REMEMBERED = 12;
	private static final Pattern LEVEL = Pattern.compile("^\\[Lvl \\d+\\] ");

	private final NewItems items = new NewItems();
	private final Deque<String> notes = new ArrayDeque<>();
	private long fight = Long.MIN_VALUE;
	private ClientLevel level;
	private int lookIn;
	private long holdUntil;

	private DragonLootWatch() {
	}

	/** Loot in the inventory: one key per item with an id of its own, one per kind for the others. */
	private record Found(String name, int color, int count) {
	}

	/** Once a tick. Returns what was picked up since the last look, usually nothing. */
	public List<DropEvent> tick(Minecraft minecraft, long now) {
		if (minecraft.player == null || minecraft.level == null) {
			return List.of();
		}
		long current = SummoningEyes.INSTANCE.fight(now);
		if (current == Long.MIN_VALUE) {
			fight = current;
			level = null;
			return List.of();
		}
		if (fight == Long.MIN_VALUE) {
			// The altar is full, or the dragon is down and the start was missed.
			fight = current;
			level = minecraft.level;
			items.start(counts(read(minecraft)));
			return List.of();
		}
		if (minecraft.level != level || --lookIn > 0) {
			return List.of();
		}
		lookIn = LOOK_EVERY;
		boolean menu = minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen && !(screen instanceof InventoryScreen);
		if (menu) {
			holdUntil = now + MENU_HOLD_MILLIS;
		}
		Map<String, Found> found = read(minecraft);
		if (now < holdUntil) {
			items.accept(counts(found));
			return List.of();
		}
		List<DropEvent> events = new ArrayList<>();
		for (String key : items.look(counts(found))) {
			Found item = found.get(key);
			events.add(DragonPickup.event(item.name(), item.color(), "You obtained " + item.name()));
			note("picked up: " + item.name());
		}
		return events;
	}

	private static Map<String, Integer> counts(Map<String, Found> found) {
		Map<String, Integer> counts = new HashMap<>();
		found.forEach((key, item) -> counts.put(key, item.count()));
		return counts;
	}

	private static Map<String, Found> read(Minecraft minecraft) {
		Map<String, Found> found = new HashMap<>();
		Inventory inventory = minecraft.player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			add(found, inventory.getItem(slot));
		}
		add(found, minecraft.player.containerMenu.getCarried());
		return found;
	}

	private static void add(Map<String, Found> found, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		if (custom == null || custom.isEmpty()) {
			return;
		}
		StyledText styled = StyledText.of(stack.getHoverName());
		String name = styled.text();
		CompoundTag tag = null;
		if (name.equals("Enchanted Book")) {
			tag = custom.copyTag();
			if (tag.getCompoundOrEmpty("enchantments").getIntOr("power", 0) < 7) {
				return;
			}
			name = DragonLoot.Kind.POWER_VII.sampleName();
		}
		var level = LEVEL.matcher(name);
		int start = level.find() ? level.end() : 0;
		name = name.substring(start);
		int color = tag != null ? DragonLoot.Kind.POWER_VII.color() : styled.colorAt(start);
		if (DragonLoot.classify(name, color) == null) {
			return;
		}
		tag = tag != null ? tag : custom.copyTag();
		String own = tag.getStringOr("uuid", "");
		found.merge(own.isEmpty() ? name : own, new Found(name, color, stack.getCount()),
				(one, other) -> new Found(one.name(), one.color(), one.count() + other.count()));
	}

	/** Remembers a chat line for the player's report if it belongs to a fight; names of players are left out right away. */
	public void heard(String line, String playerName) {
		String nameless = SummoningEyes.nameless(line, playerName);
		if (nameless != null) {
			note(nameless);
		}
	}

	private synchronized void note(String line) {
		notes.addLast(line);
		while (notes.size() > REMEMBERED) {
			notes.removeFirst();
		}
	}

	public synchronized List<String> report(long now) {
		List<String> lines = new ArrayList<>(notes);
		lines.add("Eyes of your own: " + SummoningEyes.INSTANCE.eyes(now) + ", on the altar: " + SummoningEyes.INSTANCE.altarEyes()
				+ ", looking for loot: " + (fight != Long.MIN_VALUE));
		return lines;
	}

	public synchronized void reset() {
		notes.clear();
		fight = Long.MIN_VALUE;
		level = null;
	}
}
