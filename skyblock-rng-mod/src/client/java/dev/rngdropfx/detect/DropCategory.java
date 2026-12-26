package dev.rngdropfx.detect;

import java.util.Locale;
import java.util.function.Supplier;

import dev.rngdropfx.items.Stacks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The SkyBlock area or activity a drop belongs to. Each category has its own
 * accent colour, icon, accent particle and accent sound, so a Voidgloom drop
 * looks and sounds different from a Garden drop.
 *
 * <p>Icons, particles and sounds are created lazily: the game registries are
 * only safe to touch after Minecraft has finished starting.
 */
public enum DropCategory {
	SLAYER_REVENANT(0x2E8B2E, () -> Stacks.of(Items.ROTTEN_FLESH), () -> ParticleTypes.COMPOSTER, () -> SoundEvents.ZOMBIE_AMBIENT),
	SLAYER_TARANTULA(0xB22222, () -> Stacks.of(Items.SPIDER_EYE), () -> ParticleTypes.CRIT, () -> SoundEvents.SPIDER_AMBIENT),
	SLAYER_SVEN(0xD8D8D8, () -> Stacks.of(Items.BONE), () -> ParticleTypes.WHITE_ASH, () -> SoundEvents.RAID_HORN.value()),
	SLAYER_VOIDGLOOM(0xAA00AA, () -> Stacks.of(Items.ENDER_PEARL), () -> ParticleTypes.PORTAL, () -> SoundEvents.ENDERMAN_TELEPORT),
	SLAYER_INFERNO(0xFF6A00, () -> Stacks.of(Items.BLAZE_POWDER), () -> ParticleTypes.FLAME, () -> SoundEvents.BLAZE_SHOOT),
	SLAYER_RIFTSTALKER(0xC0002A, () -> Stacks.of(Items.REDSTONE), () -> new DustParticleOptions(0xC0002A, 1.2F), () -> SoundEvents.VEX_CHARGE),
	DUNGEONS(0xC72C48, () -> Stacks.of(Items.WITHER_SKELETON_SKULL), () -> ParticleTypes.SOUL_FIRE_FLAME, () -> SoundEvents.WITHER_SHOOT),
	KUUDRA(0xFF8C00, () -> Stacks.of(Items.MAGMA_CREAM), () -> ParticleTypes.LAVA, () -> SoundEvents.ELDER_GUARDIAN_CURSE),
	DIANA(0xFFD700, () -> Stacks.of(Items.GOLDEN_SHOVEL), () -> ParticleTypes.WAX_ON, () -> SoundEvents.BELL_RESONATE),
	FISHING(0x3FA9F5, () -> Stacks.of(Items.FISHING_ROD), () -> ParticleTypes.BUBBLE_POP, () -> SoundEvents.FISHING_BOBBER_SPLASH),
	TROPHY_FISHING(0xFF7F50, () -> Stacks.of(Items.TROPICAL_FISH), () -> ParticleTypes.LAVA, () -> SoundEvents.LAVA_POP),
	MINING(0x55FFFF, () -> Stacks.of(Items.DIAMOND_PICKAXE), () -> ParticleTypes.ELECTRIC_SPARK, () -> SoundEvents.AMETHYST_CLUSTER_BREAK),
	GARDEN(0x55FF55, () -> Stacks.of(Items.WHEAT), () -> ParticleTypes.HAPPY_VILLAGER, () -> SoundEvents.COMPOSTER_READY),
	PETS(0xFF69B4, () -> Stacks.of(Items.EGG), () -> ParticleTypes.HEART, () -> SoundEvents.ALLAY_AMBIENT_WITH_ITEM),
	END(0xB04DFF, () -> Stacks.of(Items.ENDER_EYE), () -> ParticleTypes.REVERSE_PORTAL, () -> SoundEvents.ENDER_EYE_DEATH),
	CRIMSON_ISLE(0xFF5555, () -> Stacks.of(Items.NETHERITE_SCRAP), () -> ParticleTypes.SMALL_FLAME, () -> SoundEvents.FIRECHARGE_USE),
	RIFT(0xE070FF, () -> Stacks.of(Items.AMETHYST_SHARD), () -> ParticleTypes.WITCH, () -> SoundEvents.ILLUSIONER_CAST_SPELL),
	SHARDS(0x55FFFF, () -> Stacks.of(Items.PRISMARINE_SHARD), () -> ParticleTypes.GLOW, () -> SoundEvents.AMETHYST_BLOCK_RESONATE),
	GENERAL(0xFFAA00, () -> Stacks.of(Items.NETHER_STAR), () -> ParticleTypes.END_ROD, () -> SoundEvents.AMETHYST_BLOCK_CHIME);

	private final int color;
	private final Supplier<ItemStack> icon;
	private final Supplier<ParticleOptions> particle;
	private final Supplier<SoundEvent> sound;
	private ItemStack cachedIcon;

	DropCategory(int color, Supplier<ItemStack> icon, Supplier<ParticleOptions> particle, Supplier<SoundEvent> sound) {
		this.color = color;
		this.icon = icon;
		this.particle = particle;
		this.sound = sound;
	}

	/** RGB accent colour without alpha. */
	public int color() {
		return color;
	}

	/** The icon shown next to the item name. Do not modify the returned stack. */
	public ItemStack icon() {
		if (cachedIcon == null || cachedIcon.isEmpty()) {
			cachedIcon = icon.get();
		}
		return cachedIcon;
	}

	public ParticleOptions particle() {
		return particle.get();
	}

	public SoundEvent sound() {
		return sound.get();
	}

	public String translationKey() {
		return "rngdropfx.category." + name().toLowerCase(Locale.ROOT);
	}

	/** Name used in the config file and in commands. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Lenient parser: accepts the constant name or {@link #id()} in any case. */
	public static DropCategory parse(String value, DropCategory fallback) {
		if (value == null) {
			return fallback;
		}
		String key = value.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
		for (DropCategory category : values()) {
			if (category.name().equals(key)) {
				return category;
			}
		}
		return fallback;
	}
}
