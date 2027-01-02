package dev.rngdropfx.fx;

import dev.rngdropfx.config.RngConfig;

/**
 * The world behind a film that fills the whole screen: nobody sees it, but drawing it takes its part of each frame, above all in
 * a full lobby. So it is not drawn while the film covers it, and the film gets that time and runs evenly.
 *
 * <p>The game first asks what is on the screen and only then draws the world, so this is known exactly, for every single
 * frame: while a film melts into the game, the world is there. What the game keeps in order besides drawing goes on
 * (chunks that arrive, blocks that change), see {@code LevelRendererMixin}.
 */
public final class WorldBehind {
	private static boolean covered;
	private static int left;

	private WorldBehind() {
	}

	/** A new frame: nothing covers the world yet. */
	public static void newFrame() {
		covered = false;
	}

	/** A film has just been drawn over everything. */
	static void cover() {
		covered = true;
	}

	/** Whether the world has to be drawn in this frame. */
	public static boolean wanted() {
		if (covered && RngConfig.get().filmOverWorld) {
			left++;
			return false;
		}
		return true;
	}

	/** In how many frames the world was not drawn. Used by the automated client test. */
	public static int leftOut() {
		return left;
	}
}
