package dev.rngdropfx.config;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** Text made short enough to send in a message: compressed and written in URL-safe Base64. */
public final class Packed {
	private Packed() {
	}

	public static String pack(String text) {
		Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
		deflater.setInput(text.getBytes(StandardCharsets.UTF_8));
		deflater.finish();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[4096];
		while (!deflater.finished()) {
			out.write(buffer, 0, deflater.deflate(buffer));
		}
		deflater.end();
		return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
	}

	/** The text again; null if it is broken or unpacks to more than {@code most} bytes. */
	public static String unpack(String packed, int most) {
		Inflater inflater = new Inflater();
		try {
			inflater.setInput(Base64.getUrlDecoder().decode(packed));
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[4096];
			while (!inflater.finished()) {
				int read = inflater.inflate(buffer);
				if (read == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
					return null;
				}
				out.write(buffer, 0, read);
				if (out.size() > most) {
					return null;
				}
			}
			return out.toString(StandardCharsets.UTF_8);
		} catch (IllegalArgumentException | DataFormatException e) {
			return null;
		} finally {
			inflater.end();
		}
	}
}
