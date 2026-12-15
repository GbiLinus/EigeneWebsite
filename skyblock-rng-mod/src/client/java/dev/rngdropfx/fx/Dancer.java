package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.fx.Boxes3D.Basis;
import dev.rngdropfx.fx.Boxes3D.Skin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * The player's victory dance at the end of a film, built from boxes with the player's own skin (the
 * game's model only knows fixed poses): one hand held as an L against the forehead, the other arm
 * pumping, the legs kicking out to the side in turn while the body hops and shuffles from side to
 * side.
 *
 * <p>The pose is a pure function of the time since the dance began, see {@link #pose}.
 */
final class Dancer {
	/** Seconds per kick: the beat of the dance. */
	static final float KICK = 0.32F;

	private Dancer() {
	}

	/** Which leg kicks at {@code since}: -1 the right, 1 the left. */
	static int kickingSide(float since) {
		return ((int) Math.floor(Math.max(0.0F, since) / KICK)) % 2 == 0 ? -1 : 1;
	}

	/** How far the current kick is out, 0..1..0. */
	static float kick(float since) {
		float f = (Math.max(0.0F, since) / KICK) % 1.0F;
		return (float) Math.sin(Math.PI * f);
	}

	/** How high the body hops above the ground, in blocks. */
	static float hop(float since) {
		return 0.12F * kick(since);
	}

	/** The shuffle from side to side, in blocks, towards the kicking leg. */
	static float shuffle(float since) {
		return 0.14F * kickingSide(since) * kick(since);
	}

	/**
	 * The turn of every limb at {@code since}: Minecraft's x, y and z rotations in radians (x
	 * negative lifts an arm or leg forwards; z positive moves the right arm outwards, the left one in).
	 */
	static Boxes3D.Limbs pose(float since) {
		Boxes3D.Limbs limbs = new Boxes3D.Limbs();
		int side = kickingSide(since);
		float s = kick(since);
		// The L against the forehead: the right arm raised and bent in to the face.
		limbs.rightArm[0] = -2.2F + 0.05F * s;
		limbs.rightArm[1] = -0.35F;
		limbs.rightArm[2] = -0.62F;
		// The left arm pumps out to the side on every kick.
		limbs.leftArm[0] = -0.25F - 0.55F * s;
		limbs.leftArm[2] = -0.45F - 0.35F * s;
		// The kicking leg swings out to the side and a little forwards; the other one stays under the body.
		float[] kicking = side < 0 ? limbs.rightLeg : limbs.leftLeg;
		float[] standing = side < 0 ? limbs.leftLeg : limbs.rightLeg;
		kicking[0] = -0.3F * s;
		kicking[2] = (side < 0 ? 0.62F : -0.62F) * s;
		standing[2] = (side < 0 ? 0.08F : -0.08F) * s;
		// The body leans away from the kick, the head nods with the beat.
		limbs.body[2] = (side < 0 ? -0.07F : 0.07F) * s;
		limbs.head[0] = -0.12F + 0.08F * s;
		limbs.head[2] = (side < 0 ? 0.1F : -0.1F) * s;
		return limbs;
	}

	/**
	 * Draws the dancer standing at ({@code x}, {@code z}), facing {@code facing} (see
	 * {@link Camera3D#facing}), {@code since} seconds into the dance.
	 */
	static void draw(GuiGraphicsExtractor graphics, Camera3D camera, float x, float z, float facing, float since, float alpha) {
		PlayerSkin playerSkin = Sprites.playerSkin();
		Skin skin = new Skin(Sprites.skinTexture(playerSkin), 64, 64);
		boolean slim = Sprites.slim(playerSkin);
		int arm = slim ? 3 : 4;
		Boxes3D.Limbs limbs = pose(since);
		// The shuffle runs along the dancer's own left-right axis.
		float rightX = (float) Math.cos(facing);
		float rightZ = -(float) Math.sin(facing);
		float shuffle = shuffle(since);
		Basis root = Basis.model(x + rightX * shuffle, hop(since), z + rightZ * shuffle, facing, -0.04F);
		List<Boxes3D.Piece> pieces = new ArrayList<>();
		int tint = 0xFFFFFF;

		Basis head = root.part(0.0F, 0.0F, 0.0F, limbs.head[0], limbs.head[1], limbs.head[2]);
		pieces.add(piece(camera, head, 0.0F, -4.0F, 0.0F, () -> {
			Boxes3D.box(graphics, camera, head, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F, skin, 0, 0, false, tint, alpha, null);
			Boxes3D.box(graphics, camera, head, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.5F, skin, 32, 0, false, tint, alpha, null);
		}));
		Basis body = root.part(0.0F, 0.0F, 0.0F, limbs.body[0], limbs.body[1], limbs.body[2]);
		pieces.add(piece(camera, body, 0.0F, 6.0F, 0.0F, () -> {
			Boxes3D.box(graphics, camera, body, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.0F, skin, 16, 16, false, tint, alpha, null);
			Boxes3D.box(graphics, camera, body, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.25F, skin, 16, 32, false, tint, alpha, null);
		}));
		Basis rightArm = body.part(-5.0F, 2.0F, 0.0F, limbs.rightArm[0], limbs.rightArm[1], limbs.rightArm[2]);
		float rightX0 = slim ? -2.0F : -3.0F;
		pieces.add(piece(camera, rightArm, rightX0 + arm / 2.0F, 4.0F, 0.0F, () -> {
			Boxes3D.box(graphics, camera, rightArm, rightX0, -2.0F, -2.0F, arm, 12, 4, 0.0F, skin, 40, 16, false, tint, alpha, null);
			Boxes3D.box(graphics, camera, rightArm, rightX0, -2.0F, -2.0F, arm, 12, 4, 0.25F, skin, 40, 32, false, tint, alpha, null);
			// The L: a finger straight up from the hand and a thumb out to the side.
			Boxes3D.box(graphics, camera, rightArm, rightX0 + arm - 1.0F, 10.0F, -2.0F, 1, 3, 1, 0.0F, skin, 44 + arm, 16, false, tint, alpha, null);
			Boxes3D.box(graphics, camera, rightArm, rightX0 + arm - 1.0F, 9.0F, -4.0F, 1, 1, 3, 0.0F, skin, 44 + arm, 16, false, tint, alpha, null);
		}));
		Basis leftArm = body.part(5.0F, 2.0F, 0.0F, limbs.leftArm[0], limbs.leftArm[1], limbs.leftArm[2]);
		pieces.add(piece(camera, leftArm, -1.0F + arm / 2.0F, 4.0F, 0.0F, () -> {
			Boxes3D.box(graphics, camera, leftArm, -1.0F, -2.0F, -2.0F, arm, 12, 4, 0.0F, skin, 32, 48, false, tint, alpha, null);
			Boxes3D.box(graphics, camera, leftArm, -1.0F, -2.0F, -2.0F, arm, 12, 4, 0.25F, skin, 48, 48, false, tint, alpha, null);
		}));
		Basis rightLeg = root.part(-1.9F, 12.0F, 0.0F, limbs.rightLeg[0], limbs.rightLeg[1], limbs.rightLeg[2]);
		Basis leftLeg = root.part(1.9F, 12.0F, 0.0F, limbs.leftLeg[0], limbs.leftLeg[1], limbs.leftLeg[2]);
		pieces.add(piece(camera, rightLeg, 0.0F, 6.0F, 0.0F, () -> {
			Boxes3D.box(graphics, camera, rightLeg, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F, skin, 0, 16, false, tint, alpha, null);
			Boxes3D.box(graphics, camera, rightLeg, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F, skin, 0, 32, false, tint, alpha, null);
		}));
		pieces.add(piece(camera, leftLeg, 0.0F, 6.0F, 0.0F, () -> {
			Boxes3D.box(graphics, camera, leftLeg, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F, skin, 16, 48, false, tint, alpha, null);
			Boxes3D.box(graphics, camera, leftLeg, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F, skin, 0, 48, false, tint, alpha, null);
		}));
		pieces.sort((a, b) -> Float.compare(a.depth(), b.depth()));
		for (Boxes3D.Piece piece : pieces) {
			piece.draw().run();
		}
	}

	private static Boxes3D.Piece piece(Camera3D camera, Basis basis, float cx, float cy, float cz, Runnable draw) {
		float[] p = new float[3];
		basis.point(cx, cy, cz, p);
		return new Boxes3D.Piece(camera.depth(p[0], p[1], p[2]), draw);
	}
}
