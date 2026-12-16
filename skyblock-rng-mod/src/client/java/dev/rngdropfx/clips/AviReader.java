package dev.rngdropfx.clips;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the clips that {@link AviWriter} writes: the size and frame rate, each picture on demand and
 * the whole sound track. Other AVI files with Motion JPEG and PCM sound work too.
 */
public final class AviReader implements Closeable {
	private final FileChannel channel;
	private final List<long[]> video = new ArrayList<>();
	private final List<long[]> audio = new ArrayList<>();
	private int width;
	private int height;
	private int fps = 30;
	private int sampleRate;
	private int bitsPerSample;
	private int channels;

	private AviReader(FileChannel channel) {
		this.channel = channel;
	}

	public static AviReader open(Path file) throws IOException {
		FileChannel channel = FileChannel.open(file, StandardOpenOption.READ);
		AviReader reader = new AviReader(channel);
		try {
			reader.parse();
		} catch (IOException | RuntimeException e) {
			channel.close();
			throw e instanceof IOException io ? io : new IOException("Not a readable AVI file", e);
		}
		return reader;
	}

	private ByteBuffer read(long at, int size) throws IOException {
		ByteBuffer b = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
		while (b.hasRemaining()) {
			if (channel.read(b, at + b.position()) < 0) {
				throw new IOException("AVI file ends early");
			}
		}
		b.flip();
		return b;
	}

	private static String fourcc(ByteBuffer b) {
		char[] chars = new char[4];
		for (int i = 0; i < 4; i++) {
			chars[i] = (char) (b.get() & 0xFF);
		}
		return new String(chars);
	}

	private void parse() throws IOException {
		ByteBuffer riff = read(0, 12);
		if (!fourcc(riff).equals("RIFF")) {
			throw new IOException("Not a RIFF file");
		}
		riff.getInt();
		if (!fourcc(riff).equals("AVI ")) {
			throw new IOException("Not an AVI file");
		}
		walk(12, channel.size(), null);
		if (width <= 0 || height <= 0 || video.isEmpty()) {
			throw new IOException("AVI file without pictures");
		}
	}

	/** Goes through the chunks between two positions; {@code streamType} is the type of the stream whose header was read last. */
	private String walk(long from, long to, String streamType) throws IOException {
		long at = from;
		while (at + 8 <= to) {
			ByteBuffer head = read(at, 8);
			String id = fourcc(head);
			long size = head.getInt() & 0xFFFFFFFFL;
			long data = at + 8;
			if (id.equals("LIST")) {
				String type = fourcc(read(data, 4));
				streamType = walk(data + 4, Math.min(to, data + size), type.equals("strl") ? null : streamType);
			} else if (id.equals("avih")) {
				ByteBuffer b = read(data, 40);
				int micros = b.getInt();
				if (micros > 0) {
					fps = Math.max(1, Math.round(1_000_000.0F / micros));
				}
				b.position(32);
				width = b.getInt();
				height = b.getInt();
			} else if (id.equals("strh")) {
				ByteBuffer b = read(data, 32);
				streamType = fourcc(b);
				if (streamType.equals("vids")) {
					b.position(20);
					int scale = b.getInt();
					int rate = b.getInt();
					if (scale > 0 && rate > 0) {
						fps = Math.max(1, Math.round((float) rate / scale));
					}
				}
			} else if (id.equals("strf") && "auds".equals(streamType)) {
				ByteBuffer b = read(data, 16);
				int format = b.getShort() & 0xFFFF;
				channels = b.getShort() & 0xFFFF;
				sampleRate = b.getInt();
				b.getInt();
				b.getShort();
				bitsPerSample = b.getShort() & 0xFFFF;
				if (format != 1 || bitsPerSample != 16 || channels < 1) {
					sampleRate = 0;
				}
			} else if (id.length() == 4 && Character.isDigit(id.charAt(0)) && Character.isDigit(id.charAt(1))) {
				String kind = id.substring(2);
				if (kind.equals("dc") || kind.equals("db")) {
					if (size > 0) {
						video.add(new long[] {data, size});
					} else if (!video.isEmpty()) {
						// An empty chunk repeats the picture before it.
						video.add(video.get(video.size() - 1));
					}
				} else if (kind.equals("wb") && size > 0) {
					audio.add(new long[] {data, size});
				}
			} else if (id.equals("idx1")) {
				// The pictures were found by walking the file; the index is not needed.
			}
			at = data + size + (size & 1);
		}
		return streamType;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	public int fps() {
		return fps;
	}

	public int frameCount() {
		return video.size();
	}

	public float seconds() {
		return video.size() / (float) fps;
	}

	/** Samples per second of the sound track, or 0 if there is none. */
	public int sampleRate() {
		return audio.isEmpty() ? 0 : sampleRate;
	}

	/** The picture of one frame, as a JPEG file. */
	public synchronized byte[] frame(int index) throws IOException {
		long[] chunk = video.get(Math.max(0, Math.min(video.size() - 1, index)));
		ByteBuffer b = read(chunk[0], (int) chunk[1]);
		byte[] bytes = new byte[b.remaining()];
		b.get(bytes);
		return bytes;
	}

	/** The whole sound track as mono samples (the first channel of a stereo track); empty if there is none. */
	public synchronized short[] audio() throws IOException {
		if (sampleRate() == 0) {
			return new short[0];
		}
		long bytes = 0L;
		for (long[] chunk : audio) {
			bytes += chunk[1];
		}
		int frameBytes = 2 * channels;
		short[] samples = new short[(int) (bytes / frameBytes)];
		int count = 0;
		for (long[] chunk : audio) {
			ByteBuffer b = read(chunk[0], (int) chunk[1]);
			while (b.remaining() >= frameBytes && count < samples.length) {
				samples[count++] = b.getShort();
				b.position(b.position() + frameBytes - 2);
			}
		}
		return samples;
	}

	@Override
	public void close() throws IOException {
		channel.close();
	}
}
