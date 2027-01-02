package dev.rngdropfx.fx;

import java.util.Arrays;

/**
 * Tells whether a picture got a green veil on its way. A picture is the red, green and blue of all its points, 0 to 255;
 * the two that are compared have the same size.
 */
final class FilmTint {
	/** So many times greener is a fault. The veil made the films two to five times greener, their own look stays below 1.1. */
	static final float FAULT = 1.35F;
	/** So much is added to every colour, so that nearly black ones do not count as green for a trace of it. */
	private static final double BLACK = 4.0;
	private static final double GREY = 128.0;
	/** A colour that varies less than this over the picture does not show how it changes with the brightness. */
	private static final double EVEN = 36.0;
	/** So much of the screen has to show the film, or it is not the film that is compared. */
	private static final float ENOUGH = 0.4F;

	private FilmTint() {
	}

	/**
	 * How many times greener a film is than the scene it was made of. The scene counts as grey if it is less green than
	 * grey: a flash of white light takes the violet out of a picture, and that does not make it green.
	 *
	 * @return NaN if one of them is too dark to tell
	 */
	static float inFilm(int[] scene, int[] film) {
		double before = green(scene);
		double after = green(film);
		return (float) (after / Math.max(1.0, before));
	}

	/** Green against red and blue on the whole picture, or NaN if it is close to black. */
	private static double green(int[] rgb) {
		double[] sum = new double[3];
		for (int i = 0; i < rgb.length; i++) {
			sum[i % 3] += rgb[i];
		}
		int points = rgb.length / 3;
		if (sum[0] + sum[1] + sum[2] < 12.0 * points) {
			return Double.NaN;
		}
		return green(sum[0] / points, sum[1] / points, sum[2] / points);
	}

	private static double green(double red, double green, double blue) {
		return (green + BLACK) / ((red + blue) / 2.0 + BLACK);
	}

	/**
	 * How green a grey of the film comes out on the screen, 1 if it stays grey. Only the points that follow the film
	 * count: other things may lie over it, such as a chat or a scoreboard.
	 *
	 * @return NaN if the screen shows something else, or the film is too dark or too even to tell
	 */
	static float onScreen(int[] film, int[] screen) {
		double green = grey(film, screen, 1);
		return Double.isNaN(green) ? Float.NaN : (float) green(grey(film, screen, 0), green, grey(film, screen, 2));
	}

	/** What a grey of the film becomes on the screen in one of the three colours. */
	private static double grey(int[] film, int[] screen, int colour) {
		int points = film.length / 3;
		boolean[] follows = new boolean[points];
		Arrays.fill(follows, true);
		double value = Double.NaN;
		// The straight line that leads from the film to the screen, each time without what lies too far from the last one.
		for (float near : new float[] {60.0F, 30.0F, 12.0F, 0.0F}) {
			int n = 0;
			double x = 0.0;
			double y = 0.0;
			double xx = 0.0;
			double xy = 0.0;
			for (int i = 0; i < points; i++) {
				if (follows[i]) {
					double from = film[i * 3 + colour];
					double to = screen[i * 3 + colour];
					n++;
					x += from;
					y += to;
					xx += from * from;
					xy += from * to;
				}
			}
			if (n < points * ENOUGH) {
				return Double.NaN;
			}
			x /= n;
			y /= n;
			double spread = xx / n - x * x;
			double slope;
			if (spread >= EVEN) {
				slope = (xy / n - x * y) / spread;
			} else {
				slope = x < 8.0 ? 1.0 : y / x;
			}
			// Without a green that rises and falls with the film's it cannot be told that the film is there at all.
			if (colour == 1 && (spread < EVEN || slope < 0.2)) {
				return Double.NaN;
			}
			for (int i = 0; i < points; i++) {
				follows[i] = Math.abs(screen[i * 3 + colour] - y - slope * (film[i * 3 + colour] - x)) <= near;
			}
			value = Math.max(0.0, Math.min(255.0, y + slope * (GREY - x)));
		}
		return value;
	}
}
