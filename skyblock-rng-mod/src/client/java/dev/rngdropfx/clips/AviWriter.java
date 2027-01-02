package dev.rngdropfx.clips;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Writes a clip as an AVI file: Motion JPEG pictures and, if there is a microphone track, 16-bit mono
 * PCM sound. Players such as VLC and the Windows film player open it, and the mod's own player reads it
 * with {@link AviReader}. The sizes in the headers are filled in when the file is closed.
 */
public final class AviWriter implements Closeable {
	private static final int AVIF_HASINDEX = 0x10;
	private static final int AVIF_ISINTERLEAVED = 0x100;
	private static final int AVIIF_KEYFRAME = 0x10;

	private final FileChannel channel;
	private final int width;
	private final int height;
	private final int fps;
	private final int sampleRate;
	private ByteBuffer index;
	private int indexEntries;
	private int frames;
	private long samples;
	private int largestChunk;
	private long moviStart;
	// Where the sizes are that are only known at the end.
	private long riffSizeAt;
	private long totalFramesAt;
	private long maxBytesAt;
	private long suggestedAt;
	private long videoLengthAt;
	private long videoSuggestedAt;
	private long audioLengthAt;
	private long moviSizeAt;

	/**
	 * @param sampleRate samples per second of the sound track, or 0 for a clip without sound
	 */
	public AviWriter(Path file, int width, int height, int fps, int sampleRate) throws IOException {
		this.channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
		this.width = width;
		this.height = height;
		this.fps = fps;
		this.sampleRate = sampleRate;
		this.index = ByteBuffer.allocate(16 * 4096).order(ByteOrder.LITTLE_ENDIAN);
		writeHeader();
	}

	private ByteBuffer buffer(int size) {
		return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
	}

	private static void fourcc(ByteBuffer buffer, String code) {
		for (int i = 0; i < 4; i++) {
			buffer.put((byte) code.charAt(i));
		}
	}

	private void writeHeader() throws IOException {
		boolean audio = sampleRate > 0;
		int videoStrl = 4 + (8 + 56) + (8 + 40);
		int audioStrl = 4 + (8 + 56) + (8 + 18);
		int hdrl = 4 + (8 + 56) + (8 + videoStrl) + (audio ? 8 + audioStrl : 0);
		ByteBuffer b = buffer(12 + 8 + hdrl + 12);
		fourcc(b, "RIFF");
		riffSizeAt = b.position();
		b.putInt(0);
		fourcc(b, "AVI ");

		fourcc(b, "LIST");
		b.putInt(hdrl);
		fourcc(b, "hdrl");
		fourcc(b, "avih");
		b.putInt(56);
		b.putInt(1_000_000 / fps);
		maxBytesAt = b.position();
		b.putInt(0);
		b.putInt(0);
		b.putInt(AVIF_HASINDEX | AVIF_ISINTERLEAVED);
		totalFramesAt = b.position();
		b.putInt(0);
		b.putInt(0);
		b.putInt(audio ? 2 : 1);
		suggestedAt = b.position();
		b.putInt(0);
		b.putInt(width);
		b.putInt(height);
		b.putInt(0).putInt(0).putInt(0).putInt(0);

		fourcc(b, "LIST");
		b.putInt(videoStrl);
		fourcc(b, "strl");
		fourcc(b, "strh");
		b.putInt(56);
		fourcc(b, "vids");
		fourcc(b, "MJPG");
		b.putInt(0);
		b.putShort((short) 0).putShort((short) 0);
		b.putInt(0);
		b.putInt(1);
		b.putInt(fps);
		b.putInt(0);
		videoLengthAt = b.position();
		b.putInt(0);
		videoSuggestedAt = b.position();
		b.putInt(0);
		b.putInt(-1);
		b.putInt(0);
		b.putShort((short) 0).putShort((short) 0).putShort((short) width).putShort((short) height);
		fourcc(b, "strf");
		b.putInt(40);
		b.putInt(40);
		b.putInt(width);
		b.putInt(height);
		b.putShort((short) 1);
		b.putShort((short) 24);
		fourcc(b, "MJPG");
		b.putInt(width * height * 3);
		b.putInt(0).putInt(0).putInt(0).putInt(0);

		if (audio) {
			fourcc(b, "LIST");
			b.putInt(audioStrl);
			fourcc(b, "strl");
			fourcc(b, "strh");
			b.putInt(56);
			fourcc(b, "auds");
			b.putInt(0);
			b.putInt(0);
			b.putShort((short) 0).putShort((short) 0);
			b.putInt(0);
			b.putInt(2);
			b.putInt(sampleRate * 2);
			b.putInt(0);
			audioLengthAt = b.position();
			b.putInt(0);
			b.putInt(sampleRate * 2);
			b.putInt(-1);
			b.putInt(2);
			b.putShort((short) 0).putShort((short) 0).putShort((short) 0).putShort((short) 0);
			fourcc(b, "strf");
			b.putInt(18);
			b.putShort((short) 1);
			b.putShort((short) 1);
			b.putInt(sampleRate);
			b.putInt(sampleRate * 2);
			b.putShort((short) 2);
			b.putShort((short) 16);
			b.putShort((short) 0);
		}

		fourcc(b, "LIST");
		moviSizeAt = b.position();
		b.putInt(0);
		moviStart = b.position();
		fourcc(b, "movi");
		b.flip();
		write(b);
	}

	private void write(ByteBuffer b) throws IOException {
		while (b.hasRemaining()) {
			channel.write(b);
		}
	}

	private void chunk(String id, ByteBuffer data, int flags) throws IOException {
		int size = data.remaining();
		long at = channel.position();
		ByteBuffer head = buffer(8);
		fourcc(head, id);
		head.putInt(size);
		head.flip();
		write(head);
		write(data);
		if ((size & 1) == 1) {
			write(ByteBuffer.wrap(new byte[1]));
		}
		largestChunk = Math.max(largestChunk, size);
		addIndex(id, flags, (int) (at - moviStart), size);
	}

	private void addIndex(String id, int flags, int offset, int size) {
		if (index.remaining() < 16) {
			ByteBuffer bigger = ByteBuffer.allocate(index.capacity() * 2).order(ByteOrder.LITTLE_ENDIAN);
			index.flip();
			bigger.put(index);
			index = bigger;
		}
		fourcc(index, id);
		index.putInt(flags);
		index.putInt(offset);
		index.putInt(size);
		indexEntries++;
	}

	/** Adds one picture of the film. */
	public void addFrame(byte[] jpeg) throws IOException {
		chunk("00dc", ByteBuffer.wrap(jpeg), AVIIF_KEYFRAME);
		frames++;
	}

	/** Adds sound; only for a file with a sound track. */
	public void addAudio(short[] pcm, int offset, int count) throws IOException {
		if (sampleRate <= 0 || count <= 0) {
			return;
		}
		ByteBuffer data = buffer(count * 2);
		for (int i = 0; i < count; i++) {
			data.putShort(pcm[offset + i]);
		}
		data.flip();
		chunk("01wb", data, AVIIF_KEYFRAME);
		samples += count;
	}

	public int frames() {
		return frames;
	}

	@Override
	public void close() throws IOException {
		try {
			long moviEnd = channel.position();
			ByteBuffer entries = index;
			entries.flip();
			ByteBuffer head = buffer(8);
			fourcc(head, "idx1");
			head.putInt(indexEntries * 16);
			head.flip();
			write(head);
			write(entries);
			long end = channel.position();
			patch(riffSizeAt, (int) (end - 8));
			patch(moviSizeAt, (int) (moviEnd - moviStart));
			patch(totalFramesAt, frames);
			patch(videoLengthAt, frames);
			patch(suggestedAt, largestChunk + 8);
			patch(videoSuggestedAt, largestChunk + 8);
			patch(maxBytesAt, (int) Math.min(Integer.MAX_VALUE, (long) largestChunk * fps + (long) sampleRate * 2));
			if (sampleRate > 0) {
				patch(audioLengthAt, (int) samples);
			}
		} finally {
			channel.close();
		}
	}

	private void patch(long at, int value) throws IOException {
		ByteBuffer b = buffer(4);
		b.putInt(value);
		b.flip();
		channel.write(b, at);
	}
}
