package dev.rngdropfx.command;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Stream;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.AreaDetector;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.detect.PhoenixPet;
import dev.rngdropfx.detect.ScathaPet;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.detect.WikiTiki;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.nucleus.NucleusDemo;
import dev.rngdropfx.stats.DropStats;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The client command {@code /rngfx}. */
public final class RngCommands {
	private static final Random RANDOM = new Random();

	private static final SuggestionProvider<FabricClientCommandSource> TIERS = (context, builder) ->
			SharedSuggestionProvider.suggest(Arrays.stream(DropTier.values()).map(tier -> tier.name().toLowerCase(Locale.ROOT)), builder);

	private static final SuggestionProvider<FabricClientCommandSource> CATEGORIES = (context, builder) ->
			SharedSuggestionProvider.suggest(Arrays.stream(DropCategory.values()).map(DropCategory::id), builder);

	private static final SuggestionProvider<FabricClientCommandSource> DRAGON_LOOT = (context, builder) ->
			SharedSuggestionProvider.suggest(Stream.concat(Stream.of("random"),
					Arrays.stream(DragonLoot.Kind.values()).map(DragonLoot.Kind::id)), builder);

	private static final SuggestionProvider<FabricClientCommandSource> JACKPOTS = (context, builder) ->
			SharedSuggestionProvider.suggest(List.of("none", "claw", "alloy", "dye"), builder);

	private RngCommands() {
	}

	public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		dispatcher.register(literal("rngfx")
				.executes(context -> help(context.getSource()))
				.then(literal("help").executes(context -> help(context.getSource())))
				.then(literal("test")
						.executes(context -> test(context.getSource(), null, null))
						.then(argument("tier", StringArgumentType.word()).suggests(TIERS)
								.executes(context -> test(context.getSource(), StringArgumentType.getString(context, "tier"), null))
								.then(argument("category", StringArgumentType.word()).suggests(CATEGORIES)
										.executes(context -> test(context.getSource(),
												StringArgumentType.getString(context, "tier"),
												StringArgumentType.getString(context, "category"))))))
				.then(literal("demo").executes(context -> demo(context.getSource())))
				.then(literal("simulate")
						.then(argument("message", StringArgumentType.greedyString())
								.executes(context -> simulate(context.getSource(), StringArgumentType.getString(context, "message")))))
				.then(literal("toggle").executes(context -> toggle(context.getSource())))
				.then(literal("reload").executes(context -> reload(context.getSource())))
				.then(literal("stats").executes(context -> stats(context.getSource())))
				.then(literal("history").executes(context -> history(context.getSource())))
				.then(literal("reset")
						.executes(context -> resetHint(context.getSource()))
						.then(literal("confirm").executes(context -> reset(context.getSource()))))
				.then(literal("area").executes(context -> area(context.getSource())))
				.then(literal("stop").executes(context -> stop(context.getSource())))
				.then(literal("menu").executes(context -> menu(context.getSource())))
				.then(literal("trophies").executes(context -> trophies(context.getSource())))
				.then(literal("hud").executes(context -> hudEditor(context.getSource())))
				.then(literal("ui").executes(context -> customUi(context.getSource(), null))
						.then(literal("on").executes(context -> customUi(context.getSource(), true)))
						.then(literal("off").executes(context -> customUi(context.getSource(), false))))
				.then(literal("cursor").executes(context -> ownCursor(context.getSource(), !RngConfig.get().ownCursor))
						.then(literal("on").executes(context -> ownCursor(context.getSource(), true)))
						.then(literal("off").executes(context -> ownCursor(context.getSource(), false))))
				.then(literal("clip").executes(context -> clip(context.getSource())))
				.then(literal("lootbox").executes(context -> {
					dev.rngdropfx.loot.LootBoxes.INSTANCE.sample(context.getSource().getClient());
					return 1;
				}))
				.then(literal("chatlog").executes(context -> chatLog(context.getSource())))
				.then(literal("report").executes(context -> report(context.getSource())))
				.then(profitCommand())
				.then(waypointCommand())
				.then(usersCommand())
				.then(literal("profile")
						.executes(context -> profileExport(context.getSource()))
						.then(literal("import").then(argument("code", StringArgumentType.greedyString())
								.executes(context -> profileImport(context.getSource(), StringArgumentType.getString(context, "code")))))
						.then(literal("undo").executes(context -> profileUndo(context.getSource()))))
				.then(plinkoCommand())
				.then(cutsceneCommand())
				.then(movieCommand())
				.then(crashCommand())
				.then(phoenixCommand())
				.then(literal("slots").executes(context -> slots(context.getSource())))
				.then(voidgloomCommand())
				.then(revenantCommand())
				.then(tarantulaCommand())
				.then(infernoCommand())
				.then(scathaCommand())
				.then(tikiCommand()));

		// The settings menu, plus shortcuts to try the bigger animations.
		dispatcher.register(literal("rngmation")
				.executes(context -> menu(context.getSource()))
				.then(literal("trophies").executes(context -> trophies(context.getSource())))
				.then(literal("clip").executes(context -> clip(context.getSource())))
				.then(plinkoCommand())
				.then(cutsceneCommand())
				.then(movieCommand())
				.then(crashCommand())
				.then(phoenixCommand())
				.then(literal("slots").executes(context -> slots(context.getSource())))
				.then(voidgloomCommand())
				.then(revenantCommand())
				.then(tarantulaCommand())
				.then(infernoCommand())
				.then(scathaCommand())
				.then(tikiCommand()));
	}

	/** The Voidgloom film: {@code core} (the default), {@code dye}, {@code upgrade} and {@code skin} cut to black; {@code small} does not. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> voidgloomCommand() {
		com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> command = literal("voidgloom")
				.executes(context -> voidgloom(context.getSource(), "core"));
		for (String drop : VOIDGLOOM_DROPS) {
			command.then(literal(drop).executes(context -> voidgloom(context.getSource(), drop)));
		}
		return command;
	}

	private static final String[] VOIDGLOOM_DROPS = {"core", "dye", "upgrade", "skin", "small"};

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> crashCommand() {
		return literal("crash")
				.executes(context -> crash(context.getSource(), DragonLoot.Kind.PET_LEGENDARY.id(), 0))
				.then(argument("loot", StringArgumentType.word()).suggests(DRAGON_LOOT)
						.executes(context -> crash(context.getSource(), StringArgumentType.getString(context, "loot"), 0))
						.then(argument("eyes", IntegerArgumentType.integer(1, SummoningEyes.ALTAR_SIZE))
								.executes(context -> crash(context.getSource(), StringArgumentType.getString(context, "loot"),
										IntegerArgumentType.getInteger(context, "eyes")))));
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> revenantCommand() {
		return literal("revenant")
				.executes(context -> revenant(context.getSource(), true))
				.then(literal("good").executes(context -> revenant(context.getSource(), true)))
				.then(literal("poor").executes(context -> revenant(context.getSource(), false)));
	}

	private static final String[] TARANTULA_DROPS = {"swatter", "mosquito", "eye"};

	/** The Tarantula film: {@code mosquito} (the default), a rarer {@code eye} or a smaller {@code swatter}. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> tarantulaCommand() {
		com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> command = literal("tarantula")
				.executes(context -> tarantula(context.getSource(), "mosquito"));
		for (String drop : TARANTULA_DROPS) {
			command.then(literal(drop).executes(context -> tarantula(context.getSource(), drop)));
		}
		return command;
	}

	private static final String[] INFERNO_DROPS = {"kelvin", "archfiend", "smoldering", "dice", "inverter", "sharpness", "dye"};

	/** The Inferno film: {@code inverter} (the default) or another drop, and with it another throw, see {@link #infernoSample}. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> infernoCommand() {
		com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> command = literal("inferno")
				.executes(context -> inferno(context.getSource(), "inverter"));
		for (String drop : INFERNO_DROPS) {
			command.then(literal(drop).executes(context -> inferno(context.getSource(), drop)));
		}
		return command;
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> scathaCommand() {
		return literal("scatha").executes(context -> scatha(context.getSource()))
				.then(literal("kill").executes(context -> {
					AnimationManager.INSTANCE.triggerScathaKill();
					send(context.getSource(), tr("rngdropfx.cmd.scatha"));
					return 1;
				}));
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> tikiCommand() {
		return literal("tiki")
				.executes(context -> tiki(context.getSource(), 4))
				.then(literal("scriptures").executes(context -> tiki(context.getSource(), 1)))
				.then(literal("bubble").executes(context -> tiki(context.getSource(), 2)))
				.then(literal("mask").executes(context -> tiki(context.getSource(), 3)))
				.then(literal("dye").executes(context -> tiki(context.getSource(), 4)));
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> plinkoCommand() {
		return literal("plinko")
				.executes(context -> plinko(context.getSource(), "alloy"))
				.then(argument("jackpot", StringArgumentType.word()).suggests(JACKPOTS)
						.executes(context -> plinko(context.getSource(), StringArgumentType.getString(context, "jackpot"))));
	}

	/** {@code waypoint [name]} puts a point; the other words go along the route, take a point back, record, or open the page. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> waypointCommand() {
		dev.rngdropfx.waypoints.WaypointGuide guide = dev.rngdropfx.waypoints.WaypointGuide.INSTANCE;
		return literal("waypoint")
				.executes(context -> say(context.getSource(), guide.put(context.getSource().getClient(), "")))
				.then(literal("add")
						.executes(context -> say(context.getSource(), guide.put(context.getSource().getClient(), "")))
						.then(argument("name", StringArgumentType.greedyString())
								.executes(context -> say(context.getSource(), guide.put(context.getSource().getClient(), StringArgumentType.getString(context, "name"))))))
				.then(literal("next").executes(context -> say(context.getSource(), guide.step(1))))
				.then(literal("back").executes(context -> say(context.getSource(), guide.step(-1))))
				.then(literal("undo").executes(context -> say(context.getSource(), guide.undo())))
				.then(literal("record").executes(context -> say(context.getSource(), guide.toggleRecording(null))))
				.then(literal("menu").executes(context -> {
					RngDropFxClient.openMenuNextTick("waypoints");
					return 1;
				}));
	}

	/** {@code users} opens the page of the players with this mod; the other words share your look, or take and give codes of friends. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> usersCommand() {
		return literal("users")
				.executes(context -> {
					RngDropFxClient.openMenuNextTick("users");
					return 1;
				})
				.then(literal("on").executes(context -> shareLook(context.getSource(), true)))
				.then(literal("off").executes(context -> shareLook(context.getSource(), false)))
				.then(literal("code").executes(context -> {
					net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(dev.rngdropfx.gui.RngMenuScreen.ownUserCode());
					return say(context.getSource(), tr("rngdropfx.users.friends.copied"));
				}))
				.then(literal("add").then(argument("code", StringArgumentType.greedyString())
						.executes(context -> say(context.getSource(), dev.rngdropfx.gui.RngMenuScreen.takeFriend(StringArgumentType.getString(context, "code"))))));
	}

	private static int shareLook(FabricClientCommandSource source, boolean on) {
		if (on && dev.rngdropfx.users.UserSync.address().isEmpty()) {
			source.sendError(prefix().append(tr(RngConfig.get().internetAccess ? "rngdropfx.users.state.none" : "rngdropfx.users.state.offline")));
			return 0;
		}
		dev.rngdropfx.users.UserSync.INSTANCE.share(on);
		return say(source, tr(on ? "rngdropfx.users.say.on" : "rngdropfx.users.say.off"));
	}

	private static int say(FabricClientCommandSource source, Component message) {
		send(source, message);
		return 1;
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> cutsceneCommand() {
		return literal("cutscene")
				.executes(context -> cutscene(context.getSource(), null))
				.then(argument("tier", StringArgumentType.word()).suggests(TIERS)
						.executes(context -> cutscene(context.getSource(), StringArgumentType.getString(context, "tier"))));
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> movieCommand() {
		return literal("movie")
				.executes(context -> movie(context.getSource(), null))
				.then(argument("tier", StringArgumentType.word()).suggests(TIERS)
						.executes(context -> movie(context.getSource(), StringArgumentType.getString(context, "tier"))));
	}

	// ----- Output helpers -----

	private static MutableComponent prefix() {
		return Component.literal("[RNG FX] ").withStyle(ChatFormatting.GOLD);
	}

	private static void send(FabricClientCommandSource source, Component message) {
		source.sendFeedback(prefix().append(message));
	}

	private static MutableComponent tr(String key, Object... args) {
		return Component.translatable(key, args);
	}

	// ----- Sub-commands -----

	private static int help(FabricClientCommandSource source) {
		send(source, tr("rngdropfx.cmd.help.title").withStyle(ChatFormatting.YELLOW));
		String[] lines = {"menu", "trophies", "profit", "waypoint", "users", "hud", "cursor", "clip", "lootbox", "chatlog", "report", "profile", "test", "demo", "plinko", "cutscene", "movie", "crash", "phoenix", "slots", "voidgloom", "revenant", "tarantula", "inferno", "scatha", "tiki", "simulate", "toggle", "reload", "stats", "history", "reset", "area", "stop"};
		for (String line : lines) {
			source.sendFeedback(Component.literal(" /rngfx " + line).withStyle(ChatFormatting.AQUA)
					.append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY))
					.append(tr("rngdropfx.cmd.help." + line).withStyle(ChatFormatting.GRAY)));
		}
		return 1;
	}

	private static int test(FabricClientCommandSource source, String tierName, String categoryName) {
		DropTier tier = tierName == null ? DropTier.CRAZY_RARE : DropTier.parse(tierName, null);
		if (tier == null) {
			source.sendError(prefix().append(tr("rngdropfx.cmd.test.bad_tier", tierName)));
			return 0;
		}
		DropCategory category;
		if (categoryName == null) {
			DropCategory[] all = DropCategory.values();
			category = all[RANDOM.nextInt(all.length)];
		} else {
			category = DropCategory.parse(categoryName, null);
			if (category == null) {
				source.sendError(prefix().append(tr("rngdropfx.cmd.test.bad_category", categoryName)));
				return 0;
			}
		}
		DropPipeline.playTest(sample(tier, category));
		send(source, tr("rngdropfx.cmd.test.played", tr(tier.translationKey()), tr(category.translationKey())));
		return 1;
	}

	private static int demo(FabricClientCommandSource source) {
		DropCategory[] categories = {DropCategory.GARDEN, DropCategory.FISHING, DropCategory.DUNGEONS,
				DropCategory.SLAYER_VOIDGLOOM, DropCategory.SLAYER_REVENANT};
		DropTier[] tiers = DropTier.values();
		for (int i = 0; i < tiers.length; i++) {
			DropPipeline.playTest(sample(tiers[i], categories[i]));
		}
		send(source, tr("rngdropfx.cmd.demo"));
		return 1;
	}

	private static int simulate(FabricClientCommandSource source, String message) {
		String legacy = message.replace('&', '§');
		DropEvent event = DropPipeline.simulate(Component.literal(legacy));
		if (event == null) {
			send(source, tr("rngdropfx.cmd.simulate.none").withStyle(ChatFormatting.RED));
		} else {
			send(source, tr("rngdropfx.cmd.simulate.found",
					Component.literal(event.itemName()).withColor(event.itemColor()),
					tr(event.tier().translationKey()),
					tr(event.category().translationKey())));
		}
		return 1;
	}

	private static int toggle(FabricClientCommandSource source) {
		RngConfig config = RngConfig.get();
		config.enabled = !config.enabled;
		RngConfig.save();
		send(source, tr(config.enabled ? "rngdropfx.cmd.toggle.on" : "rngdropfx.cmd.toggle.off"));
		return 1;
	}

	private static int reload(FabricClientCommandSource source) {
		List<String> problems = RngConfig.load();
		if (problems.isEmpty()) {
			send(source, tr("rngdropfx.cmd.reload.ok").withStyle(ChatFormatting.GREEN));
		} else {
			send(source, tr("rngdropfx.cmd.reload.problems", problems.size()).withStyle(ChatFormatting.RED));
			for (String problem : problems) {
				source.sendFeedback(Component.literal(" - " + problem).withStyle(ChatFormatting.RED));
			}
		}
		return 1;
	}

	private static int stats(FabricClientCommandSource source) {
		send(source, tr("rngdropfx.cmd.stats.title", DropStats.sessionTotal(), DropStats.total()).withStyle(ChatFormatting.YELLOW));
		boolean any = false;
		for (DropCategory category : DropCategory.values()) {
			int total = DropStats.totalCount(category);
			if (total == 0) {
				continue;
			}
			any = true;
			source.sendFeedback(Component.literal(" ").append(tr(category.translationKey()).withColor(category.color()))
					.append(Component.literal(": " + DropStats.sessionCount(category) + " / " + total).withStyle(ChatFormatting.GRAY)));
		}
		if (!any) {
			source.sendFeedback(tr("rngdropfx.cmd.stats.empty").withStyle(ChatFormatting.GRAY));
			return 1;
		}
		MutableComponent tiers = Component.literal(" ");
		for (DropTier tier : DropTier.values()) {
			tiers.append(tr(tier.translationKey()).withColor(tier.color()))
					.append(Component.literal(" " + DropStats.totalCount(tier) + "  ").withStyle(ChatFormatting.GRAY));
		}
		source.sendFeedback(tiers);
		return 1;
	}

	private static int history(FabricClientCommandSource source) {
		List<DropStats.Entry> entries = DropStats.history();
		if (entries.isEmpty()) {
			send(source, tr("rngdropfx.cmd.stats.empty").withStyle(ChatFormatting.GRAY));
			return 1;
		}
		send(source, tr("rngdropfx.cmd.history.title").withStyle(ChatFormatting.YELLOW));
		long now = System.currentTimeMillis();
		for (int i = 0; i < Math.min(10, entries.size()); i++) {
			DropStats.Entry entry = entries.get(i);
			DropTier tier = DropTier.parse(entry.tier, DropTier.RARE);
			DropCategory category = DropCategory.parse(entry.category, DropCategory.GENERAL);
			source.sendFeedback(Component.literal(" " + ago(now - entry.time) + " ").withStyle(ChatFormatting.DARK_GRAY)
					.append(Component.literal(entry.item == null ? "???" : entry.item).withColor(entry.color & 0xFFFFFF))
					.append(Component.literal(" (").withStyle(ChatFormatting.GRAY))
					.append(tr(tier.translationKey()).withColor(tier.color()))
					.append(Component.literal(", ").withStyle(ChatFormatting.GRAY))
					.append(tr(category.translationKey()).withColor(category.color()))
					.append(Component.literal(")").withStyle(ChatFormatting.GRAY)));
		}
		return 1;
	}

	private static String ago(long millis) {
		long seconds = Math.max(0L, millis / 1000L);
		if (seconds < 60) {
			return seconds + "s";
		}
		long minutes = seconds / 60;
		if (minutes < 60) {
			return minutes + "m";
		}
		long hours = minutes / 60;
		if (hours < 24) {
			return hours + "h";
		}
		return hours / 24 + "d";
	}

	private static int resetHint(FabricClientCommandSource source) {
		send(source, tr("rngdropfx.cmd.reset.hint").withStyle(ChatFormatting.YELLOW));
		return 1;
	}

	private static int reset(FabricClientCommandSource source) {
		DropStats.reset();
		send(source, tr("rngdropfx.cmd.reset.done").withStyle(ChatFormatting.GREEN));
		return 1;
	}

	private static int area(FabricClientCommandSource source) {
		AreaDetector.update(source.getClient());
		Component yes = tr("rngdropfx.cmd.yes").withStyle(ChatFormatting.GREEN);
		Component no = tr("rngdropfx.cmd.no").withStyle(ChatFormatting.RED);
		Component none = Component.literal("-").withStyle(ChatFormatting.GRAY);
		DropCategory area = AreaDetector.area();
		DropCategory slayer = AreaDetector.slayer();
		send(source, tr("rngdropfx.cmd.area.hypixel", DropPipeline.isOnHypixel() ? yes : no));
		send(source, tr("rngdropfx.cmd.area.area", area == null ? none : tr(area.translationKey()).withColor(area.color())));
		send(source, tr("rngdropfx.cmd.area.slayer", slayer == null ? none : tr(slayer.translationKey()).withColor(slayer.color())));
		if (!AreaDetector.areaText().isEmpty()) {
			source.sendFeedback(Component.literal(" " + AreaDetector.areaText().replace('\n', ' ')).withStyle(ChatFormatting.DARK_GRAY));
		}
		return 1;
	}

	private static int menu(FabricClientCommandSource source) {
		RngDropFxClient.openMenuNextTick();
		return 1;
	}

	private static int hudEditor(FabricClientCommandSource source) {
		RngDropFxClient.openHudEditorNextTick();
		return 1;
	}

	/** The mod's own mouse pointer: a command, because without a pointer its switch is hard to hit. */
	private static int ownCursor(FabricClientCommandSource source, boolean on) {
		RngConfig.get().ownCursor = on;
		RngConfig.save();
		source.sendFeedback(Component.translatable(on ? "rngdropfx.cursor.on" : "rngdropfx.cursor.off"));
		return 1;
	}

	/** The whole own HUD on, off, or the other way round (null). */
	private static int customUi(FabricClientCommandSource source, Boolean on) {
		RngConfig config = RngConfig.get();
		if (on == null || on != config.customHud) {
			// The command answers in the chat; no second line above the hotbar.
			RngDropFxClient.toggleCustomHud(net.minecraft.client.Minecraft.getInstance(), false);
		}
		source.sendFeedback(Component.translatable(config.customHud ? "rngdropfx.hud.custom_on" : "rngdropfx.hud.custom_off"));
		return 1;
	}

	/**
	 * Your own profit tracker: {@code /rngfx profit} opens its page; start [name], pause, resume, finish [name]
	 * (with a name it is saved at once, else the menu asks for one) and discard.
	 */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> profitCommand() {
		return literal("profit")
				.executes(context -> {
					RngDropFxClient.openMenuNextTick("profit_live");
					return 1;
				})
				.then(literal("stats").executes(context -> {
					RngDropFxClient.openMenuNextTick("profit_stats");
					return 1;
				}))
				.then(literal("start")
						.executes(context -> profitStart(context.getSource(), null))
						.then(argument("name", StringArgumentType.greedyString())
								.executes(context -> profitStart(context.getSource(), StringArgumentType.getString(context, "name")))))
				.then(literal("pause").executes(context -> {
					dev.rngdropfx.profit.ProfitTrackers.pause();
					send(context.getSource(), tr("rngdropfx.cmd.profit.paused"));
					return 1;
				}))
				.then(literal("resume").executes(context -> profitStart(context.getSource(), null)))
				.then(literal("finish")
						.executes(context -> profitFinish(context.getSource(), null))
						.then(argument("name", StringArgumentType.greedyString())
								.executes(context -> profitFinish(context.getSource(), StringArgumentType.getString(context, "name")))))
				.then(literal("discard").executes(context -> {
					dev.rngdropfx.profit.ProfitTrackers.resetCustom();
					send(context.getSource(), tr("rngdropfx.cmd.profit.discarded"));
					return 1;
				}));
	}

	private static int profitStart(FabricClientCommandSource source, String name) {
		dev.rngdropfx.profit.ProfitTrackers.start(name);
		send(source, tr("rngdropfx.cmd.profit.started"));
		return 1;
	}

	private static int profitFinish(FabricClientCommandSource source, String name) {
		if (dev.rngdropfx.profit.ProfitTrackers.custom() == null) {
			send(source, tr("rngdropfx.cmd.profit.none"));
			return 0;
		}
		dev.rngdropfx.profit.ProfitTrackers.finish();
		if (name != null && !name.isBlank()) {
			dev.rngdropfx.profit.ProfitSession saved = dev.rngdropfx.profit.ProfitTrackers.savePending(name);
			send(source, tr("rngdropfx.cmd.profit.saved", saved == null ? name : saved.name));
		} else {
			// Asks for a name in the menu.
			RngDropFxClient.openMenuNextTick("profit_live");
		}
		return 1;
	}

	private static int trophies(FabricClientCommandSource source) {
		RngDropFxClient.openMenuNextTick("trophies");
		return 1;
	}

	private static int profileExport(FabricClientCommandSource source) {
		String code = dev.rngdropfx.config.SettingsCode.export(RngConfig.get());
		net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(code);
		send(source, tr("rngdropfx.cmd.profile.copied", code.length()));
		source.sendFeedback(Component.literal(code).withStyle(style -> style.withColor(ChatFormatting.AQUA)
				.withClickEvent(new net.minecraft.network.chat.ClickEvent.CopyToClipboard(code))
				.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(tr("rngdropfx.cmd.profile.click")))));
		return 1;
	}

	private static int profileImport(FabricClientCommandSource source, String code) {
		dev.rngdropfx.config.SettingsCode.Decoded decoded = dev.rngdropfx.config.SettingsCode.decode(code);
		RngConfig settings = decoded.ok() ? dev.rngdropfx.config.SettingsCode.build(decoded.settings(), RngConfig.get()) : null;
		if (settings == null) {
			send(source, tr(decoded.ok() ? "rngdropfx.profile.error.broken" : decoded.error()).withStyle(ChatFormatting.RED));
			return 0;
		}
		int changes = dev.rngdropfx.config.SettingsCode.changes(RngConfig.get(), settings);
		dev.rngdropfx.config.SettingsCode.apply(settings);
		send(source, tr("rngdropfx.cmd.profile.imported", changes));
		return 1;
	}

	private static int profileUndo(FabricClientCommandSource source) {
		boolean undone = dev.rngdropfx.config.SettingsCode.undo();
		send(source, tr(undone ? "rngdropfx.profile.undone" : "rngdropfx.cmd.profile.no_undo"));
		return undone ? 1 : 0;
	}

	private static int chatLog(FabricClientCommandSource source) {
		RngConfig config = RngConfig.get();
		config.chatLog = !config.chatLog;
		RngConfig.save();
		send(source, tr(config.chatLog ? "rngdropfx.cmd.chatlog.on" : "rngdropfx.cmd.chatlog.off",
				dev.rngdropfx.detect.ChatLog.file().toString()));
		return 1;
	}

	private static int report(FabricClientCommandSource source) {
		try {
			dev.rngdropfx.detect.CheckReport.make(net.minecraft.client.Minecraft.getInstance());
			send(source, tr("rngdropfx.cmd.report.done", dev.rngdropfx.detect.CheckReport.file().toString()));
			return 1;
		} catch (java.io.IOException e) {
			RngDropFxClient.LOGGER.warn("Could not write the report", e);
			source.sendError(prefix().append(tr("rngdropfx.cmd.report.failed")));
			return 0;
		}
	}

	private static int clip(FabricClientCommandSource source) {
		RngDropFxClient.saveClip(net.minecraft.client.Minecraft.getInstance());
		return 1;
	}

	private static int plinko(FabricClientCommandSource source, String jackpot) {
		String item = switch (jackpot.toLowerCase(Locale.ROOT)) {
			case "dye", "jade", "jade_dye" -> "Jade Dye";
			case "claw", "quick_claw", "quickclaw" -> "Quick Claw";
			case "none", "no", "nothing" -> null;
			default -> "Divan's Alloy";
		};
		DropPipeline.playPlinkoTest(NucleusDemo.rewards(item));
		send(source, tr("rngdropfx.cmd.plinko"));
		return 1;
	}

	private static int cutscene(FabricClientCommandSource source, String tierName) {
		DropTier tier = tierName == null ? DropTier.PRAY_RNGESUS : DropTier.parse(tierName, null);
		if (tier == null) {
			source.sendError(prefix().append(tr("rngdropfx.cmd.test.bad_tier", tierName)));
			return 0;
		}
		DropCategory category = tier == DropTier.RNGESUS_INCARNATE ? DropCategory.DUNGEONS : DropCategory.SLAYER_VOIDGLOOM;
		DropEvent event = sample(tier, category);
		AnimationManager.INSTANCE.triggerCutscene(event, DropStats.next(event));
		send(source, tr("rngdropfx.cmd.cutscene", tr(tier.translationKey())));
		return 1;
	}

	private static int movie(FabricClientCommandSource source, String tierName) {
		DropTier tier = tierName == null ? DropTier.PRAY_RNGESUS : DropTier.parse(tierName, null);
		if (tier == null) {
			source.sendError(prefix().append(tr("rngdropfx.cmd.test.bad_tier", tierName)));
			return 0;
		}
		DropCategory category = tier == DropTier.RNGESUS_INCARNATE ? DropCategory.DUNGEONS : DropCategory.SLAYER_VOIDGLOOM;
		DropEvent event = sample(tier, category);
		AnimationManager.INSTANCE.triggerMovie(event, DropStats.next(event));
		send(source, tr("rngdropfx.cmd.movie", tr(tier.translationKey())));
		return 1;
	}

	/** Summoning Eyes the test Crash shows when none were placed. */
	public static final int DEMO_EYES = 3;

	/** @param eyes the Summoning Eyes to show; 0 = yours in this fight, or {@link #DEMO_EYES} */
	private static int crash(FabricClientCommandSource source, String lootName, int eyes) {
		DragonLoot.Kind kind = lootName.equalsIgnoreCase("random") ? randomDragonLoot() : DragonLoot.Kind.byId(lootName);
		if (kind == null) {
			source.sendError(prefix().append(tr("rngdropfx.cmd.crash.bad_loot", lootName)));
			return 0;
		}
		DropEvent event = dragonSample(kind);
		// A test: not counted, not in the album.
		AnimationManager.INSTANCE.triggerCrash(event, eyes > 0 ? eyes : AnimationManager.eyesOr(DEMO_EYES));
		send(source, tr("rngdropfx.cmd.crash", tr(kind.translationKey())));
		return 1;
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> phoenixCommand() {
		return literal("phoenix").executes(context -> phoenix(context.getSource(), RngConfig.get().phoenixSingularity))
				.then(literal("flight").executes(context -> phoenix(context.getSource(), false)))
				.then(literal("singularity").executes(context -> phoenix(context.getSource(), true)));
	}

	private static int phoenix(FabricClientCommandSource source, boolean singularity) {
		DropEvent event = phoenixSample();
		AnimationManager.INSTANCE.triggerPhoenix(event, DropStats.next(event), singularity);
		send(source, tr("rngdropfx.cmd.phoenix"));
		return 1;
	}

	/** An example Phoenix pet find, as the server would announce it. */
	private static int slots(FabricClientCommandSource source) {
		DropEvent event = slotsSample();
		AnimationManager.INSTANCE.triggerSlots(event, DropStats.next(event));
		send(source, tr("rngdropfx.cmd.slots"));
		return 1;
	}

	private static int voidgloom(FabricClientCommandSource source, String drop) {
		DropEvent event = voidgloomSample(drop);
		AnimationManager.INSTANCE.triggerVoidgloom(event, DropStats.next(event));
		send(source, tr("rngdropfx.cmd.voidgloom"));
		return 1;
	}

	private static int revenant(FabricClientCommandSource source, boolean good) {
		DropEvent event = revenantSample(good);
		AnimationManager.INSTANCE.triggerRevenant(event, DropStats.next(event), good);
		send(source, tr(good ? "rngdropfx.cmd.revenant.good" : "rngdropfx.cmd.revenant.poor"));
		return 1;
	}

	private static int tarantula(FabricClientCommandSource source, String drop) {
		DropEvent event = tarantulaSample(drop);
		AnimationManager.INSTANCE.triggerTarantula(event, DropStats.next(event));
		send(source, tr("rngdropfx.cmd.tarantula", event.itemName()));
		return 1;
	}

	private static int inferno(FabricClientCommandSource source, String drop) {
		DropEvent event = infernoSample(drop);
		AnimationManager.INSTANCE.triggerInferno(event, DropStats.next(event));
		send(source, tr("rngdropfx.cmd.inferno", event.itemName()));
		return 1;
	}

	private static int scatha(FabricClientCommandSource source) {
		DropEvent event = scathaSample();
		AnimationManager.INSTANCE.triggerScatha(event, DropStats.next(event));
		send(source, tr("rngdropfx.cmd.scatha"));
		return 1;
	}

	private static int tiki(FabricClientCommandSource source, int level) {
		DropEvent event = tikiSample(level);
		AnimationManager.INSTANCE.triggerTiki(event, DropStats.next(event));
		send(source, tr("rngdropfx.cmd.tiki", event.itemName()));
		return 1;
	}

	/** A random big dungeon drop, as the chest line of a Catacombs run shows it. */
	public static DropEvent slotsSample() {
		String[] names = {"Necron's Handle", "Implosion", "Shadow Warp", "Wither Shield", "Dark Claymore", "Giant's Sword"};
		// The tiers of the item list (December 2026 drop tables).
		DropTier[] tiers = {DropTier.RNGESUS_INCARNATE, DropTier.PRAY_RNGESUS, DropTier.PRAY_RNGESUS, DropTier.PRAY_RNGESUS,
				DropTier.PRAY_RNGESUS, DropTier.PRAY_RNGESUS};
		int[] colors = {0xAA00AA, 0xAA00AA, 0xAA00AA, 0xAA00AA, 0xFFAA00, 0xFFAA00};
		int pick = RANDOM.nextInt(names.length);
		return new DropEvent(tiers[pick], DropCategory.DUNGEONS, "RARE REWARD!", names[pick], colors[pick], "",
				"RARE REWARD! " + names[pick]);
	}

	/** A big Voidgloom Seraph drop. */
	public static DropEvent voidgloomSample() {
		return voidgloomSample("core");
	}

	/**
	 * A Voidgloom Seraph drop for the film: {@code core}, {@code dye}, {@code upgrade} or {@code skin}
	 * (the great drops), or {@code small} (an ordinary one).
	 */
	public static DropEvent voidgloomSample(String drop) {
		String bonus = "+" + (150 + RANDOM.nextInt(250)) + "% ✯ Magic Find";
		return switch (drop) {
			case "dye" -> new DropEvent(DropTier.RNGESUS_INCARNATE, DropCategory.SLAYER_VOIDGLOOM, "RNGESUS INCARNATE DROP!", "Byzantium Dye",
					0xFFAA00, bonus, "RNGESUS INCARNATE DROP! (Byzantium Dye)");
			case "upgrade" -> new DropEvent(DropTier.RNGESUS_INCARNATE, DropCategory.SLAYER_VOIDGLOOM, "RNGESUS INCARNATE DROP!",
					"Exceedingly Rare Ender Artifact Upgrade", 0xFF55FF, bonus, "RNGESUS INCARNATE DROP! (Exceedingly Rare Ender Artifact Upgrade)");
			case "skin" -> new DropEvent(DropTier.RNGESUS_INCARNATE, DropCategory.SLAYER_VOIDGLOOM, "RNGESUS INCARNATE DROP!",
					"Void Conqueror Enderman Skin", 0xFF55FF, bonus, "RNGESUS INCARNATE DROP! (Void Conqueror Enderman Skin)");
			case "small" -> new DropEvent(DropTier.CRAZY_RARE, DropCategory.SLAYER_VOIDGLOOM, "CRAZY RARE DROP!", "Pocket Espresso Machine", 0x5555FF,
					bonus, "CRAZY RARE DROP! (Pocket Espresso Machine)");
			default -> new DropEvent(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_VOIDGLOOM, "PRAY TO RNGESUS DROP!", "Judgement Core", 0xFFAA00,
					bonus, "PRAY TO RNGESUS DROP! (Judgement Core)");
		};
	}

	/** A Revenant Horror drop: a great one (the head falls off) or a small one (the blade gets stuck). */
	public static DropEvent revenantSample(boolean good) {
		String bonus = "+" + (100 + RANDOM.nextInt(300)) + "% ✯ Magic Find";
		if (good) {
			return new DropEvent(DropTier.RNGESUS_INCARNATE, DropCategory.SLAYER_REVENANT, "RNGESUS INCARNATE DROP!", "Warden Heart",
					0xFFAA00, bonus, "RNGESUS INCARNATE DROP! (Warden Heart)");
		}
		return new DropEvent(DropTier.VERY_RARE, DropCategory.SLAYER_REVENANT, "VERY RARE DROP!", "Pestilence Rune", 0x5555FF, bonus,
				"VERY RARE DROP! (Pestilence Rune)");
	}

	/** A Tarantula Broodfather drop: {@code swatter}, {@code mosquito} or {@code eye}, each rarer than the one before. */
	public static DropEvent tarantulaSample(String drop) {
		String bonus = "+" + (100 + RANDOM.nextInt(300)) + "% ✯ Magic Find";
		return switch (drop) {
			case "swatter" -> new DropEvent(DropTier.CRAZY_RARE, DropCategory.SLAYER_TARANTULA, "CRAZY RARE DROP!", "Fly Swatter", 0xAA00AA, bonus,
					"CRAZY RARE DROP! (Fly Swatter)");
			case "eye" -> new DropEvent(DropTier.RNGESUS_INCARNATE, DropCategory.SLAYER_TARANTULA, "RNGESUS INCARNATE DROP!", "Primordial Eye", 0xFFAA00, bonus,
					"RNGESUS INCARNATE DROP! (Primordial Eye)");
			default -> new DropEvent(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_TARANTULA, "PRAY TO RNGESUS DROP!", "Digested Mosquito", 0xFFAA00, bonus,
					"PRAY TO RNGESUS DROP! (Digested Mosquito)");
		};
	}

	/**
	 * An Inferno Demonlord drop, each rarer than the one before: {@code kelvin} (a 3) and {@code archfiend} (a 5) need one die,
	 * as does {@code smoldering} (a 6); {@code dice}, {@code inverter} and {@code sharpness} (6 + 6) call a second one, and
	 * {@code dye} a third.
	 */
	public static DropEvent infernoSample(String drop) {
		String bonus = "+" + (100 + RANDOM.nextInt(300)) + "% ✯ Magic Find";
		return switch (drop) {
			case "kelvin" -> new DropEvent(DropTier.RARE, DropCategory.SLAYER_INFERNO, "RARE DROP!", "Kelvin Inverter", 0x5555FF, bonus,
					"RARE DROP! (Kelvin Inverter)");
			case "smoldering" -> new DropEvent(DropTier.CRAZY_RARE, DropCategory.SLAYER_INFERNO, "CRAZY RARE DROP!", "Smoldering VI", 0xAA00AA, bonus,
					"CRAZY RARE DROP! (Smoldering VI)");
			case "sharpness" -> new DropEvent(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_INFERNO, "PRAY TO RNGESUS DROP!", "Sharpness VII", 0xFFAA00, bonus,
					"PRAY TO RNGESUS DROP! (Sharpness VII)");
			case "archfiend" -> new DropEvent(DropTier.VERY_RARE, DropCategory.SLAYER_INFERNO, "VERY RARE DROP!", "Archfiend Dice", 0x5555FF, bonus,
					"VERY RARE DROP! (Archfiend Dice)");
			case "dice" -> new DropEvent(DropTier.CRAZY_RARE, DropCategory.SLAYER_INFERNO, "CRAZY RARE DROP!", "High Class Archfiend Dice", 0xFFAA00, bonus,
					"CRAZY RARE DROP! (High Class Archfiend Dice)");
			case "dye" -> new DropEvent(DropTier.RNGESUS_INCARNATE, DropCategory.SLAYER_INFERNO, "RNGESUS INCARNATE DROP!", "Flame Dye", 0xFFAA00, bonus,
					"RNGESUS INCARNATE DROP! (Flame Dye)");
			default -> new DropEvent(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_INFERNO, "PRAY TO RNGESUS DROP!", "Subzero Inverter", 0xFFAA00, bonus,
					"PRAY TO RNGESUS DROP! (Subzero Inverter)");
		};
	}

	/** A Scatha pet drop as Hypixel announces it: the name in white, since the Scatha drops it at Common only. */
	public static DropEvent scathaSample() {
		String bonus = "+" + (100 + RANDOM.nextInt(300)) + "% ✯ Magic Find";
		return new DropEvent(DropTier.CRAZY_RARE, DropCategory.PETS, "PET DROP!", ScathaPet.NAME, ScathaPet.Rarity.COMMON.color(), bonus,
				"PET DROP! " + ScathaPet.NAME + " (" + bonus + ")");
	}

	/**
	 * A Wiki Tiki drop for a tower of this height: 1 Bobbin' Scriptures, 2 Troubled Bubble, 3 Tiki Mask,
	 * 4 Aquamarine Dye.
	 */
	public static DropEvent tikiSample(int level) {
		int row = Math.max(1, Math.min(WikiTiki.rows(), level)) - 1;
		DropTier[] tiers = {DropTier.VERY_RARE, DropTier.VERY_RARE, DropTier.PRAY_RNGESUS, DropTier.RNGESUS_INCARNATE};
		String[] headlines = {"RARE DROP!", "RARE DROP!", "CRAZY RARE DROP!", "RNGESUS INCARNATE DROP!"};
		String name = WikiTiki.row(row);
		String bonus = "+" + (100 + RANDOM.nextInt(300)) + "% ✯ Magic Find";
		return new DropEvent(tiers[row], DropCategory.FISHING, headlines[row], name, WikiTiki.rowColor(row), bonus,
				headlines[row] + " " + name + " (" + bonus + ")");
	}

	public static DropEvent phoenixSample() {
		return new DropEvent(DropTier.RNGESUS_INCARNATE, DropCategory.PETS, "PET DROP!", PhoenixPet.NAME, PhoenixPet.SPECIAL_RED, "",
				"Wow! You found a Phoenix pet!");
	}

	/** Any kind of dragon loot, every kind equally likely. */
	public static DragonLoot.Kind randomDragonLoot() {
		DragonLoot.Kind[] kinds = DragonLoot.Kind.values();
		return kinds[java.util.concurrent.ThreadLocalRandom.current().nextInt(kinds.length)];
	}

	/** An example Ender Dragon drop of this kind, as the chat would announce it. */
	public static DropEvent dragonSample(DragonLoot.Kind kind) {
		String headline = kind.isPet() ? "PET DROP!" : kind.tier().atLeast(DropTier.CRAZY_RARE) ? "CRAZY RARE DROP!" : "RARE DROP!";
		DropCategory category = kind.isPet() ? DropCategory.PETS : DropCategory.END;
		return new DropEvent(kind.tier(), category, headline, kind.sampleName(), kind.color(), "", headline + " " + kind.sampleName());
	}

	private static int stop(FabricClientCommandSource source) {
		AnimationManager.INSTANCE.clear();
		send(source, tr("rngdropfx.cmd.stop"));
		return 1;
	}

	// ----- Test drops -----

	/** A realistic example drop for every category. */
	public static DropEvent sample(DropTier tier, DropCategory category) {
		String item;
		int color;
		switch (category) {
			case SLAYER_REVENANT -> {
				item = "Warden Heart";
				color = 0xFFAA00;
			}
			case SLAYER_TARANTULA -> {
				item = "Digested Mosquito";
				color = 0xFFAA00;
			}
			case SLAYER_SVEN -> {
				item = "Overflux Capacitor";
				color = 0xAA00AA;
			}
			case SLAYER_VOIDGLOOM -> {
				item = "Judgement Core";
				color = 0xFFAA00;
			}
			case SLAYER_INFERNO -> {
				item = "High Class Archfiend Dice";
				color = 0xFFAA00;
			}
			case SLAYER_RIFTSTALKER -> {
				item = "McGrubber's Burger";
				color = 0xAA00AA;
			}
			case DUNGEONS -> {
				item = "Necron's Handle";
				color = 0xFFAA00;
			}
			case KUUDRA -> {
				item = "Wheel of Fate";
				color = 0xFFAA00;
			}
			case DIANA -> {
				item = "Minos Relic";
				color = 0xAA00AA;
			}
			case FISHING -> {
				item = "Radioactive Vial";
				color = 0xFF55FF;
			}
			case TROPHY_FISHING -> {
				item = "Golden Fish DIAMOND";
				color = 0xFFAA00;
			}
			case MINING -> {
				item = "Divan's Alloy";
				color = 0xFFAA00;
			}
			case GARDEN -> {
				item = "Cropie";
				color = 0x55FF55;
			}
			case PETS -> {
				item = "Ender Dragon";
				color = 0xFFAA00;
			}
			case END -> {
				item = "Summoning Eye";
				color = 0xAA00AA;
			}
			case CRIMSON_ISLE -> {
				item = "Vanquisher";
				color = 0xAA00AA;
			}
			case RIFT -> {
				item = "Rift Prism";
				color = 0xFF55FF;
			}
			default -> {
				item = "Recombobulator 3000";
				color = 0xFFAA00;
			}
		}
		String bonus = "+" + (100 + RANDOM.nextInt(300)) + "% ✯ Magic Find";
		return new DropEvent(tier, category, "", item, color, bonus, "Test");
	}
}
