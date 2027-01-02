package dev.rngdropfx.fx;

/** What the check of the films' colours has found out on this computer, see {@link FilmCheck}. */
public enum FilmColours {
	/** No film has been looked at yet. */
	UNSEEN,
	/** The films look on the screen as they should. */
	RIGHT,
	/** The films come out green, so they are drawn plainly, as in the preview of the menu. */
	TINTED,
	/** The screen is green even without the films' shaders: something else lies over it. */
	VEILED
}
