package dev.rngdropfx.gametest;

import java.util.List;
import java.util.UUID;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.loot.LootBoxMode;
import dev.rngdropfx.loot.LootBoxes;
import dev.rngdropfx.stats.DropStats;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/**
 * Loot on the ground: a white box is around it before anybody sees it, its animation starts without picking it up, the
 * box opens after that, and picking it up counts nothing twice. Part of the client test; alone with
 * {@code -Drngdropfx.lootcheck=true}.
 */
public final class LootBoxCheck implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Boolean.getBoolean("rngdropfx.lootcheck")) {
			return;
		}
		context.runOnClient(client -> {
			RngConfig.get().onlyOnHypixel = false;
			client.options.guiScale().set(2);
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			if (Boolean.getBoolean("rngdropfx.lootshot")) {
				picture(context, world);
				return;
			}
			run(context, world);
		}
	}

	/** Pictures for the download page: sample loot on a platform in the End. */
	private static void picture(ClientGameTestContext context, TestSingleplayerContext world) {
		context.getInput().resizeWindow(1280, 720);
		for (String command : new String[] {"execute in minecraft:the_end run forceload add 190 190 230 230",
				"execute in minecraft:the_end run fill 190 60 190 224 60 224 minecraft:end_stone",
				"execute in minecraft:the_end run fill 202 60 203 210 60 211 minecraft:purple_terracotta",
				"execute in minecraft:the_end run fill 204 60 205 208 60 209 minecraft:purpur_block",
				"execute in minecraft:the_end run tp @a 206.5 61 202.5 0 24", "gamemode creative @a"}) {
			world.getServer().runCommand(command);
			context.waitTicks(20);
		}
		context.waitTicks(80);
		context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_F1);
		context.runOnClient(client -> LootBoxes.INSTANCE.sample(client));
		context.waitTicks(12);
		context.takeScreenshot("rngdropfx-95-loot-end");
		for (int i = 0; i < 200 && kind(context).isEmpty(); i++) {
			context.waitTick();
		}
		context.waitTicks(8);
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		for (int i = 0; i < 14; i++) {
			context.waitTick();
			context.takeScreenshot("rngdropfx-96-loot-end-open" + (char) ('a' + i));
		}
	}

	static void run(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			SummoningEyes.INSTANCE.reset();
			LootBoxes.INSTANCE.clear();
			RngConfig.get().lootBoxes = LootBoxMode.ALL.name();
			RngConfig.get().dragonNeedsEye = true;
			client.player.setXRot(28.0F);
			client.player.setYRot(0.0F);
		});
		context.waitTicks(5);

		// Before any fight: dragon loot on the ground is somebody's own.
		int own = lay(world, 3.0, 0.0, "Superior Dragon Helmet", UUID.randomUUID().toString(), null);
		context.waitTicks(10);
		check(!shut(context, own), "dragon loot without a fight got a box");

		// A fight with an eye of your own.
		String self = context.computeOnClient(client -> client.player.getName().getString());
		for (int i = 1; i <= 8; i++) {
			world.getServer().runCommand("tellraw @a {\"text\":\"☬ " + (i == 1 ? self : "Eye_Guy") + " placed a Summoning Eye!" + (i == 8 ? " Brace yourselves!" : "") + " (" + i
					+ "/8)\",\"color\":\"dark_purple\"}");
		}
		world.getServer().runCommand("tellraw @a {\"text\":\"                    SUPERIOR DRAGON DOWN!\",\"color\":\"gold\",\"bold\":true}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		int before = context.computeOnClient(client -> DropStats.sessionTotal());
		String number = UUID.randomUUID().toString();
		int fragment = lay(world, 5.0, -2.0, "Superior Dragon Fragment", UUID.randomUUID().toString(), "Superior Dragon Fragment x3");
		int plate = lay(world, 5.0, 0.0, "Superior Dragon Chestplate", number, "Superior Dragon Chestplate");
		// This one says only on its tag what it is.
		int sword = lay(world, 5.0, 2.0, "", "", "Aspect of the Dragons");
		// And this one is worn by an armour stand instead of lying there.
		int worn = world.getServer().computeOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			ArmorStand stand = new ArmorStand(net.minecraft.world.entity.EntityTypes.ARMOR_STAND, player.level());
			stand.setPos(player.getX() + 4.0, player.getY() - 1.0, player.getZ() + 5.0);
			stand.setInvisible(true);
			stand.setNoGravity(true);
			stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, stack("Superior Dragon Boots", UUID.randomUUID().toString()));
			player.level().addFreshEntity(stand);
			return stand.getId();
		});
		waitForItems(context, fragment, plate, sword, worn);
		context.waitTicks(2);
		check(shut(context, fragment) && shut(context, plate) && shut(context, sword) && shut(context, worn), "loot of the dragon lies open: " + report(context));
		context.waitTicks(6);
		context.takeScreenshot("rngdropfx-90-loot-boxes");
		for (int i = 0; i < 100 && kind(context).isEmpty(); i++) {
			context.waitTick();
		}
		check("CrashAnimation".equals(kind(context)), "no Dragon Crash for loot on the ground: " + report(context));
		context.waitTicks(5);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 3, "not all three pieces on the ground were counted: " + report(context));
		check(shut(context, plate) && shut(context, fragment), "a box opened before its animation was over");
		context.runOnClient(client -> AnimationManager.INSTANCE.clear());
		for (int i = 0; i < 40 && shut(context, plate); i++) {
			context.waitTick();
		}
		check(!shut(context, plate) && !shut(context, fragment), "the boxes stayed shut after the animation");
		context.waitTicks(4);
		context.takeScreenshot("rngdropfx-91-loot-boxes-open");
		context.waitTicks(25);
		context.takeScreenshot("rngdropfx-92-loot-open");
		check(!context.computeOnClient(client -> LootBoxes.INSTANCE.any()), "a box is left over");

		// Picked up, it is the same find.
		server(world, player -> player.getInventory().setItem(20, stack("Superior Dragon Chestplate", number)));
		context.waitTicks(15);
		check(kind(context).isEmpty(), "picking the loot up played its animation again");
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 3, "picking the loot up counted it again");
		// Thrown away, it is none.
		server(world, player -> player.drop(player.getInventory().removeItem(20, 1), false, true));
		context.waitTicks(15);
		check(!context.computeOnClient(client -> LootBoxes.INSTANCE.any()), "an item you threw away got a box: " + report(context));

		// Off: nothing on the ground is touched.
		context.runOnClient(client -> RngConfig.get().lootBoxes = LootBoxMode.OFF.name());
		int off = lay(world, 5.0, 0.0, "Superior Dragon Leggings", UUID.randomUUID().toString(), null);
		context.waitTicks(30);
		check(!shut(context, off) && kind(context).isEmpty(), "with the boxes off loot on the ground was wrapped or played");
		context.runOnClient(client -> RngConfig.get().lootBoxes = LootBoxMode.ALL.name());

		// A drop without a dragon: known in this area, close by, not thrown by anybody.
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			SummoningEyes.INSTANCE.reset();
		});
		world.getServer().runCommand("scoreboard objectives add lootarea dummy {\"text\":\"SKYBLOCK\",\"color\":\"yellow\",\"bold\":true}");
		world.getServer().runCommand("scoreboard objectives setdisplay sidebar lootarea");
		world.getServer().runCommand("scoreboard players set line0 lootarea 1");
		world.getServer().runCommand("scoreboard players display name line0 lootarea {\"text\":\"⏣ Dragon's Nest\"}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(5);
		// The area is only read by itself on Hypixel.
		context.runOnClient(dev.rngdropfx.detect.AreaDetector::update);
		int core = lay(world, 5.0, 1.0, "Tier Boost Core", UUID.randomUUID().toString(), null);
		int plain = lay(world, 5.0, -1.0, "Old Boots", UUID.randomUUID().toString(), null);
		waitForItems(context, core, plain);
		context.waitTicks(2);
		check(shut(context, core), "a drop of the area got no box: " + report(context));
		check(!shut(context, plain), "something that is no drop got a box: " + report(context));
		for (int i = 0; i < 100 && kind(context).isEmpty(); i++) {
			context.waitTick();
		}
		check(!kind(context).isEmpty(), "a drop of the area on the ground played nothing");
		context.waitTicks(3);
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 4, "the drop of the area was not counted once");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			RngConfig.get().lootBoxes = LootBoxMode.DRAGONS.name();
		});
		context.waitTicks(30);
		int only = lay(world, 5.0, 3.0, "Tier Boost Core", UUID.randomUUID().toString(), null);
		waitForItems(context, only);
		context.waitTicks(3);
		check(!shut(context, only), "with boxes for dragons only another drop got one");
		context.runOnClient(client -> RngConfig.get().lootBoxes = LootBoxMode.ALL.name());
		context.runOnClient(client -> dev.rngdropfx.detect.AreaDetector.reset());
		world.getServer().runCommand("scoreboard objectives remove lootarea");

		// Trying it out from the menu counts nothing.
		world.getServer().runCommand("kill @e[type=item]");
		world.getServer().runCommand("kill @e[type=armor_stand]");
		context.waitTicks(25);
		context.runOnClient(client -> LootBoxes.INSTANCE.sample(client));
		context.waitTicks(8);
		context.takeScreenshot("rngdropfx-93-loot-boxes-sample");
		for (int i = 0; i < 100 && kind(context).isEmpty(); i++) {
			context.waitTick();
		}
		check("CrashAnimation".equals(kind(context)), "the sample played nothing");
		check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 4, "the sample was counted");
		context.runOnClient(client -> {
			AnimationManager.INSTANCE.clear();
			SummoningEyes.INSTANCE.reset();
			LootBoxes.INSTANCE.clear();
		});
		server(world, player -> player.getInventory().setItem(20, ItemStack.EMPTY));
		world.getServer().runCommand("kill @e[type=item]");
		world.getServer().runCommand("kill @e[type=armor_stand]");
		context.waitTicks(10);
	}

	private static String report(ClientGameTestContext context) {
		return context.computeOnClient(client -> String.join(" | ", LootBoxes.INSTANCE.report()) + " | " + dev.rngdropfx.detect.DragonLootWatch.INSTANCE.report(System.currentTimeMillis())
				+ ", down " + SummoningEyes.INSTANCE.down(System.currentTimeMillis()) + ", area " + dev.rngdropfx.detect.AreaDetector.area() + ", drop "
				+ dev.rngdropfx.detect.DropDetector.onGround("Tier Boost Core", 0xFFAA00, false, false, dev.rngdropfx.detect.DropCategory.END, null) + ", items " + items(client));
	}

	private static String items(net.minecraft.client.Minecraft client) {
		StringBuilder all = new StringBuilder();
		for (var entity : client.level.entitiesForRendering()) {
			if (entity instanceof ItemEntity item) {
				all.append(item.getId()).append(' ').append(item.getItem()).append(" age ").append(item.tickCount).append("; ");
			}
		}
		return all.toString();
	}

	private static String kind(ClientGameTestContext context) {
		return context.computeOnClient(client -> AnimationManager.INSTANCE.currentKind());
	}

	private static boolean shut(ClientGameTestContext context, int id) {
		return context.computeOnClient(client -> LootBoxes.INSTANCE.isShut(id));
	}

	private static void waitForItems(ClientGameTestContext context, int... ids) {
		for (int id : ids) {
			for (int i = 0; i < 60 && context.computeOnClient(client -> client.level.getEntity(id) == null); i++) {
				context.waitTick();
			}
		}
	}

	private static void server(TestSingleplayerContext world, java.util.function.Consumer<ServerPlayer> work) {
		world.getServer().runOnServer(server -> work.accept(server.getPlayerList().getPlayers().get(0)));
	}

	private static ItemStack stack(String name, String number) {
		Item item = name.contains("Fragment") ? Items.DRAGON_BREATH : name.isEmpty() ? Items.DIAMOND_SWORD : Items.GOLDEN_CHESTPLATE;
		ItemStack stack = new ItemStack(item);
		if (!name.isEmpty()) {
			CompoundTag tag = new CompoundTag();
			tag.putString("id", name.toUpperCase(java.util.Locale.ROOT).replace(' ', '_'));
			tag.putString("uuid", number);
			stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
			stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withColor(0xFFAA00));
		}
		return stack;
	}

	/** Lays an item on the ground in front of the player, with a name on an armour stand above it, as Hypixel does it; returns its id. */
	private static int lay(TestSingleplayerContext world, double ahead, double side, String name, String number, String tag) {
		return world.getServer().computeOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			var level = player.level();
			ItemEntity item = new ItemEntity(level, player.getX() + side, player.getY() + 0.3, player.getZ() + ahead, stack(name, number), 0.0, 0.0, 0.0);
			item.setNeverPickUp();
			level.addFreshEntity(item);
			if (tag != null) {
				ArmorStand stand = new ArmorStand(net.minecraft.world.entity.EntityTypes.ARMOR_STAND, level);
				stand.setPos(player.getX() + side, player.getY() - 1.0, player.getZ() + ahead);
				stand.setInvisible(true);
				stand.setNoGravity(true);
				stand.setCustomName(Component.literal(tag).withColor(0xFFAA00));
				stand.setCustomNameVisible(true);
				level.addFreshEntity(stand);
				if (name.isEmpty()) {
					// Loot can also ride on the armour stand with its name.
					item.startRiding(stand, true, false);
				}
			}
			return item.getId();
		});
	}

	private static void check(boolean fine, String message) {
		if (!fine) {
			// Closing the world after a failure can hang, and the message with it.
			System.err.println("LOOT BOXES: " + message);
			throw new AssertionError(message);
		}
	}
}
