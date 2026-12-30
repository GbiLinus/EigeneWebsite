package dev.rngdropfx.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.ui.DrawList;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * The SkyBlock sidebar (the scoreboard on the right) in the menu's look: a panel like the menu window with
 * the title on top, and every line with a small picture of what it is about: the place, the date and time,
 * the purse, bits, motes, copper, powder and the objective. Values are coloured, the red score numbers are
 * gone. Lines the mod does not know keep the server's own colours. Place and size come from the HUD
 * editor; with the setting off the game draws its own sidebar.
 */
public final class SidebarHud {
	public static final int MIN_WIDTH = 120;
	private static final int PAD = 7;
	private static final int LINE = 10;
	private static final int EMPTY = 4;
	private static final int ICON = 11;
	private static final int TITLE = 15;
	private static final Comparator<PlayerScoreEntry> ORDER = Comparator.comparingInt(PlayerScoreEntry::value).reversed()
			.thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);
	private static final Pattern LABEL_VALUE = Pattern.compile("^\\s*([A-Za-z][A-Za-z ]{1,20}):\\s*(.+?)\\s*$");
	private static final Pattern SERVER = Pattern.compile("^\\s*\\d{2}/\\d{2}/\\d{2}\\b.*");
	private static final Pattern TIME = Pattern.compile(".*\\d{1,2}:\\d{2}\\s*(am|pm).*");
	private static final Pattern DATE = Pattern.compile("^(early |late )?(spring|summer|autumn|winter) \\d+(st|nd|rd|th)$");
	/** The sidebar is read again at most this often; between, every frame draws the last one read. */
	private static final long REFRESH_NANOS = 100_000_000L;
	private static long pausedUntil = Long.MIN_VALUE;
	private static Board cachedBoard;
	private static Object cachedLevel;
	private static long cachedAt;
	/** Size of the board last read, measured once per read. */
	private static int cachedWidth;
	private static int cachedHeight;
	/** The last board drawn, laid out, and the accent colour it was laid out with. */
	private static DrawList layout;
	private static Board layoutBoard;
	private static int layoutAccent;
	private static long layoutAt;

	/** What a line is about; it decides the picture and the colour of the value. */
	enum Kind {
		SERVER(null, 0),
		DATE(() -> Items.BOOK, 0xE8E0C8),
		TIME(() -> Items.CLOCK, 0xFFE27A),
		LOCATION(() -> Items.COMPASS, 0x8FD8FF),
		PURSE(() -> Items.GOLD_INGOT, 0xFFC94A),
		BANK(() -> Items.GOLD_BLOCK, 0xFFC94A),
		BITS(() -> Items.PRISMARINE_CRYSTALS, 0x5CE1FF),
		MOTES(() -> Items.PINK_PETALS, 0xFF8AD8),
		COPPER(() -> Items.COPPER_INGOT, 0xFF9A5C),
		GEMS(() -> Items.EMERALD, 0x5CFF8A),
		POWDER(() -> Items.AMETHYST_SHARD, 0xC88CFF),
		HEAT(() -> Items.MAGMA_CREAM, 0xFF6A3C),
		COLD(() -> Items.SNOWBALL, 0x9CE8FF),
		NORTH_STARS(() -> Items.NETHER_STAR, 0xFFF6B0),
		SLAYER(() -> Items.IRON_SWORD, 0xFF6A6A),
		OBJECTIVE(() -> Items.WRITABLE_BOOK, 0xFFE27A),
		FOOTER(null, 0),
		EMPTY(null, 0),
		OTHER(null, 0);

		/** The picture, asked for only when drawn (the item list is not there in unit tests). */
		final Supplier<Item> icon;
		final int color;

		Kind(Supplier<Item> icon, int color) {
			this.icon = icon;
			this.color = color;
		}
	}

	/** One line: as the server sends it, as plain text, and what it is about. */
	record Line(Component text, String plain, Kind kind) {
	}

	/** The sidebar: its title and lines from top to bottom. */
	record Board(Component title, List<Line> lines) {
	}

	private SidebarHud() {
	}

	/** Draws this sidebar in place of the game's while the setting is on. Call once at start-up. */
	public static void install() {
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, original -> (graphics, deltaTracker) -> {
			if (!RngConfig.get().showSidebarHud()) {
				original.extractRenderState(graphics, deltaTracker);
				return;
			}
			long start = dev.rngdropfx.perf.ModProfiler.start();
			if (start < pausedUntil) {
				original.extractRenderState(graphics, deltaTracker);
				return;
			}
			try {
				render(graphics);
			} catch (RuntimeException | LinkageError e) {
				// The game's own sidebar takes its place for a while.
				dev.rngdropfx.Guard.failed("HUD SIDEBAR", e);
				pausedUntil = System.nanoTime() + 10_000_000_000L;
			}
			dev.rngdropfx.perf.ModProfiler.end(dev.rngdropfx.perf.ModProfiler.Part.SIDEBAR, start);
		});
	}

	// ----- Reading the scoreboard -----

	/**
	 * The sidebar the server shows now, or null; read at most every {@value #REFRESH_NANOS} ns, as the HUD
	 * asks for it several times per frame (size, place, drawing).
	 */
	static Board current(Minecraft minecraft) {
		if (minecraft.level == null || minecraft.player == null) {
			cachedBoard = null;
			cachedLevel = null;
			return null;
		}
		long now = System.nanoTime();
		if (cachedLevel == minecraft.level && now - cachedAt < REFRESH_NANOS) {
			return cachedBoard;
		}
		Board read = read(minecraft);
		cachedLevel = minecraft.level;
		cachedAt = now;
		if (read != null && read.equals(cachedBoard)) {
			return cachedBoard;
		}
		cachedBoard = read;
		if (cachedBoard != null) {
			cachedWidth = width(minecraft.font, cachedBoard);
			cachedHeight = height(cachedBoard);
		}
		return cachedBoard;
	}

	/** Reads the sidebar from the scoreboard (the team colour's slot first, as the game does). */
	private static Board read(Minecraft minecraft) {
		Scoreboard scoreboard = minecraft.level.getScoreboard();
		Objective objective = null;
		PlayerTeam team = scoreboard.getPlayersTeam(minecraft.player.getScoreboardName());
		if (team != null && team.getColor().isPresent()) {
			objective = scoreboard.getDisplayObjective(team.getColor().get().displaySlot());
		}
		if (objective == null) {
			objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
		}
		if (objective == null) {
			return null;
		}
		List<Line> lines = new ArrayList<>();
		scoreboard.listPlayerScores(objective).stream().filter(entry -> !entry.isHidden()).sorted(ORDER).limit(15).forEach(entry -> {
			Component text = PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName());
			// Most lines are as they were: then the last look at them holds.
			int index = lines.size();
			Line before = cachedBoard != null && index < cachedBoard.lines().size() ? cachedBoard.lines().get(index) : null;
			lines.add(before != null && before.text().equals(text) ? before : line(text));
		});
		return new Board(objective.getDisplayName(), lines);
	}

	/** The lines of the sidebar now as "KIND|text", top to bottom; for the automated client test. */
	public static List<String> describe(Minecraft minecraft) {
		Board board = current(minecraft);
		List<String> out = new ArrayList<>();
		if (board != null) {
			for (Line line : board.lines()) {
				out.add(line.kind() + "|" + line.plain());
			}
		}
		return out;
	}

	static Line line(Component text) {
		String plain = clean(text.getString());
		return new Line(text, plain, kind(plain));
	}

	/** The text without colour codes and without the invisible marks servers add to keep lines apart. */
	static String clean(String text) {
		String plain = ChatFormatting.stripFormatting(text);
		if (plain == null) {
			return "";
		}
		StringBuilder out = new StringBuilder();
		plain.codePoints().forEach(c -> {
			// Emoji outside the basic plane are markers on SkyBlock lines, never text.
			if (c < 0x10000 && !Character.isISOControl(c)) {
				out.appendCodePoint(c);
			}
		});
		return out.toString().trim();
	}

	/** What a line (plain text) is about. */
	static Kind kind(String plain) {
		if (plain.isEmpty()) {
			return Kind.EMPTY;
		}
		String lower = plain.toLowerCase(Locale.ROOT);
		if (SERVER.matcher(plain).matches()) {
			return Kind.SERVER;
		}
		if (lower.contains("hypixel.net")) {
			return Kind.FOOTER;
		}
		if (plain.startsWith("⏣") || plain.startsWith("ф")) {
			return Kind.LOCATION;
		}
		if (TIME.matcher(lower).matches()) {
			return Kind.TIME;
		}
		if (DATE.matcher(lower).matches()) {
			return Kind.DATE;
		}
		if (lower.startsWith("purse:") || lower.startsWith("piggy:")) {
			return Kind.PURSE;
		}
		if (lower.startsWith("bank:")) {
			return Kind.BANK;
		}
		if (lower.startsWith("bits:")) {
			return Kind.BITS;
		}
		if (lower.startsWith("motes:")) {
			return Kind.MOTES;
		}
		if (lower.startsWith("copper:")) {
			return Kind.COPPER;
		}
		if (lower.startsWith("gems:")) {
			return Kind.GEMS;
		}
		if (lower.contains("powder:") || lower.startsWith("mithril:") || lower.startsWith("gemstone:") || lower.startsWith("glacite:")) {
			return Kind.POWDER;
		}
		if (lower.startsWith("heat:")) {
			return Kind.HEAT;
		}
		if (lower.startsWith("cold:")) {
			return Kind.COLD;
		}
		if (lower.startsWith("north stars:")) {
			return Kind.NORTH_STARS;
		}
		if (lower.startsWith("slayer quest")) {
			return Kind.SLAYER;
		}
		if (lower.equals("objective") || lower.startsWith("objective:")) {
			return Kind.OBJECTIVE;
		}
		return Kind.OTHER;
	}

	/** "Purse: 1,234,567 (+20)" as label and value, or null if the line is no such pair. */
	static String[] labelValue(String plain) {
		Matcher matcher = LABEL_VALUE.matcher(plain);
		return matcher.matches() ? new String[] {matcher.group(1).trim(), matcher.group(2).trim()} : null;
	}

	// ----- Size -----

	/** A sidebar to place in the HUD editor when the server shows none. */
	static Board sample() {
		List<Line> lines = new ArrayList<>();
		for (String text : new String[] {"12/20/26 m12AB", "", "Late Winter 20th", "10:20pm ☽", "⏣ Village", "", "Purse: 12,345,678", "Bits: 4,280",
				"", "Objective", "Talk to the Elder", "", "www.hypixel.net"}) {
			lines.add(line(Component.literal(text)));
		}
		return new Board(Component.literal("SKYBLOCK").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), lines);
	}

	private static Board shown(Minecraft minecraft) {
		Board board = current(minecraft);
		return board == null && HudEditorScreen.isOpen() ? sample() : board;
	}

	/** Width now, before scaling; the sample's width when the server shows no sidebar. */
	static int width(Minecraft minecraft) {
		return current(minecraft) == null ? width(minecraft.font, sample()) : cachedWidth;
	}

	/** Height now, before scaling. */
	static int height(Minecraft minecraft) {
		return current(minecraft) == null ? height(sample()) : cachedHeight;
	}

	static int width(Font font, Board board) {
		int width = font.width(board.title()) + 2 * PAD + 8;
		for (Line line : board.lines()) {
			int text = switch (line.kind()) {
				case EMPTY -> 0;
				case SERVER, FOOTER -> font.width(line.plain());
				default -> font.width(line.text()) + ICON + 4;
			};
			width = Math.max(width, text + 2 * PAD);
		}
		return Math.max(MIN_WIDTH, width);
	}

	static int height(Board board) {
		int height = PAD + TITLE;
		for (Line line : board.lines()) {
			height += line.kind() == Kind.EMPTY ? EMPTY : LINE;
		}
		return height + PAD - 2;
	}

	// ----- Drawing -----

	private static void render(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || MovieHud.isHidden()) {
			return;
		}
		if (!HudEditorScreen.isOpen() && AnimationManager.INSTANCE.playsScene()) {
			return;
		}
		Board board = shown(minecraft);
		if (board == null) {
			return;
		}
		Font font = minecraft.font;
		boolean live = board == cachedBoard;
		int width = live ? cachedWidth : width(font, board);
		int height = live ? cachedHeight : height(board);
		HudLayout.Box box = HudLayout.box(HudPart.SIDEBAR, minecraft, graphics.guiWidth(), graphics.guiHeight());
		graphics.nextStratum();
		graphics.pose().pushMatrix();
		graphics.pose().translate(box.x(), box.y());
		graphics.pose().scale(box.scale(), box.scale());
		draw(graphics, font, board, width, height);
		graphics.pose().popMatrix();
	}

	static void draw(GuiGraphicsExtractor graphics, Font font, Board board, int width, int height) {
		int accent = Theme.accent();
		HudStyle.panel(graphics, 0, 0, width, height, 7);
		// The title, centred, with a band of the accent colour fading out to both sides under it.
		int band = PAD + 11;
		float half = width / 2.0F;
		float reach = half - 6.0F;
		float[] fades = {0.0F, 0.33F, 0.67F, 1.0F};
		for (int i = 0; i < fades.length - 1; i++) {
			int outer = Theme.argb(0.85F * fades[i] * fades[i], accent);
			int inner = Theme.argb(0.85F * fades[i + 1] * fades[i + 1], accent);
			Paint.fillAcross(graphics, half - reach * (1.0F - fades[i]), band, half - reach * (1.0F - fades[i + 1]), band + 1, outer, inner);
			Paint.fillAcross(graphics, half + reach * (1.0F - fades[i + 1]), band, half + reach * (1.0F - fades[i]), band + 1, inner, outer);
		}
		if (layout == null || layoutBoard != board || layoutAccent != accent && System.nanoTime() - layoutAt > REFRESH_NANOS) {
			layout = layOut(font, board, width);
			layoutBoard = board;
			layoutAccent = accent;
			layoutAt = System.nanoTime();
		}
		layout.draw(graphics, font, 1.0F);
	}

	private static DrawList layOut(Font font, Board board, int width) {
		DrawList list = new DrawList();
		list.text(board.title(), (width - font.width(board.title())) / 2, PAD, 0xFFFFFF, true);
		int y = PAD + TITLE;
		for (Line line : board.lines()) {
			if (line.kind() == Kind.EMPTY) {
				y += EMPTY;
				continue;
			}
			layOutLine(list, font, line, width, y);
			y += LINE;
		}
		return list;
	}

	private static void layOutLine(DrawList list, Font font, Line line, int width, int y) {
		switch (line.kind()) {
			case SERVER -> list.text(line.plain(), (width - font.width(line.plain())) / 2, y, Theme.TEXT_FAINT);
			case FOOTER -> {
				int accent = Theme.accent();
				list.text(line.plain(), (width - font.width(line.plain())) / 2, y, Theme.mix(Theme.TEXT_MUTED, accent, 0.5F));
			}
			default -> {
				int x = PAD;
				Kind kind = line.kind();
				if (kind.icon != null) {
					list.item(Stacks.of(kind.icon.get()), x, y - 1, 0.5625F);
				}
				x += ICON;
				String[] pair = kind == Kind.OTHER || kind == Kind.LOCATION || kind == Kind.TIME || kind == Kind.DATE ? null : labelValue(line.plain());
				if (pair != null && kind.color != 0) {
					String label = pair[0] + ": ";
					list.text(label, x, y, Theme.TEXT_SUB);
					list.text(pair[1], x + font.width(label), y, kind.color);
				} else if (kind.color != 0 && kind != Kind.OBJECTIVE && kind != Kind.SLAYER) {
					list.text(line.plain(), x, y, kind.color);
				} else if (kind == Kind.OBJECTIVE || kind == Kind.SLAYER) {
					list.text(line.plain(), x, y, Theme.mix(kind.color, Theme.accent(), 0.35F));
				} else {
					list.text(line.text(), x, y, 0xFFFFFF, true);
				}
			}
		}
	}
}
