package dev.rngdropfx.clips;

import java.util.ArrayList;
import java.util.List;

/**
 * The last seconds of the screen, as compressed pictures in the order they were on screen. Pictures
 * come from several encoder threads and may arrive out of order; they are sorted in. When the pictures
 * take more memory than allowed, those with the closest neighbours go first: the seconds before a drop
 * stay complete, only with fewer pictures.
 */
public final class FrameRing {
	private final List<EncodedFrame> frames = new ArrayList<>();
	private long maxBytes;
	private long bytes;
	private long protectFrom = Long.MAX_VALUE;

	public FrameRing(long maxBytes) {
		this.maxBytes = maxBytes;
	}

	public synchronized void add(EncodedFrame frame) {
		int index = frames.size();
		while (index > 0 && frames.get(index - 1).nanos() > frame.nanos()) {
			index--;
		}
		frames.add(index, frame);
		bytes += frame.jpeg().length;
		while (bytes > maxBytes && frames.size() > 2) {
			thin();
		}
	}

	/** Takes out the picture that is missed least: the one whose neighbours are closest to each other. */
	private void thin() {
		int least = 1;
		long gap = Long.MAX_VALUE;
		for (int i = 1; i < frames.size() - 1; i++) {
			long between = frames.get(i + 1).nanos() - frames.get(i - 1).nanos();
			if (between < gap) {
				gap = between;
				least = i;
			}
		}
		bytes -= frames.remove(least).jpeg().length;
	}

	/** Java's memory is running out: from now on half as much is kept. */
	public synchronized void useLess() {
		maxBytes = Math.max(8L * 1024 * 1024, maxBytes / 2);
		while (bytes > maxBytes && frames.size() > 2) {
			thin();
		}
	}

	/** Forgets pictures older than this moment, except protected ones and the newest: while the window is minimised nothing newer comes. */
	public synchronized void trimBefore(long nanos) {
		long limit = Math.min(nanos, protectFrom);
		int count = 0;
		while (count < frames.size() - 1 && frames.get(count).nanos() < limit) {
			bytes -= frames.get(count).jpeg().length;
			count++;
		}
		if (count > 0) {
			frames.subList(0, count).clear();
		}
	}

	/** Pictures from this moment on are kept until {@link #unprotect()}, even when memory runs short. */
	public synchronized void protectFrom(long nanos) {
		protectFrom = nanos;
	}

	public synchronized void unprotect() {
		protectFrom = Long.MAX_VALUE;
	}

	/**
	 * The pictures between two moments, plus the last one before {@code from}, so a clip has a picture
	 * from its very start.
	 */
	public synchronized List<EncodedFrame> between(long from, long to) {
		List<EncodedFrame> result = new ArrayList<>();
		EncodedFrame before = null;
		for (EncodedFrame frame : frames) {
			if (frame.nanos() < from) {
				before = frame;
			} else if (frame.nanos() <= to) {
				result.add(frame);
			}
		}
		if (before != null) {
			result.add(0, before);
		}
		return result;
	}

	public synchronized void clear() {
		frames.clear();
		bytes = 0L;
		protectFrom = Long.MAX_VALUE;
	}

	public synchronized int size() {
		return frames.size();
	}

	public synchronized long bytes() {
		return bytes;
	}

	/** Seconds between the oldest and the newest picture. */
	public synchronized float seconds() {
		if (frames.size() < 2) {
			return 0.0F;
		}
		return (frames.get(frames.size() - 1).nanos() - frames.get(0).nanos()) / 1.0E9F;
	}
}
