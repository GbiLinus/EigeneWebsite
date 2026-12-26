package dev.rngdropfx.gametest;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.GameType;

/**
 * Sends the player what Hypixel sends while somebody plays: the tool in the hand anew in every tick, a full backpack, an
 * action bar, chat, the sidebar and a tab list of eighty lines, a big menu now and then.
 */
final class HypixelTraffic {
	private static final int TAB_LINES = 80;
	private static volatile boolean on;
	private static volatile boolean menus;
	private static boolean registered;
	private static int tick;

	private HypixelTraffic() {
	}

	static void start(boolean withMenus) {
		if (!registered) {
			registered = true;
			ServerTickEvents.END_SERVER_TICK.register(HypixelTraffic::tick);
		}
		menus = withMenus;
		on = true;
	}

	static void stop() {
		on = false;
	}

	private static void tick(MinecraftServer server) {
		if (!on || server.getPlayerList().getPlayers().isEmpty()) {
			return;
		}
		ServerPlayer player = server.getPlayerList().getPlayers().get(0);
		int now = tick++;
		if (now == 0) {
			tab(player, 0, TAB_LINES, true);
		}
		if (menus) {
			if (now % 30 == 0) {
				player.openMenu(new SimpleMenuProvider((id, inventory, who) -> ChestMenu.sixRows(id, inventory, chest(now)), Component.literal("Ender Chest (2/9)")));
			} else if (now % 30 == 20) {
				player.closeContainer();
			}
		} else {
			player.getInventory().setItem(player.getInventory().getSelectedSlot(), drill(now));
			if (now % 4 == 0) {
				player.getInventory().setItem(30, backpack(now));
			}
		}
		if (now % 2 == 0) {
			player.connection.send(new ClientboundSystemChatPacket(Component.literal("§c" + (2_300 + now % 45) + "/2,345❤     §a1,200§a❈ Defense     §b" + (400 + now % 160) + "/567✎ Mana"), true));
		}
		if (now % 4 == 0) {
			player.connection.send(new ClientboundSystemChatPacket(chat(now / 4), false));
		}
		if (now % 5 == 0) {
			player.connection.send(new ClientboundSetScorePacket("line4", "bench", 16,
					Optional.of(Component.literal("Purse: §6" + String.format(Locale.US, "%,d", 12_345_678 + now * 311))), Optional.empty()));
		}
		tab(player, now * 4 % TAB_LINES, 4, false);
	}

	private static Component chat(int number) {
		MutableComponent line = Component.empty();
		return switch (number % 6) {
			case 0 -> line.append(Component.literal("[Sacks] ").withStyle(ChatFormatting.GOLD)).append(Component.literal("+1,234").withStyle(ChatFormatting.GREEN))
					.append(Component.literal(" items. (Last 30s.)").withStyle(ChatFormatting.YELLOW));
			case 1 -> line.append(Component.literal("[312] ✫ ").withStyle(ChatFormatting.GRAY)).append(Component.literal("[MVP+] Steve" + number + ": ").withStyle(ChatFormatting.AQUA))
					.append(Component.literal("anyone want to join my party for nucleus runs? need two more, " + number));
			case 2 -> Component.literal("§5§lPRISTINE! §fYou found §a✎ Flawed Sapphire Gemstone §8x" + (number % 40) + "§f!");
			case 3 -> Component.literal("§e[NPC] §bMineral§f: §rFine diamonds make a fine day, number " + number + ".");
			case 4 -> Component.literal("§aYour pickaxe ability is on cooldown for " + number % 60 + "s.");
			default -> line.append(Component.literal("Party > ").withStyle(ChatFormatting.BLUE)).append(Component.literal("[VIP] Alex: brb " + number));
		};
	}

	private static ItemStack drill(int now) {
		ItemStack stack = new ItemStack(Items.PRISMARINE_SHARD);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "TITANIUM_DRILL_4");
		tag.putString("uuid", "0f0e0d0c-0b0a-4908-8706-050403020100");
		tag.putString("modifier", "auspicious");
		tag.putInt("drill_fuel", 3_000 - now % 3_000);
		CompoundTag enchants = new CompoundTag();
		for (String name : new String[] {"efficiency", "fortune", "compact", "pristine", "experience", "smelting_touch", "paleontologist", "ultimate_wise"}) {
			enchants.putInt(name, 5);
		}
		tag.put("enchantments", enchants);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		List<Component> lore = new ArrayList<>();
		for (int i = 0; i < 34; i++) {
			lore.add(Component.literal(i % 7 == 0 ? "" : "§7Some line of the lore with a number: §a+" + i * 13));
		}
		lore.add(Component.literal("§6Ability: Mining Speed Boost  §e§lRIGHT CLICK"));
		lore.add(Component.literal("§7Grants §a+300% §6⸕ Mining Speed §7for §a20s§7."));
		lore.add(Component.literal("§8Cooldown: §a120s"));
		lore.add(Component.literal("§7Fuel: §2" + (3_000 - now % 3_000) + "§8/3k"));
		stack.set(DataComponents.LORE, new ItemLore(lore));
		return stack;
	}

	/** Hypixel keeps what is in a backpack on the backpack itself. */
	private static ItemStack backpack(int now) {
		ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "JUMBO_BACKPACK");
		tag.putString("uuid", "1f0e0d0c-0b0a-4908-8706-050403020100");
		byte[] content = new byte[24_000];
		content[0] = (byte) now;
		tag.putByteArray("jumbo_backpack_data", content);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		return stack;
	}

	private static SimpleContainer chest(int now) {
		Item[] kinds = {Items.DIAMOND_SWORD, Items.LEATHER_CHESTPLATE, Items.BOW, Items.PLAYER_HEAD, Items.ENCHANTED_BOOK, Items.EMERALD};
		SimpleContainer chest = new SimpleContainer(54);
		for (int i = 0; i < 54; i++) {
			ItemStack stack = new ItemStack(kinds[i % kinds.length]);
			CompoundTag tag = new CompoundTag();
			tag.putString("id", "BENCH_ITEM_" + i);
			tag.putString("uuid", new UUID(now, i).toString());
			tag.putLong("timestamp", 1_700_000_000_000L + i);
			CompoundTag enchants = new CompoundTag();
			for (int e = 0; e < 18; e++) {
				enchants.putInt("enchantment_" + e, 5 + e % 3);
			}
			tag.put("enchantments", enchants);
			stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
			stack.set(DataComponents.CUSTOM_NAME, Component.literal("§6Legendary Thing " + i));
			chest.setItem(i, stack);
		}
		return chest;
	}

	private static void tab(ServerPlayer player, int from, int count, boolean add) {
		List<ClientboundPlayerInfoUpdatePacket.Entry> entries = new ArrayList<>();
		for (int i = from; i < from + count; i++) {
			UUID id = new UUID(77L, i);
			String text = switch (i) {
				case 0 -> "         §b§lInfo";
				case 1 -> "§b§lArea: §7Crystal Hollows";
				case 8 -> "§9§lPickaxe Ability:";
				case 9 -> " Mining Speed Boost: §a" + (100 - tick / 20 % 100) + "s";
				case 20 -> "§9§lForges:";
				case 21 -> " 1) §aTitanium Drill: §a" + (tick / 20 % 60) + "m";
				default -> " §7Line " + i + ": §a" + (tick + i);
			};
			entries.add(new ClientboundPlayerInfoUpdatePacket.Entry(id, new GameProfile(id, String.format(Locale.ROOT, "!line-%02d", i)), true, 1, GameType.SURVIVAL,
					Component.literal(text), false, TAB_LINES - i, null));
		}
		EnumSet<ClientboundPlayerInfoUpdatePacket.Action> actions = add
				? EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER, ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED,
						ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LIST_ORDER, ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME)
				: EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME);
		ClientboundPlayerInfoUpdatePacket packet = new ClientboundPlayerInfoUpdatePacket(actions, List.<ServerPlayer>of());
		try {
			// The game only makes such a packet for real players.
			java.lang.reflect.Field field = ClientboundPlayerInfoUpdatePacket.class.getDeclaredField("entries");
			field.setAccessible(true);
			field.set(packet, entries);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		player.connection.send(packet);
	}
}
