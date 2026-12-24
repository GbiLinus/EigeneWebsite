package dev.rngdropfx.ui;

/**
 * The picture of the mod's mouse pointer, worked out for one size in pixels of the screen: a slim white arrow with a
 * thin dark rim. It is shown pixel by pixel and never scaled, so its edges are as smooth and as sharp as they can be.
 */
final class PointerShape {
	/** The arrow with its tip at 0, 0 and a height of 1: x and y of each corner, clockwise. */
	private static final float[] ARROW = {0.0F, 0.0F, 0.70F, 0.70F, 0.29F, 0.72F, 0.0F, 1.0F};
	private static final int INK = 0x14171F;
	private static final int PAPER = 0xFFFFFF;
	/** Empty pixels around the arrow, for its rim. */
	private static final int EDGE = 3;

	/** How high the arrow is, in pixels of the screen, without its rim. */
	final int height;
	/** The picture is this wide and high. */
	final int size;
	/** Where the tip is in the picture, from its left and its top. */
	final int tip = EDGE;
	/** The pixels from the top left, row by row: alpha, red, green, blue, not multiplied. */
	final int[] argb;

	PointerShape(int height) {
		this.height = height;
		this.size = height + 2 * EDGE;
		this.argb = new int[size * size];
		// Whole pixels: the long side of the arrow is then as sharp as a ruler.
		int rim = Math.max(1, Math.round(height / 14.0F));
		// Corners a little round, or the rim would run out into thorns.
		float round = 0.03F * height;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				float far = distance((x + 0.5F - tip - round) / height, (y + 0.5F - tip - round) / height) * height - round;
				float cover = Math.clamp(0.5F - (far - rim), 0.0F, 1.0F);
				float white = Math.clamp(0.5F - far, 0.0F, 1.0F);
				if (cover > 0.0F) {
					argb[y * size + x] = Math.round(255.0F * cover) << 24 | mix(INK, PAPER, white / Math.max(white, cover));
				}
			}
		}
	}

	/** How high the arrow is on a window of this height: clearly smaller than a usual pointer, bigger on screens with many pixels. */
	static int heightFor(int windowHeight) {
		return Math.clamp(Math.round(windowHeight / 1080.0F * 13.0F), 12, 30);
	}

	/** How far a point is from the arrow's outline, below 0 inside. */
	private static float distance(float x, float y) {
		float nearest = Float.MAX_VALUE;
		boolean inside = false;
		for (int i = 0, j = ARROW.length - 2; i < ARROW.length; j = i, i += 2) {
			float ax = ARROW[i];
			float ay = ARROW[i + 1];
			float bx = ARROW[j] - ax;
			float by = ARROW[j + 1] - ay;
			float px = x - ax;
			float py = y - ay;
			float along = Math.clamp((px * bx + py * by) / (bx * bx + by * by), 0.0F, 1.0F);
			float dx = px - bx * along;
			float dy = py - by * along;
			nearest = Math.min(nearest, dx * dx + dy * dy);
			if (ay > y != ARROW[j + 1] > y && x < (ARROW[j] - ax) * (y - ay) / (ARROW[j + 1] - ay) + ax) {
				inside = !inside;
			}
		}
		float far = (float) Math.sqrt(nearest);
		return inside ? -far : far;
	}

	private static int mix(int from, int to, float share) {
		int color = 0;
		for (int shift = 16; shift >= 0; shift -= 8) {
			int a = from >> shift & 0xFF;
			int b = to >> shift & 0xFF;
			color |= Math.round(a + (b - a) * share) << shift;
		}
		return color;
	}
}
