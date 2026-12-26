package dev.rngdropfx.items;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Paint;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Draws the picture of a SkyBlock item, chosen in this order (setting "Item pictures"):
 * <ol>
 * <li>Resource pack: if a loaded resource pack (Hypixel's own pack, or FurfSky Reborn) has a
 * model for the item, the item is drawn with that model, so FurfSky textures show up.</li>
 * <li>Internet: the item's picture from sky.coflnet.com, downloaded once and cached.</li>
 * <li>Minecraft item: the item's base material, with its head skin and glint.</li>
 * <li>Off: the icon of the drop category.</li>
 * </ol>
 * Nothing from FurfSky is copied into this mod: its textures are only used when the player has
 * the pack installed.
 */
public final class ItemImages {
	public enum Source {
		/** Resource pack first, then internet, then the Minecraft item. */
		AUTO,
		/** Only resource pack models and the Minecraft item; no picture downloads. */
		RESOURCE_PACK,
		/** Internet pictures first, then the Minecraft item. */
		INTERNET,
		/** Always the category icon. */
		OFF;

		public static Source parse(String name) {
			if (name != null) {
				for (Source source : values()) {
					if (source.name().equalsIgnoreCase(name.trim())) {
						return source;
					}
				}
			}
			return AUTO;
		}

		public String translationKey() {
			return "rngdropfx.images.source." + name().toLowerCase(Locale.ROOT);
		}
	}

	/** What was found for one item name. Found anew when the item list changes; see {@link #forget} for the resource packs. */
	private record Resolved(SkyblockItem item, String iconId, ItemStack stack, boolean packModel, int indexVersion) {
	}

	private static final Map<String, Resolved> CACHE = new HashMap<>();

	/** How many item names have a picture worked out right now; for the Performance tab. */
	public static int cachedPictures() {
		return CACHE.size();
	}
	private static Boolean catharsisLoaded;

	private ItemImages() {
	}

	/**
	 * Draws the picture of an item centred on ({@code centerX}, {@code centerY}).
	 *
	 * @param fallback drawn when nothing better is known, usually the category icon
	 * @param size     width and height in GUI pixels (16 is the normal item size)
	 */
	public static void draw(GuiGraphicsExtractor graphics, String itemName, ItemStack fallback, float centerX, float centerY, float size) {
		RngConfig config = RngConfig.get();
		Source source = Source.parse(config.itemImageSource);
		if (source == Source.OFF || itemName == null || itemName.isBlank()) {
			drawStack(graphics, fallback, centerX, centerY, size);
			return;
		}
		Resolved resolved = resolve(itemName);

		if (resolved.packModel() && source != Source.INTERNET) {
			drawStack(graphics, resolved.stack(), centerX, centerY, size);
			return;
		}
		// A head with its own skin: the game draws it from the skin itself. The picture service draws old
		// 64 × 32 skins as Steve, so in the automatic mode the head wins.
		if (source == Source.AUTO && resolved.item() != null && !resolved.item().skin().isEmpty() && resolved.stack() != null
				&& resolved.stack().is(Items.PLAYER_HEAD)) {
			drawStack(graphics, resolved.stack(), centerX, centerY, size);
			return;
		}
		if (source == Source.AUTO || source == Source.INTERNET) {
			IconTextures.Icon icon = IconTextures.get(resolved.iconId(), config.internetAccess);
			if (icon.state() == IconTextures.State.READY) {
				drawTexture(graphics, icon, centerX, centerY, size);
				return;
			}
			if (icon.state() == IconTextures.State.LOADING) {
				// Only for a moment, until the picture is there.
				drawStack(graphics, fallback, centerX, centerY, size);
				return;
			}
		}
		if (resolved.packModel()) {
			drawStack(graphics, resolved.stack(), centerX, centerY, size);
			return;
		}
		ItemStack stack = resolved.stack();
		boolean useful = stack != null && !stack.isEmpty()
				// Most SkyBlock items are plain paper underneath; paper only helps if Catharsis may re-texture it.
				&& (!stack.is(Items.PAPER) || (source == Source.RESOURCE_PACK && isCatharsisLoaded()));
		drawStack(graphics, useful ? stack : fallback, centerX, centerY, size);
	}

	private static Resolved resolve(String itemName) {
		String key = ItemNames.key(itemName);
		int version = SkyblockItemIndex.version();
		Resolved cached = CACHE.get(key);
		if (cached != null && cached.indexVersion() == version) {
			return cached;
		}
		if (SkyblockItemIndex.state() == SkyblockItemIndex.State.NOT_LOADED) {
			SkyblockItemIndex.start();
		}
		// Rare spawns are creatures, not items: their own head or block, without asking the picture service.
		SkyblockItem creature = CreatureIcons.find(itemName);
		SkyblockItem item = creature != null ? creature : SkyblockItemIndex.find(itemName);
		if (item == null) {
			// Pets and special dyes are missing from Hypixel's list: their heads are bundled.
			item = HeadIcons.find(itemName);
		}
		String iconId;
		if (creature != null) {
			iconId = "";
		} else if (item != null) {
			iconId = item.id();
		} else if (SkyblockItemIndex.state() == SkyblockItemIndex.State.LOADING) {
			// Wait for the list instead of guessing; an empty ID draws the fallback for now.
			iconId = "";
		} else {
			iconId = ItemNames.guessId(itemName);
		}
		ItemStack stack = item == null ? null : buildStack(item, false);
		boolean packModel = false;
		if (item != null) {
			Identifier model = Identifier.tryParse(item.itemModel());
			if (model != null && !item.itemModel().isEmpty() && hasModel(model)) {
				stack = buildStack(item, true);
				packModel = true;
			}
			// Without a model the item still carries its SkyBlock ID (see buildStack), so mods such
			// as Catharsis, which FurfSky Reborn uses, can re-texture it in the "resource pack" mode.
		}
		Resolved resolved = new Resolved(item, iconId, stack, packModel, version);
		if (stack != null && stack.isEmpty()) {
			// Before the first world the game knows no items yet: look again next time.
			return resolved;
		}
		if (CACHE.size() > 512) {
			CACHE.clear();
		}
		CACHE.put(key, resolved);
		return resolved;
	}

	private static boolean hasModel(Identifier model) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.getModelManager() == null) {
			return false;
		}
		return !(minecraft.getModelManager().getItemModel(model) instanceof MissingItemModel);
	}

	public static boolean isCatharsisLoaded() {
		if (catharsisLoaded == null) {
			catharsisLoaded = FabricLoader.getInstance().isModLoaded("catharsis");
		}
		return catharsisLoaded;
	}

	/** True if a loaded resource pack has a model for this SkyBlock item. */
	public static boolean hasPackModel(String itemName) {
		return resolve(itemName).packModel();
	}

	/**
	 * The best real item for a name, for places that need an ItemStack (the totem animation):
	 * the resource pack model if there is one, else the base material unless it is plain paper.
	 */
	public static ItemStack bestStack(String itemName, ItemStack fallback) {
		if (Source.parse(RngConfig.get().itemImageSource) == Source.OFF || itemName == null || itemName.isBlank()) {
			return fallback;
		}
		Resolved resolved = resolve(itemName);
		ItemStack stack = resolved.stack();
		if (stack == null || stack.isEmpty()) {
			return fallback;
		}
		if (resolved.packModel() || !stack.is(Items.PAPER)) {
			return stack.copy();
		}
		return fallback;
	}

	/**
	 * A drop that can be shown as a turning 3D cube: a player head (pets, dyes, many SkyBlock items)
	 * with its skin, or a full block with its texture on every side.
	 *
	 * @param texture the skin (64 × 64, Minecraft's head layout) or the block texture
	 * @param head    true for a head: the 8 × 8 × 8 head and its hat layer from the skin
	 */
	public record Cube(Identifier texture, int width, int height, boolean head) {
	}

	/**
	 * The drop as a 3D cube, or null if it is drawn as a flat picture: items with a resource pack
	 * model, items that are not heads or full blocks, and heads whose skin has not loaded yet (it is
	 * asked for here, so it is usually there by the time the drop appears).
	 */
	public static Cube cube(String itemName) {
		RngConfig config = RngConfig.get();
		if (Source.parse(config.itemImageSource) == Source.OFF || itemName == null || itemName.isBlank()) {
			return null;
		}
		Resolved resolved = resolve(itemName);
		if (resolved.packModel() || resolved.item() == null || resolved.stack() == null) {
			return null;
		}
		if (resolved.stack().is(Items.PLAYER_HEAD)) {
			String hash = HeadIcons.skinHash(resolved.item().skin());
			if (hash.isEmpty()) {
				return null;
			}
			IconTextures.Icon skin = IconTextures.skin(hash, config.internetAccess);
			// Old skins are 64 × 32; the head and its hat sit in the same place as in a 64 × 64 one.
			if (skin.state() != IconTextures.State.READY || skin.width() != 64 || (skin.height() != 64 && skin.height() != 32)) {
				return null;
			}
			return new Cube(skin.texture(), 64, skin.height(), true);
		}
		return BlockFaces.cube(resolved.stack());
	}

	/** Whether the drop is a head whose skin is still on its way. The game would draw Steve until it is there. */
	public static boolean loading(String itemName) {
		RngConfig config = RngConfig.get();
		if (Source.parse(config.itemImageSource) == Source.OFF || itemName == null || itemName.isBlank()) {
			return false;
		}
		Resolved resolved = resolve(itemName);
		if (resolved.packModel() || resolved.item() == null || resolved.stack() == null || !resolved.stack().is(Items.PLAYER_HEAD)) {
			return false;
		}
		String hash = HeadIcons.skinHash(resolved.item().skin());
		return !hash.isEmpty() && IconTextures.skin(hash, config.internetAccess).state() == IconTextures.State.LOADING;
	}

	/** A plain white block, to be coloured. */
	public static Cube plainCube() {
		return BlockFaces.cube(Stacks.of(Items.CONCRETE.white()));
	}

	/** A downloaded picture of an item. */
	public record Picture(Identifier texture, int width, int height) {
	}

	/** The picture {@link #draw} would show for this item, if that is a downloaded one and it is there; else null. */
	public static Picture picture(String itemName) {
		RngConfig config = RngConfig.get();
		Source source = Source.parse(config.itemImageSource);
		if (source != Source.AUTO && source != Source.INTERNET || itemName == null || itemName.isBlank()) {
			return null;
		}
		Resolved resolved = resolve(itemName);
		if (resolved.packModel() && source != Source.INTERNET) {
			return null;
		}
		IconTextures.Icon icon = IconTextures.get(resolved.iconId(), config.internetAccess);
		return icon.state() == IconTextures.State.READY ? new Picture(icon.texture(), icon.width(), icon.height()) : null;
	}

	/** Forgets what was found, e.g. after resource packs or settings changed. */
	public static void invalidate() {
		forget();
		IconTextures.forgetFailed();
	}

	/** Looks up every item anew: the game has read its resource packs, which may have other models now. Render thread. */
	public static void forget() {
		CACHE.clear();
	}

	/** Builds an item that looks like the SkyBlock item, with the data Hypixel puts on it. */
	static ItemStack buildStack(SkyblockItem item, boolean withModel) {
		Item base = LegacyMaterials.item(item.material(), item.durability());
		if (base == null) {
			base = Items.PAPER;
		}
		ItemStack stack = Stacks.of(base);
		if (stack.isEmpty()) {
			return stack;
		}
		if (withModel) {
			Identifier model = Identifier.tryParse(item.itemModel());
			if (model != null) {
				stack.set(DataComponents.ITEM_MODEL, model);
			}
		}
		CompoundTag data = new CompoundTag();
		data.putString("id", item.id());
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
		if (!item.skin().isEmpty() && base == Items.PLAYER_HEAD) {
			stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile(item)));
		}
		if (item.glowing()) {
			stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		}
		if (item.color() >= 0 && item.material().startsWith("LEATHER_")) {
			stack.set(DataComponents.DYED_COLOR, new DyedItemColor(item.color()));
		}
		return stack;
	}

	/** The owner of a head with this item's skin. */
	private static GameProfile profile(SkyblockItem item) {
		Multimap<String, Property> properties = LinkedHashMultimap.create();
		properties.put("textures", item.signature().isEmpty()
				? new Property("textures", unsignedSkin(item.skin()))
				: new Property("textures", item.skin(), item.signature()));
		UUID uuid = UUID.nameUUIDFromBytes(("rngdropfx:" + item.id()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
		return new GameProfile(uuid, "rngdropfx", new PropertyMap(properties));
	}

	/** Makes the owner of a head once, so that Java has read what that takes before the first drop. Any thread. */
	public static void warmUp() {
		SkyblockItem head = HeadIcons.find("Grove Shard");
		if (head != null) {
			profile(head);
			HeadIcons.skinHash(head.skin());
		}
	}

	/**
	 * Texture data the game accepts without a signature. Hypixel's item list gives the texture data of
	 * its heads without their signature, but that data says "signatureRequired": the game then refuses
	 * the skin and draws Steve. Only the texture's address is kept, which the game takes for a head.
	 */
	static String unsignedSkin(String skinBase64) {
		String hash = HeadIcons.skinHash(skinBase64);
		if (hash.isEmpty()) {
			return skinBase64;
		}
		String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
		return java.util.Base64.getEncoder().encodeToString(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

	private static void drawStack(GuiGraphicsExtractor graphics, ItemStack stack, float centerX, float centerY, float size) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		float scale = size / 16.0F;
		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX, centerY);
		graphics.pose().scale(scale, scale);
		graphics.item(stack, -8, -8);
		graphics.pose().popMatrix();
	}

	private static void drawTexture(GuiGraphicsExtractor graphics, IconTextures.Icon icon, float centerX, float centerY, float size) {
		int width = icon.width();
		int height = icon.height();
		float scale = size / Math.max(width, height);
		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX - width * scale / 2.0F, centerY - height * scale / 2.0F);
		graphics.pose().scale(scale, scale);
		Paint.texture(graphics, icon.texture(), width, height, 0.0F, 0.0F, width, height, 0.0F, 0.0F, 0xFFFFFFFF);
		graphics.pose().popMatrix();
	}
}
