package dev.rngdropfx.tools;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.AreaDetector;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.forge.ForgeState;
import dev.rngdropfx.items.ItemData;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.profit.OwnGear;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.HitResult;

/**
 * The pickaxe ability (Pickobulus, Mining Speed Boost, ...): whether it runs, how long until it is ready again, and
 * whether you mine at all. The game says so in the chat and, if its widget is switched on, in the tab list; which
 * ability you have and what it does stands on the tool. Nothing is pressed or sent.
 */
public final class PickaxeAbility {
	public static final PickaxeAbility INSTANCE = new PickaxeAbility();

	/** The abilities of the Heart of the Mountain and their cooldown at level 1, in seconds (wiki, December 2026). */
	private static final Map<String, Integer> COOLDOWNS = Map.of("Pickobulus", 60, "Mining Speed Boost", 120, "Tunnel Vision", 120, "Maniac Miner", 120,
			"Gemstone Infusion", 120, "Sheer Force", 120);
	private static final long UNKNOWN_COOLDOWN_MS = 120_000L;
	private static final Pattern USED = Pattern.compile("^You used your (.+?) Pickaxe Ability!$");
	private static final Pattern READY = Pattern.compile("^(.+?) is now available!$");
	private static final Pattern EXPIRED = Pattern.compile("^Your (.+?) has expired!$");
	private static final Pattern WAIT = Pattern.compile("(?i)^Your (?:pickaxe )?ability is on cooldown for (\\d+)s\\.?$");
	private static final Pattern TAB_HEAD = Pattern.compile("(?i)^pickaxe ability:?$");
	private static final Pattern TAB_LINE = Pattern.compile("^(.+?):\\s*(.+)$");
	/** How often the lines of the same tool are read at most, in milliseconds. */
	private static final long LORE_MS = 1_000L;
	private static final Pattern LORE_HEAD = Pattern.compile("^Ability: (.+?)\\s+RIGHT CLICK$");
	private static final Pattern LORE_COOLDOWN = Pattern.compile("^Cooldown: ([\\d.]+)s$");
	private static final Pattern LORE_DURATION = Pattern.compile("\\bfor ([\\d.]+) ?s(?:econds)?\\b");
	/** The tab list lags behind the chat for so long. */
	private static final long TAB_LAG_MS = 5_000L;
	/** The tab list only shows whole seconds, now and then. */
	private static final long TAB_SLACK_MS = 2_500L;
	/** You mine once you worked on blocks for this many ticks, with no longer break than {@link #BREAK_MS}. */
	private static final int START_TICKS = 15;
	private static final long BREAK_MS = 3_000L;

	/** What the tool says about its ability; the times in milliseconds, 0 if it does not say. */
	record Lore(String name, long cooldown, long duration) {
	}

	/** What the screen shows. {@code progress} goes up to 1 while it loads, and down to 0 while it runs. */
	public record State(String name, boolean active, boolean ready, long remaining, float progress, long readyFor) {
	}

	private String name = "";
	private long usedAt;
	private long readyAt;
	/** Until when it runs, and how long it does in all. */
	private long activeUntil;
	private long duration;
	private long loreCooldown;
	private long loreDuration;
	private long chatAt = Long.MIN_VALUE / 4;
	/** How long it really took to load last time: perks, shards and fuel tanks make it shorter. */
	private final Map<String, Long> learned = new HashMap<>();
	private boolean inMineshaft;

	private int digTicks;
	private long dugAt = Long.MIN_VALUE / 4;
	private boolean mining;
	private CustomData toolData;
	private String toolNumber = "";
	private ItemLore toolLore;
	private long loreAt;
	private boolean tool;
	private ItemStack held = ItemStack.EMPTY;

	PickaxeAbility() {
	}

	// ----- What the game says -----

	/** A line of the chat, without colours. */
	public void onChat(String text, long now) {
		Matcher used = USED.matcher(text);
		Matcher ready = READY.matcher(text);
		Matcher expired = EXPIRED.matcher(text);
		Matcher wait = WAIT.matcher(text);
		if (used.matches()) {
			called(used.group(1));
			usedAt = now;
			readyAt = now + cooldown();
			duration = loreDuration;
			activeUntil = now + duration;
			chatAt = now;
		} else if (ready.matches() && isAbility(ready.group(1))) {
			called(ready.group(1));
			long took = now - usedAt;
			// Much sooner than expected it was reset, not loaded.
			if (took > cooldown() * 0.6 && took < cooldown() * 1.2) {
				learned.put(name, took);
			}
			readyAt = Math.min(readyAt, now);
			readyAt = now - readyAt > TAB_LAG_MS ? now : readyAt;
			activeUntil = Math.min(activeUntil, now);
			chatAt = now;
		} else if (expired.matches() && isAbility(expired.group(1))) {
			activeUntil = Math.min(activeUntil, now);
		} else if (wait.matches()) {
			remaining(Long.parseLong(wait.group(1)) * 1000L, now);
			chatAt = now;
		}
	}

	private boolean isAbility(String text) {
		return COOLDOWNS.containsKey(text) || text.equals(name);
	}

	private void called(String ability) {
		if (!ability.equals(name)) {
			name = ability;
			loreCooldown = 0L;
			loreDuration = 0L;
		}
	}

	private long cooldown() {
		Long real = learned.get(name);
		if (real != null) {
			return real;
		}
		return loreCooldown > 0L ? loreCooldown : COOLDOWNS.containsKey(name) ? COOLDOWNS.get(name) * 1000L : UNKNOWN_COOLDOWN_MS;
	}

	private void remaining(long left, long now) {
		if (Math.abs(readyAt - (now + left)) > TAB_SLACK_MS) {
			readyAt = now + left;
			if (usedAt > now || usedAt < readyAt - 2L * cooldown()) {
				// It began before anyone looked.
				usedAt = readyAt - Math.max(left, cooldown());
			}
		}
	}

	/** The lines of the tab list from top to bottom: its "Pickaxe Ability:" widget, if there is one. */
	void onTab(List<String> lines, long now) {
		if (now - chatAt < TAB_LAG_MS) {
			return;
		}
		boolean below = false;
		for (String line : lines) {
			String text = line.trim();
			if (!below) {
				below = TAB_HEAD.matcher(text).matches();
				continue;
			}
			if (text.isEmpty() || text.equalsIgnoreCase("Info")) {
				continue;
			}
			Matcher matcher = TAB_LINE.matcher(text);
			if (matcher.matches()) {
				long[] time = ForgeState.time(matcher.group(2));
				if (time != null) {
					called(matcher.group(1).trim());
					remaining(time[0], now);
				} else if (matcher.group(2).toLowerCase(Locale.ROOT).matches("available|ready")) {
					called(matcher.group(1).trim());
					readyAt = Math.min(readyAt, now);
				}
			}
			return;
		}
	}

	public void onTab(List<String> lines) {
		onTab(lines, System.currentTimeMillis());
	}

	/** Where you are: entering a Glacite Mineshaft makes it ready at once. */
	void onArea(String areaText, long now) {
		boolean mineshaft = areaText.contains("mineshaft");
		if (mineshaft && !inMineshaft) {
			readyAt = Math.min(readyAt, now);
			activeUntil = Math.min(activeUntil, now);
			chatAt = now;
		}
		inMineshaft = mineshaft;
	}

	/** The ability a mining tool's description names; null for one without. */
	static Lore lore(List<String> lines) {
		String ability = null;
		StringBuilder text = new StringBuilder();
		for (String line : lines) {
			String trimmed = line.trim();
			Matcher head = LORE_HEAD.matcher(trimmed);
			if (head.matches()) {
				ability = COOLDOWNS.containsKey(head.group(1)) ? head.group(1) : null;
				text.setLength(0);
				continue;
			}
			if (ability == null) {
				continue;
			}
			Matcher cooldown = LORE_COOLDOWN.matcher(trimmed);
			if (cooldown.matches()) {
				return new Lore(ability, millis(cooldown.group(1)), duration(text.toString()));
			}
			if (trimmed.isEmpty()) {
				break;
			}
			// A sentence may go on in the next line: "for" there, "20s" here.
			text.append(trimmed).append(' ');
		}
		return ability == null ? null : new Lore(ability, 0L, duration(text.toString()));
	}

	private static long duration(String text) {
		Matcher matcher = LORE_DURATION.matcher(text);
		return matcher.find() ? millis(matcher.group(1)) : 0L;
	}

	private static long millis(String seconds) {
		try {
			return Math.round(Double.parseDouble(seconds) * 1000.0);
		} catch (NumberFormatException e) {
			return 0L;
		}
	}

	void onTool(Lore lore) {
		if (lore != null) {
			called(lore.name());
			loreCooldown = lore.cooldown();
			loreDuration = lore.duration();
		}
	}

	// ----- What you do -----

	/** You worked on a block with a mining tool in this tick. */
	void dig(long now) {
		digTicks = now - dugAt > BREAK_MS ? 1 : digTicks + 1;
		dugAt = now;
		mining |= digTicks >= START_TICKS;
	}

	/** Whether you mine, or did until a moment ago. */
	boolean mining(long hideAfter, long now) {
		mining &= now - dugAt <= hideAfter;
		return mining;
	}

	/** Called every tick. */
	public void tick(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		if (minecraft.player == null || !config.enabled || !config.customHud || !config.pickaxeHud || config.onlyOnHypixel && !DropPipeline.isOnHypixel()) {
			mining = false;
			digTicks = 0;
			return;
		}
		long now = System.currentTimeMillis();
		lookAtTool(minecraft.player.getMainHandItem(), now);
		onArea(AreaDetector.areaText(), now);
		DropCategory area = AreaDetector.area();
		if (tool && area != DropCategory.DUNGEONS && area != DropCategory.KUUDRA && minecraft.gui.screen() == null && minecraft.options.keyAttack.isDown()
				&& minecraft.hitResult != null && minecraft.hitResult.getType() == HitResult.Type.BLOCK) {
			dig(now);
		}
	}

	private void lookAtTool(ItemStack stack, long now) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data != toolData || tool == held.isEmpty()) {
			toolData = data;
			CompoundTag tag = data == null ? null : ItemData.read(data);
			tool = tag != null && isMiningTool(stack, tag);
			held = tool ? stack.copy() : ItemStack.EMPTY;
			String number = tool ? tag.getStringOr("uuid", "") : "";
			if (!number.equals(toolNumber)) {
				toolNumber = number;
				loreAt = 0L;
			}
		}
		// A drill comes anew with every block, for its fuel. Its forty lines are read at once for another tool, else now and then.
		ItemLore lore = tool ? stack.get(DataComponents.LORE) : null;
		if (lore != null && lore != toolLore && now - loreAt >= LORE_MS) {
			toolLore = lore;
			loreAt = now;
			onTool(lore(lore.lines().stream().map(line -> ChatFormatting.stripFormatting(line.getString())).toList()));
		}
	}

	private static boolean isMiningTool(ItemStack stack, CompoundTag tag) {
		String id = tag.getStringOr("id", "");
		SkyblockItem item = SkyblockItemIndex.byId(id);
		// Drills are shards or heads to the game; the item list may not be there yet.
		return OwnGear.neverDrops(id) || (item == null || item.category().isEmpty() ? stack.is(ItemTags.PICKAXES) : item.category().equals("PICKAXE"));
	}

	// ----- For the screen -----

	/** The tool in the hand, or an empty stack. */
	public ItemStack heldTool() {
		return held;
	}

	/** What to show now; null while you do not mine or no ability is known. */
	public State shown() {
		long now = System.currentTimeMillis();
		return mining(RngConfig.get().profitHideAfter * 1000L, now) ? state(now) : null;
	}

	State state(long now) {
		if (name.isEmpty()) {
			return null;
		}
		if (now < activeUntil && duration > 0L) {
			return new State(name, true, false, activeUntil - now, (activeUntil - now) / (float) duration, 0L);
		}
		if (now >= readyAt) {
			return new State(name, false, true, 0L, 1.0F, now - readyAt);
		}
		float total = Math.max(1L, readyAt - usedAt);
		return new State(name, false, false, readyAt - now, Math.max(0.0F, Math.min(1.0F, (now - usedAt) / total)), 0L);
	}

	/** Leaving the server: whoever comes back may have waited elsewhere; the times go on. */
	public void reset() {
		mining = false;
		digTicks = 0;
		inMineshaft = false;
	}

	/** For the check report. */
	public List<String> report() {
		State state = state(System.currentTimeMillis());
		return List.of("Pickaxe ability: " + (state == null ? "unknown" : state) + ", mining: " + mining + ", tool: " + tool + ", loaded in "
				+ cooldown() + " ms, runs " + loreDuration + " ms");
	}

	/** For the tests: you mine now. */
	public void digForTest() {
		for (int i = 0; i < START_TICKS; i++) {
			dig(System.currentTimeMillis());
		}
	}
}
