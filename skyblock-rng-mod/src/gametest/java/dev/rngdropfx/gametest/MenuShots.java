package dev.rngdropfx.gametest;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.tools.ItemPlans;
import dev.rngdropfx.chat.TextFx;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import org.lwjgl.glfw.GLFW;

/**
 * Pictures of single menu pages without the whole client test, to look at while building them:
 * {@code -Drngdropfx.menushots=planner} (several with commas, {@code search:word} for a search, {@code clips+3} for three pictures
 * further down the page). {@code GERMAN} and {@code 1920x1080@4} (a window and its scale) hold for what follows. The full test takes
 * the same steps.
 */
public final class MenuShots implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		String wanted = System.getProperty("rngdropfx.menushots", "");
		if (wanted.isBlank()) {
			return;
		}
		context.runOnClient(client -> {
			RngConfig.get().onlyOnHypixel = false;
			client.options.guiScale().set(2);
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			context.getInput().resizeWindow(1280, 720);
			for (int i = 0; i < 60 && context.computeOnClient(client -> SkyblockItemIndex.state() == SkyblockItemIndex.State.LOADING); i++) {
				context.waitTicks(10);
			}
			for (String name : wanted.split(",")) {
				if (name.matches("\\d+x\\d+@\\d")) {
					// Another window from here on: 1920x1080@4 is a full screen with the scale the game picks for it.
					String[] size = name.split("[x@]");
					context.getInput().resizeWindow(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
					context.runOnClient(client -> client.options.guiScale().set(Integer.parseInt(size[2])));
					context.waitTicks(6);
					continue;
				}
				if (name.startsWith("tooltip")) {
					tooltip(context, "menu-tooltip");
					continue;
				}
				if (name.equals("modmenu")) {
					modMenu(context);
					continue;
				}
				if (name.equals("forge-live")) {
					// The whole list with live prices, to look over by hand.
					context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
					context.waitTicks(10);
					context.runOnClient(client -> {
						RngConfig.get().forgeRare = true;
						RngConfig.get().forgeShort = true;
						menu(client).openTab("forge");
					});
					context.waitTicks(1900);
					context.computeOnClient(client -> menu(client).forgeRanking()).forEach(line -> System.out.println("RANK " + line));
					context.runOnClient(client -> {
						RngConfig.get().forgeRare = false;
						RngConfig.get().forgeShort = false;
					});
					context.getInput().setCursorPos(760, 420);
					context.getInput().scroll(-9);
					context.waitTicks(14);
					context.takeScreenshot("menu-forge-live");
					continue;
				}
				if (name.equals("forge-plan")) {
					context.runOnClient(client -> client.gui.setScreen(null));
					forgePlan(context, "menu-forge");
					continue;
				}
				if (name.equals("forge")) {
					forge(context, "menu-forge");
					continue;
				}
				context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
				context.waitTicks(10);
				switch (name) {
					case "planner" -> planner(context, "menu-planner");
					case "GAME", "GERMAN", "ENGLISH" -> context.runOnClient(client -> RngConfig.get().language = name);
					case "narrow" -> {
						// What of the menu does not fit into a page, from the narrowest to the widest.
						for (int width = 222; width <= 462; width += 8) {
							int page = width;
							context.computeOnClient(client -> menu(client).tooNarrow(page)).forEach(line -> System.out.println("NARROW " + page + " | " + line));
						}
					}
					case "singularity" -> {
						// A clock that stands still at the moment wanted: drawing without a graphics card is slow.
						java.util.concurrent.atomic.AtomicLong now = new java.util.concurrent.atomic.AtomicLong(1_000_000_000L);
						context.runOnClient(client -> {
							dev.rngdropfx.fx.SceneTime.setSourceForTest(now::get);
							menu(client).openTab("phoenix");
							menu(client).preview().playPhoenix(dev.rngdropfx.command.RngCommands.phoenixSample(), 1, true);
						});
						context.waitTicks(20);
						for (float time : new float[] {7.45F, 12.15F, 24.6F}) {
							now.set(1_000_000_000L + (long) (time * 1.0E9F));
							context.waitTicks(2);
							context.takeScreenshot("menu-singularity-" + time);
						}
						context.getInput().setCursorPos(760, 420);
						context.getInput().scroll(-8);
						context.waitTicks(14);
						context.takeScreenshot("menu-singularity-switch");
						context.runOnClient(client -> dev.rngdropfx.fx.SceneTime.setSourceForTest(null));
					}
					case "film-look" -> {
						// The switch for the film look with what the check of the colours says below it.
						context.runOnClient(client -> menu(client).openTab("voidgloom"));
						context.waitTicks(10);
						context.getInput().setCursorPos(760, 420);
						for (int i = 1; i <= 3; i++) {
							context.getInput().scroll(-6);
							context.waitTicks(14);
							context.takeScreenshot("menu-film-look-" + i);
						}
					}
					case "preview-scatha", "preview-tiki" -> {
						// The previews of two films in the menu, at moments a second apart.
						java.util.concurrent.atomic.AtomicLong now = new java.util.concurrent.atomic.AtomicLong(1_000_000_000L);
						boolean scatha = name.endsWith("scatha");
						context.runOnClient(client -> {
							dev.rngdropfx.fx.SceneTime.setSourceForTest(now::get);
							menu(client).openTab(scatha ? "scatha" : "tiki");
							if (scatha) {
								menu(client).preview().playScatha(dev.rngdropfx.command.RngCommands.scathaSample(), 1);
							} else {
								menu(client).preview().playTiki(dev.rngdropfx.command.RngCommands.tikiSample(3), 1);
							}
						});
						context.waitTicks(30);
						for (float time : new float[] {1.0F, 3.0F, 4.5F, 6.6F, 7.9F, 9.0F}) {
							now.set(1_000_000_000L + (long) (time * 1.0E9F));
							context.waitTicks(2);
							context.takeScreenshot("menu-" + name + "-" + time);
						}
						context.runOnClient(client -> dev.rngdropfx.fx.SceneTime.setSourceForTest(null));
					}
					case "cursor" -> {
						// Its two shapes: over the text field of the search, and over the page.
						context.getInput().setCursorPos(980, 72);
						context.waitTicks(3);
						context.takeScreenshot("menu-cursor-text");
						context.getInput().setCursorPos(700, 300);
						context.waitTicks(3);
						context.takeScreenshot("menu-cursor-arrow");
					}
					default -> {
						// "clips+3": the page, and three more pictures further down.
						int plus = name.indexOf('+');
						String page = plus < 0 ? name : name.substring(0, plus);
						if (page.startsWith("search:")) {
							context.getInput().typeChars(page.substring(7));
						} else {
							context.runOnClient(client -> menu(client).openTab(page));
						}
						context.waitTicks(12);
						context.takeScreenshot("menu-" + page.replace(':', '-'));
						for (int i = 1; plus >= 0 && i <= Integer.parseInt(name.substring(plus + 1)); i++) {
							context.getInput().pressKey(GLFW.GLFW_KEY_PAGE_DOWN);
							context.waitTicks(12);
							context.takeScreenshot("menu-" + page.replace(':', '-') + "-" + i);
						}
					}
				}
				context.runOnClient(client -> client.gui.screen().onClose());
				context.waitTicks(3);
			}
		}
	}

	/** The settings button in Mod Menu, if that mod is there: it opens the page with the switches and comes back. */
	private static void modMenu(ClientGameTestContext context) {
		context.runOnClient(client -> client.gui.setScreen(modList()));
		context.waitTicks(10);
		context.takeScreenshot("menu-modmenu-list");
		context.runOnClient(client -> {
			Object list = client.gui.screen();
			try {
				if (!(boolean) list.getClass().getMethod("getModHasConfigScreen", String.class).invoke(list, "rngdropfx")) {
					throw new AssertionError("Mod Menu knows no settings of this mod");
				}
				list.getClass().getMethod("safelyOpenConfigScreen", String.class).invoke(list, "rngdropfx");
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
			menu(client);
		});
		context.getInput().setCursorPos(760, 420);
		context.waitTicks(12);
		context.takeScreenshot("menu-modmenu-settings");
		context.runOnClient(client -> client.gui.screen().onClose());
		context.waitTicks(6);
		context.runOnClient(client -> {
			if (client.gui.screen() == null || !client.gui.screen().getClass().getName().endsWith("ModsScreen")) {
				throw new AssertionError("closing the settings did not lead back to Mod Menu: " + client.gui.screen());
			}
			client.gui.setScreen(null);
		});
		context.waitTicks(3);
	}

	private static net.minecraft.client.gui.screens.Screen modList() {
		try {
			return (net.minecraft.client.gui.screens.Screen) Class.forName("com.terraformersmc.modmenu.gui.ModsScreen")
					.getConstructor(net.minecraft.client.gui.screens.Screen.class).newInstance((Object) null);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Mod Menu is not installed", e);
		}
	}

	private static RngMenuScreen menu(Minecraft client) {
		if (client.gui.screen() instanceof RngMenuScreen menu) {
			return menu;
		}
		throw new AssertionError("the menu is not open");
	}

	/** A half finished Hyperion as Hypixel would hand it out. */
	static ItemStack hyperion() {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "HYPERION");
		tag.putString("uuid", "00000000-0000-0000-0000-000000000001");
		tag.putInt("hot_potato_count", 12);
		tag.putInt("rarity_upgrades", 1);
		tag.putInt("upgrade_level", 5);
		tag.putString("modifier", "heroic");
		CompoundTag enchants = new CompoundTag();
		for (String id : List.of("smite", "cleave", "cubism", "ender_slayer", "giant_killer", "impaling", "life_steal", "thunderlord", "vampirism")) {
			enchants.putInt(id, 5);
		}
		for (String id : List.of("critical", "sharpness", "ultimate_wise", "looting_new", "experience", "scavenger")) {
			enchants.putInt(id, id.equals("critical") || id.equals("sharpness") ? 6 : 4);
		}
		enchants.putInt("first_strike", 5);
		enchants.putInt("champion", 10);
		tag.put("enchantments", enchants);
		CompoundTag gems = new CompoundTag();
		gems.putString("SAPPHIRE_0", "PERFECT");
		tag.put("gems", gems);
		ItemStack stack = new ItemStack(Items.IRON_SWORD);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("Heroic Hyperion ").withStyle(ChatFormatting.LIGHT_PURPLE));
		List<Component> lore = new ArrayList<>();
		lore.add(Component.literal("Damage: ").withStyle(ChatFormatting.GRAY).append(Component.literal("+345").withStyle(ChatFormatting.RED)));
		lore.add(Component.empty());
		lore.add(Component.literal("Ultimate Wise V").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
				.append(Component.literal(", Champion X, Cleave V").withStyle(style -> style.withColor(ChatFormatting.BLUE).withBold(false))));
		lore.add(Component.literal("Critical VII, Cubism V, Ender Slayer VII").withStyle(ChatFormatting.BLUE));
		lore.add(Component.literal("First Strike V, Giant Killer VII, Looting IV").withStyle(ChatFormatting.BLUE));
		lore.add(Component.literal("Sharpness VII, Smite VII, Vampirism VI").withStyle(ChatFormatting.BLUE));
		stack.set(DataComponents.LORE, new ItemLore(lore));
		return stack;
	}

	/** An enchanted book at its highest level. */
	private static ItemStack book() {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "ENCHANTED_BOOK");
		CompoundTag enchants = new CompoundTag();
		enchants.putInt("critical", 7);
		tag.put("enchantments", enchants);
		ItemStack stack = new ItemStack(Items.ENCHANTED_BOOK);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("Enchanted Book").withStyle(ChatFormatting.GOLD));
		stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Critical VII").withStyle(ChatFormatting.BLUE),
				Component.literal("Increases Critical Damage by 100%.").withStyle(ChatFormatting.GRAY), Component.empty(),
				Component.literal("LEGENDARY").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))));
		return stack;
	}

	/** The tooltip of a real item in the inventory, with its maxed enchantments in every look. */
	static void tooltip(ClientGameTestContext context, String name) {
		context.runOnClient(client -> {
			client.player.getInventory().setItem(9, hyperion());
			client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player));
		});
		context.waitTicks(4);
		// The first slot of the inventory's upper row.
		context.getInput().setCursorPos(640 - 176 + 32, 360 - 166 + 184);
		for (TextFx.Effect effect : List.of(TextFx.Effect.CHROMA, TextFx.Effect.SHINE)) {
			context.runOnClient(client -> {
				RngConfig.get().maxLook.effect = effect.name();
				RngConfig.get().nearLook.motion = effect == TextFx.Effect.SHINE ? "BOUNCE" : "NONE";
			});
			context.waitTicks(3);
			context.takeScreenshot(name + "-" + effect.name().toLowerCase(java.util.Locale.ROOT));
		}
		if (System.getProperty("rngdropfx.menushots", "").contains("book")) {
			context.runOnClient(client -> {
				RngConfig.get().maxLook.effect = "CHROMA";
			RngConfig.get().nearLook.motion = "NONE";
				client.player.getInventory().setItem(9, book());
			});
			context.waitTicks(3);
			context.takeScreenshot(name + "-book");
		}
		context.runOnClient(client -> {
			RngConfig.get().maxLook.effect = "CHROMA";
			RngConfig.get().nearLook.motion = "NONE";
			client.player.getInventory().setItem(9, ItemStack.EMPTY);
			client.gui.setScreen(null);
		});
		context.waitTicks(2);
	}

	/** The item planner with the menu open: an item looked up, one read from the hand, its options and the price order. */
	static void planner(ClientGameTestContext context, String name) {
		context.runOnClient(client -> menu(client).openTab("planner"));
		context.waitTicks(10);
		context.takeScreenshot(name + "-empty");
		int steps = context.computeOnClient(client -> menu(client).planItem("Divan's Drill"));
		System.out.println("RNG Drop FX test: Divan's Drill steps " + steps);
		if (context.computeOnClient(client -> SkyblockItemIndex.state() == SkyblockItemIndex.State.READY)) {
			if (steps < 18) {
				throw new AssertionError("the planner found too little for Divan's Drill: " + steps);
			}
			if (!context.computeOnClient(client -> ItemPlans.all().isEmpty() && ItemPlans.isDraft(ItemPlans.selected()))) {
				throw new AssertionError("an item that was only looked up was kept");
			}
			context.waitTicks(60);
			context.takeScreenshot(name + "-drill");
			ItemPlans.Read read = context.computeOnClient(client -> ItemPlans.read(hyperion()));
			if (read != ItemPlans.Read.DONE) {
				throw new AssertionError("the Hyperion was not read: " + read);
			}
		}
		context.waitTicks(60);
		context.takeScreenshot(name + "-held");
		context.runOnClient(client -> menu(client).openPlanOptions("ultimate"));
		context.getInput().setCursorPos(700, 420);
		context.getInput().scroll(-8);
		context.waitTicks(14);
		context.takeScreenshot(name + "-steps");
		context.getInput().scroll(-9);
		context.waitTicks(14);
		context.takeScreenshot(name + "-options");
		context.getInput().scroll(-40);
		context.waitTicks(14);
		context.takeScreenshot(name + "-enchants");
	}

	private static net.minecraft.world.item.ItemStack forgeItem(net.minecraft.world.item.Item item, String name, String... lore) {
		net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(item);
		stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(name));
		List<Component> lines = new java.util.ArrayList<>();
		for (String line : lore) {
			lines.add(Component.literal(line));
		}
		stack.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(lines));
		return stack;
	}

	/** Opens a chest that looks like the Forge's menu. */
	private static void openForge(ClientGameTestContext context, net.minecraft.world.item.ItemStack... slots) {
		context.runOnClient(client -> {
			net.minecraft.world.SimpleContainer chest = new net.minecraft.world.SimpleContainer(54);
			for (int i = 0; i < slots.length; i++) {
				chest.setItem(10 + i, slots[i]);
			}
			net.minecraft.world.inventory.ChestMenu menu = net.minecraft.world.inventory.ChestMenu.sixRows(78, client.player.getInventory(), chest);
			client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.ContainerScreen(menu, client.player.getInventory(),
					Component.literal("The Forge")));
		});
		context.waitTicks(8);
		context.runOnClient(client -> client.gui.setScreen(null));
	}

	/** The Forge: its menu is read, the reminder comes when a process ends, and the page shows what runs and what pays. */
	static void forge(ClientGameTestContext context, String name) {
		net.minecraft.world.item.Item furnace = net.minecraft.world.item.Items.FURNACE;
		net.minecraft.world.item.ItemStack titanium = context.computeOnClient(client -> forgeItem(furnace, "§6Refined Titanium", "Time Remaining: 3h 12m 5s"));
		net.minecraft.world.item.ItemStack plate = context.computeOnClient(client -> forgeItem(furnace, "§9Mithril Plate", "Time Remaining: 6s"));
		net.minecraft.world.item.ItemStack mole = context.computeOnClient(client -> forgeItem(furnace, "§7[Lvl 1] §6Mole", "Time Remaining: 1d 4h"));
		net.minecraft.world.item.ItemStack empty = context.computeOnClient(client -> forgeItem(furnace, "§aSlot #4", "View and start forge", "Click to select a process!"));
		net.minecraft.world.item.ItemStack locked = context.computeOnClient(client -> forgeItem(furnace, "§cSlot #7", "Requires Heart of the Mountain Tier 7!"));
		openForge(context, titanium, plate, mole, empty, empty, empty, locked);
		int running = context.computeOnClient(client -> dev.rngdropfx.forge.ForgeState.processes().size());
		int slots = context.computeOnClient(client -> dev.rngdropfx.forge.ForgeState.unlocked());
		if (running != 3 || slots != 6) {
			throw new AssertionError("the Forge's menu was read wrong: " + running + " running, " + slots + " slots");
		}
		boolean shown = false;
		for (int i = 0; i < 60 && !shown; i++) {
			context.waitTicks(5);
			shown = context.computeOnClient(client -> dev.rngdropfx.forge.ForgeReminder.INSTANCE.showing());
		}
		if (!shown) {
			throw new AssertionError("no reminder came when the Mithril Plate was done");
		}
		context.waitTicks(12);
		context.takeScreenshot(name + "-reminder");
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).openTab("forge"));
		context.waitTicks(80);
		context.takeScreenshot(name + "-page");
		context.getInput().setCursorPos(760, 420);
		context.getInput().scroll(-9);
		context.waitTicks(14);
		context.takeScreenshot(name + "-list");
		int found = context.computeOnClient(client -> menu(client).showForge("drill motor", "Drill Motor"));
		if (found != 1) {
			throw new AssertionError("the search for the Drill Motor found " + found + " recipes");
		}
		context.waitTicks(20);
		context.takeScreenshot(name + "-sum");
		context.runOnClient(client -> menu(client).showForge("", null));
		context.waitTicks(4);
		context.getInput().scroll(-60);
		context.waitTicks(16);
		context.takeScreenshot(name + "-reminder-settings");
		context.runOnClient(client -> client.gui.setScreen(null));
		forgePlan(context, name);
	}

	/** The forge planner: a DR-X655 out of a DR-X555, with some of it in the inventory and some typed in. */
	static void forgePlan(ClientGameTestContext context, String name) {
		context.runOnClient(client -> {
			var server = client.getSingleplayerServer();
			java.util.UUID id = client.player.getUUID();
			server.execute(() -> {
				net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
				tag.putString("id", "ENCHANTED_DIAMOND_BLOCK");
				net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_BLOCK, 12);
				stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
				server.getPlayerList().getPlayer(id).getInventory().setItem(20, stack);
			});
		});
		context.waitTicks(10);
		context.runOnClient(client -> client.player.connection.sendCommand("rngmation"));
		context.waitTicks(10);
		context.runOnClient(client -> menu(client).openTab("forge_plan"));
		context.waitTicks(14);
		context.takeScreenshot(name + "-plan-empty");
		context.runOnClient(client -> {
			menu(client).planForge("Titanium Drill DR-X655");
			dev.rngdropfx.forge.ForgePlans.store("PLASMA", 20);
			dev.rngdropfx.forge.ForgePlans.store("REFINED_TITANIUM", 10);
			dev.rngdropfx.forge.ForgePlans.store("CORLEONITE", 30);
			RngConfig.get().forgePlanHud = true;
		});
		context.waitTicks(20);
		String diamonds = context.computeOnClient(client -> dev.rngdropfx.forge.ForgePlans.result().base().stream()
				.filter(piece -> piece.id().equals("ENCHANTED_DIAMOND_BLOCK")).map(piece -> piece.have() + "/" + piece.needed()).findFirst().orElse("none"));
		if (!diamonds.equals("12/30")) {
			throw new AssertionError("the plan for the DR-X655 needs 30 Enchanted Diamond Blocks and 12 are in the inventory, but it says " + diamonds);
		}
		context.waitTicks(40);
		context.takeScreenshot(name + "-plan");
		context.getInput().setCursorPos(760, 420);
		for (int i = 1; i <= 3; i++) {
			context.getInput().scroll(-9);
			context.waitTicks(14);
			context.takeScreenshot(name + "-plan-" + i);
		}
		// A row takes the amount that lies in the sacks.
		java.util.Map<String, Integer> before = context.computeOnClient(client -> java.util.Map.copyOf(RngConfig.get().forgePlanHave));
		int[] row = context.computeOnClient(client -> {
			int[] point = menu(client).forgePlanRow();
			int scale = client.getWindow().getGuiScale();
			return point == null ? null : new int[] {point[0] * scale, point[1] * scale};
		});
		if (row == null) {
			throw new AssertionError("no row of the forge plan is in the page's window");
		}
		context.getInput().setCursorPos(row[0], row[1]);
		context.waitTicks(3);
		context.getInput().pressMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(4);
		context.getInput().typeChars("7");
		context.waitTicks(20);
		context.takeScreenshot(name + "-plan-typed");
		java.util.Map<String, Integer> after = context.computeOnClient(client -> java.util.Map.copyOf(RngConfig.get().forgePlanHave));
		if (after.equals(before) || !after.containsValue(7)) {
			throw new AssertionError("a click on a row and a typed 7 left the stock at " + after);
		}
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(10);
		context.takeScreenshot(name + "-plan-hud");
		context.runOnClient(client -> {
			RngConfig.get().forgePlanHud = false;
			RngConfig.get().forgePlanHave.clear();
			dev.rngdropfx.forge.ForgePlans.open(null);
		});
	}
}
