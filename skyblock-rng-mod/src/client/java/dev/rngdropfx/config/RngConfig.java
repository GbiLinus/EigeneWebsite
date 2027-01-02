package dev.rngdropfx.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.chat.LookSettings;
import dev.rngdropfx.chat.TextFx;
import dev.rngdropfx.loot.LootBoxMode;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.ui.Theme;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Settings, stored as {@code config/rngdropfx.json}. Unknown or broken values fall back
 * to their defaults, so a typo in the file never crashes the game.
 */
public final class RngConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String FILE_NAME = "rngdropfx.json";

	private static RngConfig instance = new RngConfig();
	/** Whether {@link #instance} was loaded already, or is still the defaults. */
	private static boolean inUse;
	private static List<CompiledTrigger> compiledTriggers = List.of();

	// ----- Settings (field names are the JSON keys) -----

	/** Master switch. */
	public boolean enabled = true;
	/** Only react to chat on Hypixel. The test commands work everywhere. */
	public boolean onlyOnHypixel = true;
	/** Drops below this tier are ignored: RARE, VERY_RARE, CRAZY_RARE, PRAY_RNGESUS, RNGESUS_INCARNATE. */
	public String minTier = "RARE";
	/** From this tier on the totem-style item animation plays in the middle of the screen. */
	public String totemMinTier = "PRAY_RNGESUS";

	/** Size of the on-screen banner (0.5 to 2.0). */
	public float hudScale = 1.0F;
	/** Moves the banner up (negative) or down (positive), in GUI pixels. */
	public int hudYOffset = 0;
	/** Makes every animation shorter (below 1) or longer (above 1), 0.3 to 3.0. */
	public float durationMultiplier = 1.0F;

	public boolean sounds = true;
	/** 0.0 to 2.0, on top of the game's own volume settings. */
	public float soundVolume = 1.0F;
	/** Volume of the totem sound at every scene's reveal, 0 to 2 (times the master volume). */
	public float totemSoundVolume = 1.0F;
	/** Volume of the challenge fanfare at every scene's reveal, 0 to 2 (times the master volume). */
	public float fanfareVolume = 1.0F;
	/**
	 * How a drop sounds, a {@link DropSound}: CRYSTAL (rising chimes, a pause, then a bell chord with a
	 * sparkling tail), CLASSIC (the jingles of the first versions), ARCADE or ORCHESTRA. Also sets the
	 * sound of the reveal in every scene.
	 */
	public String dropSound = DropSound.CRYSTAL.name();
	/**
	 * Dyes get their own animation, whatever their tier: a splash of their paint, the dye in a glass flask
	 * and a colour card with its name and hex code. Off: a dye plays like any other drop.
	 */
	public boolean dyeAnimation = true;
	/**
	 * How the dye itself looks, a {@link DyeLook}: HEAD (its SkyBlock head as a turning cube, with paint
	 * orbiting and dripping) or FLASK (a glass flask filled with its colour). Used in the dye animation and
	 * in every scene's reveal.
	 */
	public String dyeLook = DyeLook.HEAD.name();
	/**
	 * How much of a totem the dye animation has, a {@link DyeTotem}: OFF (the dye rises out of its splash),
	 * FLIGHT (it flies at you spinning like a totem and settles) or FULL (the flight and Minecraft's own totem
	 * animation with the dye).
	 */
	public String dyeTotem = DyeTotem.FLIGHT.name();
	/**
	 * Profit trackers: whatever you do (mining diamonds, fishing, a slayer quest, Nucleus runs, the Rift) counts what
	 * comes in on a tracker of its own and saves it by itself; plus your own tracker.
	 */
	public boolean profitTracker = true;
	/** The profit tracker panel on the screen: your own tracker, or the one of what you do. */
	public boolean profitHud = true;
	/** The pickaxe ability at the profit tracker while you mine. */
	public boolean pickaxeHud = true;
	/** How many items the profit panel lists, 3 to 20. */
	public int profitRows = 8;
	/** Show a tracker only while you do what it counts; otherwise it stays as long as you are in the place. */
	public boolean profitOnlyActive = true;
	/** How many seconds after the last sign of the action the tracker leaves the screen. */
	public int profitHideAfter = 30;
	/** Bazaar items at the instant sell price instead of the sell order price. */
	public boolean profitInstaSell = false;
	/** Trackers that are switched off, by key ("MINING/COAL", "OTHER/HUB"), or a whole kind ("FISHING"). */
	public List<String> profitAreasOff = new ArrayList<>();
	/**
	 * Writes chat lines that look like drops into {@code .minecraft/rngdropfx/chat-log.txt}, those the mod
	 * did not recognise and those it did, so a missed line can be added. Off by default.
	 */
	public boolean chatLog = false;
	public boolean worldParticles = true;
	public boolean confetti = true;
	public boolean screenFlash = true;
	public boolean lightRays = true;
	public boolean screenShake = true;
	public boolean totemAnimation = true;
	/** The banner with headline, item and category at the top of the screen. */
	public boolean banner = true;
	/** Coloured glow along the screen edges. */
	public boolean edgeGlow = true;

	/** The language of the mod's texts, a {@link ModLanguage}: GAME (the one Minecraft is set to), GERMAN or ENGLISH. */
	public String language = ModLanguage.GAME.name();

	/** Where item pictures come from: AUTO, RESOURCE_PACK, INTERNET or OFF. See README. */
	public String itemImageSource = "AUTO";
	/** Allows downloading the SkyBlock item list and item pictures. */
	public boolean internetAccess = true;
	/**
	 * Shows what a drop is worth in its animation: the Bazaar price, or the lowest BIN on the
	 * Auction House (from sky.coflnet.com). Needs {@link #internetAccess}.
	 */
	public boolean showPrices = true;

	/** Short cinematic for the biggest drops instead of the banner. */
	public boolean cutscenes = true;
	/** Cutscenes play from this tier on. */
	public String cutsceneMinTier = "PRAY_RNGESUS";
	/**
	 * Per area: from which tier a cutscene plays there. {@link #AREA_DEFAULT} follows
	 * {@link #cutsceneMinTier}; {@link #AREA_ANTI_DOWNTIME} never plays one there (banner only).
	 * Missing areas are added as {@link #AREA_DEFAULT}.
	 */
	public Map<String, String> cutsceneAreas = new LinkedHashMap<>();
	/** The black bars of a wide screen above and below every film and cutscene. Off: the picture fills the screen. */
	public boolean cinemaBars = false;
	/** Turns the camera to the front view during a cutscene. Off by default: risky in a fight. */
	public boolean cutsceneCamera = false;

	/** MovieMode: cutscenes play as a short film with titles, countdown, camera move and end credits. */
	public boolean movieMode = false;
	/** Opening titles and the 3-2-1 film leader before the drop is shown. */
	public boolean movieIntro = true;
	/** End credits after the drop. */
	public boolean movieCredits = true;
	/** The camera circles around you (third-person view) during the film. */
	public boolean movieCamera = true;
	/** Hides hotbar, hearts, scoreboard, chat and the rest of the game's HUD during the film. */
	public boolean movieHideHud = true;
	/** Film grain, vignette and a warm colour grade. */
	public boolean movieFilmLook = true;
	/** Taking damage ends the film at once. */
	public boolean movieSkipOnDamage = true;

	/** Ender Dragon loot plays the Crash gamble: the multiplier climbs higher the rarer the item. */
	public boolean dragonCrash = true;
	/** The Crash only plays from this multiplier on (1 = every piece of dragon loot). */
	public float dragonCrashMin = 1.0F;
	/** Dragon loot only gets an animation if you placed at least one Summoning Eye in that fight. */
	public boolean dragonNeedsEye = true;

	/**
	 * The loot an Ender Dragon leaves on the ground is wrapped in white boxes, and its animation starts before you pick it
	 * up: a {@link LootBoxMode}, DRAGONS or OFF. No other drop gets a box; "ALL" of 7.0 now means DRAGONS.
	 */
	public String lootBoxes = LootBoxMode.DRAGONS.name();

	/** The Phoenix pet drop: the screen goes black and a phoenix flies across it. */
	public boolean phoenix = true;
	/** Which film that is: true for the long one with the singularity, false for the flight of all versions before it. */
	public boolean phoenixSingularity = false;

	/** Dungeon loot spins a slot machine: three reels with dungeon items stop one by one on the drop. */
	public boolean slots = true;
	/** The slot machine plays from this tier on. */
	public String slotsMinTier = "PRAY_RNGESUS";

	/** Voidgloom Seraph drops: you kill the boss, and Ferocity makes it explode. */
	public boolean voidgloom = true;
	/** Which film that is, a {@link VoidgloomStyle}: ANIME (drawn like an anime), CINEMA (the same duel as a film) or CLASSIC (the film up to 5.0). */
	public String voidgloomStyle = VoidgloomStyle.ANIME.name();
	/**
	 * Films the 3D scenes like a camera would: depth of field, motion blur, glow and a colour grade.
	 * Off draws them plainly, which costs less on slow computers.
	 */
	public boolean filmLook = true;
	/**
	 * How much of the film look the 3D scenes get: AUTO keeps them between 45 and 60 frames per
	 * second by leaving out costly parts when frames get slow; HIGH, MEDIUM and LOW fix the amount.
	 */
	public String filmQuality = FilmQuality.AUTO.name();
	/** A film that fills the whole screen plays without the world behind it being drawn, which nobody sees but which takes time in each frame. */
	public boolean filmOverWorld = true;
	/** The quality that AUTO found for a computer, so the next film does not have to find it again: the computer, then the level. */
	public String filmPace = "";
	/**
	 * The computer on which the filmed scenes came out green, as the check wrote it down: there they are drawn plainly.
	 * Empty where they come out right. Another graphics card, another driver or another version of the mod tries again.
	 */
	public String filmFault = "";
	/**
	 * Plays the Tiki Tiki song from the player's resource pack: a few seconds when a Wiki Tiki is
	 * fished up, and the intro when the Tiki tower begins.
	 */
	public boolean tikiSong = true;
	/** The Voidgloom scene plays from this tier on. */
	public String voidgloomMinTier = "CRAZY_RARE";

	/** Revenant Horror drops: a guillotine falls, and the drop rolls out of the boss's head. */
	public boolean revenant = true;
	/** The guillotine plays from this tier on. */
	public String revenantMinTier = "VERY_RARE";
	/** From this tier on the head falls off; below it the blade gets stuck and green sauce runs down. */
	public String revenantGoodTier = "PRAY_RNGESUS";

	/** Tarantula Broodfather drops: a cocoon in her cave falls apart, and your drop breaks out. */
	public boolean tarantula = true;
	/** The film plays from this tier on. */
	public String tarantulaMinTier = "CRAZY_RARE";

	/** Inferno Demonlord drops: burning dice, and the higher they fall, the rarer your drop. */
	public boolean inferno = true;
	/** The film plays from this tier on. */
	public String infernoFrom = "RARE";
	/** The same up to version 7.4, when the film was only for big drops; only read, see {@link OldLooks}. */
	String infernoMinTier;

	/** The Scatha pet drop: you mine a gemstone wall until the Scatha breaks through it. */
	public boolean scatha = true;
	/** A last shot that misses, a few seconds, for every Scatha you kill that leaves no pet. */
	public boolean scathaKill = true;

	/** Wiki Tiki drops: a tower of Tiki masks, played to a phonk beat; the drop decides how high you climb. */
	public boolean tiki = true;

	/**
	 * Per scene and known drop ("REVENANT:warden heart"): true plays the scene for that drop, false
	 * does not. A drop without an entry follows the scene's tier rule; see {@link SceneDrops}.
	 */
	public Map<String, Boolean> sceneDrops = new LinkedHashMap<>();

	/** Per animation ({@link AnimationKind} ids): play it in fullscreen, on a dark stage instead of over the world. */
	public Map<String, Boolean> fullscreen = new LinkedHashMap<>();
	/** Set once the Tiki tower was switched to fullscreen, see {@link #fullscreen}. */
	public boolean tikiFilm;
	/** Per animation ({@link AnimationKind} ids): hide the chat while it plays, so the drop line does not spoil it. */
	public Map<String, Boolean> hideChat = new LinkedHashMap<>();

	/** Plinko board for the loot of a Crystal Nucleus run. */
	public boolean plinko = true;
	/** A Divan's Alloy or Jade Dye in the middle slot also plays a drop animation afterwards. */
	public boolean plinkoJackpotDrop = true;
	/** Clicks of the balls on the pins. */
	public boolean plinkoSounds = true;
	/** Every slot of the Plinko board has a multiplier, and all balls add up to the multiplier of the run. */
	public boolean plinkoMultiplier = true;

	/** Accent colour of the menu and the HUD panels, as "#RRGGBB". */
	public String themeAccent = "#6482D2";
	/** Lets the accent colour slowly cycle through all hues. */
	public boolean themeRainbow = false;
	/** Banner, Plinko board and cutscene bars use the dark menu style and the accent colour. */
	public boolean hudThemed = true;
	/** The letters of the menu: SMOOTH or PIXEL (the game's font). */
	public String menuFont = "SMOOTH";
	/** Blurs the game behind the menu (uses the game's own blur setting). */
	public boolean menuBlur = true;
	/** Colourful areas: every page of the menu in its own colour, colour tiles behind the tab icons, two-colour glows. */
	public boolean colorfulMenu = true;
	/**
	 * Set once the album was cleaned of the test drops older versions put in it (4.4): the Jade Dye of the
	 * Plinko test board. Since 4.4 tests never reach the album.
	 */
	public boolean albumTestsCleaned;
	/** Your own name in a look of your own in the chat, the tab list and more (see also {@link #userShare}). */
	public LookSettings nameLook = new LookSettings(false, "#2B5BD7 #8FA8DA #F4F7FF", TextFx.Effect.NONE);
	/** The rank tag in front of your name ("[MVP+]"): PLAIN, NAME (as your name) or OWN ({@link #rankLook}). */
	public String nameRank = "NAME";
	public LookSettings rankLook = new LookSettings(true, "#FFC83D #FFF2C2", TextFx.Effect.NONE);
	/** The SkyBlock level in front of your name ("[283]"): PLAIN, NAME or OWN ({@link #levelLook}). */
	public String nameLevel = "PLAIN";
	public LookSettings levelLook = new LookSettings(true, "#6FD8FF", TextFx.Effect.NONE);
	/** A sign before and behind your name; empty for none. */
	public String nameSymbolBefore = "";
	public String nameSymbolAfter = "";
	/** Your name in its look in tooltips and name tags too. */
	public boolean nameEverywhere = true;
	/** Your own name tag above your head when you look at yourself (F5). */
	public boolean ownNameTag = false;
	/** The sign of this mod behind the names of players who use it too. */
	public boolean userTags = true;
	/** The names of other players with this mod in the looks they gave them. */
	public boolean userLooks = true;
	/** Your name and its look go to the list that all players with this mod read. Only ever switched on by the player. */
	public boolean userShare = false;
	/** The player was told once about the list. */
	public boolean userAsked;
	/** The address of another list; empty for the one of the mod. */
	public String userServer = "";
	/** Enchantments at their highest level in item tooltips. */
	public LookSettings maxLook = new LookSettings(true, "#FFC83D", TextFx.Effect.CHROMA);
	/** Enchantments one level below their highest. */
	public LookSettings nearLook = new LookSettings(true, "#FFA63D", TextFx.Effect.NONE);
	/** Ultimate enchantments too. */
	public boolean maxEnchantsUltimate = true;
	/** How these settings were kept up to version 7.0; only read, see {@link OldLooks}. */
	Boolean nameStyle;
	String nameStylePreset;
	Boolean nameStyleRank;
	Boolean nameStyleBold;
	String nameStyleFrom;
	String nameStyleTo;
	String maxEnchants;
	String maxEnchantsColor;
	Float maxEnchantsSpeed;
	Boolean maxEnchantsBold;

	/** "GOOD CATCH!" treasure is frequent while fishing; it is ignored unless this is true. */
	public boolean showGoodCatch = false;
	/** Lowest Trophy Fish rank that is celebrated: BRONZE, SILVER, GOLD or DIAMOND. */
	public String trophyFishMinRank = "GOLD";
	/** Rare spawns: Minos Inquisitor, Vanquisher, special Zealot, legendary sea creatures, goblins. */
	public boolean spawnEvents = true;

	/**
	 * Clips for the trophy cabinet: the screen is recorded all the time and only the last seconds are
	 * kept in memory; a celebrated drop saves them with the animation that follows. Off by default.
	 */
	public boolean clips = false;
	/** Records the microphone into the clips. Off by default; only used while clips are on. */
	public boolean clipMic = false;
	/** Name of the microphone; empty for the system's default one. */
	public String clipMicDevice = "";
	/** Microphone volume in the clips, 0 to 3. */
	public float clipMicVolume = 1.0F;
	/** Seconds before the drop that a clip starts with, 3 to 30. */
	public int clipSecondsBefore = 10;
	/** Height of the clip pictures: 480, 720 or 1080. */
	public int clipHeight = 720;
	/** Pictures per second in the clips: 20, 30 or 60. */
	public int clipFps = 30;
	/** Lowest tier that gets a clip. */
	public String clipMinTier = "CRAZY_RARE";
	/**
	 * Clips per item: {@code true} always records a clip of this item, {@code false} never. Items not listed
	 * follow {@link #clipMinTier}. Keys are item names, e.g. {@code "warden heart"}.
	 */
	public Map<String, Boolean> clipItems = new LinkedHashMap<>();
	/** The clip folder may use this many gigabytes; beyond it the oldest clips are deleted. */
	public float clipMaxGb = 3.0F;
	/** Path to ffmpeg for the MP4 export; empty to look for it in the system PATH. */
	public String ffmpegPath = "";

	/** Draws the mouse pointer in the picture instead of leaving it to the system, where it can stay invisible. */
	public boolean ownCursor = true;
	/** A button at the top left of the pause menu and the options that opens this mod's menu. */
	public boolean menuButton = true;
	/** Tools: warns before Don Expresso leaves at the end of the Mithril Gourmand event. */
	public boolean donTimer = true;
	/** Seconds before Don Expresso leaves that the first warning shows; 0 for none. */
	public int donFirstWarning = 105;
	/** Seconds before Don Expresso leaves that the second warning shows; 0 for none. */
	public int donSecondWarning = 30;
	/** A small countdown in the corner while the event runs. */
	public boolean donCountdown = true;
	/** Forge: a banner and a sound when something in the Forge is finished. */
	public boolean forgeReminder = true;
	/** Forge: minutes until the reminder comes again while the finished item is not collected; 0 for only once. */
	public int forgeRemindAgain = 0;
	/** Forge: the running forges on the screen. */
	public boolean forgeHud = true;
	/** Forge: every running forge on the screen instead of only the next one. */
	public boolean forgeHudList = false;
	/** Forge: the player's Heart of the Mountain tier, read from the game's menu or set by hand; 0 shows every recipe. */
	public int forgeHotm = 0;
	/** Forge: the level of the perk Quick Forge, read from the game's menu or set by hand. */
	public int forgeQuick = 0;
	/** Forge: materials are bought with buy orders instead of instantly. */
	public boolean forgeBuyOrders = false;
	/** Forge: results are sold to the Bazaar instantly instead of with sell orders. */
	public boolean forgeInstaSell = false;
	/** Forge: what the recipes are sorted by, a {@code ForgeProfit.Sort}. */
	public String forgeSort = "HOUR";
	/** Forge: recipes that take under a minute are listed too. */
	public boolean forgeShort = false;
	/** Forge: results that sell less than once a day are listed too. */
	public boolean forgeRare = false;
	/** Forge planner: the SkyBlock ID of the item to forge; empty without a plan. */
	public String forgePlan = "";
	/** Forge planner: the older version the player has ("TITANIUM_DRILL_3"), "-" for none; empty for the last one. */
	public String forgePlanStart = "";
	/** Forge planner: how many. */
	public int forgePlanCount = 1;
	/** Forge planner: what is still missing on the screen. */
	public boolean forgePlanHud = false;
	/** Forge planner: SkyBlock ID → how many the player has outside the inventory. */
	public Map<String, Integer> forgePlanHave = new LinkedHashMap<>();
	/** Tools: in the Bazaar, "Sell Sacks Now" needs a second click. */
	public boolean bazaarConfirmSacks = true;
	/** Tools: in the Bazaar, "Sell Inventory Now" needs a second click. */
	public boolean bazaarConfirmInventory = true;
	/**
	 * The mod's own HUD as a whole: sidebar, own hotbar, inventory, stats bar and the moved HUD places. Off: the
	 * game's HUD, while each part keeps its own switch for when it is on again.
	 */
	public boolean customHud = true;
	/** HUD: the 27 slots of the main inventory, always on screen. */
	public boolean inventoryHud = true;
	/** HUD: frames per second, ping and server ticks per second in a small bar. */
	public boolean statsHud = true;
	/** The SkyBlock sidebar (scoreboard on the right) in the menu's look instead of the game's. */
	public boolean sidebarHud = true;
	public boolean statsFps = true;
	public boolean statsPing = true;
	public boolean statsTps = true;
	/** HUD: this mod's own hotbar in place of the game's. */
	public boolean customHotbar = true;
	/** The hotbar's selection slides to the new slot and the item pops up; off: it jumps. */
	public boolean hotbarAnimation = true;
	/**
	 * Where each HUD part sits, set in the HUD editor ("inventory", "stats", "hotbar", "don_timer",
	 * "banner"). A part that is missing sits at its default place.
	 */
	public Map<String, HudPlacement> hudLayout = new LinkedHashMap<>();
	/** No Fire: the flames in front of the camera while burning: NORMAL, LOW (lower on the screen) or OFF. */
	public String fireOverlay = "OFF";
	/** Command keys: on or off. */
	public boolean commandKeys = true;
	/** Command keys: each a command and the key (with Ctrl, Shift, Alt) that sends it. */
	public List<CommandKey> commandKeyList = new ArrayList<>();
	/** Waypoints: shown at all; each route is only there in its own region. */
	public boolean waypoints = true;
	/** Waypoints: seen through the ground, or hidden behind it like a block. */
	public boolean waypointThroughWalls = true;
	/** Waypoints: lines between the points of a route. */
	public boolean waypointLines = true;
	/** Waypoints: a line from the middle of the screen to the next point. */
	public boolean waypointTracer = true;
	/** Waypoints: a pillar of light on the next point. */
	public boolean waypointBeam = true;
	/** Waypoints: how far away each point is. */
	public boolean waypointDistance = true;
	/** Waypoints: a sound when a point of a route is reached. */
	public boolean waypointSound = true;
	/** Waypoints: how many points of a route are shown from the next one on; 0 for all. */
	public int waypointAhead = 5;
	/** Waypoints: how near you have to come to a point, in blocks. */
	public float waypointReach = 4.0F;
	/** Waypoints: the size of the signs. */
	public float waypointScale = 1.0F;
	/** Waypoints: a new point goes to the block you look at (LOOK; the one below you if it is out of reach) or to the one below you (FEET). */
	public String waypointTarget = "LOOK";
	/** Waypoints: what a recording notes: the blocks you mine (MINED) or your way (WALK). */
	public String waypointRecord = "MINED";
	/**
	 * Keep the settings outside the game folder too, so a new mod version or a new launcher instance starts
	 * with them (see {@link SharedStore}).
	 */
	public boolean sharedSettings = true;
	/** When these settings were last saved, in milliseconds; the newer of two copies wins at the start. */
	public long savedAt;
	/**
	 * Set once the Shards category was switched off for the player: since 3.8 the Shards tab is a book to look
	 * things up in, and a shard drop plays an animation only if the player turns the category on.
	 */
	public boolean shardsLookupOnly;
	/** Shards: the lowest rarity that plays an animation (COMMON to LEGENDARY). */
	public String shardMinRarity = "RARE";

	/** Per category on/off switch. Missing categories are added as enabled. */
	public Map<String, Boolean> categories = new LinkedHashMap<>();
	/** Items whose name contains one of these texts never trigger an animation. */
	public List<String> ignoredItems = new ArrayList<>();
	/** Your own chat patterns. See README. */
	public List<CustomTrigger> customTriggers = new ArrayList<>();

	/** A chat pattern written by the player. */
	/**
	 * The place of a HUD part, kept so it stays right when the window changes size: the part is pinned
	 * at its left edge, centre or right edge ({@code anchorX} 0, 0.5 or 1, whichever third of the screen
	 * it is in), and {@code x} is where that point is, as a share of the screen width. The same for y.
	 */
	public static final class HudPlacement {
		public float x;
		public float y;
		public float anchorX;
		public float anchorY;
		public float scale = 1.0F;

		public HudPlacement() {
		}

		public HudPlacement(float x, float y, float anchorX, float anchorY, float scale) {
			this.x = x;
			this.y = y;
			this.anchorX = anchorX;
			this.anchorY = anchorY;
			this.scale = scale;
		}

		void repair() {
			x = clamp(x, 0.0F, 1.0F, 0.5F);
			y = clamp(y, 0.0F, 1.0F, 0.5F);
			anchorX = anchorX < 0.25F ? 0.0F : anchorX > 0.75F ? 1.0F : 0.5F;
			anchorY = anchorY < 0.25F ? 0.0F : anchorY > 0.75F ? 1.0F : 0.5F;
			scale = clamp(scale, 0.5F, 2.0F, 1.0F);
		}
	}

	/** How the fire in front of the camera is drawn while the player burns. */
	public enum FireOverlay {
		NORMAL, LOW, OFF;

		public String translationKey() {
			return "rngdropfx.fire." + name().toLowerCase(Locale.ROOT);
		}
	}

	/** A command on a key: pressing the key (and exactly these modifiers) sends the command once. */
	public static final class CommandKey {
		public String command = "";
		/** GLFW key code; -1 for none yet. */
		public int key = -1;
		public boolean ctrl;
		public boolean shift;
		public boolean alt;

		public CommandKey() {
		}

		public CommandKey(String command, int key, boolean ctrl, boolean shift, boolean alt) {
			this.command = command;
			this.key = key;
			this.ctrl = ctrl;
			this.shift = shift;
			this.alt = alt;
		}
	}

	public static final class CustomTrigger {
		/** Java regular expression, searched in the chat line without colour codes. A group named "item" becomes the item name. */
		public String regex = "";
		public String tier = "CRAZY_RARE";
		public String category = "GENERAL";
		/** Headline shown above the item, e.g. "RARE SPAWN!". Empty: the tier name. */
		public String headline = "";
		/** Item name shown. Empty: the "item" group, or the matched text. */
		public String label = "";
	}

	/** A custom trigger with its pattern compiled and its values checked. */
	public record CompiledTrigger(Pattern pattern, DropTier tier, DropCategory category, String headline, String label) {
	}

	/** Value of {@link #cutsceneAreas}: follow the general cutscene tier. */
	public static final String AREA_DEFAULT = "DEFAULT";
	/** Value of {@link #cutsceneAreas}: never a cutscene in this area, so it costs no time. */
	public static final String AREA_ANTI_DOWNTIME = "ANTI_DOWNTIME";
	/** Choices for {@link #dragonCrashMin}. */
	public static final float[] CRASH_MIN_STEPS = {1.0F, 5.0F, 10.0F, 25.0F, 50.0F, 75.0F, 100.0F};

	// ----- Access -----

	public static RngConfig get() {
		return instance;
	}

	public static List<CompiledTrigger> customTriggers() {
		return compiledTriggers;
	}

	public DropTier minTierValue() {
		return DropTier.parse(minTier, DropTier.RARE);
	}

	public DropTier totemMinTierValue() {
		return DropTier.parse(totemMinTier, DropTier.PRAY_RNGESUS);
	}

	public DropTier cutsceneMinTierValue() {
		return DropTier.parse(cutsceneMinTier, DropTier.PRAY_RNGESUS);
	}

	public DropTier slotsMinTierValue() {
		return DropTier.parse(slotsMinTier, DropTier.PRAY_RNGESUS);
	}

	public DyeTotem dyeTotemValue() {
		return DyeTotem.parse(dyeTotem, DyeTotem.FLIGHT);
	}

	public VoidgloomStyle voidgloomStyleValue() {
		return VoidgloomStyle.parse(voidgloomStyle, VoidgloomStyle.ANIME);
	}

	public DyeLook dyeLookValue() {
		return DyeLook.parse(dyeLook, DyeLook.HEAD);
	}

	public DropSound dropSoundValue() {
		return DropSound.parse(dropSound, DropSound.CRYSTAL);
	}

	public FilmQuality filmQualityValue() {
		return FilmQuality.parse(filmQuality, FilmQuality.AUTO);
	}

	public DropTier voidgloomMinTierValue() {
		return DropTier.parse(voidgloomMinTier, DropTier.CRAZY_RARE);
	}

	/** True if the scene plays for this known drop: its switch, or the scene's tier rule while it has none. */
	public boolean sceneDropOn(AnimationKind kind, SceneDrops.Drop drop) {
		Boolean choice = sceneDrops == null ? null : sceneDrops.get(sceneDropKey(kind, drop.key()));
		return choice != null ? choice : sceneDropByTier(kind, drop);
	}

	/** Turns a scene on or off for one known drop. */
	public void setSceneDrop(AnimationKind kind, String key, boolean on) {
		if (sceneDrops == null) {
			sceneDrops = new LinkedHashMap<>();
		}
		sceneDrops.put(sceneDropKey(kind, key), on);
	}

	/** What the tier rule says for a known drop, before you flip its switch. */
	public boolean sceneDropByTier(AnimationKind kind, SceneDrops.Drop drop) {
		return switch (kind) {
			case CRASH -> drop.multiplier() >= dragonCrashMinValue();
			case SLOTS -> drop.tier().atLeast(slotsMinTierValue());
			case VOIDGLOOM -> drop.tier().atLeast(voidgloomMinTierValue());
			case REVENANT -> drop.tier().atLeast(revenantMinTierValue());
			case TARANTULA -> drop.tier().atLeast(tarantulaMinTierValue());
			case INFERNO -> drop.tier().atLeast(infernoMinTierValue());
			default -> true;
		};
	}

	private static String sceneDropKey(AnimationKind kind, String key) {
		return kind.id() + ":" + key;
	}

	public DropTier revenantMinTierValue() {
		return DropTier.parse(revenantMinTier, DropTier.VERY_RARE);
	}

	public DropTier revenantGoodTierValue() {
		return DropTier.parse(revenantGoodTier, DropTier.PRAY_RNGESUS);
	}

	public DropTier tarantulaMinTierValue() {
		return DropTier.parse(tarantulaMinTier, DropTier.CRAZY_RARE);
	}

	public DropTier infernoMinTierValue() {
		return DropTier.parse(infernoFrom, DropTier.RARE);
	}

	/** The raw per-area setting: {@link #AREA_DEFAULT}, {@link #AREA_ANTI_DOWNTIME} or a tier name. */
	public String cutsceneAreaValue(DropCategory category) {
		String value = cutsceneAreas == null ? null : cutsceneAreas.get(category.id());
		return normalizeArea(value);
	}

	public void setCutsceneArea(DropCategory category, String value) {
		if (cutsceneAreas == null) {
			cutsceneAreas = new LinkedHashMap<>();
		}
		cutsceneAreas.put(category.id(), normalizeArea(value));
	}

	/**
	 * From which tier a cutscene plays in this area.
	 *
	 * @return empty for Anti Downtime: never a cutscene there
	 */
	public Optional<DropTier> cutsceneTierFor(DropCategory category) {
		String value = cutsceneAreaValue(category);
		if (value.equals(AREA_ANTI_DOWNTIME)) {
			return Optional.empty();
		}
		if (value.equals(AREA_DEFAULT)) {
			return Optional.of(cutsceneMinTierValue());
		}
		return Optional.of(DropTier.parse(value, cutsceneMinTierValue()));
	}

	/** True if a drop of this tier in this area plays a cutscene instead of the banner. */
	public boolean wantsCutscene(DropTier tier, DropCategory category) {
		return cutscenes && cutsceneTierFor(category).map(tier::atLeast).orElse(false);
	}

	/** True if this area is set to Anti Downtime. */
	public boolean isAntiDowntime(DropCategory category) {
		return cutsceneAreaValue(category).equals(AREA_ANTI_DOWNTIME);
	}

	/** {@link #AREA_DEFAULT}, {@link #AREA_ANTI_DOWNTIME} or the name of a tier; anything else becomes {@link #AREA_DEFAULT}. */
	static String normalizeArea(String value) {
		if (value == null || value.isBlank()) {
			return AREA_DEFAULT;
		}
		String upper = value.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
		if (upper.equals(AREA_ANTI_DOWNTIME) || upper.equals("ANTIDOWNTIME") || upper.equals("OFF")) {
			return AREA_ANTI_DOWNTIME;
		}
		DropTier tier = DropTier.parse(upper, null);
		return tier == null ? AREA_DEFAULT : tier.name();
	}

	/** True if this animation plays in fullscreen. */
	public boolean isFullscreen(AnimationKind kind) {
		Boolean value = fullscreen == null ? null : fullscreen.get(kind.id());
		return value == null ? kind.defaultFullscreen() : value;
	}

	/**
	 * Turns every scene (not the banner) to the other size.
	 *
	 * @param playing the scene that plays now and decides which size that is, or null: then small if any is big
	 * @return true if they fill the screen now
	 */
	public boolean toggleFullscreen(AnimationKind playing) {
		boolean big = playing != null && isFullscreen(playing);
		for (AnimationKind kind : AnimationKind.values()) {
			big |= playing == null && kind != AnimationKind.BANNER && isFullscreen(kind);
		}
		for (AnimationKind kind : AnimationKind.values()) {
			if (kind != AnimationKind.BANNER) {
				setFullscreen(kind, !big);
			}
		}
		return !big;
	}

	public void setFullscreen(AnimationKind kind, boolean value) {
		if (fullscreen == null) {
			fullscreen = new LinkedHashMap<>();
		}
		fullscreen.put(kind.id(), value);
	}

	/** True if the chat is hidden while this animation plays. */
	public boolean hidesChat(AnimationKind kind) {
		Boolean value = hideChat == null ? null : hideChat.get(kind.id());
		return value == null ? kind.defaultHideChat() : value;
	}

	public void setHideChat(AnimationKind kind, boolean value) {
		if (hideChat == null) {
			hideChat = new LinkedHashMap<>();
		}
		hideChat.put(kind.id(), value);
	}

	/** The smallest Crash multiplier that still plays, one of {@link #CRASH_MIN_STEPS}. */
	public float dragonCrashMinValue() {
		float value = clamp(dragonCrashMin, 1.0F, 100.0F, 1.0F);
		float best = CRASH_MIN_STEPS[0];
		for (float step : CRASH_MIN_STEPS) {
			if (step <= value + 1.0E-3F) {
				best = step;
			}
		}
		return best;
	}

	/** 0 = BRONZE, 1 = SILVER, 2 = GOLD, 3 = DIAMOND. */
	public int trophyFishMinRankValue() {
		int rank = trophyRank(trophyFishMinRank);
		return rank < 0 ? 2 : rank;
	}

	/** 0 = BRONZE, 1 = SILVER, 2 = GOLD, 3 = DIAMOND, -1 = unknown. */
	public static int trophyRank(String name) {
		if (name == null) {
			return -1;
		}
		return switch (name.trim().toUpperCase(Locale.ROOT)) {
			case "BRONZE" -> 0;
			case "SILVER" -> 1;
			case "GOLD" -> 2;
			case "DIAMOND" -> 3;
			default -> -1;
		};
	}

	public boolean isCategoryEnabled(DropCategory category) {
		Boolean value = categories.get(category.id());
		return value == null || value;
	}

	public float hudScaleValue() {
		return clamp(hudScale, 0.5F, 2.0F, 1.0F);
	}

	public float durationMultiplierValue() {
		return clamp(durationMultiplier, 0.3F, 3.0F, 1.0F);
	}

	public dev.rngdropfx.items.Shards.Rarity shardMinRarityValue() {
		return dev.rngdropfx.items.Shards.Rarity.parse(shardMinRarity, dev.rngdropfx.items.Shards.Rarity.RARE);
	}

	/** The inventory panel shows: the own HUD is on and so is the panel. */
	public boolean showInventoryHud() {
		return customHud && inventoryHud;
	}

	/** The stats bar shows: the own HUD is on and so is the bar. */
	public boolean showStatsHud() {
		return customHud && statsHud;
	}

	/** The own hotbar replaces the game's: the own HUD is on and so is the hotbar. */
	public boolean showCustomHotbar() {
		return customHud && customHotbar;
	}

	/** The sidebar is drawn in the menu's look: the own HUD is on and so is the sidebar. */
	public boolean showSidebarHud() {
		return customHud && sidebarHud;
	}

	public FireOverlay fireOverlayValue() {
		if (fireOverlay != null) {
			for (FireOverlay value : FireOverlay.values()) {
				if (value.name().equalsIgnoreCase(fireOverlay.trim())) {
					return value;
				}
			}
		}
		return FireOverlay.OFF;
	}

	public LootBoxMode lootBoxesValue() {
		if (lootBoxes != null) {
			for (LootBoxMode value : LootBoxMode.values()) {
				if (value.name().equalsIgnoreCase(lootBoxes.trim())) {
					return value;
				}
			}
		}
		return LootBoxMode.DRAGONS;
	}

	public int donFirstWarningValue() {
		return donFirstWarning < 0 || donFirstWarning > 600 ? 105 : donFirstWarning;
	}

	public int forgeRemindAgainValue() {
		return Math.max(0, Math.min(60, forgeRemindAgain));
	}

	public int forgeHotmValue() {
		return Math.max(0, Math.min(10, forgeHotm));
	}

	public int forgePlanCountValue() {
		return Math.max(1, Math.min(64, forgePlanCount));
	}

	public int forgeQuickValue() {
		return Math.max(0, Math.min(20, forgeQuick));
	}

	public int donSecondWarningValue() {
		return donSecondWarning < 0 || donSecondWarning > 600 ? 30 : donSecondWarning;
	}

	public float totemSoundVolumeValue() {
		return clamp(totemSoundVolume, 0.0F, 2.0F, 1.0F);
	}

	public float fanfareVolumeValue() {
		return clamp(fanfareVolume, 0.0F, 2.0F, 1.0F);
	}

	public float clipMicVolumeValue() {
		return clamp(clipMicVolume, 0.0F, 3.0F, 1.0F);
	}

	public int clipSecondsBeforeValue() {
		return clipSecondsBefore < 3 || clipSecondsBefore > 30 ? 10 : clipSecondsBefore;
	}

	public int clipHeightValue() {
		return clipHeight == 480 || clipHeight == 720 || clipHeight == 1080 ? clipHeight : 720;
	}

	public int clipFpsValue() {
		return clipFps == 20 || clipFps == 30 || clipFps == 60 ? clipFps : 30;
	}

	public DropTier clipMinTierValue() {
		return DropTier.parse(clipMinTier, DropTier.CRAZY_RARE);
	}

	/** The player's own choice for this item: true, false, or null if the tier rule decides. */
	public Boolean clipItemChoice(String itemName) {
		if (clipItems == null || itemName == null) {
			return null;
		}
		String key = dev.rngdropfx.items.ItemNames.key(itemName);
		for (Map.Entry<String, Boolean> entry : clipItems.entrySet()) {
			if (entry.getValue() != null && entry.getKey() != null && dev.rngdropfx.items.ItemNames.key(entry.getKey()).equals(key)) {
				return entry.getValue();
			}
		}
		return null;
	}

	/** Whether a drop of this item and tier gets a clip: the item's own switch, else {@link #clipMinTier}. */
	public boolean clipFor(String itemName, DropTier tier) {
		return clipFor(itemName, tier, false);
	}

	/** As {@link #clipFor(String, DropTier)}; a drop with a film of its own gets a clip whatever its tier, unless its item is off. */
	public boolean clipFor(String itemName, DropTier tier, boolean film) {
		Boolean choice = clipItemChoice(itemName);
		return choice != null ? choice : film || tier.atLeast(clipMinTierValue());
	}

	/** Sets the switch of one item; {@code null} hands it back to the tier rule. */
	public void setClipItem(String itemName, Boolean on) {
		if (clipItems == null) {
			clipItems = new LinkedHashMap<>();
		}
		String key = dev.rngdropfx.items.ItemNames.key(itemName);
		clipItems.keySet().removeIf(name -> name == null || dev.rngdropfx.items.ItemNames.key(name).equals(key));
		if (on != null) {
			clipItems.put(itemName.trim().toLowerCase(Locale.ROOT), on);
		}
	}

	public float clipMaxGbValue() {
		return clamp(clipMaxGb, 0.5F, 50.0F, 3.0F);
	}

	public float soundVolumeValue() {
		return clamp(soundVolume, 0.0F, 2.0F, 1.0F);
	}

	private static float clamp(float value, float min, float max, float fallback) {
		if (Float.isNaN(value) || Float.isInfinite(value)) {
			return fallback;
		}
		return Math.max(min, Math.min(max, value));
	}

	// ----- Loading and saving -----

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	/**
	 * Loads the config file, or writes the defaults if there is none.
	 *
	 * @return problems found while loading; empty if everything was fine
	 */
	public static List<String> load() {
		List<String> problems = new ArrayList<>();
		// What was saved a moment ago may still be on its way to the disk.
		BackgroundWriter.flush(2000L);
		Path path = path();
		boolean writeBack = true;
		// A newer copy in the shared folder (or, on the first start, in another instance) takes this one's place.
		SharedStore.restore(path, SharedStore.enabledIn(path, "sharedSettings"), true, SettingsCode.LOCAL);

		KeptFile.Result<RngConfig> file = KeptFile.read(path, reader -> GSON.fromJson(reader, RngConfig.class));
		if (file.broken()) {
			problems.add("Config file could not be read: " + file.problem() + " (kept as " + FILE_NAME + ".broken)");
			// Leave the broken file for now so the player can fix it.
			writeBack = false;
		}
		// Settings in use already are newer than the copy of the last start.
		RngConfig loaded = file.broken() && inUse ? instance : file.value();

		RngConfig config = loaded == null ? new RngConfig() : loaded;
		config.repair();
		compiledTriggers = compile(config, problems);
		instance = config;
		inUse = true;

		if (writeBack) {
			save();
		}
		return problems;
	}

	/**
	 * Takes over every setting of another config. This object stays the one in use: the menu's rows read
	 * their values from it.
	 */
	public void copyFrom(RngConfig other) {
		for (java.lang.reflect.Field field : RngConfig.class.getDeclaredFields()) {
			int modifiers = field.getModifiers();
			if (java.lang.reflect.Modifier.isStatic(modifiers) || java.lang.reflect.Modifier.isTransient(modifiers)) {
				continue;
			}
			try {
				field.setAccessible(true);
				field.set(this, field.get(other));
			} catch (IllegalAccessException e) {
				throw new IllegalStateException("Could not copy the setting " + field.getName(), e);
			}
		}
		repair();
		if (this == instance) {
			compiledTriggers = compile(this, new ArrayList<>());
		}
	}

	/** Repairs values out of range, as after loading. */
	public void repairValues() {
		repair();
	}

	/** Writes the settings into the config folder and, while sharing is on, into the shared folder; both on the writer's thread. */
	public static void save() {
		instance.savedAt = System.currentTimeMillis();
		SharedStore.save(path(), GSON.toJson(instance), instance.sharedSettings);
	}

	/** Replaces nulls left by a hand-edited file and adds new categories. */
	private void repair() {
		language = ModLanguage.parse(language).name();
		OldLooks.repair(this);
		menuFont = dev.rngdropfx.ui.UiFont.Look.parse(menuFont).name();
		if (minTier == null) {
			minTier = "RARE";
		}
		if (totemMinTier == null) {
			totemMinTier = "PRAY_RNGESUS";
		}
		if (trophyFishMinRank == null) {
			trophyFishMinRank = "GOLD";
		}
		if (itemImageSource == null) {
			itemImageSource = "AUTO";
		}
		if (hudLayout == null) {
			hudLayout = new LinkedHashMap<>();
		}
		fireOverlay = fireOverlayValue().name();
		lootBoxes = lootBoxesValue().name();
		if (commandKeyList == null) {
			commandKeyList = new ArrayList<>();
		}
		commandKeyList.removeIf(entry -> entry == null);
		for (CommandKey entry : commandKeyList) {
			if (entry.command == null) {
				entry.command = "";
			}
			if (entry.key < -1 || entry.key > 400) {
				entry.key = -1;
			}
		}
		while (commandKeyList.size() > dev.rngdropfx.tools.CommandKeys.MAX) {
			commandKeyList.remove(commandKeyList.size() - 1);
		}
		waypointTarget = "FEET".equals(waypointTarget) ? "FEET" : "LOOK";
		waypointRecord = "WALK".equals(waypointRecord) ? "WALK" : "MINED";
		waypointAhead = Math.max(0, Math.min(20, waypointAhead));
		waypointReach = clamp(waypointReach, 1.5F, 12.0F, 4.0F);
		waypointScale = clamp(waypointScale, 0.5F, 2.0F, 1.0F);
		shardMinRarity = shardMinRarityValue().name();
		hudLayout.values().removeIf(placement -> placement == null);
		for (HudPlacement placement : hudLayout.values()) {
			placement.repair();
		}
		if (cutsceneMinTier == null) {
			cutsceneMinTier = "PRAY_RNGESUS";
		}
		if (slotsMinTier == null) {
			slotsMinTier = "PRAY_RNGESUS";
		}
		if (filmQuality == null) {
			filmQuality = FilmQuality.AUTO.name();
		}
		if (filmPace == null) {
			filmPace = "";
		}
		if (filmFault == null) {
			filmFault = "";
		}
		if (dropSound == null) {
			dropSound = DropSound.CRYSTAL.name();
		}
		if (dyeLook == null) {
			dyeLook = DyeLook.HEAD.name();
		}
		if (dyeTotem == null) {
			dyeTotem = DyeTotem.FLIGHT.name();
		}
		if (voidgloomStyle == null) {
			voidgloomStyle = VoidgloomStyle.ANIME.name();
		}
		profitAreasOff = profitAreasOff == null ? new ArrayList<>() : new ArrayList<>(profitAreasOff);
		profitAreasOff.removeIf(id -> id == null);
		profitRows = Math.max(3, Math.min(20, profitRows));
		profitHideAfter = Math.max(10, Math.min(180, profitHideAfter));
		if (voidgloomMinTier == null) {
			voidgloomMinTier = "CRAZY_RARE";
		}
		if (revenantMinTier == null) {
			revenantMinTier = "VERY_RARE";
		}
		if (revenantGoodTier == null) {
			revenantGoodTier = "PRAY_RNGESUS";
		}
		if (tarantulaMinTier == null) {
			tarantulaMinTier = "CRAZY_RARE";
		}
		if (infernoFrom == null) {
			infernoFrom = "RARE";
		}
		forgePlan = forgePlan == null ? "" : forgePlan;
		if (forgePlanHave == null) {
			forgePlanHave = new LinkedHashMap<>();
		}
		forgePlanHave.values().removeIf(count -> count == null || count <= 0);
		if (sceneDrops == null) {
			sceneDrops = new LinkedHashMap<>();
		}
		sceneDrops.values().removeIf(java.util.Objects::isNull);
		if (themeAccent == null || Theme.parseHex(themeAccent).isEmpty()) {
			themeAccent = Theme.toHex(Theme.DEFAULT_ACCENT);
		}
		Map<String, Boolean> repaired = new LinkedHashMap<>();
		for (DropCategory category : DropCategory.values()) {
			Boolean value = categories == null ? null : categories.get(category.id());
			repaired.put(category.id(), value == null || value);
		}
		categories = repaired;
		if (!shardsLookupOnly) {
			// Once: shards are for looking up now; their animations stay off until the player turns them on.
			categories.put(DropCategory.SHARDS.id(), false);
			shardsLookupOnly = true;
		}
		Map<String, String> areas = new LinkedHashMap<>();
		for (DropCategory category : DropCategory.values()) {
			String value = cutsceneAreas == null ? null : cutsceneAreas.get(category.id());
			areas.put(category.id(), normalizeArea(value));
		}
		cutsceneAreas = areas;
		fullscreen = repairSwitches(fullscreen, true);
		if (!tikiFilm) {
			// Once: the Tiki tower was a small board and is a film now, which fills the screen like the others.
			fullscreen.put(AnimationKind.TIKI.id(), true);
			tikiFilm = true;
		}
		hideChat = repairSwitches(hideChat, false);
		ignoredItems = ignoredItems == null ? new ArrayList<>() : new ArrayList<>(ignoredItems);
		ignoredItems.removeIf(item -> item == null || item.isBlank());
		customTriggers = customTriggers == null ? new ArrayList<>() : new ArrayList<>(customTriggers);
		customTriggers.removeIf(trigger -> trigger == null);
	}

	/** One entry per animation, in a fixed order; missing or broken entries get the default. */
	static Map<String, Boolean> repairSwitches(Map<String, Boolean> values, boolean fullscreenSwitch) {
		Map<String, Boolean> repaired = new LinkedHashMap<>();
		for (AnimationKind kind : AnimationKind.values()) {
			Boolean value = values == null ? null : values.get(kind.id());
			boolean fallback = fullscreenSwitch ? kind.defaultFullscreen() : kind.defaultHideChat();
			repaired.put(kind.id(), value == null ? fallback : value);
		}
		return repaired;
	}

	private static List<CompiledTrigger> compile(RngConfig config, List<String> problems) {
		List<CompiledTrigger> result = new ArrayList<>();
		for (int i = 0; i < config.customTriggers.size(); i++) {
			CustomTrigger trigger = config.customTriggers.get(i);
			if (trigger.regex == null || trigger.regex.isBlank()) {
				problems.add("customTriggers[" + i + "]: regex is empty");
				continue;
			}
			try {
				Pattern pattern = Pattern.compile(trigger.regex);
				DropTier tier = DropTier.parse(trigger.tier, DropTier.CRAZY_RARE);
				DropCategory category = DropCategory.parse(trigger.category, DropCategory.GENERAL);
				result.add(new CompiledTrigger(pattern, tier, category,
						trigger.headline == null ? "" : trigger.headline,
						trigger.label == null ? "" : trigger.label));
			} catch (PatternSyntaxException e) {
				problems.add("customTriggers[" + i + "]: invalid regex: " + e.getDescription());
				RngDropFxClient.LOGGER.warn("Invalid custom trigger regex {}", trigger.regex, e);
			}
		}
		return List.copyOf(result);
	}
}
