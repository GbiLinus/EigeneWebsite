package dev.rngdropfx;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.ChatLog;
import dev.rngdropfx.detect.CheckReport;
import dev.rngdropfx.detect.DropDetector;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.PhoenixPet;
import dev.rngdropfx.detect.StyledText;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.items.ItemNames;
import dev.rngdropfx.nucleus.NucleusLoot;
import dev.rngdropfx.nucleus.NucleusReward;
import dev.rngdropfx.profit.ProfitTrackers;
import dev.rngdropfx.stats.DropStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/** Chat line in, animation out. */
public final class DropPipeline {
	/** Hypixel sometimes sends the same line twice within a moment; only the first one counts. */
	private static final long DUPLICATE_WINDOW_NANOS = 400_000_000L;

	/** After a Plinko jackpot, the same item in a normal drop message shortly after is not celebrated twice. */
	private static final long SUPPRESS_NANOS = 60_000_000_000L;

	private static String lastText = "";
	private static long lastNanos;
	private static final Map<String, Long> SUPPRESSED = new HashMap<>();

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
		if (SummoningEyes.INSTANCE.onMessage(styled.text(), playerName(), System.currentTimeMillis())) {
			heard(ChatLog.Outcome.SUMMONING_EYE, message, styled.text(), null);
			return;
		}
		DropEvent phoenix = PhoenixPet.found(styled, playerName());
		if (phoenix != null) {
			boolean accepted = DropDetector.accepts(phoenix);
			heard(accepted ? ChatLog.Outcome.DETECTED : ChatLog.Outcome.FILTERED, message, styled.text(), phoenix);
			if (accepted) {
				play(phoenix);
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
		if (event == null) {
			return;
		}
		long now = System.nanoTime();
		Long suppressedAt = SUPPRESSED.get(ItemNames.key(event.itemName()));
		if (suppressedAt != null && now - suppressedAt < SUPPRESS_NANOS) {
			return;
		}
		if (styled.text().equals(lastText) && now - lastNanos < DUPLICATE_WINDOW_NANOS) {
			return;
		}
		lastText = styled.text();
		lastNanos = now;
		play(event);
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
		DropEvent phoenix = PhoenixPet.found(styled, playerName());
		if (phoenix != null) {
			playTest(phoenix);
			return phoenix;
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

	/** A real drop: counts it, puts it in the album, clips it if wanted, and starts its animation. */
	public static void play(DropEvent event) {
		// A Wiki Tiki on the hook: a few seconds of the Tiki Tiki song, if a resource pack brings it.
		if ("RARE SPAWN!".equals(event.headline()) && event.itemName().equalsIgnoreCase("Wiki Tiki")) {
			dev.rngdropfx.fx.TikiSong.onCatch(Minecraft.getInstance());
		}
		int number = DropStats.record(event);
		boolean item = dev.rngdropfx.fx.PriceTag.isItem(event);
		dev.rngdropfx.stats.Trophies.Trophy trophy = dev.rngdropfx.stats.Trophies.record(event, number,
				item ? dev.rngdropfx.fx.PriceTag.priceName(event) : null, item ? dev.rngdropfx.fx.PriceTag.petRarity(event) : null);
		AnimationManager.INSTANCE.trigger(event, number);
		dev.rngdropfx.clips.ClipRecorder.INSTANCE.onDrop(event, trophy);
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
