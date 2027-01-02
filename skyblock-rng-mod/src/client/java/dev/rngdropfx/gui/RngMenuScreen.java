package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.command.RngCommands;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.DropSound;
import dev.rngdropfx.config.DyeLook;
import dev.rngdropfx.config.FilmQuality;
import dev.rngdropfx.config.ModLanguage;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.config.VoidgloomStyle;
import dev.rngdropfx.config.SceneDrops;
import dev.rngdropfx.detect.DragonLoot;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.detect.ItemDatabase;
import dev.rngdropfx.detect.SummoningEyes;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.AnimationPreview;
import dev.rngdropfx.fx.FilmStage;
import dev.rngdropfx.fx.TikiSong;
import dev.rngdropfx.gui.Rows.Button;
import dev.rngdropfx.gui.Rows.Row;
import dev.rngdropfx.gui.Rows.Section;
import dev.rngdropfx.gui.Rows.Status;
import dev.rngdropfx.items.IconTextures;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.loot.LootBoxMode;
import dev.rngdropfx.loot.LootBoxes;
import dev.rngdropfx.nucleus.NucleusDemo;
import dev.rngdropfx.stats.DropStats;
import dev.rngdropfx.ui.Lines;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import dev.rngdropfx.ui.UiFont;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * The settings menu, opened with {@code /rngmation}: a dark window with a sidebar, search,
 * setting cards with switches, sliders and choices, and a page to pick the accent colour.
 * Everything is drawn by the mod itself; changes are saved when the menu closes.
 */
public final class RngMenuScreen extends Screen {
	private static final java.util.Set<String> UNTRANSLATED = new java.util.TreeSet<>();
	/** More lines than the description of any page needs. */
	private static final int MOST_LINES = 8;
	/** The widest line of a tooltip. */
	private static final int TOOLTIP = 220;
	/** The top groups of the sidebar: the open page's group shows its pages, the others fold away. */
	private enum Category {
		START(Items.COMPASS, 0x6C8CFF),
		ANIMATIONS(Items.NETHER_STAR, 0xFF6BB5),
		SCENES(Items.DRAGON_HEAD, 0xB06BFF),
		AREAS(Items.GRASS_BLOCK, 0x79D65A),
		COLLECTION(Items.BOOK, 0xFFC23D),
		PROFIT(Items.GOLD_INGOT, 0xF5C542),
		WAYPOINTS(Items.LODESTONE, 0x55C8FF),
		DISPLAY(Items.GLOW_ITEM_FRAME, 0x4FA8FF),
		TOOLS(Items.ANVIL, 0x3FD9A0);

		private final Item item;
		private final int color;
		private ItemStack icon = ItemStack.EMPTY;
		private List<Tab> tabs;

		Category(Item item, int color) {
			this.item = item;
			this.color = color;
		}

		ItemStack icon() {
			return icon = icon.isEmpty() ? Stacks.of(item) : icon;
		}

		int tint() {
			return RngConfig.get().colorfulMenu ? color : Theme.accent();
		}

		String key() {
			return "rngdropfx.menu.category." + name().toLowerCase(Locale.ROOT);
		}

		/** A group of one page is that page: its header opens it, and nothing unfolds. */
		boolean single() {
			return tabs().size() == 1;
		}

		/** The pages of this group, in sidebar order; worked out once. */
		List<Tab> tabs() {
			if (tabs == null) {
				List<Tab> list = new ArrayList<>();
				for (Tab candidate : Tab.values()) {
					if (candidate.category == this) {
						list.add(candidate);
					}
				}
				tabs = List.copyOf(list);
			}
			return tabs;
		}
	}

	/**
	 * The pages, in sidebar order and grouped by {@link Category}; with colourful areas on, each has its own
	 * colour (-1: the accent from the Design tab).
	 */
	private enum Tab {
		HOME(Category.START, Items.COMPASS, 0x6C8CFF),
		GENERAL(Category.ANIMATIONS, Items.COMPARATOR, 0x6C8CFF),
		EFFECTS(Category.ANIMATIONS, Items.FIREWORK_ROCKET, 0xFF5C8A),
		SOUNDS(Category.ANIMATIONS, Items.NOTE_BLOCK, 0x22D3EE),
		CUTSCENES(Category.ANIMATIONS, Items.ENDER_EYE, 0x8A6BFF),
		CATEGORIES(Category.ANIMATIONS, Items.CHEST, 0x79D65A),
		IMAGES(Category.ANIMATIONS, Items.ITEM_FRAME, 0xC77DFF),
		DRAGON(Category.SCENES, Items.DRAGON_HEAD, 0xB04DFF),
		PHOENIX(Category.SCENES, Items.BLAZE_POWDER, 0xFF8A3D),
		DUNGEONS(Category.SCENES, Items.WITHER_SKELETON_SKULL, 0xE0475F),
		VOIDGLOOM(Category.SCENES, Items.ENDER_PEARL, 0xC64DFF),
		REVENANT(Category.SCENES, Items.ROTTEN_FLESH, 0x5FBF4A),
		TARANTULA(Category.SCENES, Items.SPIDER_EYE, 0xE0475F),
		INFERNO(Category.SCENES, Items.BLAZE_ROD, 0xFF8A3D),
		SCATHA(Category.SCENES, Items.AMETHYST_SHARD, 0xE070FF),
		TIKI(Category.SCENES, Items.TROPICAL_FISH, 0x3FA9F5),
		PLINKO(Category.SCENES, Items.AMETHYST_CLUSTER, 0xE86BFF),
		DYES(Category.SCENES, Items.DYE.magenta(), 0xFF6BB5),
		// The areas that have no scene of their own yet: see areaPage.
		SVEN(Category.AREAS, Items.BONE, 0xC9D3E0),
		RIFTSTALKER(Category.AREAS, Items.REDSTONE, 0xE0203F),
		KUUDRA(Category.AREAS, Items.MAGMA_CREAM, 0xFF8C00),
		CRIMSON_ISLE(Category.AREAS, Items.NETHERITE_SCRAP, 0xFF5555),
		ZEALOTS(Category.AREAS, Items.ENDER_EYE, 0xB04DFF),
		DIANA(Category.AREAS, Items.GOLDEN_SHOVEL, 0xF5C542),
		FISHING(Category.AREAS, Items.FISHING_ROD, 0x3FA9F5),
		TROPHY_FISHING(Category.AREAS, Items.PUFFERFISH, 0xFF7F50),
		MINING(Category.AREAS, Items.DIAMOND_PICKAXE, 0x2EE6CF),
		GARDEN(Category.AREAS, Items.WHEAT, 0x79D65A),
		RIFT(Category.AREAS, Items.AMETHYST_SHARD, 0xE070FF),
		PETS(Category.AREAS, Items.EGG, 0xFF6BB5),
		TROPHIES(Category.COLLECTION, Items.TOTEM_OF_UNDYING, 0xFFC23D),
		CLIPS(Category.COLLECTION, Items.OBSERVER, 0xF97362),
		SHARDS(Category.COLLECTION, Items.PRISMARINE_SHARD, 0x2EE6CF),
		PROFIT_LIVE(Category.PROFIT, Items.CLOCK, 0xF5C542),
		PROFIT_STATS(Category.PROFIT, Items.SPYGLASS, 0xFF8A3D),
		PROFIT_AREAS(Category.PROFIT, Items.FILLED_MAP, 0x79D65A),
		PROFIT_SAVED(Category.PROFIT, Items.WRITABLE_BOOK, 0x6C8CFF),
		WAYPOINTS(Category.WAYPOINTS, Items.LODESTONE, 0x55C8FF),
		HUD(Category.DISPLAY, Items.CLOCK, 0x4FA8FF),
		ENCHANTS(Category.DISPLAY, Items.ENCHANTED_BOOK, 0xB76BFF),
		NAME(Category.DISPLAY, Items.OAK_SIGN, 0xFF6BD5),
		USERS(Category.DISPLAY, Items.HEART_OF_THE_SEA, 0x55C8FF),
		DESIGN(Category.DISPLAY, Items.PAINTING, -1),
		PLANNER(Category.TOOLS, Items.SMITHING_TABLE, 0xF5C542),
		FORGE(Category.TOOLS, Items.LAVA_BUCKET, 0xFF7A2E),
		FORGE_PLAN(Category.TOOLS, Items.ANVIL, 0xFFA94D),
		TOOLS(Category.TOOLS, Items.SPYGLASS, 0x3FD9A0),
		COMMANDS(Category.TOOLS, Items.COMMAND_BLOCK, 0xFF8A3D),
		PERFORMANCE(Category.TOOLS, Items.REDSTONE, 0xA3E635),
		PROFILES(Category.TOOLS, Items.NAME_TAG, 0xFF7A7A);

		private final Category category;
		private final Item item;
		private final int color;
		private ItemStack icon = ItemStack.EMPTY;

		Tab(Category category, Item item, int color) {
			this.category = category;
			this.item = item;
			this.color = color;
		}

		ItemStack icon() {
			return icon = icon.isEmpty() ? Stacks.of(item) : icon;
		}

		/** The page's colour now: its own with colourful areas on, else the accent. */
		int tint() {
			return color >= 0 && RngConfig.get().colorfulMenu ? color : Theme.accent();
		}

		String key() {
			return "rngdropfx.menu.tab." + name().toLowerCase(Locale.ROOT);
		}
	}

	/** One row of the sidebar: a group's header ({@code tab} null) or a page, at a height from the list's top. */
	private record SideEntry(Category category, Tab tab, int y, int height) {
	}

	private static final String[] PREVIEW_ITEMS = {"Divan's Alloy", "Jade Dye", "Judgement Core", "Necron's Handle", "Flawless Jasper Gemstone",
			"Overflux Capacitor"};
	private static final Random RANDOM = new Random();
	private static final int HEADER = 34;
	private static final int TAB_HEIGHT_MAX = 22;
	/** Height of a group's header row in the sidebar, and the room after each group. */
	private static final int GROUP_HEIGHT = 18;
	private static final int GROUP_GAP = 3;
	private static final int RADIUS = 8;
	/** The tile with the icon in the head of a page. */
	private static final int HEAD_ICON = 28;
	private static Tab lastTab = Tab.HOME;
	/** The page last open in each group: clicking a group's header goes back there. */
	private static final Map<Category, Tab> lastInCategory = new EnumMap<>(Category.class);

	private final Screen parent;
	private final Map<Tab, List<Section>> pages = new EnumMap<>(Tab.class);
	private final Map<Tab, java.util.function.Supplier<List<Section>>> makers = new EnumMap<>(Tab.class);
	/** The microphones the page of the clips was made with. */
	private List<String> microphones = List.of();
	private final TextInput search;
	private final float[] hsv;
	private final String version;
	private Tab tab;
	private boolean dirty;

	// Focus and dragging.
	private TextInput focused;
	private Row dragging;
	private boolean draggingScrollbar;
	private double scrollbarGrab;

	// Animation state.
	private long openNanos;
	private long pageNanos;
	private long lastFrameNanos;
	private float dt;
	private float time;
	private float indicatorY = Float.NaN;
	/** Speed of the tab indicator, in pixels per second: it moves on a spring. */
	private float indicatorSpeed;
	/** The page that is swiped away while the new one comes in, and from which side the new one comes. */
	private Tab previousTab;
	private float previousScroll;
	private int pageDirection = 1;
	private final float[] tabHover = new float[Tab.values().length];
	private final float[] categoryHover = new float[Category.values().length];
	/** How far each group of the sidebar is unfolded, from 0 to 1; only the open page's group unfolds. */
	private final float[] categoryOpen = new float[Category.values().length];
	private boolean categoriesPlaced;
	/** The sidebar's rows as last laid out, for clicks. */
	private List<SideEntry> sideEntries = List.of();
	private float closeHover;
	private float testHover;
	private float demoHover;
	private float scroll;
	private final AnimationPreview preview = new AnimationPreview();
	private float scrollTarget;
	private int contentHeight;

	// Layout of the last frame, used for clicks.
	private int wx;
	private int wy;
	private int ww;
	private int wh;
	private int sideWidth;
	private boolean compact;
	private int contentLeft;
	private int contentTop;
	private int contentRight;
	private int contentBottom;
	private int tabsTop;
	private int tabHeight = TAB_HEIGHT_MAX;
	/** When the tabs do not fit the window, the sidebar scrolls: how far, and how far it can. */
	private float tabScroll;
	private int tabScrollMax;
	private int tabsBottom;
	private Tab scrolledFor;
	private int closeX;
	private int closeY;
	private int testY = -1000;
	private int demoY = -1000;
	private int searchTextLeft;
	private boolean scrollbarVisible;
	private List<Section> shown = List.of();
	private String shownQuery = "";

	// Per frame.
	private Theme.Palette palette = Theme.derive(Theme.DEFAULT_ACCENT);
	/** The colour the page is drawn in now, on its way to the page's own; -1 before the first frame. */
	private int shownTint = -1;

	private GuiGraphicsExtractor frameGraphics;
	/** In place of the game's font, for everything the menu writes. */
	private Font font;
	private int fontVersion;

	public RngMenuScreen(Screen parent) {
		super(Component.translatable("rngdropfx.menu.title"));
		this.parent = parent;
		this.font = UiFont.get();
		this.fontVersion = UiFont.version();
		this.tab = lastTab;
		this.hsv = Theme.toHsv(Theme.configuredAccent(RngConfig.get()));
		this.search = new TextInput(40, codePoint -> codePoint >= 32 && codePoint != 127, text -> searchChanged());
		this.version = FabricLoader.getInstance().getModContainer(RngDropFxClient.MOD_ID)
				.map(container -> container.getMetadata().getVersion().getFriendlyString())
				.orElse("");
	}

	@Override
	protected void init() {
		if (openNanos == 0L) {
			openNanos = System.nanoTime();
			pageNanos = openNanos;
		}
		if (makers.isEmpty()) {
			dev.rngdropfx.clips.ClipRecorder.findMicrophones();
			listPages();
		}
	}

	/** Switches to a tab by name, e.g. "images". Used by the automated client test. */
	public void openTab(String name) {
		for (Tab candidate : Tab.values()) {
			if (candidate.name().equalsIgnoreCase(name)) {
				switchTab(candidate);
				return;
			}
		}
	}

	/**
	 * The centre of the visible row with this title, in GUI coordinates, or {@code null}.
	 * Used by the automated client test to click a setting.
	 */
	public int[] locateRow(String rowTitle) {
		for (Section section : sections()) {
			for (Row row : section.rows()) {
				if (row.title.equals(rowTitle) && row.h > 0 && row.y >= contentTop && row.y + row.h <= contentBottom) {
					return new int[] {row.x + row.w / 2, row.y + row.h / 2};
				}
			}
		}
		return null;
	}

	/** The texts and controls of all pages that do not fit into a page so wide, each with the reason. Used by the automated client test. */
	public List<String> tooNarrow(int width) {
		List<String> found = new ArrayList<>();
		for (Tab page : Tab.values()) {
			String description = tr(page.key() + ".desc");
			if (!Lines.whole(description, Rows.wrap(font, description, width - HEAD_ICON - 10, MOST_LINES))) {
				found.add(page + ": the page's description is cut");
			}
			for (Section section : makers.get(page).get()) {
				for (Row row : section.rows()) {
					String problem = row.problem(this, width);
					if (problem != null) {
						found.add(page + ", " + row.title + ": " + problem);
					}
				}
			}
		}
		return found;
	}

	/**
	 * Centre of one switch of a row with two switches, e.g. 1 for "hide chat", in GUI pixels; null if the row
	 * is not visible. Used by the automated client test.
	 */
	public int[] locateSwitch(String rowTitle, int index) {
		for (Section section : sections()) {
			for (Row row : section.rows()) {
				if (row instanceof Rows.SwitchPair pair && row.title.equals(rowTitle) && row.h > 0 && row.y >= contentTop
						&& row.y + row.h <= contentBottom) {
					return pair.switchCenter(this, index);
				}
			}
		}
		return null;
	}

	/**
	 * Whether a tab's row is fully inside the sidebar, after the sidebar was scrolled to the open tab. Used by
	 * the automated client test.
	 */
	public boolean tabVisible(String name) {
		for (Tab candidate : Tab.values()) {
			if (candidate.name().equalsIgnoreCase(name)) {
				if (candidate.category != tab.category) {
					return false;
				}
				int top = tabsTop + restingTop(candidate) - Math.round(tabScroll);
				return top >= tabsTop && top + tabHeight <= tabsBottom + 1;
			}
		}
		return false;
	}

	/** The open tab's name, e.g. "TROPHIES". Used by the automated client test. */
	public String openTabName() {
		return tab.name();
	}

	/**
	 * The middle of a sidebar group's header, e.g. "collection", in GUI pixels; null when it is out of view.
	 * Used by the automated client test.
	 */
	public int[] locateCategory(String name) {
		for (SideEntry entry : sideEntries) {
			if (entry.tab() == null && entry.category().name().equalsIgnoreCase(name)) {
				int top = tabsTop + entry.y() - Math.round(tabScroll);
				if (top < tabsTop || top + entry.height() > tabsBottom) {
					return null;
				}
				return new int[] {wx + sideWidth / 2, top + entry.height() / 2};
			}
		}
		return null;
	}

	/** The current search text. Used by the automated client test. */
	public String searchText() {
		return search.value();
	}

	private void switchTab(Tab target) {
		if (!search.value().isEmpty()) {
			search.setValue("");
			searchChanged();
		}
		if (target == tab) {
			return;
		}
		previousTab = tab;
		previousScroll = scroll;
		pageDirection = target.ordinal() > tab.ordinal() ? 1 : -1;
		tab = target;
		lastTab = target;
		lastInCategory.put(target.category, target);
		scroll = 0.0F;
		scrollTarget = 0.0F;
		pageNanos = System.nanoTime();
	}

	private void searchChanged() {
		scroll = 0.0F;
		scrollTarget = 0.0F;
		previousTab = null;
		pageNanos = System.nanoTime() - 60_000_000L;
	}

	// ----- Services for the rows -----

	Font font() {
		return font;
	}

	Theme.Palette palette() {
		return palette;
	}

	float dt() {
		return dt;
	}

	float time() {
		return time;
	}

	/** Whether something between these heights is inside the page's window. */
	boolean visible(int top, int bottom) {
		return top < contentBottom && bottom > contentTop;
	}

	void changed() {
		dirty = true;
	}

	void clickSound(float pitch) {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
	}

	void startDrag(Row row) {
		dragging = row;
	}

	void focus(TextInput input) {
		if (focused != null && focused != input) {
			focused.setFocused(false);
		}
		focused = input;
		if (input != null) {
			input.setFocused(true);
		}
	}

	/** A tooltip; a long text goes on in further lines, so it never runs out of the window. */
	void tooltip(Component text, int mouseX, int mouseY) {
		if (font.width(text) <= TOOLTIP) {
			if (frameGraphics != null) {
				frameGraphics.setTooltipForNextFrame(font, text, mouseX, mouseY);
			}
			return;
		}
		List<Component> lines = new ArrayList<>();
		for (String line : Rows.wrap(font, text.getString(), TOOLTIP, 10)) {
			lines.add(Component.literal(line));
		}
		tooltipLines(lines, mouseX, mouseY);
	}

	/** A tooltip of several lines, each with its own colour. */
	void tooltipLines(List<Component> lines, int mouseX, int mouseY) {
		if (frameGraphics != null && !lines.isEmpty()) {
			frameGraphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
		}
	}

	int configuredAccent() {
		return Theme.configuredAccent(RngConfig.get());
	}

	float[] workingHsv() {
		return hsv;
	}

	/** Sets the accent colour; with {@code syncSliders} the hue, saturation and brightness sliders follow. */
	void setAccent(int rgb, boolean syncSliders) {
		RngConfig.get().themeAccent = Theme.toHex(rgb);
		if (syncSliders) {
			float[] values = Theme.toHsv(rgb);
			if (values[1] < 0.01F) {
				values[0] = hsv[0];
			}
			System.arraycopy(values, 0, hsv, 0, 3);
		}
		changed();
	}

	void setHsvChannel(int channel, float value) {
		hsv[channel] = Theme.clamp01(value);
		RngConfig.get().themeAccent = Theme.toHex(Theme.hsv(hsv[0], hsv[1], hsv[2]));
		changed();
	}

	// ----- Pages -----

	/** White boxes around the loot a dragon leaves on the ground. */
	private Section lootBoxSection(RngConfig c) {
		return new Section(section("loot_boxes"), List.of(
				toggle("loot_boxes", () -> c.lootBoxesValue() != LootBoxMode.OFF,
						v -> c.lootBoxes = (v ? LootBoxMode.DRAGONS : LootBoxMode.OFF).name()),
				new Rows.Note(tr("rngdropfx.menu.loot_boxes.note")),
				new Rows.Buttons(tr("rngdropfx.menu.test_loot_boxes"), tr("rngdropfx.menu.test_loot_boxes.tip"), List.of(
						new Button(tr("rngdropfx.menu.scene_play"), true, () -> closeAndRun(() -> LootBoxes.INSTANCE.sample(net.minecraft.client.Minecraft.getInstance())))))));
	}

	private static String tr(String key, Object... args) {
		String text = Component.translatable(key, args).getString();
		if (text.equals(key) && UNTRANSLATED.add(key)) {
			dev.rngdropfx.RngDropFxClient.LOGGER.warn("The menu has no text for {}", key);
		}
		return text;
	}

	/** The names of all pages, as {@link #openTab} takes them. */
	public static List<String> tabNames() {
		return Arrays.stream(Tab.values()).map(tab -> tab.name().toLowerCase(Locale.ROOT)).toList();
	}

	/** Texts of the menu that are missing in the language files, as far as they were asked for. Used by the automated client test. */
	public static java.util.Set<String> untranslated() {
		return UNTRANSLATED;
	}

	private static String movieSkipNote() {
		String key = RngDropFxClient.skipKeyName();
		return key.isEmpty() ? tr("rngdropfx.menu.info.movie_skip_unbound") : tr("rngdropfx.menu.info.movie_skip", key);
	}

	private static String section(String id) {
		return tr("rngdropfx.menu.section." + id);
	}

	private static Rows.Toggle toggle(String key, java.util.function.BooleanSupplier getter, Consumer<Boolean> setter) {
		return new Rows.Toggle(tr("rngdropfx.menu.option." + key), tr("rngdropfx.menu.option." + key + ".tip"), getter, setter);
	}

	private static Rows.Choice<DropTier> tierChoice(String key, java.util.function.Supplier<DropTier> getter, Consumer<DropTier> setter) {
		return new Rows.Choice<>(tr("rngdropfx.menu.option." + key), tr("rngdropfx.menu.option." + key + ".tip"),
				Arrays.asList(DropTier.values()), getter, setter, tier -> tr(tier.translationKey()), DropTier::color);
	}

	private static Rows.Slider slider(String key, double min, double max, double step, java.util.function.DoubleSupplier getter,
			java.util.function.DoubleConsumer setter, java.util.function.DoubleFunction<String> format) {
		return new Rows.Slider(tr("rngdropfx.menu.option." + key), tr("rngdropfx.menu.option." + key + ".tip"), min, max, step, getter, setter,
				format);
	}

	/** One row per animation with its fullscreen and hide-chat switches, then buttons that set all of them at once. */
	private List<Row> animationSwitches(RngConfig c) {
		List<Row> rows = new ArrayList<>();
		String fullscreen = tr("rngdropfx.menu.switch.fullscreen");
		String hideChat = tr("rngdropfx.menu.switch.hide_chat");
		for (AnimationKind kind : AnimationKind.values()) {
			rows.add(new Rows.SwitchPair(tr(kind.translationKey()), tr(kind.tipKey()),
					new Rows.SwitchPair.Switch(fullscreen, () -> c.isFullscreen(kind), v -> c.setFullscreen(kind, v)),
					new Rows.SwitchPair.Switch(hideChat, () -> c.hidesChat(kind), v -> c.setHideChat(kind, v))));
		}
		rows.add(new Rows.Buttons(tr("rngdropfx.menu.all_fullscreen"), tr("rngdropfx.menu.all_fullscreen.tip"), List.of(
				new Button(tr("rngdropfx.menu.all_on"), false, () -> setAll(c, true, true)),
				new Button(tr("rngdropfx.menu.all_off"), false, () -> setAll(c, true, false)))));
		rows.add(new Rows.Buttons(tr("rngdropfx.menu.all_hide_chat"), tr("rngdropfx.menu.all_hide_chat.tip"), List.of(
				new Button(tr("rngdropfx.menu.all_on"), false, () -> setAll(c, false, true)),
				new Button(tr("rngdropfx.menu.all_off"), false, () -> setAll(c, false, false)))));
		String key = RngDropFxClient.fullscreenKeyName();
		rows.add(new Rows.Note(key.isEmpty() ? tr("rngdropfx.menu.fullscreen_key.unbound") : tr("rngdropfx.menu.fullscreen_key", key)));
		rows.add(new Rows.Note(tr("rngdropfx.menu.animations.note")));
		return rows;
	}

	private void setAll(RngConfig c, boolean fullscreenSwitch, boolean on) {
		for (AnimationKind kind : AnimationKind.values()) {
			if (fullscreenSwitch) {
				c.setFullscreen(kind, on);
			} else {
				c.setHideChat(kind, on);
			}
		}
		changed();
	}

	/**
	 * How each page is made. A page is made when it is shown for the first time, or found by the search: all of them
	 * together take a fifth of a second the first time, and the menu would open that much later.
	 */
	private void listPages() {
		RngConfig c = RngConfig.get();

		makers.put(Tab.SVEN, () -> areaPage(c, DropCategory.SLAYER_SVEN));
		makers.put(Tab.RIFTSTALKER, () -> areaPage(c, DropCategory.SLAYER_RIFTSTALKER));
		makers.put(Tab.KUUDRA, () -> areaPage(c, DropCategory.KUUDRA));
		makers.put(Tab.CRIMSON_ISLE, () -> areaPage(c, DropCategory.CRIMSON_ISLE));
		makers.put(Tab.ZEALOTS, () -> areaPage(c, DropCategory.END));
		makers.put(Tab.DIANA, () -> areaPage(c, DropCategory.DIANA));
		makers.put(Tab.FISHING, () -> areaPage(c, DropCategory.FISHING));
		makers.put(Tab.TROPHY_FISHING, () -> areaPage(c, DropCategory.TROPHY_FISHING));
		makers.put(Tab.MINING, () -> areaPage(c, DropCategory.MINING));
		makers.put(Tab.GARDEN, () -> areaPage(c, DropCategory.GARDEN));
		makers.put(Tab.RIFT, () -> areaPage(c, DropCategory.RIFT));
		makers.put(Tab.PETS, () -> areaPage(c, DropCategory.PETS));

		makers.put(Tab.GENERAL, () -> List.of(
				new Section(section("language"), List.of(
						new Rows.Buttons(tr("rngdropfx.menu.language"), tr("rngdropfx.menu.language.tip"), languageButtons(c)))),
				new Section(section("cursor"), List.of(
						toggle("own_cursor", () -> c.ownCursor, v -> c.ownCursor = v))),
				new Section(section("master"), List.of(
						toggle("enabled", () -> c.enabled, v -> c.enabled = v),
						toggle("only_hypixel", () -> c.onlyOnHypixel, v -> c.onlyOnHypixel = v),
						new Rows.Toggle(tr("rngdropfx.menu.option.menu_button"), tr("rngdropfx.menu.option.menu_button.tip", RngDropFxClient.menuKeyName()),
								() -> c.menuButton, v -> c.menuButton = v))),
				new Section(section("tiers"), List.of(
						tierChoice("min_tier", c::minTierValue, v -> c.minTier = v.name()),
						tierChoice("totem_tier", c::totemMinTierValue, v -> c.totemMinTier = v.name()))),
				new Section(section("hud"), List.of(
						slider("hud_scale", 0.5, 2.0, 0.05, c::hudScaleValue, v -> c.hudScale = (float) v,
								v -> String.format(Locale.ROOT, "%.2f×", v)),
						slider("hud_offset", -100, 100, 1, () -> c.hudYOffset, v -> c.hudYOffset = (int) Math.round(v),
								v -> String.valueOf((int) Math.round(v))),
						slider("duration", 0.3, 3.0, 0.05, c::durationMultiplierValue, v -> c.durationMultiplier = (float) v,
								v -> String.format(Locale.ROOT, "%.2f×", v)))),
				new Section(section("animations"), animationSwitches(c)),
				new Section(section("diagnostics"), List.of(
						toggle("chat_log", () -> c.chatLog, v -> c.chatLog = v),
						new Rows.StatusList(tr("rngdropfx.menu.chat_log_status"), RngMenuScreen::chatLogStatus),
						new Rows.Buttons(tr("rngdropfx.menu.chat_log_file"), tr("rngdropfx.menu.chat_log_file.tip"), List.of(
								new Button(tr("rngdropfx.menu.clip_folder"), false, RngMenuScreen::openChatLogFolder),
								new Button(tr("rngdropfx.menu.chat_log_clear"), false, dev.rngdropfx.detect.ChatLog::clear))),
						new Rows.Note(tr("rngdropfx.menu.chat_log.note")),
						new Rows.Buttons(tr("rngdropfx.menu.report"), tr("rngdropfx.menu.report.tip"), List.of(
								new Button(tr("rngdropfx.menu.report_make"), true, RngMenuScreen::makeReport))),
						new Rows.StatusList(tr("rngdropfx.menu.report_status"), RngMenuScreen::reportStatus)))));

		makers.put(Tab.SOUNDS, () -> soundPage(c));
		makers.put(Tab.TROPHIES, () -> List.of(new Section(section("cabinet"), List.of(trophyAlbum))));
		makers.put(Tab.CLIPS, () -> clipPage(c));
		makers.put(Tab.PLANNER, () -> List.of(new Section(section("planner"), List.of(itemPlanner))));
		makers.put(Tab.FORGE, () -> forgePage(c));
		makers.put(Tab.FORGE_PLAN, () -> List.of(new Section(section("forge_plan"), List.of(forgePlanner))));
		makers.put(Tab.TOOLS, () -> toolsPage(c));
		makers.put(Tab.HUD, () -> hudPage(c));
		makers.put(Tab.SHARDS, () -> shardPage(c));
		makers.put(Tab.COMMANDS, () -> List.of(
				new Section(section("command_keys"), List.of(
						toggle("command_keys", () -> c.commandKeys, v -> c.commandKeys = v),
						new Rows.Note(tr("rngdropfx.menu.command_keys.note")))),
				new Section(section("command_list"), List.of(commandKeys))));
		makers.put(Tab.WAYPOINTS, () -> waypointPage(c));
		makers.put(Tab.PERFORMANCE, () -> performancePage());
		makers.put(Tab.PROFILES, () -> profilePage());

		List<String> ranks = List.of("BRONZE", "SILVER", "GOLD", "DIAMOND");
		int[] rankColors = {0xC98A55, 0xC9D1DC, 0xF2C94C, 0x6FE3F2};
		makers.put(Tab.EFFECTS, () -> List.of(
				new Section(section("screen"), List.of(
						toggle("banner", () -> c.banner, v -> c.banner = v),
						toggle("screen_flash", () -> c.screenFlash, v -> c.screenFlash = v),
						toggle("light_rays", () -> c.lightRays, v -> c.lightRays = v),
						toggle("edge_glow", () -> c.edgeGlow, v -> c.edgeGlow = v),
						toggle("screen_shake", () -> c.screenShake, v -> c.screenShake = v),
						toggle("confetti", () -> c.confetti, v -> c.confetti = v))),
				new Section(section("world"), List.of(
						toggle("world_particles", () -> c.worldParticles, v -> c.worldParticles = v),
						toggle("totem", () -> c.totemAnimation, v -> c.totemAnimation = v))),
				new Section(section("special"), List.of(
						toggle("spawn_events", () -> c.spawnEvents, v -> c.spawnEvents = v),
						toggle("good_catch", () -> c.showGoodCatch, v -> c.showGoodCatch = v),
						new Rows.Choice<>(tr("rngdropfx.menu.option.trophy_rank"), tr("rngdropfx.menu.option.trophy_rank.tip"), ranks,
								() -> ranks.get(Math.max(0, Math.min(3, c.trophyFishMinRankValue()))), v -> c.trophyFishMinRank = v,
								v -> tr("rngdropfx.menu.rank." + v.toLowerCase(Locale.ROOT)), v -> rankColors[ranks.indexOf(v)])))));

		makers.put(Tab.IMAGES, () -> List.of(
				new Section(section("source"), List.of(
						new Rows.Choice<>(tr("rngdropfx.menu.option.image_source"), tr("rngdropfx.menu.option.image_source.tip"),
								Arrays.asList(ItemImages.Source.values()), () -> ItemImages.Source.parse(c.itemImageSource), v -> {
									c.itemImageSource = v.name();
									ItemImages.invalidate();
								}, v -> tr(v.translationKey()), v -> Theme.TEXT).withDetails(v -> tr(v.translationKey() + ".tip")),
						toggle("internet", () -> c.internetAccess, v -> {
							c.internetAccess = v;
							ItemImages.invalidate();
							if (v && SkyblockItemIndex.state() != SkyblockItemIndex.State.READY) {
								SkyblockItemIndex.start();
							}
						}),
						toggle("prices", () -> c.showPrices, v -> c.showPrices = v),
						new Rows.Buttons(tr("rngdropfx.menu.option.reload_images"), tr("rngdropfx.menu.option.reload_images.tip"),
								List.of(new Button(tr("rngdropfx.menu.reload_short"), false, () -> {
									IconTextures.clear();
									ItemImages.invalidate();
									if (RngConfig.get().internetAccess) {
										SkyblockItemIndex.refresh();
									}
								}))))),
				new Section(section("status"), List.of(
						new Rows.StatusList(section("status"), RngMenuScreen::imageStatus),
						new Rows.Note(tr("rngdropfx.menu.info.furfsky")))),
				new Section(section("preview"), List.of(
						new Rows.ItemPreview(section("preview"), List.of(PREVIEW_ITEMS))))));

		makers.put(Tab.CUTSCENES, () -> List.of(
				new Section(section("watch"), List.of(
						new Rows.PreviewStage(section("watch"), preview),
						new Rows.Buttons(tr("rngdropfx.menu.preview.scenes"), tr("rngdropfx.menu.preview.scenes.tip"), List.of(
								new Button(tr("rngdropfx.menu.preview.kind.cutscene"), false, () -> preview.playCutscene(
										RngCommands.sample(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_VOIDGLOOM), DropStats.next(RngCommands.sample(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_VOIDGLOOM)))),
								new Button(tr("rngdropfx.menu.preview.kind.movie"), false, () -> preview.playMovie(
										RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS), DropStats.next(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS)))),
								new Button(tr("rngdropfx.menu.preview.kind.phoenix"), false, () -> preview.playPhoenix(
										RngCommands.phoenixSample(), DropStats.next(RngCommands.phoenixSample()))),
								new Button(tr("rngdropfx.menu.preview.stop"), false, preview::stop))),
						new Rows.Buttons(tr("rngdropfx.menu.preview.areas"), tr("rngdropfx.menu.preview.areas.tip"), List.of(
								new Button(tr("rngdropfx.menu.preview.kind.slots"), false, this::previewSlots),
								new Button(tr("rngdropfx.menu.preview.kind.voidgloom"), false, () -> preview.playVoidgloom(
										RngCommands.voidgloomSample(), DropStats.next(RngCommands.voidgloomSample()))),
								new Button(tr("rngdropfx.menu.preview.kind.revenant"), false, () -> preview.playRevenant(
										RngCommands.revenantSample(true), DropStats.next(RngCommands.revenantSample(true)), true)),
								new Button(tr("rngdropfx.menu.preview.kind.revenant_poor"), false, () -> preview.playRevenant(
										RngCommands.revenantSample(false), DropStats.next(RngCommands.revenantSample(false)), false)),
								new Button(tr("rngdropfx.menu.preview.kind.tarantula"), false, () -> previewTarantula("mosquito")),
								new Button(tr("rngdropfx.menu.preview.kind.inferno"), false, () -> previewInferno("inverter")))),
						new Rows.Buttons(tr("rngdropfx.menu.preview.more"), tr("rngdropfx.menu.preview.more.tip"), List.of(
								new Button(tr("rngdropfx.menu.preview.kind.scatha"), false, () -> preview.playScatha(
										RngCommands.scathaSample(), DropStats.next(RngCommands.scathaSample()))),
								new Button(tr("rngdropfx.menu.preview.kind.tiki"), false, () -> preview.playTiki(
										RngCommands.tikiSample(3), DropStats.next(RngCommands.tikiSample(3)))))),
						new Rows.Buttons(tr("rngdropfx.menu.preview.crash"), tr("rngdropfx.menu.preview.crash.tip"), List.of(
								new Button("100x", true, () -> previewCrash(DragonLoot.Kind.PET_LEGENDARY)),
								new Button("75x", false, () -> previewCrash(DragonLoot.Kind.POWER_VII)),
								new Button(tr("rngdropfx.menu.crash_random"), false, () -> previewCrash(RngCommands.randomDragonLoot())))))),
				new Section(section("cutscene"), List.of(
						toggle("cutscenes", () -> c.cutscenes, v -> c.cutscenes = v),
						tierChoice("cutscene_tier", c::cutsceneMinTierValue, v -> c.cutsceneMinTier = v.name()),
						toggle("letterbox", () -> c.cinemaBars, v -> c.cinemaBars = v),
						toggle("camera", () -> c.cutsceneCamera, v -> c.cutsceneCamera = v))),
				new Section(section("movie"), List.of(
						toggle("movie_mode", () -> c.movieMode, v -> c.movieMode = v),
						toggle("movie_intro", () -> c.movieIntro, v -> c.movieIntro = v),
						toggle("movie_credits", () -> c.movieCredits, v -> c.movieCredits = v),
						toggle("movie_camera", () -> c.movieCamera, v -> c.movieCamera = v),
						toggle("movie_hide_hud", () -> c.movieHideHud, v -> c.movieHideHud = v),
						toggle("movie_film_look", () -> c.movieFilmLook, v -> c.movieFilmLook = v),
						toggle("movie_skip_damage", () -> c.movieSkipOnDamage, v -> c.movieSkipOnDamage = v),
						new Rows.Note(movieSkipNote()))),
				new Section(section("test"), List.of(
						new Rows.Buttons(tr("rngdropfx.menu.test_cutscene"), tr("rngdropfx.menu.info.cutscenes"), List.of(
								new Button(tr(DropTier.PRAY_RNGESUS.translationKey()), false, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerCutscene(RngCommands.sample(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_VOIDGLOOM),
												DropStats.next(RngCommands.sample(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_VOIDGLOOM))))),
								new Button(tr("rngdropfx.menu.max_short"), true, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerCutscene(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS),
												DropStats.next(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS))))))),
						new Rows.Buttons(tr("rngdropfx.menu.test_movie"), tr("rngdropfx.menu.test_movie.tip"), List.of(
								new Button(tr(DropTier.PRAY_RNGESUS.translationKey()), false, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerMovie(RngCommands.sample(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_VOIDGLOOM),
												DropStats.next(RngCommands.sample(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_VOIDGLOOM))))),
								new Button(tr("rngdropfx.menu.movie_play"), true, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerMovie(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS),
												DropStats.next(RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS)))))))))));

		makers.put(Tab.DRAGON, () -> List.of(
				scenePreview(() -> previewCrash(DragonLoot.Kind.PET_LEGENDARY)),
				new Section(section("dragon_crash"), List.of(
						toggle("dragon_crash", () -> c.dragonCrash, v -> c.dragonCrash = v),
						toggle("dragon_needs_eye", () -> c.dragonNeedsEye, v -> c.dragonNeedsEye = v),
						new Rows.StatusList(tr("rngdropfx.menu.eyes_status"), RngMenuScreen::eyeStatus),
						new Rows.Choice<>(tr("rngdropfx.menu.option.dragon_crash_min"), tr("rngdropfx.menu.option.dragon_crash_min.tip"),
								crashSteps(), c::dragonCrashMinValue, v -> c.dragonCrashMin = v,
								v -> tr("rngdropfx.menu.crash_min", formatMultiplier(v)), RngMenuScreen::crashStepColor),
						new Rows.Note(tr("rngdropfx.menu.dragon_crash.note")),
						new Rows.Note(tr("rngdropfx.menu.scene_drops.note")),
						sceneDropGrid(c, AnimationKind.CRASH, DropCategory.END.icon()),
						new Rows.Buttons(tr("rngdropfx.menu.test_crash"), tr("rngdropfx.menu.test_crash.tip"), List.of(
								new Button("100x", true, () -> closeAndRun(() -> playCrash(DragonLoot.Kind.PET_LEGENDARY))),
								new Button("75x", false, () -> closeAndRun(() -> playCrash(DragonLoot.Kind.POWER_VII))),
								new Button(tr("rngdropfx.menu.crash_random"), false, () -> closeAndRun(() -> playCrash(RngCommands.randomDragonLoot()))))))),
				lootBoxSection(c)));
		makers.put(Tab.PHOENIX, () -> List.of(
				new Section(section("watch"), List.of(
						new Rows.PreviewStage(section("watch"), preview),
						new Rows.Buttons(tr("rngdropfx.menu.phoenix.watch"), tr("rngdropfx.menu.phoenix.watch.tip"), List.of(
								new Button(tr("rngdropfx.menu.phoenix.flight"), !c.phoenixSingularity,
										() -> preview.playPhoenix(RngCommands.phoenixSample(), DropStats.next(RngCommands.phoenixSample()), false)),
								new Button(tr("rngdropfx.menu.phoenix.singularity"), c.phoenixSingularity,
										() -> preview.playPhoenix(RngCommands.phoenixSample(), DropStats.next(RngCommands.phoenixSample()), true)),
								new Button(tr("rngdropfx.menu.preview.stop"), false, preview::stop))))),
				new Section(section("phoenix"), List.of(
						toggle("phoenix", () -> c.phoenix, v -> c.phoenix = v),
						toggle("phoenix_singularity", () -> c.phoenixSingularity, v -> c.phoenixSingularity = v),
						new Rows.Note(tr("rngdropfx.menu.phoenix.note")),
						new Rows.Buttons(tr("rngdropfx.menu.test_phoenix"), tr("rngdropfx.menu.test_phoenix.tip"), List.of(
								new Button(tr("rngdropfx.menu.phoenix.flight"), false, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerPhoenix(RngCommands.phoenixSample(), DropStats.next(RngCommands.phoenixSample()), false))),
								new Button(tr("rngdropfx.menu.phoenix.singularity"), true, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerPhoenix(RngCommands.phoenixSample(), DropStats.next(RngCommands.phoenixSample()), true)))))))));
		makers.put(Tab.DUNGEONS, () -> List.of(
				scenePreview(this::previewSlots),
				new Section(section("slots"), List.of(
						toggle("slots", () -> c.slots, v -> c.slots = v),
						tierChoice("slots_tier", c::slotsMinTierValue, v -> c.slotsMinTier = v.name()),
						new Rows.Note(tr("rngdropfx.menu.slots.note")),
						new Rows.Note(tr("rngdropfx.menu.scene_drops.note")),
						sceneDropGrid(c, AnimationKind.SLOTS, DropCategory.DUNGEONS.icon()),
						new Rows.Buttons(tr("rngdropfx.menu.test_slots"), tr("rngdropfx.menu.test_slots.tip"), List.of(
								new Button(tr("rngdropfx.menu.scene_play"), true, () -> closeAndRun(() -> {
									DropEvent sample = RngCommands.slotsSample();
									AnimationManager.INSTANCE.triggerSlots(sample, DropStats.next(sample));
								}))))))));
		makers.put(Tab.VOIDGLOOM, () -> List.of(
				scenePreview(() -> preview.playVoidgloom(RngCommands.voidgloomSample(), DropStats.next(RngCommands.voidgloomSample()))),
				new Section(section("voidgloom"), List.of(
						toggle("voidgloom", () -> c.voidgloom, v -> c.voidgloom = v),
						new Rows.Choice<>(tr("rngdropfx.menu.option.voidgloom_style"), tr("rngdropfx.menu.option.voidgloom_style.tip"),
								Arrays.asList(VoidgloomStyle.values()), c::voidgloomStyleValue, v -> c.voidgloomStyle = v.name(),
								v -> tr(v.translationKey()), VoidgloomStyle::color),
						toggle("film_look", () -> c.filmLook, v -> {
							c.filmLook = v;
							FilmStage.tryAgain();
						}),
						new Rows.StatusList(tr("rngdropfx.menu.film_colours"), RngMenuScreen::filmStatus),
						new Rows.Choice<>(tr("rngdropfx.menu.option.film_quality"), tr("rngdropfx.menu.option.film_quality.tip"),
								Arrays.asList(FilmQuality.values()), c::filmQualityValue, v -> c.filmQuality = v.name(),
								v -> tr(v.translationKey()), FilmQuality::color),
						tierChoice("voidgloom_tier", c::voidgloomMinTierValue, v -> c.voidgloomMinTier = v.name()),
						new Rows.Note(tr("rngdropfx.menu.voidgloom.note")),
						new Rows.Note(tr("rngdropfx.menu.scene_drops.note")),
						sceneDropGrid(c, AnimationKind.VOIDGLOOM, DropCategory.SLAYER_VOIDGLOOM.icon()),
						new Rows.Buttons(tr("rngdropfx.menu.test_voidgloom"), tr("rngdropfx.menu.test_voidgloom.tip"), List.of(
								new Button(tr("rngdropfx.menu.scene_play"), true, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerVoidgloom(RngCommands.voidgloomSample(), DropStats.next(RngCommands.voidgloomSample()))))))))));
		makers.put(Tab.REVENANT, () -> List.of(
				scenePreview(() -> preview.playRevenant(RngCommands.revenantSample(true), DropStats.next(RngCommands.revenantSample(true)), true)),
				new Section(section("revenant"), List.of(
						toggle("revenant", () -> c.revenant, v -> c.revenant = v),
						tierChoice("revenant_tier", c::revenantMinTierValue, v -> c.revenantMinTier = v.name()),
						tierChoice("revenant_good_tier", c::revenantGoodTierValue, v -> c.revenantGoodTier = v.name()),
						new Rows.Note(tr("rngdropfx.menu.revenant.note")),
						new Rows.Note(tr("rngdropfx.menu.scene_drops.note")),
						sceneDropGrid(c, AnimationKind.REVENANT, DropCategory.SLAYER_REVENANT.icon()),
						new Rows.Buttons(tr("rngdropfx.menu.test_revenant"), tr("rngdropfx.menu.test_revenant.tip"), List.of(
								new Button(tr("rngdropfx.menu.revenant_good"), true, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerRevenant(RngCommands.revenantSample(true), DropStats.next(RngCommands.revenantSample(true)), true))),
								new Button(tr("rngdropfx.menu.revenant_poor"), false, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerRevenant(RngCommands.revenantSample(false), DropStats.next(RngCommands.revenantSample(false)),
												false)))))))));
		makers.put(Tab.TARANTULA, () -> List.of(
				new Section(section("watch"), List.of(
						new Rows.PreviewStage(section("watch"), preview),
						new Rows.Buttons(tr("rngdropfx.menu.tarantula.watch"), tr("rngdropfx.menu.tarantula.watch.tip"), List.of(
								new Button(tr(DropTier.CRAZY_RARE.translationKey()), false, () -> previewTarantula("swatter")),
								new Button(tr(DropTier.PRAY_RNGESUS.translationKey()), true, () -> previewTarantula("mosquito")),
								new Button(tr("rngdropfx.menu.max_short"), false, () -> previewTarantula("eye")),
								new Button(tr("rngdropfx.menu.preview.stop"), false, preview::stop))))),
				new Section(section("tarantula"), List.of(
						toggle("tarantula", () -> c.tarantula, v -> c.tarantula = v),
						tierChoice("tarantula_tier", c::tarantulaMinTierValue, v -> c.tarantulaMinTier = v.name()),
						new Rows.Note(tr("rngdropfx.menu.tarantula.note")),
						new Rows.Note(tr("rngdropfx.menu.scene_drops.note")),
						sceneDropGrid(c, AnimationKind.TARANTULA, DropCategory.SLAYER_TARANTULA.icon()),
						new Rows.Buttons(tr("rngdropfx.menu.test_tarantula"), tr("rngdropfx.menu.test_tarantula.tip"), List.of(
								tarantulaButton("swatter", DropTier.CRAZY_RARE.translationKey(), false),
								tarantulaButton("mosquito", DropTier.PRAY_RNGESUS.translationKey(), true),
								tarantulaButton("eye", "rngdropfx.menu.max_short", false)))))));
		makers.put(Tab.INFERNO, () -> List.of(
				new Section(section("watch"), List.of(
						new Rows.PreviewStage(section("watch"), preview),
						new Rows.Buttons(tr("rngdropfx.menu.inferno.watch"), tr("rngdropfx.menu.inferno.watch.tip"), List.of(
								new Button(tr("rngdropfx.menu.inferno.low"), false, () -> previewInferno("kelvin")),
								new Button(tr("rngdropfx.menu.inferno.six"), false, () -> previewInferno("smoldering")),
								new Button(tr("rngdropfx.menu.inferno.two"), true, () -> previewInferno("sharpness")),
								new Button(tr("rngdropfx.menu.inferno.devil"), false, () -> previewInferno("dye")),
								new Button(tr("rngdropfx.menu.preview.stop"), false, preview::stop))))),
				new Section(section("inferno"), List.of(
						toggle("inferno", () -> c.inferno, v -> c.inferno = v),
						tierChoice("inferno_tier", c::infernoMinTierValue, v -> c.infernoFrom = v.name()),
						new Rows.Note(tr("rngdropfx.menu.inferno.note")),
						new Rows.Note(tr("rngdropfx.menu.scene_drops.note")),
						sceneDropGrid(c, AnimationKind.INFERNO, DropCategory.SLAYER_INFERNO.icon()),
						new Rows.Buttons(tr("rngdropfx.menu.test_inferno"), tr("rngdropfx.menu.test_inferno.tip"), List.of(
								infernoButton("kelvin", "rngdropfx.menu.inferno.low", false),
								infernoButton("smoldering", "rngdropfx.menu.inferno.six", false),
								infernoButton("sharpness", "rngdropfx.menu.inferno.two", true),
								infernoButton("dye", "rngdropfx.menu.inferno.devil", false)))))));
		makers.put(Tab.SCATHA, () -> List.of(
				scenePreview(() -> preview.playScatha(RngCommands.scathaSample(), DropStats.next(RngCommands.scathaSample()))),
				new Section(section("scatha"), List.of(
						toggle("scatha", () -> c.scatha, v -> c.scatha = v),
						toggle("scathaKill", () -> c.scathaKill, v -> c.scathaKill = v),
						new Rows.Note(tr("rngdropfx.menu.scatha.note")),
						new Rows.Buttons(tr("rngdropfx.menu.test_scatha"), tr("rngdropfx.menu.test_scatha.tip"), List.of(
								new Button(tr("rngdropfx.menu.scatha_play"), true, () -> closeAndRun(() ->
										AnimationManager.INSTANCE.triggerScatha(RngCommands.scathaSample(), DropStats.next(RngCommands.scathaSample())))),
								new Button(tr("rngdropfx.menu.scatha_kill"), true, () -> closeAndRun(AnimationManager.INSTANCE::triggerScathaKill))))))));
		makers.put(Tab.TIKI, () -> List.of(
				scenePreview(() -> preview.playTiki(RngCommands.tikiSample(3), DropStats.next(RngCommands.tikiSample(3)))),
				new Section(section("tiki"), List.of(
						toggle("tiki", () -> c.tiki, v -> c.tiki = v),
						toggle("tiki_song", () -> c.tikiSong, v -> c.tikiSong = v),
						new Rows.Note(tr("rngdropfx.menu.tiki.note")),
						new Rows.Note(tikiMusicNote(c)),
						new Rows.Note(tr("rngdropfx.menu.scene_drops.note")),
						sceneDropGrid(c, AnimationKind.TIKI, DropCategory.FISHING.icon()),
						new Rows.Buttons(tr("rngdropfx.menu.test_tiki"), tr("rngdropfx.menu.test_tiki.tip"), List.of(
								tikiButton(1, false),
								tikiButton(2, false),
								tikiButton(3, false),
								tikiButton(4, true)))))));
		makers.put(Tab.DYES, () -> List.of(
				new Section(section("dyes"), List.of(
						toggle("dye_animation", () -> c.dyeAnimation, v -> c.dyeAnimation = v),
						new Rows.Choice<>(tr("rngdropfx.menu.option.dye_look"), tr("rngdropfx.menu.option.dye_look.tip"),
								Arrays.asList(DyeLook.values()), c::dyeLookValue, v -> c.dyeLook = v.name(), v -> tr(v.translationKey()), DyeLook::color),
						new Rows.Choice<>(tr("rngdropfx.menu.option.dye_totem"), tr("rngdropfx.menu.option.dye_totem.tip"),
								Arrays.asList(dev.rngdropfx.config.DyeTotem.values()), c::dyeTotemValue, v -> c.dyeTotem = v.name(), v -> tr(v.translationKey()),
								dev.rngdropfx.config.DyeTotem::color),
						new Rows.Buttons(tr("rngdropfx.menu.dye_test"), tr("rngdropfx.menu.dye_test.tip"), List.of(
								new Button("Jade Dye", true, () -> closeAndRun(() -> DropPipeline.playTest(dyeSample("Jade Dye", DropTier.CRAZY_RARE)))),
								new Button("Aurora Dye", false, () -> closeAndRun(() -> DropPipeline.playTest(dyeSample("Aurora Dye", DropTier.PRAY_RNGESUS))))))))));

		makers.put(Tab.PROFIT_LIVE, () -> List.of(
				new Section(section("profit_own"), List.of(new ProfitPanel.Controls(section("profit_own")))),
				new Section(section("profit_now"), List.of(new ProfitPanel.Live(section("profit_now")))),
				new Section(section("profit_settings"), List.of(
						toggle("profit_tracker", () -> c.profitTracker, v -> c.profitTracker = v),
						toggle("profit_hud", () -> c.profitHud, v -> c.profitHud = v),
						toggle("pickaxe_hud", () -> c.pickaxeHud, v -> c.pickaxeHud = v),
						toggle("profit_only_active", () -> c.profitOnlyActive, v -> c.profitOnlyActive = v),
						slider("profit_hide_after", 10, 180, 5, () -> c.profitHideAfter, v -> c.profitHideAfter = (int) Math.round(v),
								v -> (int) Math.round(v) + " s"),
						slider("profit_rows", 3, 20, 1, () -> c.profitRows, v -> c.profitRows = (int) Math.round(v), v -> String.valueOf((int) Math.round(v))),
						toggle("profit_insta", () -> c.profitInstaSell, v -> c.profitInstaSell = v),
						new Rows.Note(tr("rngdropfx.menu.profit.note"))))));
		makers.put(Tab.PROFIT_AREAS, () -> List.of(
				new Section(section("profit_areas"), List.of(
						new Rows.Note(tr("rngdropfx.menu.profit.areas.note")),
						new ProfitPanel.Trackers(section("profit_areas"))))));
		makers.put(Tab.PROFIT_STATS, () -> List.of(
				new Section(section("profit_overview"), List.of(new ProfitStatsPanel.Overview(section("profit_overview")))),
				new Section(section("profit_days"), List.of(new ProfitStatsPanel.Days(section("profit_days")))),
				new Section(section("profit_ranking"), List.of(new ProfitStatsPanel.Ranking(section("profit_ranking")))),
				new Section(section("profit_items"), List.of(new ProfitStatsPanel.TopItems(section("profit_items")))),
				new Section(section("profit_left"), List.of(new ProfitStatsPanel.LeftOut(section("profit_left"))))));
		makers.put(Tab.PROFIT_SAVED, () -> List.of(
				new Section(section("profit_saved"), List.of(new ProfitPanel.Saved(section("profit_saved"))))));

		makers.put(Tab.PLINKO, () -> List.of(
				new Section(section("plinko"), List.of(
						toggle("plinko", () -> c.plinko, v -> c.plinko = v),
						toggle("plinko_multiplier", () -> c.plinkoMultiplier, v -> c.plinkoMultiplier = v),
						toggle("plinko_jackpot", () -> c.plinkoJackpotDrop, v -> c.plinkoJackpotDrop = v),
						toggle("plinko_sounds", () -> c.plinkoSounds, v -> c.plinkoSounds = v))),
				new Section(section("test"), List.of(
						new Rows.Buttons(tr("rngdropfx.menu.test_plinko"), tr("rngdropfx.menu.test_plinko.tip"), List.of(
								new Button(tr("rngdropfx.menu.plinko_normal"), false, () -> closeAndRun(() -> DropPipeline.playPlinkoTest(NucleusDemo.rewards(null)))),
								new Button("Claw", false, () -> closeAndRun(() -> DropPipeline.playPlinkoTest(NucleusDemo.rewards("Quick Claw")))),
								new Button("Alloy", false, () -> closeAndRun(() -> DropPipeline.playPlinkoTest(NucleusDemo.rewards("Divan's Alloy")))),
								new Button("Dye", true, () -> closeAndRun(() -> DropPipeline.playPlinkoTest(NucleusDemo.rewards("Jade Dye"))))))))));

		makers.put(Tab.CATEGORIES, () -> List.of(
				new Section(section("categories"), List.of(
						new Rows.Buttons(tr("rngdropfx.menu.all_categories"), tr("rngdropfx.menu.all_categories.tip"), List.of(
								new Button(tr("rngdropfx.menu.all_on"), false, () -> setAllCategories(true)),
								new Button(tr("rngdropfx.menu.all_off"), false, () -> setAllCategories(false)))),
						new Rows.CategoryGrid(section("categories"), categoryCells(c)),
						new Rows.Choice<>(tr("rngdropfx.menu.option.shard_rarity"), tr("rngdropfx.menu.option.shard_rarity.tip"),
								Arrays.asList(dev.rngdropfx.items.Shards.Rarity.values()), c::shardMinRarityValue, v -> c.shardMinRarity = v.name(),
								v -> tr(v.translationKey()), v -> v.color()))),
				new Section(section("area_cutscenes"), areaCutsceneRows(c))));

		makers.put(Tab.HOME, () -> homePage(c));
		makers.put(Tab.ENCHANTS, () -> enchantsPage(c));
		makers.put(Tab.NAME, () -> namePage(c));
		makers.put(Tab.USERS, () -> usersPage(c));
		makers.put(Tab.DESIGN, () -> List.of(
				new Section(section("accent"), List.of(new Rows.Swatches(section("accent")))),
				new Section(section("custom"), List.of(
						new Rows.HsvSlider(tr("rngdropfx.theme.hue"), tr("rngdropfx.theme.hue.tip"), 0),
						new Rows.HsvSlider(tr("rngdropfx.theme.saturation"), tr("rngdropfx.theme.saturation.tip"), 1),
						new Rows.HsvSlider(tr("rngdropfx.theme.brightness"), tr("rngdropfx.theme.brightness.tip"), 2),
						new Rows.HexInput(tr("rngdropfx.theme.hex"), tr("rngdropfx.theme.hex.tip"), this))),
				new Section(section("look"), List.of(
						toggle("colorful_menu", () -> c.colorfulMenu, v -> c.colorfulMenu = v),
						toggle("theme_rainbow", () -> c.themeRainbow, v -> c.themeRainbow = v),
						toggle("hud_themed", () -> c.hudThemed, v -> c.hudThemed = v),
						toggle("menu_blur", () -> c.menuBlur, v -> c.menuBlur = v),
						LookRows.oneOf(tr("rngdropfx.menu.option.menu_font"), tr("rngdropfx.menu.option.menu_font.tip"), Arrays.asList(UiFont.Look.values()),
								v -> tr(v.translationKey()), () -> UiFont.Look.parse(c.menuFont), v -> c.menuFont = v.name()))),
				new Section(section("preview"), List.of(new Rows.ThemePreview(section("preview")))),
				new Section(section("reset"), List.of(
						new Rows.Buttons(tr("rngdropfx.theme.reset"), tr("rngdropfx.theme.reset.tip"), List.of(
								new Button(tr("rngdropfx.theme.reset_short"), false, () -> {
									c.themeRainbow = false;
									c.colorfulMenu = true;
									c.hudThemed = true;
									c.menuBlur = true;
									setAccent(Theme.DEFAULT_ACCENT, true);
								})))))));
	}

	private static List<Rows.CategoryGrid.Cell> categoryCells(RngConfig c) {
		List<Rows.CategoryGrid.Cell> cells = new ArrayList<>();
		for (DropCategory category : DropCategory.values()) {
			cells.add(new Rows.CategoryGrid.Cell(tr(category.translationKey()), category.icon(), null, category.color(),
					() -> c.isCategoryEnabled(category), v -> c.categories.put(category.id(), v)));
		}
		return cells;
	}

	/** The sections of a page. */
	private List<Section> page(Tab tab) {
		List<Section> page = pages.get(tab);
		if (page == null) {
			java.util.function.Supplier<List<Section>> maker = makers.get(tab);
			page = maker == null ? List.of() : maker.get();
			pages.put(tab, page);
		}
		return page;
	}

	/** Makes the next page that is still missing, for the search; false if all are there. */
	private boolean makeNextPage() {
		for (Tab next : Tab.values()) {
			if (!pages.containsKey(next)) {
				page(next);
				return true;
			}
		}
		return false;
	}

	private static RngMenuScreen first;

	/**
	 * Makes the pages of a menu nobody sees, one with every call: Java then knows everything the menu is made of when it
	 * is opened for the first time.
	 *
	 * @return true once there is nothing left to do
	 */
	public static boolean warmUp() {
		try {
			if (first == null) {
				first = new RngMenuScreen(null);
				first.listPages();
				return false;
			}
			if (first.makeNextPage()) {
				return false;
			}
		} catch (RuntimeException e) {
			// Not possible yet, for instance because the game does not know its items before a world: the menu does it itself then.
			RngDropFxClient.LOGGER.debug("The menu could not be prepared", e);
		}
		first = null;
		return true;
	}

	/**
	 * Draws the start page once where nobody sees it: the letters, the item pictures and the calls behind them are ready
	 * when the menu is opened for the first time. It needs a world, because the game does not know its items before.
	 */
	public static void rehearse(Minecraft minecraft) {
		RngMenuScreen menu = new RngMenuScreen(null);
		menu.width = minecraft.getWindow().getGuiScaledWidth();
		menu.height = minecraft.getWindow().getGuiScaledHeight();
		menu.openNanos = System.nanoTime();
		menu.pageNanos = menu.openNanos;
		menu.listPages();
		menu.drawMenu(new GuiGraphicsExtractor(minecraft, new net.minecraft.client.renderer.state.gui.GuiRenderState(), -1, -1), -1, -1, 0.0F);
	}

	/** The start page: numbers, the newest drops, the ways to the pages used most, what is new, and what is worth turning on. */
	private List<Section> homePage(RngConfig c) {
		List<Section> page = new ArrayList<>();
		page.add(new Section(section("home_numbers"), List.of(
				new HomeRows.Figures(section("home_numbers"), List.of(
						new HomeRows.Figure(tr("rngdropfx.home.session"), () -> HomeRows.number(DropStats.sessionTotal()), 0x6C8CFF),
						new HomeRows.Figure(tr("rngdropfx.home.total"), () -> HomeRows.number(DropStats.total()), 0xFF6BB5),
						new HomeRows.Figure(tr("rngdropfx.home.album"), () -> {
							int[] album = dev.rngdropfx.stats.Album.progress(dev.rngdropfx.stats.Album.build(dev.rngdropfx.stats.Trophies.all()));
							return album[0] + " / " + album[1];
						}, 0xFFC23D),
						new HomeRows.Figure(tr("rngdropfx.home.value"), () -> dev.rngdropfx.profit.ProfitTable.coins(dev.rngdropfx.stats.Trophies.totalCoins()), 0x3FD9A0))),
				new HomeRows.Newest(section("home_newest"), () -> switchTab(Tab.TROPHIES)))));
		page.add(new Section(section("home_ways"), List.of(new HomeRows.Ways(section("home_ways"), () -> List.of(
				way(Tab.ENCHANTS), way(Tab.NAME),
				new HomeRows.Way(tr("rngdropfx.home.editor"), tr("rngdropfx.home.editor.text"), Stacks.of(Items.GLOW_ITEM_FRAME), 0x4FA8FF,
						() -> minecraft.gui.setScreen(new dev.rngdropfx.hud.HudEditorScreen(this))),
				way(Tab.CUTSCENES), way(Tab.TROPHIES), way(Tab.PROFIT_LIVE), way(Tab.PLANNER), way(Tab.FORGE), way(Tab.PROFILES))))));
		page.add(new Section(section("home_new"), List.of(
				news("inferno", Tab.INFERNO), news("smooth", Tab.PERFORMANCE), news("waypoints", Tab.WAYPOINTS))));
		List<Row> useful = new ArrayList<>();
		useful.add(toggle("name_look", () -> c.nameLook.on, v -> c.nameLook.on = v));
		useful.add(toggle("near_look", () -> c.nearLook.on, v -> c.nearLook.on = v));
		useful.add(toggle("loot_boxes", () -> c.lootBoxesValue() != LootBoxMode.OFF, v -> c.lootBoxes = (v ? LootBoxMode.DRAGONS : LootBoxMode.OFF).name()));
		useful.add(toggle("clips", () -> c.clips, v -> c.clips = v));
		useful.add(toggle("shared_settings", () -> c.sharedSettings, v -> c.sharedSettings = v));
		page.add(new Section(section("home_useful"), useful));
		return page;
	}

	private HomeRows.Way way(Tab target) {
		return new HomeRows.Way(tr(target.key()), tr("rngdropfx.home.way." + target.name().toLowerCase(Locale.ROOT)), target.icon(),
				target.color < 0 ? Theme.accent() : target.color, () -> switchTab(target));
	}

	/** One thing that is new in this version, with a button that leads there. */
	private Rows.Buttons news(String key, Tab target) {
		return new Rows.Buttons(tr("rngdropfx.home.new." + key), tr("rngdropfx.home.new." + key + ".tip"),
				List.of(new Button(tr("rngdropfx.home.show"), true, () -> switchTab(target))));
	}

	/** Which of the two looks the page of the enchantments shows: those at their highest level, or those one below. */
	private static boolean nearPart;
	/** Which part of the name its page shows: 0 the name, 1 the rank, 2 the level. */
	private static int namePart;

	/** The colours, effect, motion and letters of one look. */
	private List<Row> lookRows(String sample, java.util.function.Supplier<dev.rngdropfx.chat.LookSettings> look) {
		return new ArrayList<>(List.of(
				new LookRows.Colors(tr("rngdropfx.look.colors"), look, this),
				LookRows.effects(tr("rngdropfx.look.effect"), tr("rngdropfx.look.effect.tip"), sample, look),
				LookRows.motions(tr("rngdropfx.look.motion"), tr("rngdropfx.look.motion.tip"), sample, look),
				new Rows.Slider(tr("rngdropfx.look.speed"), tr("rngdropfx.look.speed.tip"), 0.0, 3.0, 0.1, () -> look.get().speed, v -> look.get().speed = (float) v,
						v -> v < 0.05 ? tr("rngdropfx.look.still") : String.format(Locale.ROOT, "%.1fx", v)),
				LookRows.letters(tr("rngdropfx.look.letters"), tr("rngdropfx.look.letters.tip"), look)));
	}

	/** Enchantments in item tooltips: the highest level and the one below it, each in a look of its own, with a live tooltip. */
	private List<Section> enchantsPage(RngConfig c) {
		java.util.function.Supplier<dev.rngdropfx.chat.LookSettings> look = () -> nearPart ? c.nearLook : c.maxLook;
		List<Row> rows = new ArrayList<>();
		rows.add(new LookRows.Parts(section("enchant_level"), List.of(
				new LookRows.Chip(tr("rngdropfx.max_enchants.part.max"), () -> !nearPart, () -> showNear(false)),
				new LookRows.Chip(tr("rngdropfx.max_enchants.part.near"), () -> nearPart, () -> showNear(true)))));
		rows.add(nearPart ? toggle("near_look", () -> c.nearLook.on, v -> c.nearLook.on = v) : toggle("max_look", () -> c.maxLook.on, v -> c.maxLook.on = v));
		rows.addAll(lookRows(nearPart ? "Critical VI" : "Critical VII", look));
		return List.of(
				new Section(section("preview"), List.of(new Rows.EnchantPreview(section("preview")))),
				new Section(section("enchant_level"), rows),
				new Section(section("enchant_both"), List.of(
						toggle("max_enchants_ultimate", () -> c.maxEnchantsUltimate, v -> c.maxEnchantsUltimate = v),
						new Rows.Note(tr("rngdropfx.max_enchants.note")))));
	}

	private void showNear(boolean near) {
		if (nearPart != near) {
			nearPart = near;
			pages.remove(Tab.ENCHANTS);
		}
	}

	/** Your own name: its look, that of rank and level, signs beside it, and where it is shown. */
	private List<Section> namePage(RngConfig c) {
		String name = dev.rngdropfx.chat.NameStyle.ownName().isEmpty() ? "Steve" : dev.rngdropfx.chat.NameStyle.ownName();
		List<LookRows.Chip> parts = new ArrayList<>();
		String[] keys = {"name", "rank", "level"};
		for (int i = 0; i < keys.length; i++) {
			int part = i;
			parts.add(new LookRows.Chip(tr("rngdropfx.name_style.which." + keys[i]), () -> namePart == part, () -> {
				namePart = part;
				pages.remove(Tab.NAME);
			}));
		}
		List<Row> rows = new ArrayList<>();
		rows.add(new LookRows.Parts(section("name_part"), parts));
		if (namePart > 0) {
			boolean rank = namePart == 1;
			rows.add(LookRows.oneOf(tr("rngdropfx.name_style.part." + keys[namePart]), tr("rngdropfx.name_style.part." + keys[namePart] + ".tip"),
					Arrays.asList(dev.rngdropfx.chat.NameStyle.Part.values()), v -> tr(v.translationKey()),
					() -> dev.rngdropfx.chat.NameStyle.Part.parse(rank ? c.nameRank : c.nameLevel, dev.rngdropfx.chat.NameStyle.Part.PLAIN), v -> {
						if (rank) {
							c.nameRank = v.name();
						} else {
							c.nameLevel = v.name();
						}
						pages.remove(Tab.NAME);
					}));
			if ((rank ? c.nameRank : c.nameLevel).equals("OWN")) {
				rows.addAll(lookRows(rank ? "[MVP+]" : "[283]", () -> rank ? c.rankLook : c.levelLook));
			}
		} else {
			rows.addAll(lookRows(name.length() > 10 ? name.substring(0, 10) : name, () -> c.nameLook));
		}
		List<String> symbols = dev.rngdropfx.chat.NameStyle.SYMBOLS;
		java.util.function.Function<String, String> sign = symbol -> symbol.isEmpty() ? tr("rngdropfx.name_style.no_symbol") : symbol;
		return List.of(
				new Section(section("preview"), List.of(new Rows.NamePreview(section("preview")),
						toggle("name_look", () -> c.nameLook.on, v -> c.nameLook.on = v))),
				new Section(section("name_part"), rows),
				new Section(section("name_symbols"), List.of(
						LookRows.oneOf(tr("rngdropfx.name_style.before"), "", symbols, sign, () -> c.nameSymbolBefore, v -> c.nameSymbolBefore = v),
						LookRows.oneOf(tr("rngdropfx.name_style.after"), "", symbols, sign, () -> c.nameSymbolAfter, v -> c.nameSymbolAfter = v))),
				new Section(section("name_where"), List.of(
						toggle("name_everywhere", () -> c.nameEverywhere, v -> c.nameEverywhere = v),
						toggle("own_name_tag", () -> c.ownNameTag, v -> c.ownNameTag = v),
						new Rows.Note(tr("rngdropfx.name_style.note")))));
	}

	/** The players with this mod: whether they see you, whether you see them, and friends by code. */
	private List<Section> usersPage(RngConfig c) {
		List<Section> sections = new ArrayList<>();
		sections.add(new Section(section("users_now"), List.of(new Rows.StatusList(section("users_now"), RngMenuScreen::usersStatus))));
		if (!dev.rngdropfx.users.UserSync.address().isEmpty()) {
			sections.add(new Section(section("users_you"), List.of(
					toggle("user_share", () -> c.userShare, dev.rngdropfx.users.UserSync.INSTANCE::share),
					new Rows.Note(tr("rngdropfx.users.privacy")))));
		}
		sections.add(new Section(section("users_others"), List.of(
				toggle("user_tags", () -> c.userTags, v -> c.userTags = v),
				toggle("user_looks", () -> c.userLooks, v -> c.userLooks = v))));
		sections.add(new Section(section("users_friends"), List.of(new FriendsBoard(section("users_friends")))));
		return sections;
	}

	private static List<Status> usersStatus() {
		dev.rngdropfx.users.UserSync sync = dev.rngdropfx.users.UserSync.INSTANCE;
		RngConfig config = RngConfig.get();
		List<Status> lines = new ArrayList<>();
		switch (sync.state()) {
			case NONE -> lines.add(new Status(Theme.TEXT_FAINT, tr(config.internetAccess ? "rngdropfx.users.state.none" : "rngdropfx.users.state.offline")));
			case WAITING -> lines.add(new Status(Theme.TEXT_FAINT, tr("rngdropfx.users.state.waiting")));
			case FAILED -> lines.add(new Status(Theme.WARNING, tr("rngdropfx.users.state.failed", dev.rngdropfx.users.ModUsers.listed())));
			case GOOD -> lines.add(new Status(Theme.SUCCESS, tr("rngdropfx.users.state.good", dev.rngdropfx.users.ModUsers.listed())));
		}
		if (sync.state() != dev.rngdropfx.users.UserSync.State.NONE) {
			if (sync.published()) {
				lines.add(config.userShare ? new Status(Theme.SUCCESS, tr("rngdropfx.users.you.seen")) : new Status(Theme.TEXT_FAINT, tr("rngdropfx.users.you.leaving")));
			} else if (!config.userShare) {
				lines.add(new Status(Theme.TEXT_FAINT, tr("rngdropfx.users.you.hidden")));
			} else if (sync.problem().isEmpty()) {
				lines.add(new Status(Theme.TEXT_FAINT, tr("rngdropfx.users.you.sending")));
			} else {
				lines.add(new Status(Theme.WARNING, tr("rngdropfx.users.you." + sync.problem())));
			}
		}
		return lines;
	}

	/** For the chat command: a friend's code. */
	public static Component takeFriend(String code) {
		return FriendsBoard.take(code);
	}

	/** For the chat command: the player's own code. */
	public static String ownUserCode() {
		return FriendsBoard.ownCode();
	}

	private static List<Float> crashSteps() {
		List<Float> steps = new ArrayList<>();
		for (float step : RngConfig.CRASH_MIN_STEPS) {
			steps.add(step);
		}
		return steps;
	}

	private static String formatMultiplier(float value) {
		return Math.abs(value - Math.round(value)) < 0.01F ? Math.round(value) + "x" : String.format(Locale.ROOT, "%.1fx", value);
	}

	private static int crashStepColor(float value) {
		if (value >= 75.0F) {
			return 0xFFAA00;
		}
		if (value >= 50.0F) {
			return 0xFF55FF;
		}
		if (value >= 25.0F) {
			return 0xC040FF;
		}
		if (value >= 10.0F) {
			return 0x5599FF;
		}
		return value >= 5.0F ? 0x55FF55 : Theme.TEXT;
	}

	/** Your Summoning Eyes as the mod counted them, so you can check it at the altar. */
	private static List<Status> eyeStatus() {
		int eyes = SummoningEyes.INSTANCE.eyes(System.currentTimeMillis());
		if (eyes <= 0) {
			return List.of(new Status(Theme.TEXT_FAINT, tr("rngdropfx.menu.eyes_status.none")));
		}
		return List.of(new Status(0xB04DFF, tr("rngdropfx.menu.eyes_status.count", eyes, SummoningEyes.INSTANCE.altarEyes())));
	}

	private void previewCrash(DragonLoot.Kind kind) {
		preview.playCrash(RngCommands.dragonSample(kind), AnimationManager.eyesOr(RngCommands.DEMO_EYES));
	}

	private static void playCrash(DragonLoot.Kind kind) {
		AnimationManager.INSTANCE.triggerCrash(RngCommands.dragonSample(kind), AnimationManager.eyesOr(RngCommands.DEMO_EYES));
	}

	/** One choice per area: from which tier a cutscene plays there, or Anti Downtime. */
	/** One button per language; the one in use is lit. */
	private List<Button> languageButtons(RngConfig c) {
		List<Button> buttons = new ArrayList<>();
		for (ModLanguage language : ModLanguage.values()) {
			buttons.add(new Button(tr(language.translationKey()), ModLanguage.parse(c.language) == language, () -> {
				c.language = language.name();
				changed();
				// Every text of the menu is new.
				pages.clear();
			}));
		}
		return buttons;
	}

	/** The page of an area whose drops have no scene of their own yet: what plays instead, and which drops it knows. */
	private List<Section> areaPage(RngConfig c, DropCategory category) {
		List<Rows.CategoryGrid.Cell> cells = new ArrayList<>();
		for (ItemDatabase.Entry entry : ItemDatabase.inCategory(category)) {
			String name = entry.label();
			if (name != null && !hasScene(name)) {
				cells.add(new Rows.CategoryGrid.Cell(name, category.icon(), name, entry.minTier().color(), null, clicked -> closeAndRun(() ->
						DropPipeline.playTest(new dev.rngdropfx.detect.DropEvent(entry.minTier(), category, "", name, entry.minTier().color(),
								"+120% ✯ Magic Find", "Test")))));
			}
		}
		List<Section> sections = new ArrayList<>();
		sections.add(new Section(section("planned"), List.of(
				new Rows.Planned(tr("rngdropfx.menu.planned"), tr("rngdropfx.menu.planned.text", tr(category.translationKey()))))));
		sections.add(new Section(section("area_now"), List.of(
				new Rows.Toggle(tr("rngdropfx.menu.option.area_on"), tr("rngdropfx.menu.option.area_on.tip"),
						() -> c.isCategoryEnabled(category), v -> c.categories.put(category.id(), v)),
				areaCutscene(c, category, tr("rngdropfx.menu.option.area_cutscene")),
				new Rows.Buttons(tr("rngdropfx.menu.area_test"), tr("rngdropfx.menu.area_test.tip"), List.of(
						new Button(tr(DropTier.VERY_RARE.translationKey()), false, () -> closeAndRun(() ->
								DropPipeline.playTest(RngCommands.sample(DropTier.VERY_RARE, category)))),
						new Button(tr(DropTier.PRAY_RNGESUS.translationKey()), true, () -> closeAndRun(() ->
								DropPipeline.playTest(RngCommands.sample(DropTier.PRAY_RNGESUS, category)))))))));
		if (!cells.isEmpty()) {
			sections.add(new Section(section("area_drops"), List.of(
					new Rows.Note(tr("rngdropfx.menu.area_drops.note")),
					new Rows.CategoryGrid(section("area_drops"), cells))));
		}
		return sections;
	}

	/** Whether a drop has a scene of its own although the rest of its area has none. */
	private static boolean hasScene(String item) {
		return dev.rngdropfx.detect.PhoenixPet.isPhoenix(item) || dev.rngdropfx.detect.ScathaPet.isScatha(item)
				|| dev.rngdropfx.detect.WikiTiki.level(item) > 0 || dev.rngdropfx.detect.DragonLoot.classify(item, 0xFFAA00) != null
				|| dev.rngdropfx.items.Dyes.find(item) != null;
	}

	/** From which tier a cutscene plays in an area. */
	private static Rows.Choice<String> areaCutscene(RngConfig c, DropCategory category, String title) {
		List<String> values = new ArrayList<>();
		values.add(RngConfig.AREA_DEFAULT);
		for (DropTier tier : DropTier.values()) {
			values.add(tier.name());
		}
		values.add(RngConfig.AREA_ANTI_DOWNTIME);
		return new Rows.Choice<>(title, tr("rngdropfx.menu.area.tip"), values, () -> c.cutsceneAreaValue(category), v -> c.setCutsceneArea(category, v),
				RngMenuScreen::areaName, RngMenuScreen::areaColor).withDetails(RngMenuScreen::areaDetail);
	}

	private List<Rows.Row> areaCutsceneRows(RngConfig c) {
		List<Rows.Row> rows = new ArrayList<>();
		rows.add(new Rows.Buttons(tr("rngdropfx.menu.area_all"), tr("rngdropfx.menu.area_all.tip"), List.of(
				new Button(tr("rngdropfx.menu.area.default"), false, () -> setAllAreas(RngConfig.AREA_DEFAULT)),
				new Button(tr("rngdropfx.menu.area.anti_downtime"), false, () -> setAllAreas(RngConfig.AREA_ANTI_DOWNTIME)))));
		for (DropCategory category : DropCategory.values()) {
			rows.add(areaCutscene(c, category, tr(category.translationKey())));
		}
		return rows;
	}

	private static String areaName(String value) {
		return switch (value) {
			case RngConfig.AREA_DEFAULT -> tr("rngdropfx.menu.area.default");
			case RngConfig.AREA_ANTI_DOWNTIME -> tr("rngdropfx.menu.area.anti_downtime");
			default -> tr(DropTier.parse(value, DropTier.CRAZY_RARE).translationKey());
		};
	}

	private static int areaColor(String value) {
		return switch (value) {
			case RngConfig.AREA_DEFAULT -> Theme.TEXT_SUB;
			case RngConfig.AREA_ANTI_DOWNTIME -> Theme.SUCCESS;
			default -> DropTier.parse(value, DropTier.CRAZY_RARE).color();
		};
	}

	private static String areaDetail(String value) {
		RngConfig c = RngConfig.get();
		return switch (value) {
			case RngConfig.AREA_DEFAULT -> tr("rngdropfx.menu.area.default.tip", tr(c.cutsceneMinTierValue().translationKey()));
			case RngConfig.AREA_ANTI_DOWNTIME -> tr("rngdropfx.menu.area.anti_downtime.tip");
			default -> tr("rngdropfx.menu.area.tier.tip", tr(DropTier.parse(value, DropTier.CRAZY_RARE).translationKey()));
		};
	}

	private void setAllAreas(String value) {
		RngConfig c = RngConfig.get();
		for (DropCategory category : DropCategory.values()) {
			c.setCutsceneArea(category, value);
		}
		changed();
	}

	private void setAllCategories(boolean value) {
		RngConfig c = RngConfig.get();
		for (DropCategory category : DropCategory.values()) {
			c.categories.put(category.id(), value);
		}
		changed();
	}

	private static List<Status> imageStatus() {
		List<Status> lines = new ArrayList<>();
		switch (SkyblockItemIndex.state()) {
			case READY -> lines.add(new Status(Theme.SUCCESS, tr("rngdropfx.menu.info.items_ready", SkyblockItemIndex.size())));
			case LOADING -> lines.add(new Status(Theme.WARNING, tr("rngdropfx.menu.info.items_loading")));
			case FAILED -> lines.add(new Status(Theme.DANGER, tr("rngdropfx.menu.info.items_failed")));
			case NOT_LOADED -> lines.add(new Status(Theme.TEXT_FAINT, tr("rngdropfx.menu.info.items_off")));
		}
		boolean pack = false;
		for (String item : PREVIEW_ITEMS) {
			pack |= ItemImages.hasPackModel(item);
		}
		lines.add(new Status(pack ? Theme.SUCCESS : Theme.TEXT_FAINT, tr(pack ? "rngdropfx.menu.info.pack_found" : "rngdropfx.menu.info.pack_missing")));
		boolean catharsis = ItemImages.isCatharsisLoaded();
		lines.add(new Status(catharsis ? Theme.SUCCESS : Theme.TEXT_FAINT,
				tr(catharsis ? "rngdropfx.menu.info.catharsis_found" : "rngdropfx.menu.info.catharsis_missing")));
		lines.add(new Status(Theme.INFO, tr("rngdropfx.menu.info.icons", IconTextures.loadedCount(), IconTextures.cachedCount())));
		return lines;
	}

	/** The sections to show: the current page, or the search results across all pages. */
	private List<Section> sections() {
		String query = search.value().trim().toLowerCase(Locale.ROOT);
		if (query.isEmpty()) {
			shownQuery = "";
			return page(tab);
		}
		if (query.equals(shownQuery)) {
			return shown;
		}
		String[] terms = query.split("\\s+");
		List<Section> results = new ArrayList<>();
		// The start page only points to other pages: what it has comes after the settings themselves.
		List<Section> start = new ArrayList<>();
		for (Tab candidate : Tab.values()) {
			String tabName = tr(candidate.key());
			for (Section section : page(candidate)) {
				String context = (tabName + " " + section.label()).toLowerCase(Locale.ROOT);
				List<Row> rows = new ArrayList<>();
				for (Row row : section.rows()) {
					String text = context + " " + row.searchText();
					boolean all = true;
					for (String term : terms) {
						if (!text.contains(term)) {
							all = false;
							break;
						}
					}
					if (all) {
						rows.add(row);
					}
				}
				if (!rows.isEmpty()) {
					(candidate == Tab.HOME ? start : results).add(new Section(tabName + "  ·  " + section.label(), rows));
				}
			}
		}
		results.addAll(start);
		shown = results;
		shownQuery = query;
		return results;
	}

	// ----- Actions -----

	private void testDrop() {
		DropCategory[] categories = DropCategory.values();
		DropCategory category = categories[RANDOM.nextInt(categories.length)];
		closeAndRun(() -> DropPipeline.playTest(RngCommands.sample(DropTier.CRAZY_RARE, category)));
	}

	private void demo() {
		closeAndRun(() -> {
			DropCategory[] categories = {DropCategory.GARDEN, DropCategory.FISHING, DropCategory.DUNGEONS,
					DropCategory.SLAYER_VOIDGLOOM, DropCategory.SLAYER_REVENANT};
			DropTier[] tiers = DropTier.values();
			for (int i = 0; i < tiers.length; i++) {
				DropPipeline.playTest(RngCommands.sample(tiers[i], categories[i]));
			}
		});
	}

	/**
	 * The switches for each drop a scene knows, with its picture; a switch you have not flipped
	 * follows the scene's tier rule.
	 */
	private static Rows.CategoryGrid sceneDropGrid(RngConfig c, AnimationKind kind, ItemStack icon) {
		List<Rows.CategoryGrid.Cell> cells = new ArrayList<>();
		for (SceneDrops.Drop drop : SceneDrops.of(kind)) {
			cells.add(new Rows.CategoryGrid.Cell(drop.name(), icon, drop.name(), drop.tier().color(),
					() -> c.sceneDropOn(kind, drop), v -> c.setSceneDrop(kind, drop.key(), v)));
		}
		return new Rows.CategoryGrid(tr("rngdropfx.menu.scene_drops"), cells);
	}

	/** Whose music the Tiki tower plays now. */
	private static String tikiMusicNote(RngConfig c) {
		TikiSong.Source source = c.tikiSong ? TikiSong.source(net.minecraft.client.Minecraft.getInstance()) : TikiSong.Source.OWN;
		return tr("rngdropfx.menu.tiki_music." + source.name().toLowerCase(Locale.ROOT));
	}

	/** A test button for the Tiki tower up to row {@code level}, named after the row's drop. */
	private Button tikiButton(int level, boolean primary) {
		return new Button(tr("rngdropfx.menu.tiki_" + level), primary, () -> closeAndRun(() ->
				AnimationManager.INSTANCE.triggerTiki(RngCommands.tikiSample(level), DropStats.next(RngCommands.tikiSample(level)))));
	}

	/** Useful things that are no animations: Don Expresso, the Bazaar guard and checklists. */
	private List<Section> toolsPage(RngConfig c) {
		java.util.function.DoubleFunction<String> seconds = v -> {
			int whole = (int) Math.round(v);
			return whole <= 0 ? tr("rngdropfx.menu.off") : String.format(Locale.ROOT, "%d:%02d", whole / 60, whole % 60);
		};
		String donKey = RngDropFxClient.donKeyName();
		return List.of(
				new Section(section("don"), List.of(
						toggle("don_timer", () -> c.donTimer, v -> c.donTimer = v),
						slider("don_first", 0, 300, 5, c::donFirstWarningValue, v -> c.donFirstWarning = (int) Math.round(v), seconds),
						slider("don_second", 0, 120, 5, c::donSecondWarningValue, v -> c.donSecondWarning = (int) Math.round(v), seconds),
						toggle("don_countdown", () -> c.donCountdown, v -> c.donCountdown = v),
						new Rows.Buttons(tr("rngdropfx.menu.don_test"), tr("rngdropfx.menu.don_test.tip"), List.of(
								new Button(tr("rngdropfx.menu.don_test_first"), false, () -> closeAndRun(() ->
										dev.rngdropfx.tools.DonExpresso.INSTANCE.preview(c.donFirstWarningValue() > 0 ? c.donFirstWarningValue() : 105))),
								new Button(tr("rngdropfx.menu.don_test_second"), true, () -> closeAndRun(() ->
										dev.rngdropfx.tools.DonExpresso.INSTANCE.preview(c.donSecondWarningValue() > 0 ? c.donSecondWarningValue() : 30))))),
						new Rows.Note(donKey.isEmpty() ? tr("rngdropfx.menu.don.note_unbound") : tr("rngdropfx.menu.don.note_key", donKey)))),
				new Section(section("bazaar"), List.of(
						toggle("bazaar_sacks", () -> c.bazaarConfirmSacks, v -> c.bazaarConfirmSacks = v),
						toggle("bazaar_inventory", () -> c.bazaarConfirmInventory, v -> c.bazaarConfirmInventory = v))),
				new Section(section("checklists"), List.of(checklists)));
	}

	private final WaypointBoard waypoints = new WaypointBoard(section("waypoint_list"));

	/** Waypoints: the routes, each for its own region, then how points are made and how they look. */
	private List<Section> waypointPage(RngConfig c) {
		java.util.function.DoubleFunction<String> blocks = v -> tr("rngdropfx.waypoints.blocks", String.format(Locale.ROOT, "%.1f", v));
		String key = RngDropFxClient.waypointKeyName();
		return List.of(
				new Section(section("waypoint_now"), List.of(
						toggle("waypoints", () -> c.waypoints, v -> c.waypoints = v),
						new Rows.StatusList(section("waypoint_now"), RngMenuScreen::waypointStatus))),
				new Section(section("waypoint_list"), List.of(waypoints)),
				new Section(section("waypoint_new"), List.of(
						new Rows.Note(key.isEmpty() ? tr("rngdropfx.menu.waypoints.no_key") : tr("rngdropfx.menu.waypoints.key", key)),
						choice("waypoint_target", List.of("LOOK", "FEET"), () -> c.waypointTarget, v -> c.waypointTarget = v),
						choice("waypoint_record", List.of("MINED", "WALK"), () -> c.waypointRecord, v -> c.waypointRecord = v),
						slider("waypoint_reach", 1.5, 12.0, 0.5, () -> c.waypointReach, v -> c.waypointReach = (float) v, blocks),
						toggle("waypoint_sound", () -> c.waypointSound, v -> c.waypointSound = v))),
				new Section(section("waypoint_look"), List.of(
						slider("waypoint_ahead", 0, 20, 1, () -> c.waypointAhead, v -> c.waypointAhead = (int) Math.round(v),
								v -> v < 0.5 ? tr("rngdropfx.waypoints.all_points") : String.valueOf((int) Math.round(v))),
						toggle("waypoint_lines", () -> c.waypointLines, v -> c.waypointLines = v),
						toggle("waypoint_tracer", () -> c.waypointTracer, v -> c.waypointTracer = v),
						toggle("waypoint_beam", () -> c.waypointBeam, v -> c.waypointBeam = v),
						toggle("waypoint_distance", () -> c.waypointDistance, v -> c.waypointDistance = v),
						toggle("waypoint_through", () -> c.waypointThroughWalls, v -> c.waypointThroughWalls = v),
						slider("waypoint_scale", 0.5, 2.0, 0.05, () -> c.waypointScale, v -> c.waypointScale = (float) v, v -> String.format(Locale.ROOT, "%.2f×", v)))));
	}

	/** One of a few values, each with a name and a line of its own. */
	private static Rows.Choice<String> choice(String key, List<String> values, java.util.function.Supplier<String> getter, Consumer<String> setter) {
		java.util.function.Function<String, String> name = v -> "rngdropfx.menu.option." + key + "." + v.toLowerCase(Locale.ROOT);
		return new Rows.Choice<>(tr("rngdropfx.menu.option." + key), tr("rngdropfx.menu.option." + key + ".tip"), values, getter, setter,
				v -> tr(name.apply(v)), v -> Theme.TEXT).withDetails(v -> tr(name.apply(v) + ".tip"));
	}

	private static List<Status> waypointStatus() {
		dev.rngdropfx.waypoints.WaypointGuide guide = dev.rngdropfx.waypoints.WaypointGuide.INSTANCE;
		if (guide.region().isEmpty()) {
			return List.of(new Status(Theme.TEXT_FAINT, tr("rngdropfx.waypoints.nowhere")));
		}
		List<Status> lines = new ArrayList<>();
		String place = dev.rngdropfx.waypoints.Regions.name(guide.region());
		lines.add(new Status(dev.rngdropfx.waypoints.Regions.color(guide.region()),
				tr("rngdropfx.waypoints.you_are_in", guide.zone().isEmpty() ? place : place + " · " + guide.zone())));
		for (dev.rngdropfx.waypoints.Route route : guide.here()) {
			if (route == guide.recording()) {
				lines.add(new Status(Theme.DANGER, tr("rngdropfx.waypoints.now_recording", route.name, route.points.size())));
			} else if (route.numbered && !route.points.isEmpty()) {
				lines.add(new Status(route.color, tr("rngdropfx.waypoints.now_next", route.name, guide.next(route) + 1, route.points.size())));
			} else {
				lines.add(new Status(route.color, tr("rngdropfx.waypoints.now_places", route.name, route.points.size())));
			}
		}
		if (lines.size() == 1) {
			lines.add(new Status(Theme.TEXT_FAINT, tr("rngdropfx.waypoints.nothing_here")));
		}
		return lines;
	}

	/** Takes in a route as the button does with the clipboard; for the automated client test. */
	public void importRoute(String text) {
		waypoints.take(text);
	}

	private final ForgePanel.Board forgeBoard = new ForgePanel.Board(section("forge_profit"));

	/** The Forge: what runs, what brings the most money, the player's tier and the reminder. */
	private List<Section> forgePage(RngConfig c) {
		java.util.function.DoubleFunction<String> minutes = v -> v < 0.5 ? tr("rngdropfx.menu.off") : tr("rngdropfx.forge.minutes", (int) Math.round(v));
		return List.of(
				new Section(section("forge_running"), List.of(new ForgePanel.Running(section("forge_running")))),
				new Section(section("forge_profit"), List.of(forgeBoard)),
				new Section(section("forge_mine"), List.of(
						slider("forge_hotm", 0, 10, 1, c::forgeHotmValue, v -> c.forgeHotm = (int) Math.round(v),
								v -> v < 0.5 ? tr("rngdropfx.forge.hotm_all") : String.valueOf((int) Math.round(v))),
						slider("forge_quick", 0, 20, 1, c::forgeQuickValue, v -> c.forgeQuick = (int) Math.round(v),
								v -> v < 0.5 ? tr("rngdropfx.menu.off") : String.valueOf((int) Math.round(v))),
						new Rows.StatusList(section("forge_mine"), RngMenuScreen::forgeStatus),
						new Rows.Note(tr("rngdropfx.forge.note")))),
				new Section(section("forge_reminder"), List.of(
						toggle("forge_reminder", () -> c.forgeReminder, v -> c.forgeReminder = v),
						slider("forge_again", 0, 60, 5, c::forgeRemindAgainValue, v -> c.forgeRemindAgain = (int) Math.round(v), minutes),
						toggle("forge_hud", () -> c.forgeHud, v -> c.forgeHud = v),
						toggle("forge_hud_list", () -> c.forgeHudList, v -> c.forgeHudList = v),
						new Rows.Buttons(tr("rngdropfx.menu.forge_test"), tr("rngdropfx.menu.forge_test.tip"), List.of(
								new Button(tr("rngdropfx.menu.forge_test_short"), true,
										() -> closeAndRun(dev.rngdropfx.forge.ForgeReminder.INSTANCE::preview)))))));
	}

	/** Whether the mayor makes the Forge faster now. */
	private static List<Status> forgeStatus() {
		boolean cole = dev.rngdropfx.items.Mayor.has("Molten Forge");
		return List.of(new Status(cole ? Theme.SUCCESS : Theme.INFO, tr(cole ? "rngdropfx.forge.cole_on" : "rngdropfx.forge.cole_off")));
	}

	private final ForgePlanner forgePlanner = new ForgePlanner(section("forge_plan"));

	/** For the automated client test: plans an item of the Forge. */
	public void planForge(String name) {
		forgePlanner.pick(dev.rngdropfx.forge.ForgeRecipes.find(name));
	}

	/** For the automated client test: a point on a row of the forge plan, in the menu's own pixels. */
	public int[] forgePlanRow() {
		return forgePlanner.rowPoint();
	}

	/** For the automated client test: searches the Forge's recipes and opens one; returns how many are listed. */
	public int showForge(String search, String openName) {
		forgeBoard.show(search, openName);
		return forgeBoard.shown().size();
	}

	/** For the automated client test: the Forge's list as text, best first. */
	public List<String> forgeRanking() {
		return forgeBoard.shown().stream().map(result -> String.format(java.util.Locale.ROOT, "%-28s %-10s %,14.0f/h %,14.0f each  %8.2f a day  cost %,.0f",
				result.recipe().name(), result.state(), result.perHour(), result.profit(), result.perDay(), result.cost())).toList();
	}

	/** For the automated client test: fixed prices for the Forge's list; null for the live ones. */
	public static void useForgePrices(dev.rngdropfx.forge.ForgeProfit.Market market) {
		ForgePanel.useMarket(market);
	}

	/** The HUD editor, inventory on screen, the stats bar and the own hotbar. */
	private List<Section> hudPage(RngConfig c) {
		String key = RngDropFxClient.hudEditorKeyName();
		String toggleKey = RngDropFxClient.hudToggleKeyName();
		return List.of(
				new Section(section("hud_master"), List.of(
						toggle("custom_hud", () -> c.customHud, v -> c.customHud = v),
						new Rows.Note(toggleKey.isEmpty() ? tr("rngdropfx.menu.custom_hud.note") : tr("rngdropfx.menu.custom_hud.note_key", toggleKey)))),
				new Section(section("hud_layout"), List.of(
						new Rows.Buttons(tr("rngdropfx.menu.hud_editor"), tr("rngdropfx.menu.hud_editor.tip"), List.of(
								new Button(tr("rngdropfx.menu.hud_editor.open"), true,
										() -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new dev.rngdropfx.hud.HudEditorScreen(this))),
								new Button(tr("rngdropfx.menu.hud_editor.reset"), false, dev.rngdropfx.hud.HudLayout::resetAll))),
						new Rows.Note(key.isEmpty() ? tr("rngdropfx.menu.hud_editor.note") : tr("rngdropfx.menu.hud_editor.note_key", key)))),
				new Section(section("hud_screen"), List.of(
						new Rows.Choice<>(tr("rngdropfx.menu.option.fire_overlay"), tr("rngdropfx.menu.option.fire_overlay.tip"),
								Arrays.asList(RngConfig.FireOverlay.values()), c::fireOverlayValue, v -> c.fireOverlay = v.name(),
								v -> tr(v.translationKey()), v -> Theme.TEXT).withDetails(v -> tr(v.translationKey() + ".tip")))),
				new Section(section("hud_sidebar"), List.of(
						toggle("sidebar_hud", () -> c.sidebarHud, v -> c.sidebarHud = v),
						new Rows.Note(tr("rngdropfx.menu.sidebar.note")))),
				new Section(section("hud_inventory"), List.of(
						toggle("inventory_hud", () -> c.inventoryHud, v -> c.inventoryHud = v))),
				new Section(section("hud_stats"), List.of(
						toggle("stats_hud", () -> c.statsHud, v -> c.statsHud = v),
						toggle("stats_fps", () -> c.statsFps, v -> c.statsFps = v),
						toggle("stats_ping", () -> c.statsPing, v -> c.statsPing = v),
						toggle("stats_tps", () -> c.statsTps, v -> c.statsTps = v),
						new Rows.Note(tr("rngdropfx.menu.stats.note")))),
				new Section(section("hud_hotbar"), List.of(
						toggle("custom_hotbar", () -> c.customHotbar, v -> c.customHotbar = v),
						toggle("hotbar_animation", () -> c.hotbarAnimation, v -> c.hotbarAnimation = v))));
	}

	private final ShardBrowser shardBrowser = new ShardBrowser(section("shard_book"));
	private final CommandKeyList commandKeys = new CommandKeyList(section("command_list"));
	/** Waits for a key for a command key; returns true when it took the key. Null when nothing waits. */
	private java.util.function.Predicate<KeyEvent> keyCapture;
	private Runnable keyCaptureCancel;
	/** The character of a captured key comes after it: it must not start a search. */
	private boolean swallowChar;

	/** The next key press goes to {@code capture} (until it returns true); Esc and clicks elsewhere cancel. */
	void captureKey(java.util.function.Predicate<KeyEvent> capture, Runnable onCancel) {
		cancelKeyCapture();
		keyCapture = capture;
		keyCaptureCancel = onCancel;
	}

	void cancelKeyCapture() {
		Runnable cancel = keyCaptureCancel;
		keyCapture = null;
		keyCaptureCancel = null;
		if (cancel != null) {
			cancel.run();
		}
	}

	/** Adds a command key line and waits for its key, as the button does; for the automated client test. */
	public void addCommandKey() {
		openTab("commands");
		commandKeys.add(this);
	}

	/** True while a command key waits for its key; for the automated client test. */
	public boolean waitsForKey() {
		return keyCapture != null;
	}

	/** Shards: a book to look every shard up in; nothing on this page is a setting. */
	private List<Section> shardPage(RngConfig c) {
		return List.of(new Section(section("shard_book"), List.of(new Rows.Note(tr("rngdropfx.menu.shards.note")), shardBrowser)));
	}

	/** For the automated client test: what the shard book shows (null for every skill, stat or rarity). */
	public void showShards(String search, dev.rngdropfx.items.Shards.Skill skill, dev.rngdropfx.items.Shards.Filter filter,
			dev.rngdropfx.items.Shards.Rarity rarity, String openName) {
		shardBrowser.show(search, skill, filter, rarity, openName);
	}

	/** How many shards the shard book shows now; for the automated client test. */
	public int shownShards() {
		return shardBrowser.shownCount();
	}

	/** How much the mod takes of each frame, live: overview with graph, every part, memory and saving. */
	private List<Section> performancePage() {
		return List.of(
				new Section(section("perf_overview"), List.of(new PerformancePanel.Overview(section("perf_overview")))),
				new Section(section("perf_parts"), List.of(new PerformancePanel.Parts(section("perf_parts")),
						new Rows.Buttons(tr("rngdropfx.perf.reset"), tr("rngdropfx.perf.reset.tip"), List.of(
								new Button(tr("rngdropfx.perf.reset_short"), false, PerformancePanel::reset))))),
				new Section(section("perf_films"), List.of(
						toggle("film_over_world", () -> RngConfig.get().filmOverWorld, v -> RngConfig.get().filmOverWorld = v))),
				new Section(section("perf_memory"), List.of(
						new Rows.StatusList(section("perf_memory"), RngMenuScreen::memoryStatus),
						new Rows.Note(tr("rngdropfx.perf.note")))));
	}

	private static List<Status> memoryStatus() {
		Runtime runtime = Runtime.getRuntime();
		long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
		long max = runtime.maxMemory() / (1024L * 1024L);
		List<Status> lines = new ArrayList<>();
		lines.add(new Status(used > max * 0.85 ? Theme.WARNING : Theme.INFO, tr("rngdropfx.perf.memory.heap", used, max)));
		dev.rngdropfx.clips.ClipRecorder.Status clips = dev.rngdropfx.clips.ClipRecorder.INSTANCE.status();
		if (clips.recording()) {
			lines.add(new Status(Theme.WARNING, tr("rngdropfx.perf.memory.clips_on", clips.bytes() / (1024L * 1024L))));
		} else {
			lines.add(new Status(Theme.SUCCESS, tr("rngdropfx.perf.memory.clips_off")));
		}
		lines.add(new Status(Theme.INFO, tr("rngdropfx.perf.memory.pictures", dev.rngdropfx.items.ItemImages.cachedPictures())));
		lines.add(new Status(Theme.SUCCESS, tr("rngdropfx.perf.memory.saved", dev.rngdropfx.config.BackgroundWriter.written())));
		return lines;
	}

	/** What the Performance tab shows now; for the automated client test. */
	public dev.rngdropfx.perf.ModProfiler.Report performanceReport() {
		return PerformancePanel.report();
	}

	private final ProfileImport profileImport = new ProfileImport(section("profile_import"));
	private static long profileCopiedAt;

	/** Settings as a code: copy it, import one from a friend, keep profiles. */
	private List<Section> profilePage() {
		RngConfig c = RngConfig.get();
		return List.of(
				new Section(section("profile_sync"), List.of(
						toggle("shared_settings", () -> c.sharedSettings, v -> c.sharedSettings = v),
						new Rows.StatusList(tr("rngdropfx.profile.sync_status"), RngMenuScreen::syncStatus),
						new Rows.Buttons(tr("rngdropfx.profile.sync_folder"), tr("rngdropfx.profile.sync_folder.tip"), List.of(
								new Button(tr("rngdropfx.profile.sync_open"), false, RngMenuScreen::openSharedFolder))))),
				new Section(section("profile_share"), List.of(
						new Rows.Buttons(tr("rngdropfx.profile.share"), tr("rngdropfx.profile.share.tip"), List.of(
								new Button(tr("rngdropfx.profile.copy_code"), true, () -> {
									net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(
											dev.rngdropfx.config.SettingsCode.export(RngConfig.get()));
									profileCopiedAt = System.currentTimeMillis();
								}))),
						new Rows.StatusList(tr("rngdropfx.profile.code_status"), RngMenuScreen::profileStatus),
						new Rows.Note(tr("rngdropfx.profile.local_note")))),
				new Section(section("profile_import"), List.of(profileImport)),
				new Section(section("profile_saved"), List.of(new ProfileList(section("profile_saved")))));
	}

	private static List<Status> syncStatus() {
		List<Status> lines = new ArrayList<>();
		if (!RngConfig.get().sharedSettings) {
			lines.add(new Status(Theme.TEXT_FAINT, tr("rngdropfx.profile.sync.off")));
			return lines;
		}
		dev.rngdropfx.config.SharedStore.Restored restored = dev.rngdropfx.config.SharedStore.lastRestore();
		switch (restored.origin()) {
			case SHARED -> lines.add(new Status(Theme.SUCCESS, tr("rngdropfx.profile.sync.from_shared")));
			case OTHER_INSTANCE -> lines.add(new Status(Theme.SUCCESS, tr("rngdropfx.profile.sync.from_other", restored.from().toString())));
			default -> lines.add(new Status(Theme.SUCCESS, tr("rngdropfx.profile.sync.on")));
		}
		lines.add(new Status(Theme.INFO, dev.rngdropfx.config.SharedStore.dir().toString()));
		String error = dev.rngdropfx.config.SharedStore.lastError();
		if (error != null) {
			lines.add(new Status(Theme.WARNING, tr("rngdropfx.profile.sync.error", error)));
		}
		return lines;
	}

	private static void openSharedFolder() {
		try {
			java.nio.file.Path folder = dev.rngdropfx.config.SharedStore.dir();
			java.nio.file.Files.createDirectories(folder);
			net.minecraft.util.Util.getPlatform().openPath(folder);
		} catch (java.io.IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not open the shared settings folder", e);
		}
	}

	private static List<Status> profileStatus() {
		String code = dev.rngdropfx.config.SettingsCode.export(RngConfig.get());
		List<Status> lines = new ArrayList<>();
		lines.add(new Status(Theme.INFO, tr("rngdropfx.profile.code_length", code.length())));
		if (System.currentTimeMillis() - profileCopiedAt < 3000L) {
			lines.add(new Status(Theme.SUCCESS, tr("rngdropfx.profile.copied")));
		}
		return lines;
	}

	/** Takes over a profile code as if pasted in the menu; used by the automated client test. */
	public int importProfileCode(String code) {
		return profileImport.importCode(code);
	}

	private final ChecklistBoard checklists = new ChecklistBoard(section("checklists"));
	private final ItemPlanner itemPlanner = new ItemPlanner(section("planner"));

	/**
	 * Looks an item up in the planner.
	 *
	 * @return how many steps its plan has; used by the automated client test
	 */
	public int planItem(String itemName) {
		return itemPlanner.lookUp(itemName);
	}

	/** Opens the options of a step of the shown plan, e.g. "ultimate"; used by the automated client test. */
	public void openPlanOptions(String step) {
		itemPlanner.openOptions(step);
	}

	/** The trophy cabinet: the shelves, then how clips are recorded, the microphone and the MP4 export. */
	private final TrophyAlbum trophyAlbum = new TrophyAlbum(section("cabinet"));

	/** Shows this page of the sticker album; for the automated client test. */
	public void showAlbumPage(DropCategory category) {
		trophyAlbum.showPage(category);
	}

	/** A scene page's preview: the stage and a button that plays this scene on it, without leaving the menu. */
	private Section scenePreview(Runnable play) {
		return new Section(section("watch"), List.of(
				new Rows.PreviewStage(section("watch"), preview),
				new Rows.Buttons(tr("rngdropfx.menu.preview.this"), tr("rngdropfx.menu.preview.this.tip"), List.of(
						new Button(tr("rngdropfx.menu.preview.play"), true, play),
						new Button(tr("rngdropfx.menu.preview.stop"), false, preview::stop)))));
	}

	/** Plays the Tarantula film in the menu, with a drop of the test command. */
	private void previewTarantula(String drop) {
		DropEvent sample = RngCommands.tarantulaSample(drop);
		preview.playTarantula(sample, DropStats.next(sample));
	}

	/** The same in the game, from a test button. */
	private Button tarantulaButton(String drop, String name, boolean primary) {
		return new Button(tr(name), primary, () -> closeAndRun(() -> {
			DropEvent sample = RngCommands.tarantulaSample(drop);
			AnimationManager.INSTANCE.triggerTarantula(sample, DropStats.next(sample));
		}));
	}

	/** Plays the Inferno film in the menu, with a drop of the test command. */
	private void previewInferno(String drop) {
		DropEvent sample = RngCommands.infernoSample(drop);
		preview.playInferno(sample, DropStats.next(sample));
	}

	/** The same in the game, from a test button. */
	private Button infernoButton(String drop, String name, boolean primary) {
		return new Button(tr(name), primary, () -> closeAndRun(() -> {
			DropEvent sample = RngCommands.infernoSample(drop);
			AnimationManager.INSTANCE.triggerInferno(sample, DropStats.next(sample));
		}));
	}

	/** A dye drop for the test buttons. */
	private static dev.rngdropfx.detect.DropEvent dyeSample(String name, DropTier tier) {
		return new dev.rngdropfx.detect.DropEvent(tier, DropCategory.MINING, "", name, 0xFFAA00, "+120% ✯ Magic Find", "Test");
	}

	private List<Section> soundPage(RngConfig c) {
		return List.of(
				new Section(section("sound_style"), List.of(
						new Rows.Choice<>(tr("rngdropfx.menu.option.drop_sound"), tr("rngdropfx.menu.option.drop_sound.tip"),
								Arrays.asList(DropSound.values()), c::dropSoundValue, v -> c.dropSound = v.name(),
								v -> tr(v.translationKey()), DropSound::color),
						new SoundPads(tr("rngdropfx.menu.sound_pads")),
						new Rows.Note(tr("rngdropfx.menu.sound_style.note")))),
				new Section(section("sound"), List.of(
						toggle("sounds", () -> c.sounds, v -> c.sounds = v),
						slider("volume", 0.0, 2.0, 0.05, c::soundVolumeValue, v -> c.soundVolume = (float) v, v -> Math.round(v * 100) + "%"),
						slider("totem_volume", 0.0, 2.0, 0.05, c::totemSoundVolumeValue, v -> c.totemSoundVolume = (float) v,
								v -> Math.round(v * 100) + "%"),
						slider("fanfare_volume", 0.0, 2.0, 0.05, c::fanfareVolumeValue, v -> c.fanfareVolume = (float) v,
								v -> Math.round(v * 100) + "%"))));
	}

	private List<Section> clipPage(RngConfig c) {
		this.microphones = dev.rngdropfx.clips.ClipRecorder.microphones();
		List<String> microphones = new ArrayList<>();
		microphones.add("");
		microphones.addAll(this.microphones);
		if (c.clipMicDevice != null && !c.clipMicDevice.isEmpty() && !microphones.contains(c.clipMicDevice)) {
			microphones.add(c.clipMicDevice);
		}
		List<Integer> seconds = List.of(3, 5, 10, 15, 20, 30);
		List<Integer> heights = List.of(480, 720, 1080);
		List<Integer> rates = List.of(20, 30, 60);
		ClipItemGrid clipItems = new ClipItemGrid(section("clip_items"));
		return List.of(
				new Section(section("clip_cards"), List.of(new TrophyShelf(section("clip_cards"), true))),
				new Section(section("clips"), List.of(
						toggle("clips", () -> c.clips, v -> c.clips = v),
						tierChoice("clip_tier", c::clipMinTierValue, v -> c.clipMinTier = v.name()),
						new Rows.Choice<>(tr("rngdropfx.menu.option.clip_before"), tr("rngdropfx.menu.option.clip_before.tip"), seconds,
								c::clipSecondsBeforeValue, v -> c.clipSecondsBefore = v, v -> tr("rngdropfx.menu.seconds", v), v -> Theme.TEXT_SUB),
						new Rows.Choice<>(tr("rngdropfx.menu.option.clip_height"), tr("rngdropfx.menu.option.clip_height.tip"), heights,
								c::clipHeightValue, v -> c.clipHeight = v, v -> v + "p", v -> v >= 1080 ? Theme.WARNING : Theme.TEXT_SUB),
						new Rows.Choice<>(tr("rngdropfx.menu.option.clip_fps"), tr("rngdropfx.menu.option.clip_fps.tip"), rates,
								c::clipFpsValue, v -> c.clipFps = v, v -> v + " FPS", v -> v >= 60 ? Theme.WARNING : Theme.TEXT_SUB),
						slider("clip_space", 0.5, 20.0, 0.5, c::clipMaxGbValue, v -> c.clipMaxGb = (float) v,
								v -> String.format(Locale.ROOT, "%.1f GB", v)),
						new Rows.StatusList(tr("rngdropfx.menu.clip_status"), RngMenuScreen::clipStatus),
						new Rows.Buttons(tr("rngdropfx.menu.clip_actions"), tr("rngdropfx.menu.clip_actions.tip"), List.of(
								new Button(tr("rngdropfx.menu.clip_folder"), false, RngMenuScreen::openClipFolder),
								new Button(tr("rngdropfx.menu.clip_save"), true, () -> closeAndRun(() ->
										RngDropFxClient.saveClip(net.minecraft.client.Minecraft.getInstance()))))))),
				new Section(section("clip_items"), List.of(
						new Rows.Note(tr("rngdropfx.menu.clip_items.note")),
						clipItems,
						new Rows.Buttons(tr("rngdropfx.menu.clip_items.all"), tr("rngdropfx.menu.clip_items.all.tip"), List.of(
								new Button(tr("rngdropfx.menu.all_on"), false, () -> {
									clipItems.setAllShown(true);
									changed();
								}),
								new Button(tr("rngdropfx.menu.all_off"), false, () -> {
									clipItems.setAllShown(false);
									changed();
								}),
								new Button(tr("rngdropfx.menu.clip_items.reset"), false, () -> {
									if (c.clipItems != null) {
										c.clipItems.clear();
									}
									changed();
								}))))),
				new Section(section("microphone"), List.of(
						toggle("clip_mic", () -> c.clipMic, v -> c.clipMic = v),
						new Rows.Choice<>(tr("rngdropfx.menu.option.clip_mic_device"), tr("rngdropfx.menu.option.clip_mic_device.tip"), microphones,
								() -> c.clipMicDevice == null ? "" : c.clipMicDevice, v -> c.clipMicDevice = v,
								v -> v.isEmpty() ? tr("rngdropfx.menu.mic_default") : v, v -> Theme.TEXT_SUB),
						slider("clip_mic_volume", 0.0, 3.0, 0.05, c::clipMicVolumeValue, v -> c.clipMicVolume = (float) v,
								v -> Math.round(v * 100) + "%"),
						new MicMeter(tr("rngdropfx.menu.option.mic_level"), tr("rngdropfx.menu.option.mic_level.tip")),
						new Rows.Note(tr("rngdropfx.menu.mic.note")))),
				new Section(section("export"), List.of(
						new Rows.StatusList(tr("rngdropfx.menu.ffmpeg_status"), RngMenuScreen::ffmpegStatus),
						new Rows.Note(tr("rngdropfx.menu.export.note")))));
	}

	private static List<Status> clipStatus() {
		RngConfig c = RngConfig.get();
		dev.rngdropfx.clips.ClipRecorder.Status status = dev.rngdropfx.clips.ClipRecorder.INSTANCE.status();
		List<Status> lines = new ArrayList<>();
		if (!c.clips) {
			lines.add(new Status(Theme.TEXT_FAINT, tr("rngdropfx.menu.clip_status.off")));
		} else if (status.failed()) {
			lines.add(new Status(Theme.WARNING, tr("rngdropfx.menu.clip_status.failed")));
		} else if (!status.recording()) {
			lines.add(new Status(Theme.INFO, tr("rngdropfx.menu.clip_status.starting")));
		} else {
			lines.add(new Status(Theme.SUCCESS, tr("rngdropfx.menu.clip_status.recording", Math.round(status.seconds()),
					Math.round(status.bytes() / 1048576.0F), c.clipHeightValue(), c.clipFpsValue())));
			if (status.skippedPerSecond() > 0) {
				lines.add(new Status(Theme.WARNING, tr("rngdropfx.menu.clip_status.skipped", status.skippedPerSecond())));
			}
		}
		if (c.clips) {
			String mic = switch (status.mic()) {
				case OFF -> "off";
				case STARTING -> "starting";
				case RECORDING -> "recording";
				case NO_DEVICE -> "no_device";
				case FAILED -> "failed";
			};
			int color = switch (status.mic()) {
				case RECORDING -> Theme.SUCCESS;
				case NO_DEVICE -> Theme.WARNING;
				case FAILED -> Theme.DANGER;
				case STARTING -> Theme.INFO;
				case OFF -> Theme.TEXT_FAINT;
			};
			lines.add(new Status(color, tr("rngdropfx.menu.mic_status." + mic)));
		}
		if (status.pending()) {
			lines.add(new Status(Theme.INFO, tr("rngdropfx.menu.clip_status.pending")));
		}
		if (status.saving() > 0) {
			lines.add(new Status(Theme.INFO, tr("rngdropfx.menu.clip_status.saving")));
		}
		if (c.clips && status.last() != null) {
			lines.add(new Status(status.last().saved() ? Theme.SUCCESS : Theme.WARNING, tr(status.last().key(), status.last().detail())));
		}
		return lines;
	}

	private static List<Status> chatLogStatus() {
		if (!RngConfig.get().chatLog) {
			return List.of(new Status(Theme.TEXT_FAINT, tr("rngdropfx.menu.chat_log_status.off")));
		}
		return List.of(new Status(Theme.SUCCESS, tr("rngdropfx.menu.chat_log_status.on", dev.rngdropfx.detect.ChatLog.written())),
				new Status(Theme.INFO, dev.rngdropfx.detect.ChatLog.file().toString()));
	}

	private static void openChatLogFolder() {
		try {
			java.nio.file.Path folder = dev.rngdropfx.detect.ChatLog.file().getParent();
			java.nio.file.Files.createDirectories(folder);
			net.minecraft.util.Util.getPlatform().openPath(folder);
		} catch (java.io.IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not open the chat log folder", e);
		}
	}

	private static String reportState = "off";

	private static void makeReport() {
		try {
			dev.rngdropfx.detect.CheckReport.make(net.minecraft.client.Minecraft.getInstance());
			reportState = "done";
		} catch (java.io.IOException e) {
			RngDropFxClient.LOGGER.warn("Could not write the report", e);
			reportState = "failed";
		}
	}

	private static List<Status> reportStatus() {
		Status state = new Status(reportState.equals("done") ? Theme.SUCCESS : reportState.equals("failed") ? Theme.DANGER : Theme.TEXT_FAINT,
				tr("rngdropfx.menu.report_status." + reportState));
		return reportState.equals("done") ? List.of(state, new Status(Theme.INFO, dev.rngdropfx.detect.CheckReport.file().toString())) : List.of(state);
	}

	/** Whether the films come out in the right colours on this computer. */
	private static List<Status> filmStatus() {
		return switch (FilmStage.colours()) {
			case UNSEEN -> List.of(new Status(Theme.TEXT_FAINT, tr("rngdropfx.menu.film_colours.unseen")));
			case RIGHT -> List.of(new Status(Theme.SUCCESS, tr("rngdropfx.menu.film_colours.right")));
			case TINTED -> List.of(new Status(Theme.WARNING, tr("rngdropfx.menu.film_colours.tinted")),
					new Status(Theme.INFO, tr("rngdropfx.menu.film_colours.tinted.hint")));
			case VEILED -> List.of(new Status(Theme.DANGER, tr("rngdropfx.menu.film_colours.veiled")),
					new Status(Theme.INFO, tr("rngdropfx.menu.film_colours.veiled.hint")));
		};
	}

	private static List<Status> ffmpegStatus() {
		java.nio.file.Path ffmpeg = dev.rngdropfx.clips.Ffmpeg.find(RngConfig.get().ffmpegPath);
		if (ffmpeg == null) {
			return List.of(new Status(Theme.TEXT_FAINT, tr("rngdropfx.menu.ffmpeg_status.none")));
		}
		return List.of(new Status(Theme.SUCCESS, tr("rngdropfx.menu.ffmpeg_status.found", ffmpeg.toString())));
	}

	private static void openClipFolder() {
		try {
			java.nio.file.Files.createDirectories(dev.rngdropfx.clips.ClipRecorder.folder());
			net.minecraft.util.Util.getPlatform().openPath(dev.rngdropfx.clips.ClipRecorder.folder());
		} catch (java.io.IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not open the clip folder", e);
		}
	}

	/** Opens the player for a trophy's clip; back from there returns to this menu. */
	void openClip(dev.rngdropfx.stats.Trophies.Trophy trophy) {
		minecraft.gui.setScreen(new ClipPlayerScreen(this, trophy));
	}

	/** Closes the menu (so the animation is visible) and then runs the action. */
	private void closeAndRun(Runnable action) {
		onClose();
		action.run();
	}

	@Override
	public void tick() {
		super.tick();
		preview.tick(minecraft);
	}

	/** The slot machine with a random drop. */
	private void previewSlots() {
		DropEvent sample = RngCommands.slotsSample();
		preview.playSlots(sample, DropStats.next(sample));
	}

	/** The preview stage of the cutscene page. Used by the automated client test. */
	public AnimationPreview preview() {
		return preview;
	}

	@Override
	public void removed() {
		preview.stop();
		if (dirty) {
			dirty = false;
			RngConfig.save();
		}
		super.removed();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	// ----- Input -----

	private boolean inContent(double mouseX, double mouseY) {
		return mouseX >= contentLeft && mouseX < contentRight && mouseY >= contentTop && mouseY < contentBottom;
	}

	private boolean inClose(double mouseX, double mouseY) {
		return mouseX >= closeX && mouseX < closeX + 18 && mouseY >= closeY && mouseY < closeY + 18;
	}

	/** The sidebar row under the mouse: a group's header or a page; null for none. */
	private SideEntry sideEntryAt(double mouseX, double mouseY) {
		if (mouseX < wx + 4 || mouseX >= wx + sideWidth - 4 || mouseY < tabsTop || mouseY >= tabsBottom) {
			return null;
		}
		double y = mouseY - tabsTop + Math.round(tabScroll);
		for (SideEntry entry : sideEntries) {
			if (y >= entry.y() && y < entry.y() + entry.height()) {
				return entry;
			}
		}
		return null;
	}

	/**
	 * Where a page's row sits, from the top of the sidebar's list, with its group unfolded and the others
	 * folded: the place it settles at.
	 */
	private int restingTop(Tab target) {
		int y = 0;
		for (Category category : Category.values()) {
			y += GROUP_HEIGHT;
			if (category == target.category && category.single()) {
				return y - GROUP_HEIGHT;
			}
			if (category == target.category) {
				return y + category.tabs().indexOf(target) * tabHeight;
			}
			y += GROUP_GAP;
		}
		return y;
	}

	/** The height of the sidebar's list with its biggest group unfolded. */
	private int restingHeight() {
		int most = 0;
		for (Category category : Category.values()) {
			most = Math.max(most, category.tabs().size());
		}
		return Category.values().length * (GROUP_HEIGHT + GROUP_GAP) + most * tabHeight;
	}

	/** Lays the sidebar's rows out as the groups are unfolded now. */
	private List<SideEntry> layOutSide() {
		List<SideEntry> entries = new ArrayList<>();
		int y = 0;
		for (Category category : Category.values()) {
			entries.add(new SideEntry(category, null, y, GROUP_HEIGHT));
			y += GROUP_HEIGHT;
			float open = FxEase.inOut(categoryOpen[category.ordinal()]);
			if (open > 0.001F && !category.single()) {
				int child = y;
				for (Tab candidate : category.tabs()) {
					entries.add(new SideEntry(category, candidate, child, tabHeight));
					child += tabHeight;
				}
				y += Math.round((child - y) * open);
			}
			y += GROUP_GAP;
		}
		return entries;
	}

	private boolean inSideButton(int buttonY, double mouseX, double mouseY) {
		int left = compact ? wx + 6 : wx + 10;
		int right = compact ? wx + sideWidth - 6 : wx + sideWidth - 10;
		return mouseX >= left && mouseX < right && mouseY >= buttonY && mouseY < buttonY + 18;
	}

	private boolean inScrollbar(double mouseX, double mouseY) {
		return scrollbarVisible && mouseX >= contentRight - 9 && mouseX < contentRight && mouseY >= contentTop && mouseY < contentBottom;
	}

	private Row rowAt(double mouseX, double mouseY) {
		if (!inContent(mouseX, mouseY)) {
			return null;
		}
		for (Section section : sections()) {
			for (Row row : section.rows()) {
				if (row.contains(mouseX, mouseY)) {
					return row;
				}
			}
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = event.button();
		// A click anywhere ends waiting for a key (the key button itself starts it again).
		cancelKeyCapture();
		swallowChar = false;
		if (search.contains(mouseX, mouseY)) {
			search.click(font, mouseX, searchTextLeft);
			focus(search);
			return true;
		}
		focus(null);
		if (inClose(mouseX, mouseY)) {
			clickSound(1.0F);
			onClose();
			return true;
		}
		SideEntry entry = sideEntryAt(mouseX, mouseY);
		if (entry != null) {
			clickSound(1.0F);
			if (entry.tab() != null) {
				switchTab(entry.tab());
			} else if (entry.category() != tab.category || !search.value().isBlank()) {
				// A group's header opens the page last used in that group.
				List<Tab> tabs = entry.category().tabs();
				switchTab(lastInCategory.getOrDefault(entry.category(), tabs.get(0)));
			}
			return true;
		}
		if (inSideButton(testY, mouseX, mouseY)) {
			clickSound(1.0F);
			testDrop();
			return true;
		}
		if (inSideButton(demoY, mouseX, mouseY)) {
			clickSound(1.0F);
			demo();
			return true;
		}
		if (inScrollbar(mouseX, mouseY)) {
			draggingScrollbar = true;
			float[] thumb = scrollThumb();
			if (mouseY >= thumb[0] && mouseY < thumb[0] + thumb[1]) {
				scrollbarGrab = mouseY - thumb[0];
			} else {
				scrollbarGrab = thumb[1] / 2.0;
				dragScrollbar(mouseY);
			}
			return true;
		}
		Row row = rowAt(mouseX, mouseY);
		if (row != null && row.click(this, mouseX, mouseY, button)) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (dragging != null) {
			dragging.drag(this, event.x(), event.y());
			return true;
		}
		if (draggingScrollbar) {
			dragScrollbar(event.y());
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		boolean handled = dragging != null || draggingScrollbar;
		if (dragging != null) {
			dragging.release(this);
			dragging = null;
		}
		draggingScrollbar = false;
		return handled || super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (tabScrollMax > 0 && mouseX >= wx && mouseX < wx + sideWidth && mouseY >= tabsTop && mouseY < tabsBottom) {
			tabScroll = Math.max(0.0F, Math.min(tabScrollMax, tabScroll - (float) scrollY * tabHeight));
			return true;
		}
		if (inContent(mouseX, mouseY)) {
			scrollTarget = clampScroll(scrollTarget - (float) scrollY * 30.0F);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		swallowChar = false;
		if (keyCapture != null) {
			if (keyCapture.test(event)) {
				keyCapture = null;
				keyCaptureCancel = null;
				// A key that types a character sends it right after: it must not land in the next field.
				swallowChar = GLFW.glfwGetKeyName(key, event.scancode()) != null;
			}
			return true;
		}
		if (focused != null) {
			if (key == GLFW.GLFW_KEY_ESCAPE) {
				if (focused == search && !search.value().isEmpty()) {
					search.setValue("");
					searchChanged();
				} else {
					focus(null);
				}
				return true;
			}
			if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_TAB) {
				TextInput submitted = focused;
				focus(null);
				if (submitted.onSubmit != null && key != GLFW.GLFW_KEY_TAB) {
					submitted.onSubmit.run();
				}
				return true;
			}
			focused.keyPressed(event, minecraft);
			// While typing, no other key does anything (so "E" does not close the menu, for example).
			return true;
		}
		if (key == GLFW.GLFW_KEY_ESCAPE && !search.value().isEmpty()) {
			// The first Escape clears an active search, the next one closes the menu.
			search.setValue("");
			searchChanged();
			return true;
		}
		if (event.hasControlDown() && key == GLFW.GLFW_KEY_F) {
			focus(search);
			return true;
		}
		if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP || (key == GLFW.GLFW_KEY_TAB && event.hasControlDown())) {
			boolean back = key == GLFW.GLFW_KEY_UP || (key == GLFW.GLFW_KEY_TAB && event.hasShiftDown());
			int next = Math.floorMod(tab.ordinal() + (back ? -1 : 1), Tab.values().length);
			switchTab(Tab.values()[next]);
			return true;
		}
		if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_PAGE_UP) {
			float page = (contentBottom - contentTop) * 0.8F;
			scrollTarget = clampScroll(scrollTarget + (key == GLFW.GLFW_KEY_PAGE_DOWN ? page : -page));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (swallowChar) {
			swallowChar = false;
			return true;
		}
		if (focused != null) {
			return focused.charTyped(event);
		}
		if (event.isAllowedChatCharacter() && !Character.isWhitespace(event.codepoint())) {
			// Typing anywhere starts a search.
			focus(search);
			return search.charTyped(event);
		}
		return super.charTyped(event);
	}

	private float clampScroll(float value) {
		float max = Math.max(0, contentHeight - (contentBottom - contentTop));
		return Math.max(0.0F, Math.min(max, value));
	}

	/** Top and height of the scrollbar thumb. */
	private float[] scrollThumb() {
		float view = contentBottom - contentTop - 8;
		float height = Math.max(18.0F, view * view / Math.max(1, contentHeight));
		float max = Math.max(1, contentHeight - (contentBottom - contentTop));
		float top = contentTop + 4 + (view - height) * (scroll / max);
		return new float[] {top, height};
	}

	private void dragScrollbar(double mouseY) {
		float view = contentBottom - contentTop - 8;
		float[] thumb = scrollThumb();
		float max = Math.max(0, contentHeight - (contentBottom - contentTop));
		float fraction = (float) ((mouseY - scrollbarGrab - contentTop - 4) / Math.max(1.0F, view - thumb[1]));
		scrollTarget = clampScroll(fraction * max);
		scroll = scrollTarget;
	}

	// ----- Drawing -----

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		float open = FxEase.out(Theme.clamp01((System.nanoTime() - openNanos) / 220_000_000.0F));
		if (minecraft.level == null) {
			extractPanorama(graphics, partialTick);
		}
		if (RngConfig.get().menuBlur) {
			extractBlurredBackground(graphics);
		}
		Paint.fill(graphics, 0, 0, width, height, Theme.argb(0.62F * open, Theme.BG_DEEP));
		int accent = palette.accent();
		Paint.fillGradient(graphics, 0, 0, width, height / 2, Theme.argb(0.12F * open, accent), Theme.argb(0.0F, accent));
		if (RngConfig.get().colorfulMenu) {
			// A second colour from below: the page's colour turned round the colour wheel.
			int second = Theme.secondary(accent);
			Paint.fillGradient(graphics, 0, height / 2, width, height, Theme.argb(0.0F, second), Theme.argb(0.10F * open, second));
		}
		minecraft.gui.hud.extractDeferredSubtitles();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		long measured = dev.rngdropfx.perf.ModProfiler.start();
		try {
			drawMenu(graphics, mouseX, mouseY, partialTick);
		} finally {
			dev.rngdropfx.perf.ModProfiler.end(dev.rngdropfx.perf.ModProfiler.Part.MENU, measured);
		}
	}

	private void drawMenu(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		long now = System.nanoTime();
		dt = lastFrameNanos == 0L ? 0.0F : Math.min((now - lastFrameNanos) / 1.0E9F, 0.1F);
		lastFrameNanos = now;
		time = (now - openNanos) / 1.0E9F;
		// The page's colour; on a change of page it blends over in about a sixth of a second.
		int tintTarget = search.value().isBlank() ? tab.tint() : Theme.accent();
		shownTint = shownTint < 0 ? tintTarget : Theme.mix(shownTint, tintTarget, Math.min(1.0F, dt * 10.0F));
		palette = Theme.derive(shownTint);
		frameGraphics = graphics;

		if (pages.containsKey(Tab.CLIPS) && !microphones.equals(dev.rngdropfx.clips.ClipRecorder.microphones())) {
			pages.remove(Tab.CLIPS);
		}
		if (time > 0.5F && now - pageNanos > 400_000_000L) {
			// Nothing moves any more: the other pages, one per frame, so the search has them at hand.
			makeNextPage();
		}

		if (fontVersion != UiFont.version()) {
			// Other letters, or another size of the interface: every text is measured anew.
			fontVersion = UiFont.version();
			font = UiFont.get();
			pages.clear();
		}
		layout();
		float open = FxEase.out(Theme.clamp01((now - openNanos) / 220_000_000.0F));
		graphics.pose().pushMatrix();
		if (open < 1.0F) {
			float scale = 0.965F + 0.035F * open;
			graphics.pose().translate(width / 2.0F, height / 2.0F + (1.0F - open) * 10.0F);
			graphics.pose().scale(scale, scale);
			graphics.pose().translate(-width / 2.0F, -height / 2.0F);
		}

		drawWindow(graphics);
		boolean clickable = drawHeader(graphics, mouseX, mouseY);
		clickable |= drawSidebar(graphics, mouseX, mouseY);
		clickable |= drawContent(graphics, mouseX, mouseY, now);

		graphics.pose().popMatrix();

		if (search.contains(mouseX, mouseY)) {
			graphics.requestCursor(CursorTypes.IBEAM);
		} else if (dragging != null || draggingScrollbar) {
			graphics.requestCursor(CursorTypes.RESIZE_EW);
		} else if (clickable) {
			graphics.requestCursor(CursorTypes.POINTING_HAND);
		}
		frameGraphics = null;
	}

	private void layout() {
		compact = width < 440;
		ww = Math.max(Math.min(300, width - 8), Math.min(620, width - 40));
		wh = Math.max(Math.min(200, height - 8), Math.min(380, height - 36));
		wx = (width - ww) / 2;
		wy = (height - wh) / 2;
		sideWidth = compact ? 36 : 128;
		contentLeft = wx + sideWidth + 1;
		contentTop = wy + HEADER + 1;
		contentRight = wx + ww - 1;
		contentBottom = wy + wh - 1;
		int most = 0;
		for (Category category : Category.values()) {
			most = Math.max(most, category.tabs().size());
		}
		tabsBottom = wy + wh - 6;
		tabsTop = wy + HEADER + 8;
		// Squeeze the pages so the biggest group stays inside the window; if even that is not enough, the sidebar scrolls.
		int groups = Category.values().length * (GROUP_HEIGHT + GROUP_GAP);
		tabHeight = Math.max(16, Math.min(TAB_HEIGHT_MAX, (tabsBottom - tabsTop - groups) / most));
		if (!categoriesPlaced) {
			categoriesPlaced = true;
			categoryOpen[tab.category.ordinal()] = 1.0F;
		}
		tabScrollMax = Math.max(0, restingTop(tab) + (tab.category.tabs().size() - tab.category.tabs().indexOf(tab)) * tabHeight
				+ (Category.values().length - tab.category.ordinal() - 1) * (GROUP_HEIGHT + GROUP_GAP) + GROUP_GAP - (tabsBottom - tabsTop));
		tabScroll = Math.max(0.0F, Math.min(tabScrollMax, tabScroll));
		if (scrolledFor != tab) {
			// The open tab is always in view.
			scrolledFor = tab;
			int top = restingTop(tab);
			int visible = tabsBottom - tabsTop;
			if (top < tabScroll) {
				tabScroll = top;
			} else if (top + tabHeight > tabScroll + visible) {
				tabScroll = Math.min(tabScrollMax, top + tabHeight - visible);
			}
		}
	}

	private void drawWindow(GuiGraphicsExtractor graphics) {
		int right = wx + ww;
		int bottom = wy + wh;
		UiDraw.shadow(graphics, wx, wy, right, bottom, RADIUS, 1.0F);
		UiDraw.roundRect(graphics, wx, wy, right, bottom, RADIUS, Theme.argb(0.97F, Theme.PANEL));
		// Content well: darker, only its bottom right corner follows the window's rounding.
		fillContentShape(graphics, Theme.argb(0.92F, Theme.BG));
		boolean colourful = RngConfig.get().colorfulMenu;
		UiDraw.sheen(graphics, wx + 1, wy + 1, right - 1, wy + HEADER, RADIUS - 1, Theme.argb(colourful ? 0.20F : 0.13F, palette.accent()), true);
		Paint.fill(graphics, wx + 1, wy + HEADER, right - 1, wy + HEADER + 1, Theme.argb(1.0F, colourful ? Theme.mix(Theme.LINE, palette.accent(), 0.3F) : Theme.LINE));
		Paint.fill(graphics, wx + sideWidth, wy + HEADER + 1, wx + sideWidth + 1, bottom - 1, Theme.argb(1.0F, Theme.LINE));
		UiDraw.roundBorder(graphics, wx, wy, right, bottom, RADIUS, Theme.argb(1.0F, colourful ? Theme.mix(Theme.LINE_STRONG, palette.accent(), 0.35F)
				: Theme.LINE_STRONG));
		if (colourful) {
			UiDraw.glowLine(graphics, wx + 16, right - 16, wy, 0.9F, palette.accent(), Theme.secondary(palette.accent()));
		} else {
			UiDraw.glowLine(graphics, wx + 16, right - 16, wy, 0.9F, palette.accent());
		}
	}

	/** Fills the content well; only its bottom right corner follows the window's rounding. */
	private void fillContentShape(GuiGraphicsExtractor graphics, int argb) {
		UiDraw.roundRect(graphics, contentLeft, contentTop, contentRight, contentBottom, RADIUS - 1, argb, false, false, false, true);
	}

	private boolean drawHeader(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int right = wx + ww;
		// Logo mark.
		int lx = wx + 12;
		int ly = wy + (HEADER - 18) / 2;
		UiDraw.roundRect(graphics, lx, ly, lx + 18, ly + 18, 5, Theme.argb(1.0F, palette.strong()));
		UiDraw.sheen(graphics, lx + 1, ly + 1, lx + 17, ly + 10, 4, Theme.argb(0.45F, palette.text()), true);
		UiDraw.roundBorder(graphics, lx, ly, lx + 18, ly + 18, 5, Theme.argb(0.5F, palette.text()));
		graphics.text(font, "✦", lx + 9 - font.width("✦") / 2, ly + 5, 0xFFFFFFFF, false);

		int textX = lx + 26;
		Component name = UiFont.bold(font, "RNG Drop FX");
		if (compact) {
			graphics.text(font, name, textX, wy + (HEADER - 8) / 2, Theme.argb(1.0F, Theme.TEXT), false);
		} else {
			graphics.text(font, name, textX, wy + 8, Theme.argb(1.0F, Theme.TEXT), false);
			String sub = "/rngmation" + (version.isEmpty() ? "" : "  ·  v" + version);
			UiDraw.text(graphics, font, sub, textX, wy + 19, Theme.argb(1.0F, Theme.TEXT_FAINT));
		}

		// Close button.
		closeX = right - 12 - 18;
		closeY = wy + (HEADER - 18) / 2;
		boolean overClose = inClose(mouseX, mouseY);
		closeHover = UiDraw.approach(closeHover, overClose ? 1.0F : 0.0F, dt, 16.0F);
		if (closeHover > 0.01F) {
			UiDraw.roundRect(graphics, closeX, closeY, closeX + 18, closeY + 18, 5, Theme.argb(closeHover, Theme.mix(Theme.HOVER, Theme.DANGER, 0.18F)));
		}
		int crossColor = Theme.argb(1.0F, Theme.mix(Theme.TEXT_MUTED, Theme.DANGER, closeHover));
		UiDraw.stroke(graphics, closeX + 6.0F, closeY + 6.0F, closeX + 12.5F, closeY + 12.5F, 1.2F, crossColor);
		UiDraw.stroke(graphics, closeX + 12.5F, closeY + 6.0F, closeX + 6.0F, closeY + 12.5F, 1.2F, crossColor);

		// Search field.
		int searchWidth = compact ? Math.max(70, ww - sideWidth - 120) : Math.min(170, Math.max(100, ww / 3));
		search.width = searchWidth;
		search.height = 18;
		search.x = closeX - 8 - searchWidth;
		search.y = wy + (HEADER - 18) / 2;
		String placeholder = tr("rngdropfx.menu.search") + (compact ? "" : "   Ctrl+F");
		searchTextLeft = search.render(graphics, font, palette, dt, search.contains(mouseX, mouseY), placeholder, "", false, true);
		return overClose;
	}

	private boolean drawSidebar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		boolean clickable = false;
		boolean searching = !search.value().isBlank();
		boolean colourful = RngConfig.get().colorfulMenu;
		// The open page's group unfolds, the others fold away.
		for (Category category : Category.values()) {
			float target = category == tab.category ? 1.0F : 0.0F;
			float now = categoryOpen[category.ordinal()];
			categoryOpen[category.ordinal()] = now < target ? Math.min(target, now + dt / 0.28F) : Math.max(target, now - dt / 0.28F);
		}
		sideEntries = layOutSide();
		int scroll = Math.round(tabScroll);
		if (tabScrollMax > 0) {
			graphics.enableScissor(wx + 1, tabsTop, wx + sideWidth, tabsBottom);
		}
		int left = wx + 6;
		int right = wx + sideWidth - 6;
		int indent = compact ? 0 : 10;
		float target = tabsTop + restingTop(tab);
		for (SideEntry entry : sideEntries) {
			if (entry.tab() == tab) {
				target = tabsTop + entry.y();
			}
		}
		moveIndicator(target);
		int iy = Math.round(indicatorY) - scroll;
		// Stretched along the way it moves, the trailing edge lagging behind.
		int stretch = Math.round(Math.min(10.0F, Math.abs(indicatorSpeed) * 0.025F));
		int indicatorTop = indicatorSpeed > 0.0F ? iy - stretch : iy;
		int indicatorBottom = indicatorSpeed < 0.0F ? iy + tabHeight - 2 + stretch : iy + tabHeight - 2;
		float selectedAlpha = (searching ? 0.35F : 1.0F) * (tab.category.single() ? 0.0F : FxEase.inOut(categoryOpen[tab.category.ordinal()]));
		int rowLeft = left + indent;
		UiDraw.roundRect(graphics, rowLeft, indicatorTop, right, indicatorBottom, 5, Theme.argb(selectedAlpha, Theme.HOVER));
		Paint.fillGradient(graphics, rowLeft + 1, indicatorTop + 1, right - 1, indicatorBottom - 1, Theme.argb(0.16F * selectedAlpha, palette.accent()),
				Theme.argb(0.03F * selectedAlpha, palette.accent()));
		UiDraw.roundBorder(graphics, rowLeft, indicatorTop, right, indicatorBottom, 5,
				Theme.argb(0.35F * selectedAlpha, Theme.mix(Theme.LINE_STRONG, palette.accent(), 0.5F)));
		UiDraw.roundRect(graphics, rowLeft - 1, indicatorTop + 4, rowLeft + 3, indicatorBottom - 4, 2, Theme.argb(0.25F * selectedAlpha, palette.accent()));
		UiDraw.roundRect(graphics, rowLeft, indicatorTop + 5, rowLeft + 2, indicatorBottom - 5, 1, Theme.argb(selectedAlpha, palette.accent()));

		SideEntry hovered = sideEntryAt(mouseX, mouseY);
		for (Category category : Category.values()) {
			float hover = categoryHover[category.ordinal()];
			categoryHover[category.ordinal()] = UiDraw.approach(hover,
					hovered != null && hovered.tab() == null && hovered.category() == category ? 1.0F : 0.0F, dt, 16.0F);
		}
		for (Tab candidate : Tab.values()) {
			tabHover[candidate.ordinal()] = UiDraw.approach(tabHover[candidate.ordinal()], hovered != null && hovered.tab() == candidate ? 1.0F : 0.0F,
					dt, 16.0F);
		}
		for (SideEntry entry : sideEntries) {
			if (entry.tab() != null) {
				continue;
			}
			Category category = entry.category();
			int groupColor = category.tint();
			boolean active = category == tab.category;
			float hover = categoryHover[category.ordinal()];
			float open = FxEase.inOut(categoryOpen[category.ordinal()]);
			int hy = tabsTop + entry.y() - scroll;
			if (hover > 0.01F || category.single() && open > 0.01F) {
				UiDraw.roundRect(graphics, left, hy, right, hy + GROUP_HEIGHT - 2, 5, Theme.argb(Math.max(0.45F * hover, category.single() ? open : 0.0F), Theme.HOVER));
			}
			if (compact) {
				int iconX = wx + (sideWidth - 16) / 2;
				UiDraw.roundRect(graphics, iconX - 2, hy - 1, iconX + 18, hy + 17, 4, Theme.argb(active ? 0.5F : 0.22F + 0.2F * hover, groupColor));
				icon(graphics, category.icon(), category.tint(), iconX, hy);
				if (hovered == entry) {
					graphics.setTooltipForNextFrame(font, Component.literal(tr(category.key())), mouseX, mouseY);
				}
			} else {
				// The group's icon, small, on a tile in its colour; then its name and a fold arrow.
				UiDraw.roundRect(graphics, left + 1, hy + 1, left + 15, hy + 15, 4, Theme.argb(active ? 0.42F : 0.18F + 0.16F * hover, groupColor));
				graphics.pose().pushMatrix();
				graphics.pose().translate(left + 2.5F, hy + 2.5F);
				graphics.pose().scale(0.6875F, 0.6875F);
				icon(graphics, category.icon(), category.tint(), 0, 0);
				graphics.pose().popMatrix();
				String name = tr(category.key());
				int idle = colourful ? Theme.mix(Theme.TEXT_MUTED, groupColor, 0.45F) : Theme.TEXT_MUTED;
				int nameColor = active ? (colourful ? Theme.mix(Theme.TEXT, groupColor, 0.35F) : Theme.TEXT) : Theme.mix(idle, Theme.TEXT_SUB, hover);
				UiDraw.label(graphics, font, UiDraw.ellipsize(font, name, right - left - 34), left + 20, hy + 4, Theme.argb(1.0F, nameColor));
				int fold = Theme.argb(0.55F + 0.45F * Math.max(hover, open), active ? groupColor : Theme.TEXT_FAINT);
				if (!category.single()) {
					foldArrow(graphics, right - 9, hy + 5, open, fold);
				}
			}
			if (open <= 0.001F || category.single()) {
				continue;
			}
			// The group's pages, uncovered as it unfolds.
			List<Tab> tabs = category.tabs();
			int childTop = hy + GROUP_HEIGHT;
			int shown = Math.round(tabs.size() * tabHeight * open);
			int clipTop = Math.max(childTop, tabScrollMax > 0 ? tabsTop : childTop);
			int clipBottom = Math.min(childTop + shown, tabScrollMax > 0 ? tabsBottom : childTop + shown);
			if (clipBottom <= clipTop) {
				continue;
			}
			graphics.enableScissor(wx + 1, clipTop, wx + sideWidth, clipBottom);
			// A thin line in the group's colour joins its pages, with a tick to each.
			int guideX = compact ? wx + 3 : left + 6;
			int lastCenter = childTop + (tabs.size() - 1) * tabHeight + (tabHeight - 2) / 2;
			Paint.fill(graphics, guideX, childTop - 1, guideX + 1, lastCenter + 1, Theme.argb(0.32F, groupColor));
			for (int i = 0; i < tabs.size(); i++) {
				Tab candidate = tabs.get(i);
				int ty = childTop + i * tabHeight;
				boolean selected = candidate == tab && !searching;
				float tabHoverNow = tabHover[candidate.ordinal()];
				int center = ty + (tabHeight - 2) / 2;
				if (!compact) {
					Paint.fill(graphics, guideX + 1, center, rowLeft - 1, center + 1, Theme.argb(selected ? 0.9F : 0.32F, groupColor));
				}
				if (selected) {
					Paint.fill(graphics, guideX, ty, guideX + 1, ty + tabHeight - 2, Theme.argb(0.95F, groupColor));
				}
				if (!selected && tabHoverNow > 0.01F) {
					UiDraw.roundRect(graphics, rowLeft, ty, right, ty + tabHeight - 2, 5, Theme.argb(0.55F * tabHoverNow, Theme.HOVER));
				}
				int iconX = compact ? wx + (sideWidth - 16) / 2 + 1 : rowLeft + 6;
				int iconY = ty + (tabHeight - 2 - 16) / 2;
				int tabColor = candidate.tint();
				// In tight rows the icon is smaller, so there is air around its tile.
				boolean tight = tabHeight < 20 && !compact;
				if (colourful) {
					// A small tile in the page's colour behind its icon.
					float strength = selected ? 0.42F : 0.16F + 0.14F * tabHoverNow;
					int out = tight ? -1 : 2;
					UiDraw.roundRect(graphics, iconX - out, iconY - out, iconX + 16 + out, iconY + 16 + out, 4, Theme.argb(strength, tabColor));
				}
				if (tight) {
					graphics.pose().pushMatrix();
					graphics.pose().translate(iconX + 2.5F, iconY + 2.5F);
					graphics.pose().scale(0.6875F, 0.6875F);
					icon(graphics, candidate.icon(), candidate.tint(), 0, 0);
					graphics.pose().popMatrix();
				} else {
					icon(graphics, candidate.icon(), candidate.tint(), iconX, iconY);
				}
				String label = tr(candidate.key());
				if (!compact) {
					int idle = colourful ? Theme.mix(Theme.TEXT_MUTED, tabColor, 0.35F) : Theme.TEXT_MUTED;
					int color = selected ? palette.text() : Theme.mix(idle, Theme.TEXT_SUB, tabHoverNow);
					UiDraw.text(graphics, font, UiDraw.ellipsize(font, label, right - rowLeft - 30), rowLeft + 27, ty + (tabHeight - 2 - 8) / 2,
							Theme.argb(1.0F, color));
				} else if (hovered != null && hovered.tab() == candidate) {
					graphics.setTooltipForNextFrame(font, Component.literal(label), mouseX, mouseY);
				}
			}
			graphics.disableScissor();
		}
		clickable |= hovered != null && (hovered.tab() != null || hovered.category() != tab.category || searching);
		if (tabScrollMax > 0) {
			graphics.disableScissor();
			// Fades at the edges that have more tabs behind them.
			int fade = 12;
			if (scroll > 0) {
				Paint.fillGradient(graphics, wx + 1, tabsTop, wx + sideWidth, tabsTop + fade, Theme.argb(0.95F, Theme.PANEL), Theme.argb(0.0F, Theme.PANEL));
			}
			if (scroll < tabScrollMax) {
				Paint.fillGradient(graphics, wx + 1, tabsBottom - fade, wx + sideWidth, tabsBottom, Theme.argb(0.0F, Theme.PANEL), Theme.argb(0.95F, Theme.PANEL));
				foldArrow(graphics, wx + sideWidth / 2 - 3, tabsBottom - 9, 1.0F, Theme.argb(1.0F, Theme.TEXT_MUTED));
			}
			testY = -1000;
			demoY = -1000;
			return clickable;
		}

		// Quick test buttons at the bottom, if there is room.
		int tabsEnd = tabsTop + restingHeight();
		int bottom = wy + wh;
		int buttonsTop = bottom - (compact ? 50 : 72);
		if (buttonsTop < tabsEnd + 6) {
			testY = -1000;
			demoY = -1000;
			return clickable;
		}
		int buttonLeft = compact ? wx + 6 : wx + 10;
		int buttonWidth = compact ? sideWidth - 12 : sideWidth - 20;
		if (!compact) {
			UiDraw.label(graphics, font, tr("rngdropfx.menu.section.quick"), wx + 14, buttonsTop, Theme.argb(1.0F, Theme.TEXT_FAINT));
			testY = buttonsTop + 13;
		} else {
			testY = buttonsTop;
		}
		demoY = testY + 22;
		boolean overTest = inSideButton(testY, mouseX, mouseY);
		boolean overDemo = inSideButton(demoY, mouseX, mouseY);
		testHover = UiDraw.approach(testHover, overTest ? 1.0F : 0.0F, dt, 16.0F);
		demoHover = UiDraw.approach(demoHover, overDemo ? 1.0F : 0.0F, dt, 16.0F);
		String testLabel = compact ? "▶" : "▶  " + tr("rngdropfx.menu.test_drop");
		String demoLabel = compact ? "✦" : "✦  " + tr("rngdropfx.menu.demo");
		Rows.drawButton(graphics, font, palette, buttonLeft, testY, buttonWidth, 18, testLabel, true, testHover);
		Rows.drawButton(graphics, font, palette, buttonLeft, demoY, buttonWidth, 18, demoLabel, false, demoHover);
		if (overTest) {
			graphics.setTooltipForNextFrame(font, Component.translatable("rngdropfx.menu.test_drop.tip"), mouseX, mouseY);
		} else if (overDemo) {
			graphics.setTooltipForNextFrame(font, Component.translatable("rngdropfx.menu.demo.tip"), mouseX, mouseY);
		}
		if (!compact) {
			String stats = tr("rngdropfx.menu.session", DropStats.total());
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, stats, buttonWidth), wx + 14, demoY + 24, Theme.argb(1.0F, Theme.TEXT_FAINT));
		}
		return clickable || overTest || overDemo;
	}

	/** A small triangle that turns from pointing right to pointing down as its group unfolds. */
	static void foldArrow(GuiGraphicsExtractor graphics, int x, int y, float open, int argb) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x + 3.0F, y + 3.0F);
		graphics.pose().rotate((float) Math.PI / 2.0F * open);
		UiDraw.stroke(graphics, -1.2F, -2.8F, 1.6F, 0.0F, 1.2F, argb);
		UiDraw.stroke(graphics, 1.6F, 0.0F, -1.2F, 2.8F, 1.2F, argb);
		graphics.pose().popMatrix();
	}

	/** An item, or a dot in the page's colour while the game does not know its items yet (on the title screen, before the first world). */
	private static void icon(GuiGraphicsExtractor graphics, ItemStack stack, int color, int x, int y) {
		if (stack.isEmpty()) {
			UiDraw.circle(graphics, x + 8.0F, y + 8.0F, 4.0F, Theme.argb(1.0F, color));
		} else {
			graphics.item(stack, x, y);
		}
	}

	/** The tab indicator follows its target on a spring: it overshoots a little and settles. */
	private void moveIndicator(float target) {
		if (Float.isNaN(indicatorY)) {
			indicatorY = target;
			indicatorSpeed = 0.0F;
			return;
		}
		// Small steps keep the spring stable when a frame takes long.
		float left = dt;
		while (left > 0.0F) {
			float step = Math.min(left, 1.0F / 120.0F);
			float pull = (target - indicatorY) * 360.0F - indicatorSpeed * 28.0F;
			indicatorSpeed += pull * step;
			indicatorY += indicatorSpeed * step;
			left -= step;
		}
		if (Math.abs(target - indicatorY) < 0.05F && Math.abs(indicatorSpeed) < 1.0F) {
			indicatorY = target;
			indicatorSpeed = 0.0F;
		}
	}

	private boolean drawContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, long now) {
		List<Section> sections = sections();
		boolean searching = !search.value().isBlank();
		float age = (now - pageNanos) / 1.0E9F;
		float pageIn = FxEase.out(Theme.clamp01(age / 0.2F));
		scroll = draggingScrollbar ? scroll : UiDraw.approach(scroll, scrollTarget, dt, 22.0F);

		int viewHeight = contentBottom - contentTop;
		scrollbarVisible = contentHeight > viewHeight;
		boolean mouseInContent = inContent(mouseX, mouseY) && !draggingScrollbar;

		graphics.enableScissor(contentLeft, contentTop, contentRight, contentBottom);
		boolean clickable;
		float swipe = FxEase.outQuint(Theme.clamp01(age / 0.36F));
		if (previousTab != null && previousTab != tab && swipe < 1.0F && !searching) {
			// A swipe: the old page drifts away a little and sinks into the dark, the new one slides over it
			// like a sheet from the side of the tab it belongs to.
			int span = contentRight - contentLeft;
			graphics.pose().pushMatrix();
			graphics.pose().translate(-pageDirection * span * 0.3F * swipe, 0.0F);
			drawPage(graphics, page(previousTab), previousTab.category, tr(previousTab.key()), tr(previousTab.key() + ".desc"),
					previousScroll, -10_000, -10_000, false, false, 1.0F);
			graphics.pose().popMatrix();
			fillContentShape(graphics, Theme.argb(0.6F * swipe, Theme.BG_DEEP));
			float offset = pageDirection * span * (1.0F - swipe);
			graphics.pose().pushMatrix();
			graphics.pose().translate(offset, 0.0F);
			drawSheetEdge(graphics, 1.0F - swipe);
			fillContentShape(graphics, Theme.argb(1.0F, Theme.BG));
			clickable = drawPage(graphics, sections, tab.category, tr(tab.key()), tr(tab.key() + ".desc"), scroll, -10_000, -10_000, false, true, age);
			graphics.pose().popMatrix();
		} else {
			String title;
			String description;
			if (searching) {
				int count = 0;
				for (Section section : sections) {
					count += section.rows().size();
				}
				title = tr("rngdropfx.menu.search_title");
				description = tr("rngdropfx.menu.search_count", count, search.value().trim());
			} else {
				title = tr(tab.key());
				description = tr(tab.key() + ".desc");
			}
			clickable = drawPage(graphics, sections, searching ? null : tab.category, title, description, scroll, mouseX, mouseY, mouseInContent, true,
					age);
			// A search result fades in from the background colour.
			if (previousTab == null && pageIn < 1.0F) {
				fillContentShape(graphics, Theme.argb(1.0F - pageIn, Theme.BG));
			}
		}
		// Soft fade at the top and bottom edge of the scrolled content.
		if (scroll > 1.0F) {
			Paint.fillGradient(graphics, contentLeft, contentTop, contentRight, contentTop + 10, Theme.argb(0.9F, Theme.BG), Theme.argb(0.0F, Theme.BG));
		}
		graphics.disableScissor();

		if (scrollbarVisible) {
			float[] thumb = scrollThumb();
			boolean over = inScrollbar(mouseX, mouseY) || draggingScrollbar;
			int barX = contentRight - 6;
			Paint.fill(graphics, barX, contentTop + 4, barX + 2, contentBottom - 4 - RADIUS / 2, Theme.argb(0.6F, Theme.LINE));
			UiDraw.roundRect(graphics, barX - (over ? 1 : 0), Math.round(thumb[0]), barX + 2 + (over ? 1 : 0), Math.round(thumb[0] + thumb[1]), 1,
					Theme.argb(over ? 0.9F : 0.55F, palette.accent()));
			clickable |= over;
		}
		return clickable;
	}

	/** The shadow the sliding page casts on the old one, at its leading edge. */
	private void drawSheetEdge(GuiGraphicsExtractor graphics, float strength) {
		if (strength <= 0.01F) {
			return;
		}
		int edge = pageDirection > 0 ? contentLeft : contentRight;
		for (int i = 0; i < 8; i++) {
			float alpha = 0.28F * strength * (1.0F - i / 8.0F);
			int x = pageDirection > 0 ? edge - 1 - i : edge + i;
			Paint.fill(graphics, x, contentTop, x + 1, contentBottom, Theme.argb(alpha, 0x000000));
		}
		// A thin line of light along the edge of the sheet.
		int line = pageDirection > 0 ? contentLeft : contentRight - 1;
		Paint.fill(graphics, line, contentTop, line + 1, contentBottom, Theme.argb(0.5F * strength, palette.accent()));
	}

	/**
	 * Draws one page: its title, its description and its sections as cards. Fresh pages let their cards
	 * rise into place one after another.
	 *
	 * @param group       the sidebar group the page belongs to, shown as a small tag after the title; null for none
	 * @param interactive whether the rows react to the mouse
	 * @param measure     whether this page's height sets the scroll range
	 * @param age         seconds since the page was opened, for the cards rising in
	 * @return whether the mouse is over something clickable
	 */
	private boolean drawPage(GuiGraphicsExtractor graphics, List<Section> sections, Category group, String title, String description,
			float pageScroll, int mouseX, int mouseY, boolean interactive, boolean measure, float age) {
		int viewHeight = contentBottom - contentTop;
		int padLeft = 14;
		int padRight = scrollbarVisible ? 18 : 14;
		int left = contentLeft + padLeft;
		int innerWidth = contentRight - padRight - left;
		int y = contentTop + 14 - Math.round(pageScroll);
		int startY = y;

		y += drawHead(graphics, group, title, description, left, y, innerWidth, age) + 12;

		boolean clickable = false;
		for (int index = 0; index < sections.size(); index++) {
			Section section = sections.get(index);
			// Cards rise into place one after another.
			float rise = FxEase.out(Theme.clamp01((age - 0.04F * index) / 0.32F));
			int lift = Math.round((1.0F - rise) * 14.0F);
			boolean colourful = RngConfig.get().colorfulMenu;
			UiDraw.roundRect(graphics, left + 2, y + lift + 2, left + 5, y + lift + 5, 1, Theme.argb(0.85F, palette.accent()));
			UiDraw.label(graphics, font, section.label(), left + 9, y + lift,
					Theme.argb(1.0F, colourful ? Theme.mix(Theme.TEXT_FAINT, palette.accent(), 0.65F) : Theme.TEXT_FAINT));
			y += 13;
			int cardTop = y + lift;
			int cardHeight = 0;
			for (Row row : section.rows()) {
				cardHeight += row.height(this, innerWidth);
			}
			cardHeight += Math.max(0, section.rows().size() - 1);
			boolean visible = cardTop < contentBottom && cardTop + cardHeight > contentTop;
			if (visible) {
				UiDraw.shadow(graphics, left, cardTop, left + innerWidth, cardTop + cardHeight, 6, 0.35F);
				UiDraw.panel(graphics, left, cardTop, left + innerWidth, cardTop + cardHeight, 6, Theme.argb(1.0F, Theme.TILE),
						Theme.argb(1.0F, colourful ? Theme.mix(Theme.LINE, palette.accent(), 0.28F) : Theme.LINE));
				// A sheen along the top of the card, in the page's colour with colourful areas on.
				int sheen = colourful ? palette.accent() : 0xFFFFFF;
				UiDraw.sheen(graphics, left + 1, cardTop + 1, left + innerWidth - 1, cardTop + 14, 5, Theme.argb(colourful ? 0.10F : 0.05F, sheen), true);
				if (colourful) {
					UiDraw.glowLine(graphics, left + 8, left + innerWidth - 8, cardTop, 0.55F, palette.accent(), Theme.secondary(palette.accent()));
				}
			}
			int rowY = cardTop;
			for (int i = 0; i < section.rows().size(); i++) {
				Row row = section.rows().get(i);
				int height = row.height(this, innerWidth);
				row.x = left;
				row.y = rowY;
				row.w = innerWidth;
				row.h = height;
				boolean rowVisible = rowY < contentBottom && rowY + height > contentTop;
				boolean hovered = interactive && row.contains(mouseX, mouseY) && (dragging == null || dragging == row);
				row.hover = UiDraw.approach(row.hover, hovered && row.highlights() ? 1.0F : 0.0F, dt, 16.0F);
				if (rowVisible) {
					if (row.hover > 0.01F) {
						UiDraw.roundRect(graphics, left + 2, rowY + 2, left + innerWidth - 2, rowY + height - 2, 4,
								Theme.argb(0.75F * row.hover, Theme.HOVER));
						// An accent bar on the left that grows out from the middle.
						int bar = Math.round((height - 10) / 2.0F * row.hover);
						int middle = rowY + height / 2;
						UiDraw.roundRect(graphics, left + 3, middle - bar, left + 5, middle + bar, 1, Theme.argb(row.hover, palette.accent()));
					}
					row.render(graphics, this, mouseX, mouseY, hovered);
					if (hovered && row.clickableAt(mouseX, mouseY)) {
						clickable = true;
					}
				}
				rowY += height;
				if (i < section.rows().size() - 1) {
					if (rowVisible) {
						Paint.fill(graphics, left + 10, rowY, left + innerWidth - 10, rowY + 1, Theme.argb(1.0F, Theme.LINE));
					}
					rowY += 1;
				}
			}
			y = cardTop - lift + cardHeight + 16;
		}

		if (measure && !search.value().isBlank() && sections.isEmpty()) {
			int cy = Math.max(y + 10, contentTop + viewHeight / 2 - 10);
			int cx = left + innerWidth / 2;
			UiDraw.searchIcon(graphics, cx - 4, cy - 14, Theme.argb(1.0F, Theme.TEXT_FAINT));
			String empty = tr("rngdropfx.menu.search_empty");
			UiDraw.text(graphics, font, empty, cx - font.width(empty) / 2, cy, Theme.argb(1.0F, Theme.TEXT_MUTED));
			y = cy + 20;
		}

		if (measure) {
			contentHeight = y - startY + 14;
			scrollTarget = clampScroll(scrollTarget);
		}
		return clickable;
	}

	/**
	 * The head of a page: its icon on a lit tile, its name large, what it is for, and the group it belongs to.
	 *
	 * @param group null on the results of a search
	 * @return how high it is
	 */
	private int drawHead(GuiGraphicsExtractor graphics, Category group, String title, String description, int left, int top, int width, float age) {
		int accent = palette.accent();
		float in = FxEase.out(Theme.clamp01(age / 0.4F));
		List<String> lines = Rows.wrap(font, description, width - HEAD_ICON - 10, MOST_LINES);
		int extra = UiFont.titleExtra(font);
		int height = Math.max(HEAD_ICON, 12 + extra + lines.size() * 10);
		// A light in the page's colour behind the icon, fading to the right.
		Paint.fillAcross(graphics, left - 14, top - 14, left + width * 0.7F, top + height + 6, Theme.argb(0.13F * in, accent), Theme.argb(0.0F, accent));
		Paint.fillAcross(graphics, left - 14, top + height + 5, left + width, top + height + 6, Theme.argb(0.55F * in, accent), Theme.argb(0.0F, accent));
		UiDraw.roundRect(graphics, left - 2, top - 2, left + HEAD_ICON + 2, top + HEAD_ICON + 2, 8, Theme.argb(0.18F * in, accent));
		UiDraw.panel(graphics, left, top, left + HEAD_ICON, top + HEAD_ICON, 6, Theme.argb(1.0F, Theme.mix(Theme.TILE, accent, 0.28F)),
				Theme.argb(1.0F, Theme.mix(Theme.LINE_STRONG, accent, 0.7F)));
		UiDraw.sheen(graphics, left + 1, top + 1, left + HEAD_ICON - 1, top + HEAD_ICON / 2, 5, Theme.argb(0.20F, 0xFFFFFF), true);
		ItemStack icon = group == null ? ItemStack.EMPTY : pageIcon(title);
		if (group == null) {
			UiDraw.searchIcon(graphics, left + HEAD_ICON / 2 - 4, top + HEAD_ICON / 2 - 4, Theme.argb(1.0F, Theme.TEXT));
		} else if (icon.isEmpty()) {
			UiDraw.circle(graphics, left + HEAD_ICON / 2.0F, top + HEAD_ICON / 2.0F, 5.0F, Theme.argb(1.0F, accent));
		} else {
			graphics.item(icon, left + (HEAD_ICON - 16) / 2, top + (HEAD_ICON - 16) / 2);
		}
		int textLeft = left + HEAD_ICON + 10;
		Component heading = UiFont.title(font, title);
		graphics.text(font, heading, textLeft, top + 1 + extra / 2, Theme.argb(1.0F, Theme.TEXT), false);
		if (group != null && !group.single()) {
			String groupName = tr(group.key());
			int tagLeft = textLeft + font.width(heading) + 8;
			int tagWidth = UiDraw.labelWidth(font, groupName) + 10;
			if (tagLeft + tagWidth < left + width) {
				int groupColor = group.tint();
				int tagTop = top;
				UiDraw.roundRect(graphics, tagLeft, tagTop, tagLeft + tagWidth, tagTop + 11, 5, Theme.argb(0.16F, groupColor));
				UiDraw.roundBorder(graphics, tagLeft, tagTop, tagLeft + tagWidth, tagTop + 11, 5, Theme.argb(0.4F, groupColor));
				UiDraw.label(graphics, font, groupName, tagLeft + 5, tagTop + 2, Theme.argb(1.0F, Theme.mix(Theme.TEXT_SUB, groupColor, 0.5F)));
			}
		}
		int y = top + 13 + extra;
		for (String line : lines) {
			UiDraw.text(graphics, font, line, textLeft, y, Theme.argb(1.0F, Theme.TEXT_MUTED));
			y += 10;
		}
		return height + 6;
	}

	/** The icon of the page with this name. */
	private ItemStack pageIcon(String title) {
		for (Tab candidate : List.of(tab, previousTab == null ? tab : previousTab)) {
			if (tr(candidate.key()).equals(title)) {
				return candidate.icon();
			}
		}
		return ItemStack.EMPTY;
	}

	/** Easing used by the menu animations. */
	private static final class FxEase {
		private FxEase() {
		}

		static float out(float x) {
			float k = 1.0F - Theme.clamp01(x);
			return 1.0F - k * k * k;
		}

		/** Slow at both ends: for a group of the sidebar folding open or shut. */
		static float inOut(float x) {
			float t = Theme.clamp01(x);
			return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float) Math.pow(-2.0F * t + 2.0F, 3) / 2.0F;
		}

		/** A swipe: fast, then a long soft landing. */
		static float outQuint(float x) {
			float k = 1.0F - Theme.clamp01(x);
			return 1.0F - k * k * k * k * k;
		}
	}
}
