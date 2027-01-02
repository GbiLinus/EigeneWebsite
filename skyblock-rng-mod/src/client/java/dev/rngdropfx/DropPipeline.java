package dev.rngdropfx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.clips.ClipRecorder;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.ChatLog;
import dev.rngdropfx.detect.CheckReport;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DragonLootWatch;
import dev.rngdropfx.detect.DragonPickup;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropDetector;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.KillWatch;
import dev.rngdropfx.detect.PetWatch;
import dev.rngdropfx.detect.PhoenixPet;
import dev.rngdropfx.detect.ScathaPet;
import dev.rngdropfx.detect.StyledText;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.items.ItemNames;
import dev.rngdropfx.loot.GroundLoot;
import dev.rngdropfx.loot.LootBoxes;
import dev.rngdropfx.nucleus.NucleusLoot;
import dev.rngdropfx.nucleus.NucleusReward;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.stats.DropStats;
import dev.rngdropfx.stats.Trophies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** Chat line in, animation out. */
public final class DropPipeline {
	/** Hypixel sometimes sends the same line twice within a moment; only the first one counts. */
	private static final long DUPLICATE_WINDOW_NANOS = 400_000_000L;

	/** After a Plinko jackpot, the same item in a normal drop message shortly after is not celebrated twice. */
	private static final long SUPPRESS_NANOS = 60_000_000_000L;

	/** Should the same find be told by two different lines, "RARE DROP!" and "has obtained", it is one find. */
	private static final long RETOLD_NANOS = 5_000_000_000L;

	private static final long TOLD_NANOS = 300_000_000_000L;
	/** When dragon loot and pets were told of that are not picked up yet. */
	private static final Map<String, List<Long>> TOLD = new HashMap<>();

	private static String lastText = "";
	private static long lastNanos;
	private static final Map<String, Long> SUPPRESSED = new HashMap<>();
	/** The last find of each item, by how the mod came to know of it. */
	private static final Map<String, Heard> RECENT = new HashMap<>();

	/** The chat told of it, it lay on the ground, or it was new in the inventory. */
	private enum Source {
		CHAT, GROUND, PICKUP;

		static Source of(String line) {
			return line.startsWith(DropDetector.ON_GROUND) ? GROUND : line.contains(" obtained ") ? PICKUP : CHAT;
		}
	}

	private record Heard(Source source, long nanos) {
	}

	/** Rare mobs whose film waits for the kill. */
	private static final KillWatch<Waiting> KILLS = new KillWatch<>();
	/** The film of a kill's loot stands for the kill: the mob's own does not follow it. */
	private static final long LOOT_MILLIS = 4_000L;
	/** Ticks between two looks at the name tags. */
	private static final int LOOK_EVERY = 4;
	private static ClientLevel killLevel;
	private static ClientLevel lastLevel;
	private static int lookIn;
	private static long lastFilmMillis;

	/** A rare spawn that is counted already and still has to be celebrated. */
	private record Waiting(DropEvent event, int number, Trophies.Trophy trophy) {
	}

	/** Stands for a Scatha, whose kill is no drop. */
	private static final Waiting SCATHA = new Waiting(ScathaPet.killed(), 0, null);

	private DropPipeline() {
	}

	/** Called for every server chat line (not for the action bar). */
	public static void onGameMessage(Component message) {
		RngConfig config = RngConfig.get();
		if (!config.enabled) {
			return;
		}
		if (config.onlyOnHypixel && !isOnHypixel()) {
			return;
		}
		StyledText styled = StyledText.of(message);
		boolean eye = SummoningEyes.INSTANCE.onMessage(styled.text(), playerName(), System.currentTimeMillis());
		DragonLootWatch.INSTANCE.heard(styled.text(), playerName());
		if (eye) {
			heard(ChatLog.Outcome.SUMMONING_EYE, message, styled.text(), null);
			return;
		}
		if (config.scathaKill && ScathaPet.isWormComing(styled.text())) {
			killLevel = Minecraft.getInstance().level;
			KILLS.watch(ScathaPet.NAME, SCATHA, System.currentTimeMillis(), true);
			return;
		}
		DropEvent named = namesYou(styled);
		if (named != null) {
			boolean accepted = DropDetector.accepts(named);
			heard(accepted ? ChatLog.Outcome.DETECTED : ChatLog.Outcome.FILTERED, message, styled.text(), named);
			if (accepted) {
				celebrate(named);
			}
			return;
		}
		if ((config.plinko || config.profitTracker) && NucleusLoot.onMessage(styled)) {
			heard(ChatLog.Outcome.NUCLEUS, message, styled.text(), null);
			return;
		}
		DropEvent event = DropDetector.detect(styled);
		if (event != null || config.chatLog || ChatLog.isCandidate(styled.text())) {
			DropEvent seen = event != null ? event : DropDetector.detectUnfiltered(styled);
			ChatLog.Outcome outcome = event != null ? ChatLog.Outcome.DETECTED : seen != null ? ChatLog.Outcome.FILTERED : ChatLog.Outcome.NOT_DETECTED;
			heard(outcome, message, styled.text(), seen);
		}
		if (event != null) {
			celebrate(event);
		}
	}

	/** Lines that tell the whole lobby what somebody found: a drop only if they name you. */
	private static DropEvent namesYou(StyledText styled) {
		DropEvent phoenix = PhoenixPet.found(styled, playerName());
		return phoenix != null ? phoenix : DragonPickup.found(styled, playerName());
	}

	/** Plays a drop unless it is one that was celebrated a moment ago. */
	private static void celebrate(DropEvent event) {
		long now = System.nanoTime();
		String key = ItemNames.key(event.itemName());
		Long suppressedAt = SUPPRESSED.get(key);
		if (suppressedAt != null && now - suppressedAt < SUPPRESS_NANOS) {
			return;
		}
		Source source = Source.of(event.message());
		if (source != Source.GROUND && event.message().equals(lastText) && now - lastNanos < DUPLICATE_WINDOW_NANOS) {
			return;
		}
		if (told(event, source, key, now)) {
			return;
		}
		RECENT.values().removeIf(heard -> now - heard.nanos() >= RETOLD_NANOS);
		Heard before = RECENT.get(key);
		if (before != null && before.source() != source) {
			return;
		}
		RECENT.put(key, new Heard(source, now));
		lastText = event.message();
		lastNanos = now;
		play(event);
	}

	/** Dragon loot or a pet that its own line already told is not celebrated again when it is picked up minutes later. */
	private static boolean told(DropEvent event, Source source, String key, long now) {
		if (event.category() != DropCategory.PETS && DragonLoot.classify(event.itemName(), event.itemColor()) == null) {
			return false;
		}
		List<Long> times = TOLD.computeIfAbsent(key, name -> new ArrayList<>());
		times.removeIf(at -> now - at >= TOLD_NANOS);
		if (source == Source.PICKUP) {
			return !times.isEmpty() && times.removeFirst() != null;
		}
		Heard before = RECENT.get(key);
		if (before == null || before.source() == source || now - before.nanos() >= RETOLD_NANOS) {
			times.add(now);
		}
		return false;
	}

	/** Notes what became of a line: for the report, and in the chat log if that is on. */
	private static void heard(ChatLog.Outcome outcome, Component message, String text, DropEvent event) {
		CheckReport.heard(outcome, message, text, event);
		if (RngConfig.get().chatLog) {
			ChatLog.record(outcome, message, text, event);
		}
	}

	/** Called every client tick: hands a finished Crystal Nucleus loot bundle to the Plinko board. */
	public static void tick() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null && minecraft.level != lastLevel) {
			lastLevel = minecraft.level;
			SummoningEyes.INSTANCE.onNewWorld();
		}
		watchKills(minecraft);
		watchLoot(minecraft);
		NucleusLoot.tick();
		List<NucleusReward> rewards = NucleusLoot.takeFinished();
		if (rewards.isEmpty() || !RngConfig.get().enabled) {
			return;
		}
		// Every run counts in the profit tracker, with or without the board.
		ProfitTrackers.Run run = ProfitTrackers.onNucleusRun(rewards);
		if (RngConfig.get().plinko) {
			playPlinko(rewards, run, false);
		}
	}

	/**
	 * A test board of the menu or the command: its jackpot plays as a test drop that is not counted and not put in the
	 * album.
	 */
	public static void playPlinkoTest(List<NucleusReward> rewards) {
		playPlinko(rewards, ProfitTrackers.Run.sample(), true);
	}

	/** Starts the Plinko board for these rewards; {@code run} is what the profit tracker made of it, or null. */
	private static void playPlinko(List<NucleusReward> rewards, ProfitTrackers.Run run, boolean test) {
		long now = System.nanoTime();
		SUPPRESSED.values().removeIf(time -> now - time > SUPPRESS_NANOS);
		for (NucleusReward reward : rewards) {
			if (reward.isJackpot() && RngConfig.get().plinkoJackpotDrop) {
				SUPPRESSED.put(ItemNames.key(reward.name()), now);
			}
		}
		AnimationManager.INSTANCE.triggerPlinko(rewards, run, test);
	}

	/**
	 * Runs a line through the detector without the Hypixel and on/off checks and plays what it finds as a
	 * test drop (not counted, not in the album). Used by {@code /rngfx simulate}.
	 *
	 * @return the detected event, or {@code null}
	 */
	public static DropEvent simulate(Component message) {
		StyledText styled = StyledText.of(message);
		if (SummoningEyes.INSTANCE.onMessage(styled.text(), playerName(), System.currentTimeMillis())) {
			return null;
		}
		DropEvent named = namesYou(styled);
		if (named != null) {
			playTest(named);
			return named;
		}
		if (NucleusLoot.onMessage(styled)) {
			return null;
		}
		DropEvent event = DropDetector.detect(styled);
		if (event != null) {
			playTest(event);
		}
		return event;
	}

	/**
	 * Plays a drop for a test or a preview (test buttons, {@code /rngfx test}, {@code demo}, {@code simulate},
	 * the scene commands, the test boards of Plinko): only the animation. It is not counted, not put in the
	 * album and not clipped; it shows the number the next real drop of this item would get.
	 */
	public static void playTest(DropEvent event) {
		AnimationManager.INSTANCE.trigger(event, DropStats.next(event));
	}

	/**
	 * A real drop: counts it, puts it in the album, clips it if wanted, and starts its animation. The film of a rare mob
	 * would be in the way of the fight, so it waits for the kill; a banner is not and comes at once.
	 */
	public static void play(DropEvent event) {
		// A Wiki Tiki on the hook: a few seconds of the Tiki Tiki song, if a resource pack brings it.
		if ("RARE SPAWN!".equals(event.headline()) && event.itemName().equalsIgnoreCase("Wiki Tiki")) {
			dev.rngdropfx.fx.TikiSong.onCatch(Minecraft.getInstance());
		}
		int number = DropStats.record(event);
		boolean item = dev.rngdropfx.fx.PriceTag.isItem(event);
		Trophies.Trophy trophy = Trophies.record(event, number,
				item ? dev.rngdropfx.fx.PriceTag.priceName(event) : null, item ? dev.rngdropfx.fx.PriceTag.petRarity(event) : null);
		if (!item && RngConfig.get().wantsCutscene(event.tier(), event.category())) {
			killLevel = Minecraft.getInstance().level;
			KILLS.watch(event.itemName(), new Waiting(event, number, trophy), System.currentTimeMillis());
			return;
		}
		boolean film = false;
		try {
			film = AnimationManager.INSTANCE.trigger(event, number);
			if (film) {
				lastFilmMillis = System.currentTimeMillis();
			}
		} finally {
			// Whatever becomes of the animation, the drop gets its clip.
			ClipRecorder.INSTANCE.onDrop(event, trophy, film);
		}
	}

	/** Looks for the name tags of the rare mobs and celebrates those that are dead. */
	private static void watchKills(Minecraft minecraft) {
		if (KILLS.isEmpty()) {
			return;
		}
		if (minecraft.level == null || minecraft.player == null || minecraft.level != killLevel) {
			KILLS.clear();
			return;
		}
		if (--lookIn > 0) {
			return;
		}
		lookIn = LOOK_EVERY;
		List<KillWatch.Sight> tags = new ArrayList<>();
		for (Entity entity : minecraft.level.entitiesForRendering()) {
			Component name = entity.getCustomName();
			if (name == null) {
				continue;
			}
			String text = StyledText.of(name).text();
			if (KILLS.concerns(text)) {
				tags.add(new KillWatch.Sight(entity.getId(), text, entity.getX(), entity.getY(), entity.getZ(), entity.tickCount * 50L));
			}
		}
		long now = System.currentTimeMillis();
		for (KillWatch.Verdict<Waiting> over : KILLS.look(now, minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ(), tags)) {
			Waiting waiting = over.what();
			if (waiting == SCATHA) {
				// Its pet has a film of its own, which stands for the kill.
				if (over.end() == KillWatch.End.KILLED && RngConfig.get().enabled && now - lastFilmMillis > LOOT_MILLIS) {
					AnimationManager.INSTANCE.onScathaKill();
				}
				continue;
			}
			if (over.end() == KillWatch.End.GONE || !RngConfig.get().enabled) {
				continue;
			}
			boolean film = false;
			if (over.end() == KillWatch.End.UNSEEN) {
				// Nobody can tell when it dies, so the fight gets no film at all.
				AnimationManager.INSTANCE.banner(waiting.event(), waiting.number());
			} else if (now - lastFilmMillis > LOOT_MILLIS) {
				film = AnimationManager.INSTANCE.trigger(waiting.event(), waiting.number());
			}
			ClipRecorder.INSTANCE.onDrop(waiting.event(), waiting.trophy(), film);
		}
	}

	/** Hypixel does not say what a dragon dropped: what you pick up after the fight is the drop. So is a pet nobody told of. */
	private static void watchLoot(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		if (!config.enabled || config.onlyOnHypixel && !isOnHypixel()) {
			return;
		}
		long now = System.currentTimeMillis();
		List<DropEvent> ground = new ArrayList<>();
		for (GroundLoot.Drop drop : LootBoxes.INSTANCE.tick(minecraft, now)) {
			if (drop.sample()) {
				AnimationManager.INSTANCE.triggerCrash(drop.event(), AnimationManager.eyesOr(3));
			} else {
				ground.add(drop.event());
			}
		}
		pickedUp(ground);
		pickedUp(DragonLootWatch.INSTANCE.tick(minecraft, now));
		pickedUp(PetWatch.INSTANCE.tick(minecraft, now));
	}

	private static void pickedUp(List<DropEvent> events) {
		for (DropEvent event : events) {
			boolean accepted = DropDetector.accepts(event);
			heard(accepted ? ChatLog.Outcome.DETECTED : ChatLog.Outcome.FILTERED, Component.literal(event.message()), event.message(), event);
			if (accepted) {
				celebrate(event);
			}
		}
	}

	/** Leaving a server: its mobs are gone. */
	public static void reset() {
		KILLS.clear();
		TOLD.clear();
		RECENT.clear();
		LootBoxes.INSTANCE.clear();
		DragonLootWatch.INSTANCE.reset();
		PetWatch.INSTANCE.reset();
		killLevel = null;
		lastLevel = null;
	}

	/** What the last rare mob's name tag looked like and how it ended, for {@code /rngfx report}. */
	public static List<String> killReport() {
		return KILLS.report();
	}

	/** Your own name, to tell your Summoning Eyes from the others'. */
	private static String playerName() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.player == null ? "" : minecraft.player.getName().getString();
	}

	public static boolean isOnHypixel() {
		ServerData server = Minecraft.getInstance().getCurrentServer();
		if (server == null || server.ip == null) {
			return false;
		}
		String ip = server.ip.toLowerCase(Locale.ROOT);
		return ip.contains("hypixel.net") || ip.contains("hypixel.io");
	}
}
