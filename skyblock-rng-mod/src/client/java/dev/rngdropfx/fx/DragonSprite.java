package dev.rngdropfx.fx;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A small Ender Dragon in side view, drawn from shapes: a dark scaly body with spikes along the back, a swaying tail,
 * a blocky head with glowing purple eyes and two membrane wings that beat. It faces right, with its chest at the
 * origin of the current pose; it is about 44 units long (tail tip at -25, snout at +19) and 30 units high with the
 * wings up. Scale and turn the pose to place it.
 *
 * <p>A thin rim of light in a given colour runs around the body, so the black dragon stays readable on a dark sky.
 */
final class DragonSprite {
	private static final int BODY = 0x1B1422;
	private static final int BELLY = 0x33283F;
	private static final int SPINE = 0x5A4A6B;
	private static final int MEMBRANE = 0x553A73;
	private static final int MEMBRANE_FAR = 0x2E2142;
	private static final int BONE = 0x120C18;
	private static final int EYE = 0xE07BFF;
	private static final int HURT = 0xFF3B30;
	private static final int TAIL_PARTS = 11;
	private static final int NECK_PARTS = 7;
	private static final float RIM = 0.8F;

	private DragonSprite() {
	}

	/**
	 * Draws the dragon.
	 *
	 * @param t     seconds, for the sway of the tail and the glow of the eyes
	 * @param flap  wing angle: 1 up, 0 straight back, -1 down
	 * @param alpha 0..1
	 * @param hurt  0..1, tints it red (a hit, the crash)
	 * @param jaw   0..1, how far the jaw is open
	 * @param eyes  0..1, how bright the eyes glow
	 * @param rim   colour of the light rim around the body (RGB), drawn at {@code rimAlpha}
	 */
	static void draw(GuiGraphicsExtractor graphics, float t, float flap, float alpha, float hurt, float jaw, float eyes, int rim,
			float rimAlpha) {
		if (alpha <= 0.01F) {
			return;
		}
		int body = color(alpha, BODY, hurt);
		int belly = color(alpha, BELLY, hurt);
		int spine = color(alpha, SPINE, hurt * 0.6F);
		int bone = color(alpha, BONE, 0.0F);

		// Where the parts of the tail and the neck are this frame.
		float[] tailX = new float[TAIL_PARTS];
		float[] tailY = new float[TAIL_PARTS];
		float[] tailR = new float[TAIL_PARTS];
		for (int i = 0; i < TAIL_PARTS; i++) {
			tailX[i] = -7.0F - i * 1.7F;
			tailY[i] = (float) Math.sin(t * 5.0F - i * 0.55F) * (0.25F + i * 0.16F) + i * 0.12F;
			tailR[i] = 2.7F - i * 0.19F;
		}
		float[] neckX = new float[NECK_PARTS];
		float[] neckY = new float[NECK_PARTS];
		float[] neckR = new float[NECK_PARTS];
		for (int i = 0; i < NECK_PARTS; i++) {
			float u = i / (float) (NECK_PARTS - 1);
			neckX[i] = 3.5F + 7.0F * u;
			neckY[i] = -0.6F - 2.6F * u;
			neckR[i] = 2.4F - 0.6F * u;
		}
		float open = 1.6F * Math.max(0.0F, Math.min(1.0F, jaw));
		float wingFar = Math.max(-1.0F, Math.min(1.0F, flap * 0.85F + 0.15F));

		// The far wing first, a little behind in its beat and darker.
		wing(graphics, -1.5F, wingFar, color(alpha, MEMBRANE_FAR, hurt * 0.5F), bone, 0, 0.0F);

		// The rim: the body's outline, a little larger, in the colour of the light.
		int rimColor = FxMath.argb(alpha * Math.max(0.0F, Math.min(1.0F, rimAlpha)), rim);
		if ((rimColor >>> 24) != 0) {
			for (int i = 0; i < TAIL_PARTS; i++) {
				Shapes.disc(graphics, tailX[i], tailY[i], tailR[i] + RIM, rimColor);
			}
			for (int i = 0; i <= 12; i++) {
				Shapes.disc(graphics, -8.0F + i, 0.0F, bodyRadius(-8.0F + i) + RIM, rimColor);
			}
			for (int i = 0; i < NECK_PARTS; i++) {
				Shapes.disc(graphics, neckX[i], neckY[i], neckR[i] + RIM, rimColor);
			}
			Sprites.quad(graphics, 10.0F - RIM, -6.2F - RIM, 15.2F + RIM, -6.2F - RIM, 15.2F + RIM, -1.6F + RIM, 10.0F - RIM, -1.6F + RIM,
					rimColor);
			Sprites.quad(graphics, 15.0F, -4.8F - RIM, 19.4F + RIM, -4.4F - RIM, 19.4F + RIM, -0.9F + open + RIM, 15.0F, -0.6F + RIM,
					rimColor);
		}

		// The far legs, tucked under the body.
		Sprites.bar(graphics, -4.0F, 1.5F, -6.0F, 5.0F, 1.6F, color(alpha, 0x120D17, hurt));
		Sprites.bar(graphics, 2.5F, 1.5F, 3.5F, 4.5F, 1.4F, color(alpha, 0x120D17, hurt));

		// The tail: a chain of discs that gets thinner and sways, with spikes and a fin at the tip.
		for (int i = 0; i < TAIL_PARTS; i++) {
			Shapes.disc(graphics, tailX[i], tailY[i], tailR[i], body);
			if (i % 2 == 1) {
				float x = tailX[i];
				float top = tailY[i] - tailR[i];
				Sprites.triangle(graphics, x - 0.8F, top + 0.4F, x + 0.8F, top + 0.4F, x + 0.3F, top - 1.3F, spine);
			}
		}
		float tipX = tailX[TAIL_PARTS - 1];
		float tipY = tailY[TAIL_PARTS - 1];
		Sprites.triangle(graphics, tipX + 0.5F, tipY - 0.6F, tipX + 0.5F, tipY + 0.6F, tipX - 3.0F, tipY - 1.2F, spine);

		// The body, with a lighter belly and spikes along the back.
		for (int i = 0; i <= 12; i++) {
			float x = -8.0F + i;
			Shapes.disc(graphics, x, 0.0F, bodyRadius(x), body);
		}
		for (int i = 0; i <= 9; i++) {
			Shapes.disc(graphics, -6.5F + i, 1.6F, 1.3F, belly);
		}
		for (int i = 0; i < 5; i++) {
			float x = -6.0F + i * 2.4F;
			float top = -3.2F + Math.abs(x + 2.0F) * 0.12F;
			Sprites.triangle(graphics, x - 1.0F, top + 0.5F, x + 1.0F, top + 0.5F, x + 0.4F, top - 1.9F, spine);
		}

		// The neck rises to the head.
		for (int i = 0; i < NECK_PARTS; i++) {
			Shapes.disc(graphics, neckX[i], neckY[i], neckR[i], body);
			if (i % 2 == 0 && i > 0) {
				float x = neckX[i];
				float y = neckY[i];
				Sprites.triangle(graphics, x - 0.7F, y - 1.9F, x + 0.7F, y - 1.9F, x + 0.2F, y - 3.4F, spine);
			}
		}

		// The near legs.
		Sprites.bar(graphics, -5.0F, 2.0F, -7.5F, 5.8F, 1.9F, body);
		Sprites.bar(graphics, -7.5F, 5.8F, -5.6F, 6.4F, 1.3F, body);
		Sprites.bar(graphics, 1.5F, 2.2F, 2.5F, 5.4F, 1.7F, body);
		Sprites.bar(graphics, 2.5F, 5.4F, 4.0F, 5.6F, 1.2F, body);

		// The head: a block with a long snout, a jaw that can open, horns and glowing eyes.
		Sprites.quad(graphics, 10.0F, -6.2F, 15.2F, -6.2F, 15.2F, -1.6F, 10.0F, -1.6F, body);
		Sprites.quad(graphics, 15.0F, -4.8F, 19.4F, -4.4F, 19.4F, -2.2F, 15.0F, -2.0F, body);
		Sprites.quad(graphics, 12.0F, -1.8F, 18.6F, -2.0F + open, 18.6F, -0.9F + open, 12.0F, -0.6F, belly);
		// Nostrils on the snout.
		Sprites.quad(graphics, 17.4F, -5.2F, 18.4F, -5.1F, 18.4F, -4.4F, 17.4F, -4.5F, spine);
		// Horns.
		Sprites.triangle(graphics, 10.4F, -6.0F, 12.0F, -6.0F, 9.0F, -8.6F, spine);
		Sprites.triangle(graphics, 12.6F, -6.0F, 14.0F, -6.0F, 11.8F, -8.2F, spine);
		// The eye, with a soft glow.
		float glow = Math.max(0.0F, Math.min(1.0F, eyes)) * (0.8F + 0.2F * (float) Math.sin(t * 7.0F));
		if (glow > 0.01F) {
			Shapes.disc(graphics, 14.0F, -4.4F, 2.4F, FxMath.argb(alpha * 0.3F * glow, EYE));
			Sprites.quad(graphics, 12.9F, -5.0F, 15.0F, -5.0F, 15.0F, -3.9F, 12.9F, -3.9F, FxMath.argb(alpha * glow, EYE));
			Sprites.quad(graphics, 14.2F, -5.0F, 15.0F, -5.0F, 15.0F, -4.5F, 14.2F, -4.5F, FxMath.argb(alpha * glow, 0xFFE6FF));
		} else {
			Sprites.quad(graphics, 12.9F, -5.0F, 15.0F, -5.0F, 15.0F, -3.9F, 12.9F, -3.9F, color(alpha, 0x2A1F33, 0.0F));
		}

		// The near wing last, over the body, with a lit edge.
		wing(graphics, 0.0F, flap, color(alpha, MEMBRANE, hurt * 0.5F), bone, rim, alpha * 0.7F * Math.max(0.0F, Math.min(1.0F, rimAlpha)));
	}

	private static float bodyRadius(float x) {
		float u = (x + 2.0F) / 6.8F;
		return 3.6F * (float) Math.sqrt(Math.max(0.15F, 1.0F - u * u));
	}

	/**
	 * One wing from the shoulder: an arm bone to the elbow, three fingers, and the membrane between them. The leading
	 * edge (arm and first finger) can be lit in {@code edge}.
	 */
	private static void wing(GuiGraphicsExtractor graphics, float shift, float flap, int membrane, int bone, int edge, float edgeAlpha) {
		float shoulderX = -0.5F + shift;
		float shoulderY = -2.6F;
		// Up: the wing points up and back. Down: it hangs below the body.
		float lift = flap;
		float elbowX = shoulderX - 3.0F;
		float elbowY = shoulderY - 9.5F * lift - 1.0F;
		float tipX = shoulderX - 15.0F + 3.0F * Math.abs(lift);
		float tipY = shoulderY - 13.0F * lift - 1.0F;
		float midX = shoulderX - 13.0F + 2.0F * Math.abs(lift);
		float midY = shoulderY - 6.0F * lift + 1.0F;
		float rearX = shoulderX - 9.5F;
		float rearY = shoulderY - 2.0F * lift + 1.5F;
		float rootX = shoulderX - 6.0F;
		float rootY = shoulderY + 1.0F;

		// The membrane between the fingers, with a scalloped edge.
		Sprites.triangle(graphics, shoulderX, shoulderY, elbowX, elbowY, tipX, tipY, membrane);
		Sprites.triangle(graphics, shoulderX, shoulderY, tipX, tipY, midX, midY, membrane);
		Sprites.triangle(graphics, shoulderX, shoulderY, midX, midY, rearX, rearY, membrane);
		Sprites.triangle(graphics, shoulderX, shoulderY, rearX, rearY, rootX, rootY, membrane);
		// The bones, the leading edge lit.
		if (edgeAlpha > 0.01F) {
			int lit = FxMath.argb(edgeAlpha, edge);
			Sprites.bar(graphics, shoulderX, shoulderY - 0.5F, elbowX, elbowY - 0.5F, 1.4F, lit);
			Sprites.bar(graphics, elbowX, elbowY - 0.4F, tipX, tipY - 0.4F, 0.9F, lit);
		}
		Sprites.bar(graphics, shoulderX, shoulderY, elbowX, elbowY, 1.3F, bone);
		Sprites.bar(graphics, elbowX, elbowY, tipX, tipY, 0.8F, bone);
		Sprites.bar(graphics, elbowX, elbowY, midX, midY, 0.6F, bone);
		Sprites.bar(graphics, elbowX, elbowY, rearX, rearY, 0.6F, bone);
		// A claw at the elbow.
		Sprites.triangle(graphics, elbowX - 0.6F, elbowY, elbowX + 0.6F, elbowY, elbowX + 1.2F, elbowY - 1.6F, bone);
	}

	private static int color(float alpha, int rgb, float hurt) {
		int mixed = hurt <= 0.0F ? rgb : FxMath.mix(rgb, HURT, Math.min(1.0F, hurt) * 0.7F);
		return FxMath.argb(alpha, mixed);
	}
}
