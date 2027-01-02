package dev.rngdropfx.fx;

import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.imageio.ImageIO;

/**
 * Packs numbered pictures into a film that {@link FilmReel} shows: ReelMaker (folder) (file) (pictures per second)
 * (roughness, about 26) (seconds at which there is a cut, with commas) [folder for what comes out again].
 *
 * <p>For every square it tries what {@link ReelCodec} can do and takes what costs least: how wrong it is, and so many times
 * the bits that are needed for it. A film between two pictures that start anew can be packed by itself, so all processors
 * have something to do.
 */
public final class ReelMaker {
	/** How much a bit may cost for a roughness of 1. */
	private static final double PRICE = Double.parseDouble(System.getProperty("price", "0.13"));
	/** How much finer an even wall is rounded than a crowded one. */
	private static final double EVEN = Double.parseDouble(System.getProperty("even", "1.0"));
	/** So much finer the pictures are that others are taken from. */
	private static final int BASE = Integer.getInteger("base", 4);
	private static final int EVERY = Integer.getInteger("every", 4);
	private static final int BETTER = Integer.getInteger("better", 2);
	/** Who comes in late waits for the next picture that starts anew: there is one after so many seconds at the latest. */
	private static final double LONGEST = 3.6;

	private ReelMaker() {
	}

	public static void main(String[] args) throws Exception {
		File[] files = new File(args[0]).listFiles((folder, name) -> name.matches("\\d+\\.png"));
		Arrays.sort(files);
		double perSecond = Double.parseDouble(args[2]);
		int rough = Integer.parseInt(args[3]);
		List<Integer> starts = starts(args[4], perSecond, files.length);
		byte[][] packed = new byte[files.length][];
		int[] means = new int[files.length];
		double[] wrong = new double[files.length];
		BufferedImage one = ImageIO.read(files[0]);
		ExecutorService workers = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
		List<Future<?>> all = new ArrayList<>();
		for (int i = 0; i + 1 < starts.size(); i++) {
			int from = starts.get(i);
			int to = starts.get(i + 1);
			all.add(workers.submit(() -> {
				new Stretch(one.getWidth(), one.getHeight()).pack(files, from, to, rough, packed, means, wrong, args.length > 5 ? args[5] : null);
				return null;
			}));
		}
		for (Future<?> stretch : all) {
			stretch.get();
		}
		workers.shutdown();
		try (DataOutputStream to = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[1]))))) {
			to.writeShort(one.getWidth());
			to.writeShort(one.getHeight());
			to.writeInt((int) Math.round(perSecond * 100.0));
			to.writeInt(files.length);
			for (int i = 0; i < files.length; i++) {
				to.writeByte(means[i] >> 16);
				to.writeShort(means[i]);
				to.writeInt(packed[i].length);
			}
			for (byte[] picture : packed) {
				to.write(picture);
			}
		}
		for (int i = 0; i + 1 < starts.size(); i++) {
			int from = starts.get(i);
			int to = starts.get(i + 1);
			long bytes = 0;
			double sum = 0.0;
			for (int k = from; k < to; k++) {
				bytes += packed[k].length;
				sum += wrong[k];
			}
			System.out.printf("%4d-%4d: first %6d, others %6.0f bytes, %.2f dB%n", from, to - 1, packed[from].length, (bytes - packed[from].length) / Math.max(1.0, to - from - 1.0),
					10.0 * Math.log10(255.0 * 255.0 * (to - from) / sum));
		}
		System.out.printf("%d pictures, %.3f MB, %.2f dB%n", files.length, new File(args[1]).length() / 1.0E6,
				10.0 * Math.log10(255.0 * 255.0 * files.length / Arrays.stream(wrong).sum()));
	}

	/** The pictures that start anew, and after them the number of all pictures. Picture i shows the moment (i + 0.5) / perSecond. */
	private static List<Integer> starts(String cuts, double perSecond, int count) {
		TreeSet<Integer> shots = new TreeSet<>(List.of(0, count));
		for (String cut : cuts.split(",")) {
			shots.add(Math.clamp((int) Math.ceil(Double.parseDouble(cut) * perSecond - 0.5 - 1.0E-6), 0, count));
		}
		List<Integer> starts = new ArrayList<>();
		int from = 0;
		for (int to : shots.tailSet(1)) {
			int parts = (int) Math.ceil((to - from) / perSecond / LONGEST);
			for (int i = 0; i < parts; i++) {
				starts.add(from + (int) Math.round((to - from) * (double) i / parts));
			}
			from = to;
		}
		starts.add(count);
		return starts;
	}

	/** Puts the bits of a picture into bytes. */
	private static final class Writer implements ReelCodec.Bits {
		private final ReelCodec.Guesses guesses;
		private final ByteArrayOutputStream to = new ByteArrayOutputStream();
		private long low;
		private int range = -1;
		private int held;
		private long waiting = 1;

		Writer(ReelCodec.Guesses guesses) {
			this.guesses = guesses;
		}

		private void shift() {
			if (low < 0xFF000000L || low > 0xFFFFFFFFL) {
				int carry = (int) (low >>> 32);
				do {
					to.write(held + carry);
					held = 0xFF;
				} while (--waiting > 0);
				held = (int) (low >>> 24) & 0xFF;
			}
			waiting++;
			low = (low & 0x00FFFFFFL) << 8;
		}

		private void grow() {
			while ((range & 0xFF000000) == 0) {
				range <<= 8;
				shift();
			}
		}

		@Override
		public int bit(int guess, int value) {
			int bound = (range >>> 15) * guesses.zeros(guess);
			if (value == 0) {
				range = bound;
			} else {
				low += Integer.toUnsignedLong(bound);
				range -= bound;
			}
			guesses.learn(guess, value);
			grow();
			return value;
		}

		@Override
		public int raw(int count, int value) {
			for (int i = count - 1; i >= 0; i--) {
				range >>>= 1;
				if ((value >> i & 1) == 1) {
					low += Integer.toUnsignedLong(range);
				}
				grow();
			}
			return value;
		}

		@Override
		public boolean reading() {
			return false;
		}

		/** All bytes; the first one, which says nothing, makes room for what the picture is. */
		byte[] end(int head) {
			for (int i = 0; i < 5; i++) {
				shift();
			}
			byte[] bytes = to.toByteArray();
			bytes[0] = (byte) head;
			// What the reader takes for granted need not be there.
			int length = bytes.length;
			while (length > 1 && bytes[length - 1] == 0) {
				length--;
			}
			return Arrays.copyOf(bytes, length);
		}
	}

	/** Counts what bits would cost without writing them. */
	private static final class Price implements ReelCodec.Bits {
		private static final float[] COST = new float[4097];
		private final ReelCodec.Guesses guesses;
		float bits;

		static {
			for (int i = 0; i <= 4096; i++) {
				COST[i] = (float) (-Math.log(Math.max(i, 0.5) / 4096.0) / Math.log(2.0));
			}
		}

		Price(ReelCodec.Guesses guesses) {
			this.guesses = guesses;
		}

		@Override
		public int bit(int guess, int value) {
			int zeros = guesses.zeros(guess);
			bits += COST[(value == 0 ? zeros : 32768 - zeros) >> 3];
			return value;
		}

		@Override
		public int raw(int count, int value) {
			bits += count;
			return value;
		}

		@Override
		public boolean reading() {
			return false;
		}
	}

	/** Packs the pictures from one that starts anew to the next. */
	private static final class Stretch {
		private final int width;
		private final int height;
		private final ReelCodec codec;
		private final Price price;
		private final ReelCodec.Planes real;
		private final double[][] cosine = new double[8][8];
		private final double[] waves = new double[64];
		private final double[] half = new double[64];
		private final short[] tried = new short[256];
		private final int[] spread = new int[64];
		private final short[] smallReal;
		private final short[] smallLast;
		private final int smallWide;
		private final int smallHigh;
		private ReelCodec.Square best = new ReelCodec.Square();
		private ReelCodec.Square other = new ReelCodec.Square();
		private int foundX;
		private int foundY;
		private double lambda;
		private int mean;

		Stretch(int width, int height) {
			this.width = width;
			this.height = height;
			codec = new ReelCodec(width, height);
			price = new Price(codec.guesses);
			real = new ReelCodec.Planes(codec);
			smallWide = codec.wide * 4;
			smallHigh = codec.high * 4;
			smallReal = new short[smallWide * smallHigh];
			smallLast = new short[smallWide * smallHigh];
			for (int k = 0; k < 8; k++) {
				for (int n = 0; n < 8; n++) {
					cosine[k][n] = (k == 0 ? Math.sqrt(0.125) : 0.5) * Math.cos((2 * n + 1) * k * Math.PI / 16.0);
				}
			}
		}

		void pack(File[] files, int from, int to, int rough, byte[][] packed, int[] means, double[] wrong, String out) throws IOException {
			ReelCodec check = new ReelCodec(width, height);
			int[] shown = new int[width * height];
			for (int n = from; n < to; n++) {
				read(files[n]);
				means[n] = mean;
				boolean first = n == from;
				int own = rough - (first ? BASE : (n - from) % EVERY == 0 ? BETTER : 0);
				packed[n] = picture(first, own);
				wrong[n] = wrong();
				check.read(packed[n]);
				if (!Arrays.equals(check.last.light, codec.last.light) || !Arrays.equals(check.last.blue, codec.last.blue) || !Arrays.equals(check.last.red, codec.last.red)) {
					throw new IllegalStateException("Picture " + n + " is not read as it was written");
				}
				if (out != null) {
					check.show(shown, width, height, n);
					BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
					for (int i = 0; i < shown.length; i++) {
						int p = shown[i];
						shown[i] = p & 0xFF00 | (p & 0xFF) << 16 | p >> 16 & 0xFF;
					}
					image.setRGB(0, 0, width, height, shown, 0, width);
					ImageIO.write(image, "png", new File(out, files[n].getName()));
				}
			}
		}

		// ----- The real picture -----

		private void read(File file) throws IOException {
			BufferedImage image = ImageIO.read(file);
			int[] rgb = image.getRGB(0, 0, width, height, null, 0, width);
			int wide = codec.wide * 8;
			int high = codec.high * 8;
			long red = 0;
			long green = 0;
			long blue = 0;
			for (int y = 0; y < high; y++) {
				for (int x = 0; x < wide; x++) {
					double u = 0.0;
					double v = 0.0;
					for (int i = 0; i < 4; i++) {
						int px = Math.min(width - 1, x * 2 + i % 2);
						int py = Math.min(height - 1, y * 2 + i / 2);
						int p = rgb[py * width + px];
						int r = p >> 16 & 0xFF;
						int g = p >> 8 & 0xFF;
						int b = p & 0xFF;
						double l = 0.299 * r + 0.587 * g + 0.114 * b;
						u += (b - l) / 1.772;
						v += (r - l) / 1.402;
						real.light[codec.at(x * 2 + i % 2, y * 2 + i / 2)] = (short) Math.round(l);
						if (x * 2 + i % 2 < width && y * 2 + i / 2 < height) {
							red += r;
							green += g;
							blue += b;
						}
					}
					real.blue[codec.atColour(x, y)] = ReelCodec.clip((int) Math.round(128.0 + u / 4.0));
					real.red[codec.atColour(x, y)] = ReelCodec.clip((int) Math.round(128.0 + v / 4.0));
				}
			}
			int points = width * height;
			mean = (int) (red / points) << 16 | (int) (green / points) << 8 | (int) (blue / points);
			small(real.light, smallReal);
		}

		private void small(short[] from, short[] to) {
			for (int y = 0; y < smallHigh; y++) {
				for (int x = 0; x < smallWide; x++) {
					int sum = 8;
					int at = codec.at(x * 4, y * 4);
					for (int i = 0; i < 16; i++) {
						sum += from[at + i % 4 + i / 4 * codec.stride];
					}
					to[y * smallWide + x] = (short) (sum >> 4);
				}
			}
		}

		/** How wrong the last picture is: the mean square over its points. */
		private double wrong() {
			long sum = 0;
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					int d = codec.last.light[codec.at(x, y)] - real.light[codec.at(x, y)];
					sum += d * d;
				}
			}
			return sum / (double) (width * height);
		}

		// ----- A picture -----

		private byte[] picture(boolean first, int rough) {
			small(codec.last.light, smallLast);
			codec.begin(first);
			Writer writer = new Writer(codec.guesses);
			for (int y = 0; y < codec.high; y++) {
				for (int x = 0; x < codec.wide; x++) {
					choose(x, y, first, rough);
					codec.code(writer, best, x, y, first);
					codec.rebuild(best, x, y, rough);
				}
			}
			codec.finish(rough);
			return writer.end((first ? 0x80 : 0) | rough);
		}

		/** Finds the best way to write a square down; afterwards it is {@link #best}. */
		private void choose(int x, int y, boolean first, int rough) {
			int fine = fine(x, y);
			double step = 0.625 * Math.pow(2.0, ReelCodec.rough(rough, fine) / 6.0);
			lambda = PRICE * step * step;
			double least = Double.MAX_VALUE;
			if (!first) {
				other.skip = true;
				other.fine = fine;
				least = Math.min(least, keep(least, x, y, false, rough));
				// Where it would come from without a word.
				int skipX = codec.guessX;
				int skipY = codec.guessY;
				search(x * 16, y * 16, 16, skipX, skipY, x, y);
				other.skip = false;
				other.intra = false;
				other.split = false;
				other.fine = fine;
				Arrays.fill(other.x, foundX);
				Arrays.fill(other.y, foundY);
				int wholeX = foundX;
				int wholeY = foundY;
				round(other, x, y, rough);
				least = Math.min(least, keep(least, x, y, false, rough));
				if (least > lambda * 24.0) {
					other.skip = false;
					other.intra = false;
					other.split = true;
					other.fine = fine;
					for (int i = 0; i < 4; i++) {
						search(x * 16 + i % 2 * 8, y * 16 + i / 2 * 8, 8, wholeX, wholeY, x, y);
						other.x[i] = foundX;
						other.y[i] = foundY;
					}
					round(other, x, y, rough);
					least = Math.min(least, keep(least, x, y, false, rough));
				}
			}
			if (first || least > lambda * 60.0) {
				other.skip = false;
				other.intra = true;
				other.split = false;
				other.fine = fine;
				goOn(other, x, y, rough);
				keep(least, x, y, first, rough);
			}
		}

		/** Compares what is in {@link #other} with the best so far and keeps the better one. */
		private double keep(double least, int x, int y, boolean first, int rough) {
			price.bits = 0.0F;
			codec.code(price, other, x, y, first);
			codec.rebuild(other, x, y, rough);
			double cost = lambda * price.bits + square(codec.now.light, real.light, codec.at(x * 16, y * 16), codec.stride, 16)
					+ square(codec.now.blue, real.blue, codec.atColour(x * 8, y * 8), codec.half, 8) + square(codec.now.red, real.red, codec.atColour(x * 8, y * 8), codec.half, 8);
			if (cost < least) {
				ReelCodec.Square swap = best;
				best = other;
				other = swap;
			}
			return cost;
		}

		private static double square(short[] a, short[] b, int at, int row, int size) {
			int sum = 0;
			for (int y = 0; y < size; y++) {
				for (int p = at + y * row, end = p + size; p < end; p++) {
					int d = a[p] - b[p];
					sum += d * d;
				}
			}
			return sum;
		}

		/** How finely a square is rounded: on an even wall every step can be seen, in a crowded place none. */
		private int fine(int x, int y) {
			double energy = uneven(real.light, codec.at(x * 16, y * 16), codec.stride, 16) + uneven(real.blue, codec.atColour(x * 8, y * 8), codec.half, 8)
					+ uneven(real.red, codec.atColour(x * 8, y * 8), codec.half, 8);
			double coarser = EVEN * (Math.log(Math.max(1.0, energy)) / Math.log(2.0) - 14.4);
			return Math.clamp(Math.round(coarser / 2.0) + ReelCodec.FINES / 2, 0, ReelCodec.FINES - 1);
		}

		private static double uneven(short[] plane, int at, int row, int size) {
			long sum = 0;
			long squares = 0;
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					int v = plane[at + y * row + x];
					sum += v;
					squares += v * v;
				}
			}
			return squares - (double) (sum * sum) / (size * size);
		}

		// ----- Where a piece comes from -----

		private int searchX;
		private int searchY;
		private int searchSize;
		private double leastFar;
		private int nearX;
		private int nearY;
		private double root;

		private double distance(int moveX, int moveY) {
			return root * (places(moveX - nearX) + places(moveY - nearY));
		}

		private static int places(int away) {
			return away == 0 ? 1 : 2 * (32 - Integer.numberOfLeadingZeros(Math.abs(away))) + 1;
		}

		/** Tries whole points: how different the piece at this place is. */
		private void tryWhole(int x, int y) {
			if (searchX + x < 2 - ReelCodec.EDGE || searchY + y < 2 - ReelCodec.EDGE || searchX + x > codec.wide * 16 + ReelCodec.EDGE - 3 - searchSize
					|| searchY + y > codec.high * 16 + ReelCodec.EDGE - 3 - searchSize) {
				return;
			}
			double cost = distance(x * 4, y * 4);
			int from = codec.at(searchX + x, searchY + y);
			int to = codec.at(searchX, searchY);
			short[] last = codec.last.light;
			short[] now = real.light;
			int sum = 0;
			for (int i = 0; i < searchSize; i++) {
				int p = from + i * codec.stride;
				int q = to + i * codec.stride;
				for (int k = 0; k < searchSize; k++) {
					sum += Math.abs(last[p + k] - now[q + k]);
				}
				if (cost + sum >= leastFar) {
					return;
				}
			}
			leastFar = cost + sum;
			foundX = x;
			foundY = y;
		}

		private void search(int x, int y, int size, int guessX, int guessY, int squareX, int squareY) {
			searchX = x;
			searchY = y;
			searchSize = size;
			nearX = guessX;
			nearY = guessY;
			root = Math.sqrt(lambda);
			leastFar = Double.MAX_VALUE;
			foundX = foundY = 0;
			tryWhole(0, 0);
			tryWhole(guessX + 2 >> 2, guessY + 2 >> 2);
			// Where the neighbours come from, and in the picture before those that follow.
			int part = codec.part(x / 8, y / 8);
			int row = codec.part(0, 1) - codec.part(0, 0);
			int reach = size / 8;
			for (int p : new int[] {part - 1, part - row, part - row + reach, part, part + reach, part + reach * row}) {
				if (p >= 0 && p < codec.moveX.length) {
					tryWhole(codec.moveX[p] + 2 >> 2, codec.moveY[p] + 2 >> 2);
				}
			}
			if (size == 16 && leastFar > 256.0 * 5.0) {
				far(x / 4, y / 4);
			}
			for (int step = size == 16 ? 8 : 2; step > 0; step /= 2) {
				boolean closer = true;
				for (int i = 0; i < 12 && closer; i++) {
					double before = leastFar;
					int cx = foundX;
					int cy = foundY;
					tryWhole(cx + step, cy);
					tryWhole(cx - step, cy);
					tryWhole(cx, cy + step);
					tryWhole(cx, cy - step);
					closer = leastFar < before;
				}
			}
			// Between the points it is the shape of the difference that counts.
			int bestX = foundX * 4;
			int bestY = foundY * 4;
			double least = shape(bestX, bestY);
			double guess = shape(guessX, guessY);
			if (guess < least) {
				least = guess;
				bestX = guessX;
				bestY = guessY;
			}
			for (int step = 2; step > 0; step--) {
				for (int round = 0; round < 2; round++) {
					int cx = bestX;
					int cy = bestY;
					for (int i = 0; i < 9; i++) {
						if (i != 4) {
							int tx = cx + (i % 3 - 1) * step;
							int ty = cy + (i / 3 - 1) * step;
							double cost = shape(tx, ty);
							if (cost < least) {
								least = cost;
								bestX = tx;
								bestY = ty;
							}
						}
					}
					if (cx == bestX && cy == bestY) {
						break;
					}
				}
			}
			foundX = bestX;
			foundY = bestY;
		}

		/** Looks for it far away, on small pictures. */
		private void far(int x, int y) {
			int least = Integer.MAX_VALUE;
			int bestX = 0;
			int bestY = 0;
			int left = Math.clamp(x - 2, 0, smallWide - 8);
			int top = Math.clamp(y - 2, 0, smallHigh - 8);
			for (int my = Math.max(-24, -top); my <= Math.min(24, smallHigh - 8 - top); my++) {
				for (int mx = Math.max(-28, -left); mx <= Math.min(28, smallWide - 8 - left); mx++) {
					int sum = (Math.abs(mx) + Math.abs(my)) / 2;
					for (int i = 0; i < 8 && sum < least; i++) {
						int p = (top + my + i) * smallWide + left + mx;
						int q = (top + i) * smallWide + left;
						for (int k = 0; k < 8; k++) {
							sum += Math.abs(smallLast[p + k] - smallReal[q + k]);
						}
					}
					if (sum < least) {
						least = sum;
						bestX = mx;
						bestY = my;
					}
				}
			}
			for (int i = 0; i < 9; i++) {
				tryWhole(bestX * 4 + (i % 3 - 1) * 2, bestY * 4 + (i / 3 - 1) * 2);
			}
		}

		private double shape(int moveX, int moveY) {
			codec.light(searchX, searchY, searchSize, moveX, moveY, tried, 0, searchSize);
			double sum = distance(moveX, moveY);
			for (int y = 0; y < searchSize; y += 8) {
				for (int x = 0; x < searchSize; x += 8) {
					sum += spread(y * searchSize + x, codec.at(searchX + x, searchY + y));
				}
			}
			return sum;
		}

		/** The difference of 8 × 8 points after a quick transform. */
		private int spread(int at, int to) {
			int[] s = spread;
			for (int y = 0; y < 8; y++) {
				int p = at + y * searchSize;
				int q = to + y * codec.stride;
				int i = y * 8;
				for (int x = 0; x < 8; x++) {
					s[i + x] = tried[p + x] - real.light[q + x];
				}
				spread(s, i, 1);
			}
			int sum = 0;
			for (int x = 0; x < 8; x++) {
				spread(s, x, 8);
			}
			for (int v : s) {
				sum += Math.abs(v);
			}
			return sum + 2 >> 2;
		}

		private static void spread(int[] s, int at, int step) {
			for (int far = 4; far > 0; far /= 2) {
				for (int i = 0; i < 8; i++) {
					if ((i & far) == 0) {
						int a = s[at + i * step];
						int b = s[at + (i + far) * step];
						s[at + i * step] = a + b;
						s[at + (i + far) * step] = a - b;
					}
				}
			}
		}

		// ----- What is wrong with it -----

		/** Writes down what is wrong with a square that is taken out of the last picture. */
		private void round(ReelCodec.Square s, int x, int y, int rough) {
			codec.fetch(s, x, y);
			int[] step = codec.steps(ReelCodec.rough(rough, s.fine));
			for (int i = 0; i < 4; i++) {
				int at = codec.at(x * 16 + i % 2 * 8, y * 16 + i / 2 * 8);
				s.full[i] = round(real.light, codec.now.light, at, codec.stride, step, 0, around(x, y, i), s.waves[i]) < 0.0;
			}
			int at = codec.atColour(x * 8, y * 8);
			s.full[4] = round(real.blue, codec.now.blue, at, codec.half, step, 2, 2, s.waves[4]) < 0.0;
			s.full[5] = round(real.red, codec.now.red, at, codec.half, step, 2, 2, s.waves[5]) < 0.0;
		}

		private int around(int x, int y, int i) {
			return codec.around(x * 2 + i % 2, y * 2 + i / 2);
		}

		/**
		 * Turns the difference of 8 × 8 points into waves and rounds them so that they are worth their bits.
		 *
		 * @return what is won against writing nothing; below 0 if it is worth it
		 */
		private double round(short[] real, short[] made, int at, int row, int[] step, int kind, int around, short[] to) {
			for (int y = 0; y < 8; y++) {
				int p = at + y * row;
				for (int k = 0; k < 8; k++) {
					double sum = 0.0;
					double[] c = cosine[k];
					for (int x = 0; x < 8; x++) {
						sum += (real[p + x] - made[p + x]) * c[x];
					}
					half[y * 8 + k] = sum;
				}
			}
			boolean any = false;
			for (int x = 0; x < 8; x++) {
				for (int k = 0; k < 8; k++) {
					double sum = 0.0;
					double[] c = cosine[k];
					for (int y = 0; y < 8; y++) {
						sum += half[y * 8 + x] * c[y];
					}
					int i = k * 8 + x;
					waves[i] = sum;
					double size = Math.abs(sum) * 16.0 / step[i];
					int whole = (int) (size + (kind % 2 == 1 ? 0.45 : 0.40));
					any |= whole > 0;
					to[i] = (short) (sum < 0.0 ? -whole : whole);
				}
			}
			if (!any) {
				return 0.0;
			}
			double cost = cost(kind, around, to);
			// One step less wherever that saves more than it spoils, from the shortest wave to the longest.
			for (int n = 63; n >= 0; n--) {
				int i = ReelCodec.ORDER[n];
				while (to[i] != 0) {
					short before = to[i];
					double size = Math.abs(waves[i]);
					double unit = step[i] / 16.0;
					double worse = square(size - (Math.abs(before) - 1) * unit) - square(size - Math.abs(before) * unit);
					to[i] -= (short) Integer.signum(before);
					double less = worse;
					double now = 0.0;
					if (empty(to)) {
						less -= cost;
					} else {
						now = cost(kind, around, to);
						less += now - cost;
					}
					if (less >= 0.0) {
						to[i] = before;
						break;
					}
					cost = now;
				}
			}
			if (empty(to)) {
				return 0.0;
			}
			double won = cost;
			for (int i = 0; i < 64; i++) {
				if (to[i] != 0) {
					double size = Math.abs(waves[i]);
					won += square(size - Math.abs(to[i]) * step[i] / 16.0) - size * size;
				}
			}
			return won;
		}

		private static double square(double x) {
			return x * x;
		}

		private static boolean empty(short[] waves) {
			for (short wave : waves) {
				if (wave != 0) {
					return false;
				}
			}
			return true;
		}

		private double cost(int kind, int around, short[] waves) {
			price.bits = 0.0F;
			codec.waves(price, kind, around, waves);
			return lambda * price.bits;
		}

		/** Writes a square down that goes on from its neighbours. */
		private void goOn(ReelCodec.Square s, int x, int y, int rough) {
			int[] step = codec.steps(ReelCodec.rough(rough, s.fine));
			short[] waves = new short[64];
			for (int i = 0; i < 4; i++) {
				int at = codec.at(x * 16 + i % 2 * 8, y * 16 + i / 2 * 8);
				double least = Double.MAX_VALUE;
				for (int way = 0; way < 4; way++) {
					ReelCodec.goOn(codec.now.light, at, codec.stride, way);
					double cost = square(codec.now.light, real.light, at, codec.stride, 8);
					double won = round(real.light, codec.now.light, at, codec.stride, step, 1, 6, waves);
					cost += Math.min(0.0, won);
					if (cost < least) {
						least = cost;
						s.way[i] = way;
						s.full[i] = won < 0.0;
						System.arraycopy(waves, 0, s.waves[i], 0, 64);
					}
				}
				ReelCodec.goOn(codec.now.light, at, codec.stride, s.way[i]);
				if (s.full[i]) {
					codec.add(s.waves[i], step, codec.now.light, at, codec.stride);
				}
			}
			int at = codec.atColour(x * 8, y * 8);
			double least = Double.MAX_VALUE;
			for (int way = 0; way < 4; way++) {
				double cost = 0.0;
				for (int i = 0; i < 2; i++) {
					short[] plane = i == 0 ? codec.now.blue : codec.now.red;
					short[] own = i == 0 ? real.blue : real.red;
					ReelCodec.goOn(plane, at, codec.half, way);
					cost += square(plane, own, at, codec.half, 8);
				}
				if (cost < least) {
					least = cost;
					s.wayColours = way;
				}
			}
			for (int i = 0; i < 2; i++) {
				short[] plane = i == 0 ? codec.now.blue : codec.now.red;
				ReelCodec.goOn(plane, at, codec.half, s.wayColours);
				s.full[4 + i] = round(i == 0 ? real.blue : real.red, plane, at, codec.half, step, 3, 6, s.waves[4 + i]) < 0.0;
			}
		}
	}
}
