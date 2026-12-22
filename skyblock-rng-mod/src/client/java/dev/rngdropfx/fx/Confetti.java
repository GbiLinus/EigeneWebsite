package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import dev.rngdropfx.ui.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * 2D confetti on the HUD: small spinning paper pieces with gravity and air drag.
 * Time-based, so it moves smoothly at any frame rate.
 */
final class Confetti {
	private static final int MAX_PIECES = 450;
	private static final float GRAVITY = 260.0F;
	private static final float DRAG = 0.985F;

	private static final class Piece {
		float x;
		float y;
		float vx;
		float vy;
		float rotation;
		float spin;
		float age;
		float life;
		float width;
		float height;
		int color;
		float wobble;
	}

	private final List<Piece> pieces = new ArrayList<>();
	private final Random random = new Random();
	private long lastNanos;

	/** Throws {@code count} pieces from one point in all upward directions. */
	void burst(float x, float y, int count, int[] palette, float power) {
		for (int i = 0; i < count && pieces.size() < MAX_PIECES; i++) {
			Piece piece = newPiece(palette);
			double angle = -Math.PI / 2.0 + (random.nextDouble() - 0.5) * Math.PI * 1.5;
			float speed = (90.0F + random.nextFloat() * 210.0F) * power;
			piece.x = x + (random.nextFloat() - 0.5F) * 20.0F;
			piece.y = y + (random.nextFloat() - 0.5F) * 8.0F;
			piece.vx = (float) Math.cos(angle) * speed;
			piece.vy = (float) Math.sin(angle) * speed;
			pieces.add(piece);
		}
	}

	/** Lets {@code count} pieces fall from the top edge. */
	void rain(int screenWidth, int count, int[] palette) {
		for (int i = 0; i < count && pieces.size() < MAX_PIECES; i++) {
			Piece piece = newPiece(palette);
			piece.x = random.nextFloat() * screenWidth;
			piece.y = -10.0F - random.nextFloat() * 40.0F;
			piece.vx = (random.nextFloat() - 0.5F) * 40.0F;
			piece.vy = 20.0F + random.nextFloat() * 50.0F;
			pieces.add(piece);
		}
	}

	private Piece newPiece(int[] palette) {
		Piece piece = new Piece();
		piece.rotation = random.nextFloat() * (float) Math.PI * 2.0F;
		piece.spin = (random.nextFloat() - 0.5F) * 14.0F;
		piece.life = 2.2F + random.nextFloat() * 1.8F;
		// Half sizes: a piece is drawn from -1 to 1, so it ends up 2 to 5 by 1.2 to 2.8 GUI pixels.
		piece.width = 1.0F + random.nextFloat() * 1.5F;
		piece.height = 0.6F + random.nextFloat() * 0.8F;
		piece.color = palette[random.nextInt(palette.length)];
		piece.wobble = random.nextFloat() * 10.0F;
		return piece;
	}

	boolean isEmpty() {
		return pieces.isEmpty();
	}

	void clear() {
		pieces.clear();
	}

	void render(GuiGraphicsExtractor graphics) {
		long now = System.nanoTime();
		float dt = lastNanos == 0L ? 0.0F : (now - lastNanos) / 1.0E9F;
		lastNanos = now;
		if (pieces.isEmpty()) {
			return;
		}
		dt = Math.min(dt, 0.05F);
		int height = graphics.guiHeight();

		Iterator<Piece> iterator = pieces.iterator();
		while (iterator.hasNext()) {
			Piece piece = iterator.next();
			piece.age += dt;
			piece.vy += GRAVITY * dt;
			float drag = (float) Math.pow(DRAG, dt * 60.0F);
			piece.vx *= drag;
			piece.vy *= drag;
			piece.vy = Math.min(piece.vy, 140.0F);
			piece.x += (piece.vx + (float) Math.sin(piece.age * 6.0F + piece.wobble) * 18.0F) * dt;
			piece.y += piece.vy * dt;
			piece.rotation += piece.spin * dt;
			if (piece.age >= piece.life || piece.y > height + 20) {
				iterator.remove();
				continue;
			}
			float alpha = 1.0F - FxMath.clamp01((piece.age - piece.life + 0.6F) / 0.6F);
			// Paper flips: the visible width follows a cosine.
			float flip = Math.abs((float) Math.cos(piece.age * 8.0F + piece.wobble));
			graphics.pose().pushMatrix();
			graphics.pose().translate(piece.x, piece.y);
			graphics.pose().rotate(piece.rotation);
			graphics.pose().scale(Math.max(0.15F, flip) * piece.width, piece.height);
			Paint.fill(graphics, -1, -1, 1, 1, FxMath.argb(alpha, piece.color));
			graphics.pose().popMatrix();
		}
	}
}
