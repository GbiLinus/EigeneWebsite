package dev.rngdropfx.loot;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.AreaDetector;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropDetector;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.StyledText;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.items.ItemData;
import dev.rngdropfx.tools.Enchants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/**
 * Reads the loot that lies on the ground, so that its animation starts before you pick it up, and wraps it in a white
 * box until then ({@link LootBoxRenderer}). The mod picks nothing up and shows no box where you would not see the item.
 *
 * <p>After an Ender Dragon everything new is wrapped for a moment, as the name of a piece may come later than the piece
 * itself. Everywhere else only a drop the mod knows from this area is. What a player threw away is never loot.
 */
public final class LootBoxes {
	public static final LootBoxes INSTANCE = new LootBoxes();

	/** What an entity looks like instead: a box, or nothing at all for the name above it. */
	public record Look(boolean box, float opening, float ageSeconds, float seed, float height) {
	}

	/** So long after "DRAGON DOWN!" everything new is wrapped until it is known. */
	private static final long EVERYTHING_MILLIS = 25_000L;
	private static final double FARTHEST = 32.0;
	/** Away from a dragon only what appears near you: farther off, things come into view that have lain there for long, */
	private static final double FARTHEST_ELSEWHERE = 18.0;
	/** just as they do right after you teleported. */
	private static final long SETTLES_MILLIS = 1_000L;
	private static final double JUMP = 6.0;
	/** Ticks an entity gets until what it carries has arrived. */
	private static final int PATIENCE = 40;
	private static final int LOOK_AT_INVENTORY_EVERY = 10;
	private static final int REMEMBERED = 24;
	private static final int FIRST_SAMPLE_ID = -7_402_000;
	private static final long SAMPLE_MILLIS = 12_000L;
	private static final Pattern LEVEL = Pattern.compile("^\\[Lvl (\\d+)] ");
	/** "x3" or "3x" beside the name on a tag. */
	private static final Pattern COUNT = Pattern.compile("^\\d+x\\s+|\\s+x?\\d+x?$");

	private final GroundLoot loot = new GroundLoot();
	/** Entities that came in and are not decided yet, with the ticks they still have. */
	private final Map<Integer, Integer> fresh = new HashMap<>();
	/** Name tags of wrapped items. */
	private final Set<Integer> hidden = new HashSet<>();
	/** The numbers of the items you had, and the names of those you carry or carried a moment ago. */
	private final Set<String> owned = new HashSet<>();
	private Set<String> names = Set.of();
	private Set<String> namesBefore = Set.of();
	private final Deque<String> notes = new ArrayDeque<>();
	private final List<Integer> samples = new ArrayList<>();
	private long samplesGone;
	private int nextSample = FIRST_SAMPLE_ID;
	private ClientLevel level;
	private int inventoryIn;
	private long jumped;
	private double lastX;
	private double lastZ;
	private boolean chimed;

	private LootBoxes() {
	}

	/** An entity came into view. */
	public void loaded(Entity entity) {
		if (entity instanceof ItemEntity || entity instanceof ArmorStand) {
			fresh.put(entity.getId(), PATIENCE);
		}
	}

	/** Once a tick. Returns the drops to celebrate, usually none. */
	public List<GroundLoot.Drop> tick(Minecraft minecraft, long now) {
		if (minecraft.level == null || minecraft.player == null) {
			return List.of();
		}
		if (minecraft.level != level) {
			// What came in with the world came in before this look at it.
			Map<Integer, Integer> kept = new HashMap<>(fresh);
			clear();
			fresh.putAll(kept);
			level = minecraft.level;
			jumped = now + 2_000L;
		}
		double dx = minecraft.player.getX() - lastX;
		double dz = minecraft.player.getZ() - lastZ;
		if (dx * dx + dz * dz > JUMP * JUMP) {
			jumped = Math.max(jumped, now);
		}
		lastX = minecraft.player.getX();
		lastZ = minecraft.player.getZ();
		if (--inventoryIn <= 0) {
			inventoryIn = LOOK_AT_INVENTORY_EVERY;
			rememberInventory(minecraft);
		}
		for (Iterator<Map.Entry<Integer, Integer>> all = fresh.entrySet().iterator(); all.hasNext(); ) {
			Map.Entry<Integer, Integer> one = all.next();
			Entity entity = level.getEntity(one.getKey());
			if (entity == null || decide(entity, now) || one.setValue(one.getValue() - 1) <= 1) {
				all.remove();
			}
		}
		if (loot.isEmpty()) {
			hidden.clear();
			chimed = false;
			removeSamples(now);
			return List.of();
		}
		readTags();
		if (!chimed) {
			chimed = true;
			sound(minecraft, true);
		}
		List<GroundLoot.Drop> drops = loot.look(now, AnimationManager.INSTANCE.isPlaying());
		List<Integer> opening = loot.openedAt(now);
		if (!opening.isEmpty()) {
			chimed = false;
			sound(minecraft, false);
			for (int id : opening) {
				sparkle(level.getEntity(id));
			}
			if (samplesGone == Long.MAX_VALUE) {
				samplesGone = now + SAMPLE_MILLIS;
			}
		}
		return drops;
	}

	/** How to draw this entity; null for as it is. Called for every entity in every frame. */
	public Look look(Entity entity, float partialTick) {
		if (!(entity instanceof ItemEntity) && !(entity instanceof ArmorStand)) {
			return null;
		}
		long now = System.currentTimeMillis();
		if (!fresh.isEmpty() && fresh.containsKey(entity.getId()) && entity.level() == level && decide(entity, now)) {
			// Before its first frame: the item itself is never seen.
			fresh.remove(entity.getId());
		}
		if (loot.isBoxed(entity.getId())) {
			return new Look(true, loot.opening(entity.getId(), now), loot.age(entity.getId(), now) / 1000.0F, (entity.getId() * 0.618F) % 1.0F,
					height(entity));
		}
		return hidden.contains(entity.getId()) ? new Look(false, 0.0F, 0.0F, 0.0F, 0.0F) : null;
	}

	/** Where the middle of what it carries is, above its feet. */
	private static float height(Entity entity) {
		if (!(entity instanceof ArmorStand stand)) {
			return 0.38F;
		}
		boolean head = !stand.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
		return (head ? 1.7F : 0.9F) * (stand.isSmall() ? 0.5F : 1.0F);
	}

	// ----- Deciding -----

	/** @return true if there is nothing more to find out about it */
	private boolean decide(Entity entity, long now) {
		RngConfig config = RngConfig.get();
		boolean sample = samples.contains(entity.getId());
		LootBoxMode mode = config.lootBoxesValue();
		if (!sample && (mode == LootBoxMode.OFF || !config.enabled || config.onlyOnHypixel && !DropPipeline.isOnHypixel())) {
			return true;
		}
		// The rule of your own eyes: without one there is no animation, and nothing to wrap.
		boolean fight = SummoningEyes.INSTANCE.fight(now) != Long.MIN_VALUE && (!config.dragonNeedsEye || SummoningEyes.INSTANCE.eyes(now) > 0);
		long down = SummoningEyes.INSTANCE.down(now);
		boolean everything = sample || fight && down != Long.MIN_VALUE && now - down < EVERYTHING_MILLIS;
		ItemStack stack = carried(entity);
		if (stack.isEmpty()) {
			if (fight && entity.getCustomName() != null && !loot.isEmpty()) {
				// A tag of its own above the item.
				readTag(entity);
			}
			return false;
		}
		if (entity instanceof ArmorStand && !fight || stack.is(Items.BONE)) {
			// Elsewhere things on armour stands are decoration; bones fly around whoever wears a skeleton's hat.
			return true;
		}
		double distance = Math.sqrt(Minecraft.getInstance().player.distanceToSqr(entity));
		if (distance > FARTHEST) {
			return true;
		}
		Item item = Item.of(stack);
		DropEvent drop = null;
		if (fight || sample) {
			drop = dragonDrop(item.name(), item.color());
		}
		if (entity instanceof ArmorStand && (stack.is(Items.PLAYER_HEAD) || entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001)) {
			// Pets and thrown weapons are armour stands too.
			everything = false;
		}
		if (drop == null && !sample && mode == LootBoxMode.ALL && distance <= FARTHEST_ELSEWHERE && now - jumped > SETTLES_MILLIS) {
			drop = areaDrop(item);
		}
		if (drop != null && !DropDetector.accepts(drop)) {
			drop = null;
			everything &= sample;
		}
		boolean had = !item.own().isEmpty() && owned.contains(item.own());
		GroundLoot.Thing thing = new GroundLoot.Thing(entity.getId(), item.own().isEmpty() ? item.name() : item.own(), !item.own().isEmpty(), drop,
				entity.getX(), entity.getY(), entity.getZ(), !sample && thrown(entity, item), had, sample);
		GroundLoot.Verdict verdict = loot.appeared(thing, now, everything);
		if (verdict != GroundLoot.Verdict.NO_DROP || fight) {
			note(verdict.name().toLowerCase(Locale.ROOT) + ": " + item.name() + ", " + (entity instanceof ArmorStand ? "armor stand" : "item")
					+ (entity.isPassenger() ? " riding " + entity.getVehicle().getType().toShortString() : "") + (item.data() ? "" : ", no item data")
					+ (entity.getCustomName() != null ? ", own tag" : "") + String.format(Locale.ROOT, ", %.0f blocks away",
							distance));
		}
		return true;
	}

	/** What an item on the ground says about itself. */
	private record Item(String name, int color, String own, String id, boolean freshPet, boolean data) {
		static Item of(ItemStack stack) {
			StyledText styled = StyledText.of(stack.getHoverName());
			CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
			CompoundTag tag = custom == null || custom.isEmpty() ? null : ItemData.read(custom);
			String text = styled.text();
			int start = text.length() - text.stripLeading().length();
			int color = styled.colorAt(start);
			String name = text.strip();
			Matcher pet = LEVEL.matcher(name);
			boolean freshPet = false;
			if (pet.find()) {
				freshPet = pet.group(1).equals("1");
				color = styled.colorAt(start + pet.end());
				name = name.substring(pet.end()).strip();
			}
			if (tag == null) {
				return new Item(name, color, "", "", freshPet, false);
			}
			if (name.equals("Enchanted Book")) {
				CompoundTag enchants = tag.getCompoundOrEmpty("enchantments");
				if (enchants.size() == 1) {
					String id = enchants.keySet().iterator().next();
					name = bookName(id, enchants.getIntOr(id, 1));
					color = id.equals("power") ? DragonLoot.Kind.POWER_VII.color() : color;
				}
			}
			return new Item(name, color, tag.getStringOr("uuid", ""), tag.getStringOr("id", ""), freshPet, true);
		}
	}

	/** "Enchanted Book (Power VII)", as the drop list writes it. */
	static String bookName(String id, int level) {
		StringBuilder name = new StringBuilder("Enchanted Book (");
		for (String word : id.toLowerCase(Locale.ROOT).replaceFirst("^ultimate_", "").split("_")) {
			if (!word.isEmpty()) {
				name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(' ');
			}
		}
		return name.append(Enchants.roman(level)).append(')').toString();
	}

	private static DropEvent dragonDrop(String name, int color) {
		return DropDetector.dragonOnGround(name, color);
	}

	private static DropEvent areaDrop(Item item) {
		DropCategory area = AreaDetector.area();
		// Loot of a dungeon and of the Garden never lies on the ground; what does was thrown there or is a crop.
		if (!item.data() || area == null || area == DropCategory.DUNGEONS || area == DropCategory.GARDEN) {
			return null;
		}
		return DropDetector.onGround(item.name(), item.color(), item.id().equals("PET"), item.freshPet(), area, AreaDetector.slayer());
	}

	/** An item leaves a player's hand at the height of the eyes and flies away; you may have run on in the meantime. */
	private boolean thrown(Entity entity, Item item) {
		if (!(entity instanceof ItemEntity) || entity.isPassenger() || entity.getDeltaMovement().horizontalDistanceSqr() < 0.004) {
			return false;
		}
		Player you = Minecraft.getInstance().player;
		for (Player player : level.players()) {
			double x = entity.getX() - player.getX();
			double z = entity.getZ() - player.getZ();
			double up = entity.getY() - player.getY();
			boolean near = x * x + z * z < 0.8 * 0.8 && up > 0.7 && up < 1.8;
			if (near || player == you && (names.contains(item.name()) || namesBefore.contains(item.name())) && x * x + z * z < 9.0 && Math.abs(up) < 3.0) {
				return true;
			}
		}
		return false;
	}

	private static ItemStack carried(Entity entity) {
		if (entity instanceof ItemEntity item) {
			return item.getItem();
		}
		if (entity instanceof ArmorStand stand) {
			ItemStack head = stand.getItemBySlot(EquipmentSlot.HEAD);
			return head.isEmpty() ? stand.getItemBySlot(EquipmentSlot.MAINHAND) : head;
		}
		return ItemStack.EMPTY;
	}

	/** Names and numbers of what you carry: thrown away, it is no loot. */
	private void rememberInventory(Minecraft minecraft) {
		namesBefore = names;
		names = new HashSet<>();
		Inventory inventory = minecraft.player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			CustomData custom = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
			if (custom == null || custom.isEmpty()) {
				continue;
			}
			String own = ItemData.read(custom).getStringOr("uuid", "");
			if (own.isEmpty()) {
				names.add(StyledText.of(stack.getHoverName()).text().strip());
			} else {
				owned.add(own);
			}
		}
	}

	// ----- Name tags -----

	/** Hides the tags of the wrapped items, and learns from them what an item without a name is. */
	private void readTags() {
		for (Entity entity : level.entitiesForRendering()) {
			if (entity instanceof ArmorStand && entity.getCustomName() != null && !loot.isBoxed(entity.getId())) {
				readTag(entity);
			}
		}
		hidden.removeIf(id -> level.getEntity(id) == null);
	}

	private void readTag(Entity tag) {
		String text = null;
		for (Entity item : level.entitiesForRendering()) {
			if (!loot.isBoxed(item.getId())) {
				continue;
			}
			double x = item.getX() - tag.getX();
			double z = item.getZ() - tag.getZ();
			double up = tag.getY() - item.getY();
			if (x * x + z * z > 0.6 * 0.6 || up < -2.5 || up > 2.5) {
				continue;
			}
			if (!loot.isShut(item.getId())) {
				hidden.remove(tag.getId());
				return;
			}
			hidden.add(tag.getId());
			if (loot.isUnnamed(item.getId())) {
				StyledText styled = StyledText.of(tag.getCustomName());
				text = text == null ? styled.text().strip() : text;
				Matcher pet = LEVEL.matcher(text);
				String name = COUNT.matcher(pet.replaceFirst("")).replaceAll("").strip();
				DropEvent drop = name.isEmpty() ? null : dragonDrop(name, styled.colorAt(Math.max(0, styled.text().indexOf(name))));
				if (drop != null && DropDetector.accepts(drop)) {
					loot.named(item.getId(), drop);
					note("named by its tag: " + name);
				}
			}
			return;
		}
	}

	// ----- Showing -----

	private static void sound(Minecraft minecraft, boolean appear) {
		if (!RngConfig.get().sounds) {
			return;
		}
		float volume = appear ? 0.55F : 0.7F;
		minecraft.level.playLocalSound(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ(),
				appear ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED, SoundSource.PLAYERS, volume, appear ? 0.9F : 1.2F, false);
	}

	private void sparkle(Entity entity) {
		if (entity == null || !RngConfig.get().worldParticles) {
			return;
		}
		for (int i = 0; i < 10; i++) {
			double angle = Math.PI * 2.0 * i / 10.0;
			level.addParticle(ParticleTypes.END_ROD, entity.getX() + Math.cos(angle) * 0.25, entity.getY() + height(entity), entity.getZ() + Math.sin(angle) * 0.25,
					Math.cos(angle) * 0.05, 0.05, Math.sin(angle) * 0.05);
		}
	}

	// ----- Trying it out -----

	/** Lays sample loot of a dragon in front of you, seen only by you: it cannot be picked up and is gone after a while. */
	public void sample(Minecraft minecraft) {
		if (minecraft.level == null || minecraft.player == null) {
			return;
		}
		if (minecraft.level != level) {
			clear();
			level = minecraft.level;
		}
		samplesGone = 0L;
		removeSamples(1L);
		samplesGone = Long.MAX_VALUE;
		double yaw = Math.toRadians(minecraft.player.getYRot());
		double x = minecraft.player.getX() - Math.sin(yaw) * 4.0;
		double z = minecraft.player.getZ() + Math.cos(yaw) * 4.0;
		List<ItemStack> stacks = Samples.dragon();
		for (int i = 0; i < stacks.size(); i++) {
			double side = i - (stacks.size() - 1) / 2.0;
			ItemEntity item = new ItemEntity(minecraft.level, x + Math.cos(yaw) * side * 1.3, minecraft.player.getY() + 0.6, z + Math.sin(yaw) * side * 1.3,
					stacks.get(i), 0.0, 0.0, 0.0);
			item.setId(nextSample--);
			samples.add(item.getId());
			minecraft.level.addEntity(item);
		}
	}

	private void removeSamples(long now) {
		if (samples.isEmpty() || now < samplesGone) {
			return;
		}
		for (int id : samples) {
			level.removeEntity(id, Entity.RemovalReason.DISCARDED);
		}
		samples.clear();
	}

	// ----- The rest -----

	private void note(String line) {
		notes.addLast(line);
		while (notes.size() > REMEMBERED) {
			notes.removeFirst();
		}
	}

	/** What lay on the ground, for the player's report. */
	public List<String> report() {
		List<String> lines = new ArrayList<>(notes);
		lines.add("White boxes: " + RngConfig.get().lootBoxesValue() + ", there now: " + !loot.isEmpty());
		return lines;
	}

	public void clear() {
		loot.clear();
		fresh.clear();
		hidden.clear();
		samples.clear();
		owned.clear();
		names = Set.of();
		namesBefore = Set.of();
		chimed = false;
		level = null;
	}

	/** Whether this entity is wrapped and shut. For the automated client test. */
	public boolean isShut(int id) {
		return loot.isShut(id);
	}

	/** Whether any box is there. For the automated client test. */
	public boolean any() {
		return !loot.isEmpty();
	}
}
