package dev.rngdropfx.detect;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/**
 * The second way to notice a pet drop: a new level 1 pet in the inventory, should its line in the chat be missing or read
 * differently. Only where mobs drop pets, so not in the Hub, where Kat hands pets back; what comes out of a menu is no drop.
 */
public final class PetWatch {
	public static final PetWatch INSTANCE = new PetWatch();

	private static final int LOOK_EVERY = 5;
	/** The server moves the items a moment after a menu is closed. */
	private static final long MENU_HOLD_MILLIS = 1_500L;
	/** So long after a change of server the inventory may still be on its way. */
	private static final long ARRIVAL_MILLIS = 8_000L;
	/** The chat gets so long to tell the drop first: its line knows more. */
	private static final long CHAT_FIRST_MILLIS = 1_500L;
	private static final int REMEMBERED = 6;
	private static final Pattern FRESH = Pattern.compile("^\\[Lvl 1] (?<pet>.+)$");

	private final NewItems items = new NewItems();
	private final List<Pending> pending = new ArrayList<>();
	private final Deque<String> notes = new ArrayDeque<>();
	private ClientLevel level;
	private int lookIn;
	private long holdUntil;

	private record Pet(String name, int color) {
	}

	private record Pending(Pet pet, long due) {
	}

	private PetWatch() {
	}

	/** Once a tick. Returns the pets that came in a moment ago, usually none. */
	public List<DropEvent> tick(Minecraft minecraft, long now) {
		if (minecraft.player == null || minecraft.level == null) {
			return List.of();
		}
		if (minecraft.level != level) {
			level = minecraft.level;
			holdUntil = now + ARRIVAL_MILLIS;
		}
		if (minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen && !(screen instanceof InventoryScreen)) {
			holdUntil = Math.max(holdUntil, now + MENU_HOLD_MILLIS);
		}
		if (--lookIn > 0) {
			return List.of();
		}
		lookIn = LOOK_EVERY;
		Map<String, Pet> found = read(minecraft);
		Map<String, Integer> counts = new HashMap<>();
		found.keySet().forEach(key -> counts.put(key, 1));
		if (now < holdUntil || AreaDetector.area() == null && AreaDetector.slayer() == null) {
			items.accept(counts);
		} else {
			for (String key : items.look(counts)) {
				pending.add(new Pending(found.get(key), now + CHAT_FIRST_MILLIS));
			}
		}
		if (pending.isEmpty()) {
			return List.of();
		}
		List<DropEvent> events = new ArrayList<>();
		for (Iterator<Pending> all = pending.iterator(); all.hasNext(); ) {
			Pending one = all.next();
			if (now >= one.due()) {
				all.remove();
				note(one.pet().name());
				events.add(DropDetector.petInInventory(one.pet().name(), one.pet().color()));
			}
		}
		return events;
	}

	private static Map<String, Pet> read(Minecraft minecraft) {
		Map<String, Pet> found = new HashMap<>();
		Inventory inventory = minecraft.player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			add(found, inventory.getItem(slot));
		}
		add(found, minecraft.player.containerMenu.getCarried());
		return found;
	}

	private static void add(Map<String, Pet> found, ItemStack stack) {
		// Every pet is a head; nothing else is read any further.
		if (!stack.is(Items.PLAYER_HEAD)) {
			return;
		}
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		if (custom == null || custom.isEmpty()) {
			return;
		}
		StyledText styled = StyledText.of(stack.getHoverName());
		Matcher fresh = FRESH.matcher(styled.text().strip());
		if (!fresh.matches()) {
			return;
		}
		CompoundTag tag = custom.copyTag();
		String own = tag.getStringOr("uuid", "");
		if (!tag.getStringOr("id", "").equals("PET") || own.isEmpty()) {
			return;
		}
		String name = fresh.group("pet").strip();
		found.put(own, new Pet(name, styled.colorAt(styled.text().indexOf(name))));
	}

	private synchronized void note(String pet) {
		notes.addLast("new in the inventory: " + pet);
		while (notes.size() > REMEMBERED) {
			notes.removeFirst();
		}
	}

	/** For the player's report. */
	public synchronized List<String> report() {
		return List.copyOf(notes);
	}

	public synchronized void reset() {
		pending.clear();
		level = null;
	}
}
