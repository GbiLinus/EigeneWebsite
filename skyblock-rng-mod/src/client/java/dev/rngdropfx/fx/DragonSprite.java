package dev.rngdropfx.fx;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A small Ender Dragon in side view, drawn from shapes: a dark scaly body with spikes along the back, a swaying tail,
 * a blocky head with glowing purple eyes and two membrane wings that beat. It faces right, with its chest at the
 * origin of the current pose; it is about 44 units long (tail tip at -25, snout at +19) and 30 units high with the
 * wings up. Scale and turn the pose to place it.
 */
final class DragonSprite {
	private static final int BODY = 0x1B1422;
	private static final int BELLY = 0x2C2236;
	private static final int SPINE = 0x4A3D57;
	private static final int MEMBRANE = 0x3C2B4D;
	private static final int MEMBRANE_FAR = 0x24192F;
	private static final int BONE = 0x0D0910;
	private static final int EYE = 0xE07BFF;
	private static final int HURT = 0xFF3B30;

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
	 */
	static void draw(GuiGraphicsExtractor graphics, float t, float flap, float alpha, float hurt, float jaw, float eyes) {
		if (alpha <= 0.01F) {
			return;
		}
		int body = color(alpha, BODY, hurt);
		int belly = color(alpha, BELLY, hurt);
		int spine = color(alpha, SPINE, hurt * 0.6F);

		// The far wing first, a little behind in its beat and darker.
		wing(graphics, -1.5F, Math.max(-1.0F, Math.min(1.0F, flap * 0.85F + 0.15F)), color(alpha, MEMBRANE_FAR, hurt * 0.5F),
				color(alpha, BONE, 0.0F));

		// The far legs, tucked under the body.
		Sprites.bar(graphics, -4.0F, 1.5F, -6.0F, 5.0F, 1.6F, color(alpha, 0x120D17, hurt));
		Sprites.bar(graphics, 2.5F, 1.5F, 3.5F, 4.5F, 1.4F, color(alpha, 0x120D17, hurt));

		// The tail: a chain of discs that gets thinner and sways.
		float prevX = -7.0F;
		float prevY = 0.0F;
		for (int i = 0; i < 11; i++) {
			float x = -7.0F - i * 1.7F;
			float y = (float) Math.sin(t * 5.0F - i * 0.55F) * (0.25F + i * 0.16F) + i * 0.12F;
			float radius = 2.7F - i * 0.19F;
			Shapes.disc(graphics, x, y, radius, body);
			if (i % 2 == 1) {
				Sprites.triangle(graphics, x - 0.8F, y - radius + 0.4F, x + 0.8F, y - radius + 0.4F, x + 0.3F, y - radius - 1.3F, spine);
			}
			prevX = x;
			prevY = y;
		}
		// A small fin at the tip.
		Sprites.triangle(graphics, prevX + 0.5F, prevY - 0.6F, prevX + 0.5F, prevY + 0.6F, prevX - 3.0F, prevY - 1.2F, spine);

		// The body, with a lighter belly.
		for (int i = 0; i <= 12; i++) {
			float x = -8.0F + i;
			float u = (x + 2.0F) / 6.8F;
			float radius = 3.6F * (float) Math.sqrt(Math.max(0.15F, 1.0F - u * u));
			Shapes.disc(graphics, x, 0.0F, radius, body);
		}
		for (int i = 0; i <= 9; i++) {
			float x = -6.5F + i;
			Shapes.disc(graphics, x, 1.6F, 1.3F, belly);
		}
		for (int i = 0; i < 5; i++) {
			float x = -6.0F + i * 2.4F;
			float top = -3.2F + Math.abs(x + 2.0F) * 0.12F;
			Sprites.triangle(graphics, x - 1.0F, top + 0.5F, x + 1.0F, top + 0.5F, x + 0.4F, top - 1.9F, spine);
		}

		// The neck rises to the head.
		for (int i = 0; i < 7; i++) {
			float u = i / 6.0F;
			float x = 3.5F + 7.0F * u;
			float y = -0.6F - 2.6F * u;
			Shapes.disc(graphics, x, y, 2.4F - 0.6F * u, body);
			if (i % 2 == 0 && i > 0) {
				Sprites.triangle(graphics, x - 0.7F, y - 1.9F, x + 0.7F, y - 1.9F, x + 0.2F, y - 3.4F, spine);
			}
		}

		// The near legs.
		Sprites.bar(graphics, -5.0F, 2.0F, -7.5F, 5.8F, 1.9F, body);
		Sprites.bar(graphics, -7.5F, 5.8F, -5.6F, 6.4F, 1.3F, body);
		Sprites.bar(graphics, 1.5F, 2.2F, 2.5F, 5.4F, 1.7F, body);
		Sprites.bar(graphics, 2.5F, 5.4F, 4.0F, 5.6F, 1.2F, body);

		// The head: a block with a long snout, a jaw that can open, horns and glowing eyes.
		float open = 1.6F * Math.max(0.0F, Math.min(1.0F, jaw));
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
			Shapes.disc(graphics, 14.0F, -4.4F, 2.2F, FxMath.argb(alpha * 0.25F * glow, EYE));
			Sprites.quad(graphics, 12.9F, -5.0F, 15.0F, -5.0F, 15.0F, -3.9F, 12.9F, -3.9F, FxMath.argb(alpha * glow, EYE));
			Sprites.quad(graphics, 14.2F, -5.0F, 15.0F, -5.0F, 15.0F, -4.5F, 14.2F, -4.5F, FxMath.argb(alpha * glow, 0xFFE6FF));
		} else {
			Sprites.quad(graphics, 12.9F, -5.0F, 15.0F, -5.0F, 15.0F, -3.9F, 12.9F, -3.9F, color(alpha, 0x2A1F33, 0.0F));
		}

		// The near wing last, over the body.
		wing(graphics, 0.0F, flap, color(alpha, MEMBRANE, hurt * 0.5F), color(alpha, BONE, 0.0F));
	}

	/** One wing from the shoulder: an arm bone to the elbow, three fingers, and the membrane between them. */
	private static void wing(GuiGraphicsExtractor graphics, float shift, float flap, int membrane, int bone) {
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
		// The bones.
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
