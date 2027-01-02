package dev.rngdropfx.fx;

import java.util.function.BiFunction;
import java.util.function.Consumer;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Plate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * One moment of a film that is shot on painted sets, see {@link Plate}: the set, the camera that stands before it and
 * how the cameraman moves the picture. What the game draws goes through the same camera, so it stands in the set.
 *
 * <p>Between {@link #on} and {@link #off} everything is drawn in the units of the set's picture; the cameraman's
 * movement is on top of it.
 */
abstract class PlateShot implements CinemaStage.Scene {
	static final float W = SceneFrame.WIDTH;
	static final float H = SceneFrame.HEIGHT;
	/** The film waits this long for its sets, in seconds; then it starts without them. */
	private static final float WAIT = 3.0F;
	private static final Atlas.Sprite MIST = Atlas.sprite("mist");
	private static final Atlas.Sprite SHADOW = Atlas.sprite("shadow");

	final Font font;
	final SceneFrame frame;
	final float t;
	/** Drawn straight onto the screen, without the stage's shaders. */
	final boolean plain;
	Plate plate;
	Camera3D camera;
	/** How the picture moves: how much bigger, where to (stage units) and how it turns (radians). */
	float grown = 1.0F;
	float moveX;
	float moveY;
	float turned;
	final float[] p = new float[3];
	final float[] q = new float[3];

	PlateShot(Font font, SceneFrame frame, float t, boolean plain) {
		this.font = font;
		this.frame = frame;
		this.t = t;
		this.plain = plain;
	}

	// ----- Showing it -----

	/** Reads the sets of a film in the background. */
	static void prepare(AnimationKind kind, String... sets) {
		Minecraft minecraft = Minecraft.getInstance();
		Atlas.preparePlates(minecraft.getWindow().getWidth() * (RngConfig.get().isFullscreen(kind) ? 1.0F : 0.5F), sets);
	}

	/** True once the film can start: its sets are there, or it has waited long enough since {@code askedNanos}. */
	static boolean ready(long askedNanos, String... sets) {
		boolean ready = true;
		for (String set : sets) {
			ready &= Atlas.plate(set).ready();
		}
		return ready || SceneTime.nanos() - askedNanos > WAIT * 1.0E9F;
	}

	/**
	 * Films a moment on the {@link CinemaStage}, or draws it plainly if there is no stage or the scene is a preview.
	 *
	 * @param shoot makes the shot for a frame, plain or not
	 * @param over  draws what goes over the shot that is on the screen
	 */
	static <S extends PlateShot> void show(GuiGraphicsExtractor graphics, FilmWindow window, boolean preview, BiFunction<SceneFrame, Boolean, S> shoot, Consumer<S> over) {
		if (FilmWindow.staged(preview)) {
			// The stage films the whole picture; in a window it is shown smaller.
			SceneFrame stage = stage(graphics, window);
			S shot = shoot.apply(stage, false);
			if (CinemaStage.render(graphics, shot, stage, window)) {
				over.accept(shot);
				return;
			}
		}
		window.plain(graphics, () -> {
			S shot = shoot.apply(window.frame().picture(graphics), true);
			CinemaStage.plain(graphics, shot);
			over.accept(shot);
		});
	}

	/** Where a film is laid out on the {@link CinemaStage}: over the whole screen, or as a picture that is shown smaller in a window. */
	static SceneFrame stage(GuiGraphicsExtractor graphics, FilmWindow window) {
		return window.frame().fullscreen ? window.frame().picture(graphics) : SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), true);
	}

	// ----- The camera -----

	/** Puts the camera before a set. */
	final void film(String set) {
		plate = Atlas.plate(set);
		camera = new Camera3D(plate.targetX, plate.targetY, plate.targetZ, (float) Math.toRadians(plate.yaw), (float) Math.toRadians(plate.pitch), 0.0F, plate.zoom,
				plate.centerX, plate.centerY, plate.distance);
	}

	/** The cameraman goes closer, swings and turns, but never past the edge of the painted set. */
	final void move(float zoom, float x, float y, float turn) {
		move(zoom, x, y, turn, W / 2.0F, H / 2.0F);
	}

	/** Like {@link #move(float, float, float, float)}, if only so much around the middle of the picture is seen. */
	final void move(float zoom, float x, float y, float turn, float seenX, float seenY) {
		// Turned, the corners of the picture reach farther out: to the sides by its height, up and down by its width.
		float halfX = seenX + Math.abs(turn) * seenY;
		float halfY = seenY + Math.abs(turn) * seenX;
		grown = Math.max(zoom, Math.max(halfX / (W * Plate.REACH / 2.0F), halfY / (H * Plate.REACH / 2.0F)));
		turned = turn;
		float roomX = Math.max(0.0F, W * Plate.REACH / 2.0F * grown - halfX);
		float roomY = Math.max(0.0F, H * Plate.REACH / 2.0F * grown - halfY);
		moveX = Math.max(-roomX, Math.min(roomX, x));
		moveY = Math.max(-roomY, Math.min(roomY, y));
	}

	final void on(GuiGraphicsExtractor graphics) {
		frame.push(graphics);
		frame.clip(graphics);
		graphics.pose().translate(W / 2.0F + moveX, H / 2.0F + moveY);
		graphics.pose().rotate(turned);
		graphics.pose().scale(grown, grown);
		graphics.pose().translate(-W / 2.0F, -H / 2.0F);
	}

	/** Draws on the stage itself: what hangs before the picture, not in it. */
	final void onStage(GuiGraphicsExtractor graphics) {
		frame.push(graphics);
		frame.clip(graphics);
	}

	final void off(GuiGraphicsExtractor graphics) {
		frame.unclip(graphics);
		frame.pop(graphics);
	}

	/** Where a place of the picture is on the stage after the cameraman moved. */
	final float stageX(float x) {
		return W / 2.0F + moveX + (x - W / 2.0F) * grown;
	}

	final float stageY(float y) {
		return H / 2.0F + moveY + (y - H / 2.0F) * grown;
	}

	/** Where a place of the stage is on the picture. */
	final float pictureX(float x) {
		return W / 2.0F + (x - W / 2.0F - moveX) / grown;
	}

	final float pictureY(float y) {
		return H / 2.0F + (y - H / 2.0F - moveY) / grown;
	}

	/** Where a place of the picture is on the screen. */
	final float screenX(float x) {
		return frame.screenX(stageX(x));
	}

	final float screenY(float y) {
		return frame.screenY(stageY(y));
	}

	// ----- What every set needs -----

	/** A bank of mist that drifts to the left. */
	final void bank(GuiGraphicsExtractor graphics, float top, float height, float drift, float alpha, float from, int color) {
		float width = height * 4.0F;
		float x = frame.seenLeft - 20.0F - (from + t * drift) % width;
		for (; x < frame.seenRight + 20.0F; x += width) {
			Paint.sprite(graphics, MIST, x, top, x + width, top + height, FxMath.argb(alpha, color));
		}
	}

	/** A soft shadow lying on the ground. */
	final void shadow(GuiGraphicsExtractor graphics, float x, float y, float z, float halfX, float halfZ, float strength) {
		float[] at = new float[8];
		for (int i = 0; i < 4; i++) {
			camera.project(x + (i == 0 || i == 3 ? -halfX : halfX) * 1.5F, y, z + (i < 2 ? -halfZ : halfZ) * 1.5F, q);
			at[i * 2] = q[0];
			at[i * 2 + 1] = q[1];
		}
		Paint.sprite(graphics, SHADOW, at[0], at[1], at[2], at[3], at[4], at[5], at[6], at[7], Math.round(255.0F * FxMath.clamp01(strength)) << 24);
	}

	/** A glowing splinter that was thrown {@code age} seconds ago and falls. */
	final void spark(GuiGraphicsExtractor graphics, float x, float y, float z, float vx, float vy, float vz, float age, float own, int hot, int cold) {
		float before = Math.max(0.0F, age - 0.016F);
		camera.project(x + vx * before, y + vy * before - 5.0F * before * before, z + vz * before, q);
		camera.project(x + vx * age, y + vy * age - 5.0F * age * age, z + vz * age, p);
		float heat = 1.0F - age / own;
		int color = FxMath.mix(cold, hot, FxMath.clamp01(heat * 1.4F - 0.2F));
		Sprites.bar(graphics, q[0], q[1], p[0], p[1], 0.4F + 0.5F * heat, FxMath.argb(FxMath.clamp01(heat * 2.0F), color));
		Shapes.light(graphics, p[0], p[1], 2.4F * heat, FxMath.argb(0.7F * heat, color));
	}

	/** Sharp over the picture: the bars of a wide screen, if they are wanted and the stage did not draw them. */
	final void bars(GuiGraphicsExtractor graphics, SceneFrame on, float height) {
		if (plain) {
			on.bars(graphics, height, 1.0F);
		}
	}
}
