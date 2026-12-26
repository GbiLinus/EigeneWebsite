package dev.rngdropfx.fx;

import java.util.Arrays;

/**
 * Packs the moving pictures of a {@link FilmReel} small enough for a mod: as JPEG pictures the same film would be five
 * times as big. Java itself cannot read any film format, so this is one of its own, kept as simple as it can be.
 *
 * <p>A picture is cut into squares of 16 × 16 points. A square is taken out of the picture before it, moved by quarters
 * of a point, as a whole or in four parts; what is still wrong then is written down as waves of different lengths (a
 * cosine transform), rounded the more the less of it can be seen. Where nothing in the picture before fits, and in the
 * first picture after a cut, a square goes on from its neighbours instead. Every decision and number becomes bits, and
 * for each bit the coder guesses from what came before how likely it is a one: the better the guess, the less it costs.
 *
 * <p>What is written and in which order stands here once, in {@link #code}: with a {@link Reader} it reads, and with the
 * writer of {@code film/tarantula/reel} it writes the same.
 */
final class ReelCodec {
	/** So many points around every picture repeat its edge: a square may come from outside. */
	static final int EDGE = 32;
	/** How finely the squares can be rounded: this many steps apart from each other, 2 of them a quarter coarser each. */
	static final int FINES = 8;
	private static final int FINE_STEP = 2;

	/** Where the guesses for each kind of bit begin. */
	private static final int SKIP = 0;
	private static final int INTRA = SKIP + 3;
	private static final int SPLIT = INTRA + 3;
	private static final int MOVE = SPLIT + 3;
	private static final int WAY = MOVE + 2 * 32;
	private static final int FULL = WAY + 2 * 20;
	private static final int FINE = FULL + 4 * 6;
	private static final int LAST = FINE + 1 + FINES;
	private static final int THERE = LAST + 4 * 3 * 64;
	private static final int MORE = THERE + 4 * 4 * 64;
	private static final int REST = MORE + 4 * 2 * 3 * 4;
	private static final int GUESSES = REST + 4 * 32;

	/** From the longest waves to the shortest. */
	static final int[] ORDER = order();
	/** Between two points lie three more: the weights of the six around them, and seven for the colours with four around. */
	private static final int[][] BETWEEN = between(4, 3);
	private static final int[][] BETWEEN_COLOURS = between(8, 2);
	/** Half of cos(k * 22.5 / 2 degrees), and in front 1 / sqrt(8): times 4096. */
	private static final int C1 = 2009;
	private static final int C2 = 1892;
	private static final int C3 = 1703;
	private static final int C4 = 1448;
	private static final int C5 = 1138;
	private static final int C6 = 784;
	private static final int C7 = 400;

	/** The bits of a picture, on their way out of a file or into it. */
	interface Bits {
		/**
		 * One bit that can be guessed.
		 *
		 * @param guess which of the guesses is about it
		 * @param value what is written; anything when reading
		 * @return what it is
		 */
		int bit(int guess, int value);

		/** Some bits nobody can guess. */
		int raw(int count, int value);

		boolean reading();
	}

	/** How likely every kind of bit is a zero, learned from those before: one memory is quick, the other thorough. */
	static final class Guesses {
		private final char[] quick = new char[GUESSES];
		private final char[] slow = new char[GUESSES];
		private final byte[] age = new byte[GUESSES];

		Guesses() {
			forget();
		}

		void forget() {
			Arrays.fill(quick, (char) 0x8000);
			Arrays.fill(slow, (char) 0x8000);
			Arrays.fill(age, (byte) 0);
		}

		/** Of 32768 bits of this kind so many are zeros; never none and never all. */
		int zeros(int guess) {
			return quick[guess] + slow[guess] >> 2;
		}

		void learn(int guess, int bit) {
			int old = age[guess];
			// The first ones of a kind say a lot.
			int fast = old < 3 ? old + 2 : 4;
			int deep = old < 5 ? old + 2 : 7;
			if (old < 5) {
				age[guess]++;
			}
			if (bit == 0) {
				quick[guess] += (char) (0xFFFF - quick[guess] >> fast);
				slow[guess] += (char) (0xFFFF - slow[guess] >> deep);
			} else {
				quick[guess] -= (char) (quick[guess] >> fast);
				slow[guess] -= (char) (slow[guess] >> deep);
			}
		}
	}

	/** Takes the bits of a picture out of its bytes. */
	static final class Reader implements Bits {
		private final Guesses guesses;
		private final byte[] from;
		private int at = 1;
		private int range = -1;
		private int code;

		Reader(Guesses guesses, byte[] from) {
			this.guesses = guesses;
			this.from = from;
			for (int i = 0; i < 4; i++) {
				code = code << 8 | next();
			}
		}

		private int next() {
			return at < from.length ? from[at++] & 0xFF : 0;
		}

		@Override
		public int bit(int guess, int value) {
			int bound = (range >>> 15) * guesses.zeros(guess);
			int bit;
			if (Integer.compareUnsigned(code, bound) < 0) {
				range = bound;
				bit = 0;
			} else {
				range -= bound;
				code -= bound;
				bit = 1;
			}
			guesses.learn(guess, bit);
			while ((range & 0xFF000000) == 0) {
				range <<= 8;
				code = code << 8 | next();
			}
			return bit;
		}

		@Override
		public int raw(int count, int value) {
			int bits = 0;
			for (int i = 0; i < count; i++) {
				range >>>= 1;
				int bit = 0;
				if (Integer.compareUnsigned(code, range) >= 0) {
					code -= range;
					bit = 1;
				}
				bits = bits << 1 | bit;
				while ((range & 0xFF000000) == 0) {
					range <<= 8;
					code = code << 8 | next();
				}
			}
			return bits;
		}

		@Override
		public boolean reading() {
			return true;
		}
	}

	/** A picture: how bright it is, and at half the size its two colours, 0 to 255, with an edge around. */
	static final class Planes {
		final short[] light;
		final short[] blue;
		final short[] red;

		Planes(ReelCodec of) {
			light = new short[of.stride * (of.high * 16 + 2 * EDGE)];
			blue = new short[of.half * (of.high * 8 + 2 * EDGE)];
			red = new short[of.half * (of.high * 8 + 2 * EDGE)];
		}
	}

	/** What is written down about a square. */
	static final class Square {
		/** It is where its neighbours come from, and nothing is wrong with it. */
		boolean skip;
		/** It goes on from its neighbours. */
		boolean intra;
		/** Its four parts come from different places: how far away, in quarters of a point. */
		boolean split;
		final int[] x = new int[4];
		final int[] y = new int[4];
		/** How its parts go on: level, down, across, or both ways; and how its colours do. */
		final int[] way = new int[4];
		int wayColours;
		int fine;
		/** The four parts and the two colours: whether anything is wrong with them, and the waves that put it right. */
		final boolean[] full = new boolean[6];
		final short[][] waves = new short[6][64];
	}

	/** How many squares there are. */
	final int wide;
	final int high;
	/** From one row of points to the next, and the same for the colours. */
	final int stride;
	final int half;
	final Guesses guesses = new Guesses();
	/** The picture before, and the one in the making. */
	Planes last;
	Planes now;

	/** About the parts of all squares, 8 × 8 points each, with a row above and a column on both sides that stay empty. */
	private final int parts;
	final int[] moveX;
	final int[] moveY;
	private final byte[] ways;
	private final byte[] much;
	/** The same about whole squares. */
	private final int squares;
	private final byte[] skipped;
	private final byte[] intra;
	private final byte[] split;
	private final byte[] fines;
	private final byte[][] muchColour = new byte[2][];

	/** Where a part is likely to come from, see {@link #guess}. */
	int guessX;
	int guessY;
	private final Square square = new Square();
	private final int[] between = new int[16 * 21];
	private final int[] waves = new int[64];
	/** How coarse each wave is rounded, for each roughness, in sixteenths. */
	private final int[][] steps = new int[64][];

	ReelCodec(int width, int height) {
		wide = (width + 15) / 16;
		high = (height + 15) / 16;
		stride = wide * 16 + 2 * EDGE;
		half = wide * 8 + 2 * EDGE;
		last = new Planes(this);
		now = new Planes(this);
		parts = wide * 2 + 2;
		int all = parts * (high * 2 + 1);
		moveX = new int[all];
		moveY = new int[all];
		ways = new byte[all];
		much = new byte[all];
		squares = wide + 2;
		all = squares * (high + 1);
		skipped = new byte[all];
		intra = new byte[all];
		split = new byte[all];
		fines = new byte[all];
		muchColour[0] = new byte[all];
		muchColour[1] = new byte[all];
		Arrays.fill(ways, (byte) 4);
		Arrays.fill(fines, (byte) (FINES / 2));
	}

	private static int[] order() {
		int[] order = new int[64];
		int n = 0;
		for (int sum = 0; sum < 15; sum++) {
			for (int i = Math.max(0, sum - 7); i <= Math.min(7, sum); i++) {
				// There and back along the diagonals.
				order[n++] = sum % 2 == 1 ? i * 8 + sum - i : (sum - i) * 8 + i;
			}
		}
		return order;
	}

	/** The weights of the points on both sides for each place between two of them, 64 together: a smooth and sharp curve through all of them. */
	private static int[][] between(int places, int side) {
		int[][] weights = new int[places][];
		for (int place = 0; place < places; place++) {
			double[] exact = new double[side * 2];
			double sum = 0.0;
			for (int i = 0; i < exact.length; i++) {
				double far = (i - side + 1 - (double) place / places) * Math.PI;
				exact[i] = Math.abs(far) < 1.0E-9 ? 1.0 : StrictMath.sin(far) / far * StrictMath.sin(far / side) / (far / side);
				sum += exact[i];
			}
			int[] rounded = new int[exact.length];
			int left = 64;
			for (int i = 0; i < exact.length; i++) {
				rounded[i] = (int) Math.round(exact[i] / sum * 64.0);
				left -= rounded[i];
			}
			rounded[place * 2 < places ? side - 1 : side] += left;
			weights[place] = rounded;
		}
		return weights;
	}

	/** Where the point at the top left of a square or part lies in a picture. */
	int at(int x, int y) {
		return (y + EDGE) * stride + x + EDGE;
	}

	int atColour(int x, int y) {
		return (y + EDGE) * half + x + EDGE;
	}

	int part(int x, int y) {
		return (y + 1) * parts + x + 1;
	}

	private int square(int x, int y) {
		return (y + 1) * squares + x + 1;
	}

	/** How many waves the parts on the left and above have. */
	int around(int x, int y) {
		int part = part(x, y);
		return much[part - 1] + much[part - parts];
	}

	/** How roughly the waves of a square are rounded, 0 to 63: six more are twice as rough. */
	static int rough(int picture, int fine) {
		return Math.clamp(picture + (fine - FINES / 2) * FINE_STEP, 0, 63);
	}

	int[] steps(int rough) {
		int[] step = steps[rough];
		if (step == null) {
			step = new int[64];
			for (int i = 0; i < 64; i++) {
				// Short waves can be a little coarser.
				step[i] = (int) Math.round(16.0 * 0.625 * StrictMath.pow(2.0, rough / 6.0) * (1.0 + (i / 8 + i % 8) / 28.0));
			}
			steps[rough] = step;
		}
		return step;
	}

	// ----- Reading a picture -----

	/**
	 * Makes the next picture; afterwards it is {@link #last}.
	 *
	 * @param first true if it does not need the one before
	 */
	void read(byte[] bytes) {
		boolean first = (bytes[0] & 0x80) != 0;
		int rough = bytes[0] & 0x3F;
		begin(first);
		Reader bits = new Reader(guesses, bytes);
		for (int y = 0; y < high; y++) {
			for (int x = 0; x < wide; x++) {
				code(bits, square, x, y, first);
				rebuild(square, x, y, rough);
			}
		}
		finish(rough);
	}

	/** Whether these are the bytes of a picture that does not need the one before. */
	static boolean first(byte[] bytes) {
		return bytes.length > 0 && (bytes[0] & 0x80) != 0;
	}

	void begin(boolean first) {
		if (first) {
			guesses.forget();
			Arrays.fill(moveX, 0);
			Arrays.fill(moveY, 0);
		}
		// Squares at the edge go on from a middle grey.
		grey(now.light, stride, 16);
		grey(now.blue, half, 8);
		grey(now.red, half, 8);
	}

	private void grey(short[] plane, int row, int size) {
		int top = (EDGE - 1) * row + EDGE - 1;
		Arrays.fill(plane, top, top + wide * size + 1, (short) 128);
		for (int y = 0; y < high * size; y++) {
			plane[top + (y + 1) * row] = 128;
		}
	}

	void finish(int rough) {
		smooth(rough);
		widen(now.light, stride, 16);
		widen(now.blue, half, 8);
		widen(now.red, half, 8);
		Planes made = now;
		now = last;
		last = made;
	}

	/** Repeats the edge of a picture around it. */
	private void widen(short[] plane, int row, int size) {
		int across = wide * size;
		int down = high * size;
		for (int y = EDGE; y < EDGE + down; y++) {
			Arrays.fill(plane, y * row, y * row + EDGE, plane[y * row + EDGE]);
			Arrays.fill(plane, y * row + EDGE + across, (y + 1) * row, plane[y * row + EDGE + across - 1]);
		}
		for (int y = 0; y < EDGE; y++) {
			System.arraycopy(plane, EDGE * row, plane, y * row, row);
			System.arraycopy(plane, (EDGE + down - 1) * row, plane, (EDGE + down + y) * row, row);
		}
	}

	// ----- What is written down -----

	private static int one(boolean is) {
		return is ? 1 : 0;
	}

	/**
	 * Reads what is written about a square, or writes it.
	 *
	 * @param first true in a picture that does not need the one before
	 */
	void code(Bits bits, Square s, int x, int y, boolean first) {
		int here = square(x, y);
		int part = part(x * 2, y * 2);
		if (first) {
			guessX = guessY = 0;
			s.skip = false;
			s.intra = true;
		} else {
			guess(x * 2, y * 2, 2);
			s.skip = bits.bit(SKIP + skipped[here - 1] + skipped[here - squares], one(s.skip)) == 1;
			s.intra = !s.skip && bits.bit(INTRA + intra[here - 1] + intra[here - squares], one(s.intra)) == 1;
		}
		s.split = !s.skip && !s.intra && bits.bit(SPLIT + split[here - 1] + split[here - squares], one(s.split)) == 1;
		skipped[here] = (byte) one(s.skip);
		intra[here] = (byte) one(s.intra);
		split[here] = (byte) one(s.split);
		for (int i = 0; i < 4; i++) {
			int p = part + i % 2 + i / 2 * parts;
			if (s.split) {
				guess(x * 2 + i % 2, y * 2 + i / 2, 1);
			}
			if (i > 0 && !s.split) {
				s.x[i] = s.x[0];
				s.y[i] = s.y[0];
			} else if (s.skip || s.intra) {
				s.x[i] = guessX;
				s.y[i] = guessY;
			} else {
				s.x[i] = guessX + number(bits, MOVE, s.x[i] - guessX);
				s.y[i] = guessY + number(bits, MOVE + 32, s.y[i] - guessY);
			}
			moveX[p] = s.x[i];
			moveY[p] = s.y[i];
			if (s.intra) {
				s.way[i] = way(bits, WAY + ways[p - 1] * 4, s.way[i]);
			}
			ways[p] = (byte) (s.intra ? s.way[i] : 4);
		}
		if (s.intra) {
			s.wayColours = way(bits, WAY + 20 + s.way[0] * 4, s.wayColours);
		}
		int kind = one(s.intra);
		int full = 0;
		for (int i = 0; i < 4; i++) {
			int p = part + i % 2 + i / 2 * parts;
			int left = much[p - 1];
			int above = much[p - parts];
			s.full[i] = !s.skip && bits.bit(FULL + kind * 6 + one(left > 0) + one(above > 0), one(s.full[i])) == 1;
			full += one(s.full[i]);
			much[p] = (byte) (s.full[i] ? waves(bits, kind, left + above, s.waves[i]) : 0);
		}
		int lights = full;
		for (int i = 0; i < 2; i++) {
			byte[] of = muchColour[i];
			int guess = FULL + (kind + 2) * 6 + (lights == 0 ? 0 : lights < 3 ? 1 : 2) + (i == 1 && s.full[4] ? 3 : 0);
			s.full[4 + i] = !s.skip && bits.bit(guess, one(s.full[4 + i])) == 1;
			full += one(s.full[4 + i]);
			of[here] = (byte) (s.full[4 + i] ? waves(bits, kind + 2, of[here - 1] + of[here - squares], s.waves[4 + i]) : 0);
		}
		int before = fines[here - 1];
		if (full > 0 && bits.bit(FINE, one(s.fine != before)) == 1) {
			int node = 1;
			for (int b = 2; b >= 0; b--) {
				node = node << 1 | bits.bit(FINE + node, s.fine >> b & 1);
			}
			s.fine = node - FINES;
		} else {
			s.fine = before;
		}
		fines[here] = (byte) s.fine;
	}

	/**
	 * Where a part is likely to come from: the middle one of what is known of the parts on its left, above it and beside
	 * that.
	 */
	private void guess(int x, int y, int size) {
		int left = part(x, y) - 1;
		if (y == 0) {
			guessX = moveX[left];
			guessY = moveY[left];
			return;
		}
		int above = left + 1 - parts;
		// To the right nothing may be known yet: then the one on the other side.
		boolean known = x + size < wide * 2 && (size == 2 || (x & 1) == 0 || (y & 1) == 0);
		int beside = known ? above + size : above - 1;
		guessX = middle(moveX[left], moveX[above], moveX[beside]);
		guessY = middle(moveY[left], moveY[above], moveY[beside]);
	}

	private static int middle(int a, int b, int c) {
		return Math.max(Math.min(a, b), Math.min(Math.max(a, b), c));
	}

	private static int way(Bits bits, int guess, int way) {
		int high = bits.bit(guess + 1, way >> 1);
		return high << 1 | bits.bit(guess + 2 + high, way & 1);
	}

	/** A number of 0 or more: first how many binary places it has, then those. */
	private static int size(Bits bits, int guess, int value) {
		int up = value + 1;
		int places = 31 - Integer.numberOfLeadingZeros(up);
		int n = 0;
		while (n < 15 && bits.bit(guess + n, one(n < places)) == 1) {
			n++;
		}
		if (n == 0) {
			return 0;
		}
		int top = bits.bit(guess + 16 + n, up >> n - 1 & 1);
		int rest = n > 1 ? bits.raw(n - 1, up & (1 << n - 1) - 1) : 0;
		return (1 << n | top << n - 1 | rest) - 1;
	}

	private static int number(Bits bits, int guess, int value) {
		int size = size(bits, guess, Math.abs(value));
		return size == 0 ? 0 : bits.raw(1, one(value < 0)) == 1 ? -size : size;
	}

	/**
	 * The waves of a part: where the last one stands, and from there back to the longest which ones there are and how
	 * strong each is.
	 *
	 * @param around how many the parts beside it have
	 * @return how many there are
	 */
	int waves(Bits bits, int kind, int around, short[] waves) {
		boolean reading = bits.reading();
		int last = 63;
		if (reading) {
			Arrays.fill(waves, (short) 0);
		} else {
			while (last > 0 && waves[ORDER[last]] == 0) {
				last--;
			}
		}
		int base = LAST + (kind * 3 + (around < 3 ? 0 : around < 9 ? 1 : 2)) * 64;
		int node = 1;
		for (int b = 5; b >= 0; b--) {
			node = node << 1 | bits.bit(base + node, last >> b & 1);
		}
		last = node - 64;
		int found = 0;
		int before = 0;
		for (int i = last; i >= 0; i--) {
			int at = ORDER[i];
			int value = waves[at];
			if (i < last && bits.bit(THERE + (kind * 4 + Math.min(found, 4) - 1) * 64 + i, one(value != 0)) == 0) {
				continue;
			}
			found++;
			int size = Math.abs(value);
			int more = MORE + kind * 24 + (i == 0 ? 0 : i < 6 ? 4 : 8) + Math.min(before, 3);
			if (bits.bit(more, one(size > 1)) == 0) {
				size = 1;
			} else if (bits.bit(more + 12, one(size > 2)) == 0) {
				size = 2;
			} else {
				size = 3 + size(bits, REST + kind * 32, size - 3);
			}
			int minus = bits.raw(1, one(value < 0));
			if (reading) {
				waves[at] = (short) (minus == 1 ? -size : size);
			}
			before = size;
		}
		return found;
	}

	// ----- Making a square -----

	void rebuild(Square s, int x, int y, int rough) {
		int[] step = steps(rough(rough, s.fine));
		if (!s.intra) {
			fetch(s, x, y);
		}
		for (int i = 0; i < 4; i++) {
			int at = at(x * 16 + i % 2 * 8, y * 16 + i / 2 * 8);
			if (s.intra) {
				goOn(now.light, at, stride, s.way[i]);
			}
			if (s.full[i]) {
				add(s.waves[i], step, now.light, at, stride);
			}
		}
		int at = atColour(x * 8, y * 8);
		for (int i = 0; i < 2; i++) {
			short[] plane = i == 0 ? now.blue : now.red;
			if (s.intra) {
				goOn(plane, at, half, s.wayColours);
			}
			if (s.full[4 + i]) {
				add(s.waves[4 + i], step, plane, at, half);
			}
		}
	}

	/** Takes a square out of the last picture. */
	void fetch(Square s, int x, int y) {
		if (!s.split) {
			fetch(x * 16, y * 16, 16, s.x[0], s.y[0]);
			return;
		}
		for (int i = 0; i < 4; i++) {
			fetch(x * 16 + i % 2 * 8, y * 16 + i / 2 * 8, 8, s.x[i], s.y[i]);
		}
	}

	private void fetch(int x, int y, int size, int moveX, int moveY) {
		light(x, y, size, moveX, moveY, now.light, at(x, y), stride);
		int fromX = Math.clamp((x >> 1) + (moveX >> 3), 1 - EDGE, wide * 8 + EDGE - 2 - size / 2);
		int fromY = Math.clamp((y >> 1) + (moveY >> 3), 1 - EDGE, high * 8 + EDGE - 2 - size / 2);
		int from = atColour(fromX, fromY);
		int to = atColour(x >> 1, y >> 1);
		colour(last.blue, from, moveX & 7, moveY & 7, now.blue, to, size / 2);
		colour(last.red, from, moveX & 7, moveY & 7, now.red, to, size / 2);
	}

	/** How bright a piece of the last picture is, for any place between its points. */
	void light(int x, int y, int size, int moveX, int moveY, short[] to, int place, int row) {
		int fromX = Math.clamp(x + (moveX >> 2), 2 - EDGE, wide * 16 + EDGE - 3 - size);
		int fromY = Math.clamp(y + (moveY >> 2), 2 - EDGE, high * 16 + EDGE - 3 - size);
		int at = at(fromX, fromY);
		short[] from = last.light;
		int across = moveX & 3;
		int down = moveY & 3;
		if (across == 0 && down == 0) {
			for (int i = 0; i < size; i++) {
				System.arraycopy(from, at + i * stride, to, place + i * row, size);
			}
			return;
		}
		if (down == 0) {
			int[] w = BETWEEN[across];
			int a = w[0], b = w[1], c = w[2], d = w[3], e = w[4], f = w[5];
			for (int i = 0; i < size; i++) {
				int p = at + i * stride;
				int q = place + i * row;
				for (int end = p + size; p < end; p++, q++) {
					to[q] = clip(a * from[p - 2] + b * from[p - 1] + c * from[p] + d * from[p + 1] + e * from[p + 2] + f * from[p + 3] + 32 >> 6);
				}
			}
			return;
		}
		int[] w = BETWEEN[down];
		int a = w[0], b = w[1], c = w[2], d = w[3], e = w[4], f = w[5];
		if (across == 0) {
			int r = stride;
			for (int i = 0; i < size; i++) {
				int p = at + i * stride;
				int q = place + i * row;
				for (int end = p + size; p < end; p++, q++) {
					to[q] = clip(a * from[p - 2 * r] + b * from[p - r] + c * from[p] + d * from[p + r] + e * from[p + 2 * r] + f * from[p + 3 * r] + 32 >> 6);
				}
			}
			return;
		}
		int[] v = BETWEEN[across];
		int g = v[0], h = v[1], j = v[2], k = v[3], l = v[4], m = v[5];
		int[] half = between;
		int n = 0;
		for (int i = -2; i < size + 3; i++) {
			int p = at + i * stride;
			for (int end = p + size; p < end; p++) {
				half[n++] = g * from[p - 2] + h * from[p - 1] + j * from[p] + k * from[p + 1] + l * from[p + 2] + m * from[p + 3];
			}
		}
		n = 0;
		for (int i = 0; i < size; i++) {
			int q = place + i * row;
			for (int end = q + size; q < end; q++, n++) {
				to[q] = clip(a * half[n] + b * half[n + size] + c * half[n + 2 * size] + d * half[n + 3 * size] + e * half[n + 4 * size] + f * half[n + 5 * size] + 2048 >> 12);
			}
		}
	}

	private void colour(short[] from, int at, int across, int down, short[] to, int place, int size) {
		if (across == 0 && down == 0) {
			for (int i = 0; i < size; i++) {
				System.arraycopy(from, at + i * half, to, place + i * half, size);
			}
			return;
		}
		int[] v = BETWEEN_COLOURS[across];
		int[] w = BETWEEN_COLOURS[down];
		int a = v[0], b = v[1], c = v[2], d = v[3];
		int e = w[0], f = w[1], g = w[2], h = w[3];
		int[] temp = between;
		int n = 0;
		for (int i = -1; i < size + 2; i++) {
			int p = at + i * half;
			for (int end = p + size; p < end; p++) {
				temp[n++] = a * from[p - 1] + b * from[p] + c * from[p + 1] + d * from[p + 2];
			}
		}
		n = 0;
		for (int i = 0; i < size; i++) {
			int q = place + i * half;
			for (int end = q + size; q < end; q++, n++) {
				to[q] = clip(e * temp[n] + f * temp[n + size] + g * temp[n + 2 * size] + h * temp[n + 3 * size] + 2048 >> 12);
			}
		}
	}

	static short clip(int value) {
		return (short) ((value & ~255) == 0 ? value : value < 0 ? 0 : 255);
	}

	/** Goes on from the points above and on the left. */
	static void goOn(short[] plane, int at, int row, int way) {
		int above = at - row;
		switch (way) {
			case 0 -> {
				int sum = 8;
				for (int i = 0; i < 8; i++) {
					sum += plane[above + i] + plane[at - 1 + i * row];
				}
				for (int y = 0; y < 8; y++) {
					Arrays.fill(plane, at + y * row, at + y * row + 8, (short) (sum >> 4));
				}
			}
			case 1 -> {
				for (int y = 0; y < 8; y++) {
					System.arraycopy(plane, above, plane, at + y * row, 8);
				}
			}
			case 2 -> {
				for (int y = 0; y < 8; y++) {
					Arrays.fill(plane, at + y * row, at + y * row + 8, plane[at + y * row - 1]);
				}
			}
			default -> {
				for (int y = 0; y < 8; y++) {
					int more = plane[at + y * row - 1] - plane[above - 1];
					for (int x = 0; x < 8; x++) {
						plane[at + y * row + x] = clip(plane[above + x] + more);
					}
				}
			}
		}
	}

	/** Adds waves of all lengths to a part. */
	void add(short[] strong, int[] step, short[] plane, int at, int row) {
		int others = 0;
		for (int i = 1; i < 64; i++) {
			others |= strong[i];
		}
		if (others == 0) {
			int level = strong[0] * step[0] + 64 >> 7;
			for (int y = 0; y < 8; y++) {
				for (int p = at + y * row, end = p + 8; p < end; p++) {
					plane[p] = clip(plane[p] + level);
				}
			}
			return;
		}
		int[] w = waves;
		for (int x = 0; x < 8; x++) {
			int d0 = strong[x] * step[x];
			int d1 = strong[x + 8] * step[x + 8];
			int d2 = strong[x + 16] * step[x + 16];
			int d3 = strong[x + 24] * step[x + 24];
			int d4 = strong[x + 32] * step[x + 32];
			int d5 = strong[x + 40] * step[x + 40];
			int d6 = strong[x + 48] * step[x + 48];
			int d7 = strong[x + 56] * step[x + 56];
			if ((d1 | d2 | d3 | d4 | d5 | d6 | d7) == 0) {
				int level = d0 * C4 + 1024 >> 11;
				for (int y = 0; y < 8; y++) {
					w[x + y * 8] = level;
				}
				continue;
			}
			int a = C4 * (d0 + d4) + 1024;
			int b = C4 * (d0 - d4) + 1024;
			int c = C2 * d2 + C6 * d6;
			int d = C6 * d2 - C2 * d6;
			int e = C1 * d1 + C3 * d3 + C5 * d5 + C7 * d7;
			int f = C3 * d1 - C7 * d3 - C1 * d5 - C5 * d7;
			int g = C5 * d1 - C1 * d3 + C7 * d5 + C3 * d7;
			int h = C7 * d1 - C5 * d3 + C3 * d5 - C1 * d7;
			w[x] = a + c + e >> 11;
			w[x + 56] = a + c - e >> 11;
			w[x + 8] = b + d + f >> 11;
			w[x + 48] = b + d - f >> 11;
			w[x + 16] = b - d + g >> 11;
			w[x + 40] = b - d - g >> 11;
			w[x + 24] = a - c + h >> 11;
			w[x + 32] = a - c - h >> 11;
		}
		for (int y = 0; y < 8; y++) {
			int i = y * 8;
			int p = at + y * row;
			int a = C4 * (w[i] + w[i + 4]) + (1 << 16);
			int b = C4 * (w[i] - w[i + 4]) + (1 << 16);
			int c = C2 * w[i + 2] + C6 * w[i + 6];
			int d = C6 * w[i + 2] - C2 * w[i + 6];
			int d1 = w[i + 1];
			int d3 = w[i + 3];
			int d5 = w[i + 5];
			int d7 = w[i + 7];
			int e = C1 * d1 + C3 * d3 + C5 * d5 + C7 * d7;
			int f = C3 * d1 - C7 * d3 - C1 * d5 - C5 * d7;
			int g = C5 * d1 - C1 * d3 + C7 * d5 + C3 * d7;
			int h = C7 * d1 - C5 * d3 + C3 * d5 - C1 * d7;
			plane[p] = clip(plane[p] + (a + c + e >> 17));
			plane[p + 7] = clip(plane[p + 7] + (a + c - e >> 17));
			plane[p + 1] = clip(plane[p + 1] + (b + d + f >> 17));
			plane[p + 6] = clip(plane[p + 6] + (b + d - f >> 17));
			plane[p + 2] = clip(plane[p + 2] + (b - d + g >> 17));
			plane[p + 5] = clip(plane[p + 5] + (b - d - g >> 17));
			plane[p + 3] = clip(plane[p + 3] + (a - c + h >> 17));
			plane[p + 4] = clip(plane[p + 4] + (a - c - h >> 17));
		}
	}

	// ----- The seams between the parts -----

	/** Where two parts were rounded differently a seam can be seen: small steps between them are evened out. */
	private void smooth(int rough) {
		for (int y = 0; y < high * 2; y++) {
			for (int x = 1; x < wide * 2; x++) {
				int part = part(x, y);
				int hard = hard(part, part - 1);
				if (hard > 0) {
					int r = rough(rough, fines[square(x >> 1, y >> 1)]);
					even(now.light, at(x * 8, y * 8), 1, stride, 8, r, hard, true);
					if ((x & 1) == 0) {
						int at = atColour(x * 4, y * 4);
						even(now.blue, at, 1, half, 4, r, hard, false);
						even(now.red, at, 1, half, 4, r, hard, false);
					}
				}
			}
			for (int x = 0; x < wide * 2 && y > 0; x++) {
				int part = part(x, y);
				int hard = hard(part, part - parts);
				if (hard > 0) {
					int r = rough(rough, fines[square(x >> 1, y >> 1)]);
					even(now.light, at(x * 8, y * 8), stride, 1, 8, r, hard, true);
					if ((y & 1) == 0) {
						int at = atColour(x * 4, y * 4);
						even(now.blue, at, half, 1, 4, r, hard, false);
						even(now.red, at, half, 1, 4, r, hard, false);
					}
				}
			}
		}
	}

	/** How much of a seam there is to expect between two parts: none, some or a lot. */
	private int hard(int a, int b) {
		if (ways[a] < 4 || ways[b] < 4) {
			return 2;
		}
		return (much[a] | much[b]) != 0 || Math.abs(moveX[a] - moveX[b]) >= 4 || Math.abs(moveY[a] - moveY[b]) >= 4 ? 1 : 0;
	}

	/** So big a step may be a seam, so uneven the parts may be beside it, and so much of it is taken away, for each roughness. */
	private static final int[] STEP = new int[64];
	private static final int[] UNEVEN = new int[64];
	private static final int[] TAKEN = new int[64];

	static {
		for (int i = 0; i < 64; i++) {
			double coarse = StrictMath.pow(2.0, i / 6.0);
			STEP[i] = (int) Math.round(0.8 * (coarse - 1.0));
			UNEVEN[i] = Math.max(0, i / 2 - 7);
			TAKEN[i] = (int) (0.045 * coarse + 0.4);
		}
	}

	private static void even(short[] plane, int at, int over, int along, int count, int rough, int hard, boolean light) {
		int step = STEP[rough];
		int uneven = UNEVEN[rough];
		if (uneven == 0) {
			return;
		}
		int most = TAKEN[rough] * hard;
		for (int i = 0; i < count; i++, at += along) {
			int p0 = plane[at - over];
			int q0 = plane[at];
			int d = q0 - p0;
			if (d >= step || d <= -step) {
				continue;
			}
			int p1 = plane[at - 2 * over];
			int q1 = plane[at + over];
			if (Math.abs(p1 - p0) >= uneven || Math.abs(q1 - q0) >= uneven) {
				continue;
			}
			int limit = most;
			if (light) {
				int p2 = plane[at - 3 * over];
				int q2 = plane[at + 2 * over];
				int mean = p0 + q0 + 1 >> 1;
				if (Math.abs(p2 - p0) < uneven) {
					limit++;
					plane[at - 2 * over] = (short) (p1 + Math.clamp(p2 + mean - 2 * p1 >> 1, -most, most));
				}
				if (Math.abs(q2 - q0) < uneven) {
					limit++;
					plane[at + over] = (short) (q1 + Math.clamp(q2 + mean - 2 * q1 >> 1, -most, most));
				}
			} else {
				limit++;
			}
			int less = Math.clamp(4 * d + p1 - q1 + 4 >> 3, -limit, limit);
			plane[at - over] = clip(p0 + less);
			plane[at] = clip(q0 - less);
		}
	}

	// ----- Showing a picture -----

	/** Grain like that of the film from the studio. It also hides the steps of a dark, smooth wall. */
	private static final byte[] GRAIN = new byte[1 << 16];
	private static final int[] GRAINY = new int[256];

	static {
		new java.util.Random(7L).nextBytes(GRAIN);
		for (int i = 0; i < 256; i++) {
			GRAINY[i] = (int) Math.round(0.028 * 255.0 * 256.0 * (1.1 - i / 255.0));
		}
	}

	/** The last picture in the colours of the game's textures, 0xAABBGGRR, row by row from the top. */
	void show(int[] to, int width, int height, int index) {
		int[] blue = new int[wide * 8 + 2];
		int[] red = new int[wide * 8 + 2];
		short[] light = last.light;
		for (int y = 0; y < height; y++) {
			int near = atColour(-1, y >> 1);
			int far = (y & 1) == 0 ? near - half : near + half;
			for (int i = 0; i < blue.length; i++) {
				blue[i] = 3 * last.blue[near + i] + last.blue[far + i];
				red[i] = 3 * last.red[near + i] + last.red[far + i];
			}
			int from = at(0, y);
			int n = y * width;
			int grain = (index * 7919 + y) * 40503 >>> 3;
			for (int x = 0; x < width; x++) {
				int i = (x >> 1) + 1;
				int j = (x & 1) == 0 ? i - 1 : i + 1;
				int b = 3 * blue[i] + blue[j] - 2048;
				int r = 3 * red[i] + red[j] - 2048;
				int l = light[from + x];
				l = (l << 16) + GRAIN[grain + x & 0xFFFF] * GRAINY[l] + 32768;
				int cr = l + 5743 * r >> 16;
				int cg = l - 1410 * b - 2925 * r >> 16;
				int cb = l + 7258 * b >> 16;
				to[n + x] = 0xFF000000 | clip(cb) << 16 | clip(cg) << 8 | clip(cr);
			}
		}
	}
}
