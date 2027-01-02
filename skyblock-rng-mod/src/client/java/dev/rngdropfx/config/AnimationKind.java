package dev.rngdropfx.config;

import java.util.Locale;

/**
 * The animations the mod plays. Each one has its own switches for fullscreen and for hiding
 * the chat while it plays.
 */
public enum AnimationKind {
	/** The drop banner. */
	BANNER(false, false),
	/** The short cutscene for big drops. */
	CUTSCENE(false, true),
	/** A MovieMode film. */
	MOVIE(false, true),
	/** The Dragon Crash for Ender Dragon loot. */
	CRASH(false, true),
	/** The Plinko board for a Crystal Nucleus run. */
	PLINKO(false, true),
	/** The Phoenix pet flight. It is a black-screen scene, so it plays in fullscreen by default. */
	PHOENIX(true, true),
	/** The slot machine for the big Catacombs drops. */
	SLOTS(false, true),
	/** The fight against the Voidgloom Seraph, which ends with the boss exploding. */
	VOIDGLOOM(true, true),
	/** The guillotine for the Revenant Horror. */
	REVENANT(true, true),
	/** The cocoon in the cave of the Tarantula Broodfather. */
	TARANTULA(true, true),
	/** The devil's dice on the altar of the Inferno Demonlord. */
	INFERNO(true, true),
	/** The gemstone wall the Scatha breaks through, for the Scatha pet. */
	SCATHA(true, true),
	/** The Tiki tower for Wiki Tiki drops, a film in a lagoon. */
	TIKI(true, true),
	/** A dye drop: a splash of its paint, the dye in a glass flask and its colour card. */
	DYE(false, true);

	private final boolean defaultFullscreen;
	private final boolean defaultHideChat;

	AnimationKind(boolean defaultFullscreen, boolean defaultHideChat) {
		this.defaultFullscreen = defaultFullscreen;
		this.defaultHideChat = defaultHideChat;
	}

	/** The key in the config file, e.g. "CRASH". */
	public String id() {
		return name();
	}

	public boolean defaultFullscreen() {
		return defaultFullscreen;
	}

	public boolean defaultHideChat() {
		return defaultHideChat;
	}

	/** Name in the menu, e.g. {@code rngdropfx.anim.crash}. */
	public String translationKey() {
		return "rngdropfx.anim." + name().toLowerCase(Locale.ROOT);
	}

	/** Short help text in the menu. */
	public String tipKey() {
		return translationKey() + ".tip";
	}
}
