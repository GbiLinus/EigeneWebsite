package dev.rngdropfx.clips;

/**
 * One captured picture of the screen, already compressed.
 *
 * @param nanos  when it was on screen, in {@link System#nanoTime()} terms
 * @param jpeg   the picture as a JPEG file
 * @param width  its width in pixels
 * @param height its height in pixels
 */
public record EncodedFrame(long nanos, byte[] jpeg, int width, int height) {
}
