package dev.rngdropfx.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.google.gson.JsonParseException;

import dev.rngdropfx.RngDropFxClient;

/**
 * Reads the mod's own files without ever losing what is in them. After a power cut or a slip while editing by hand a
 * file can be broken: then it is kept as {@code <name>.broken}, and the copy of the last start, {@code <name>.bak},
 * takes its place. Without this the mod would start empty and its next save would overwrite the only copy.
 */
public final class KeptFile {
	/** Turns the text of a file into what it holds; null if there is nothing in it. */
	@FunctionalInterface
	public interface Parser<T> {
		T parse(Reader reader) throws IOException;
	}

	/**
	 * What came out of a file.
	 *
	 * @param value   what it holds, or null if there is no file or nothing of it can be read
	 * @param problem why the file itself could not be read, or null if it was fine (or is not there)
	 */
	public record Result<T>(T value, String problem) {
		public boolean broken() {
			return problem != null;
		}
	}

	private KeptFile() {
	}

	private static Path beside(Path path, String ending) {
		return path.resolveSibling(path.getFileName() + ending);
	}

	/** Reads a file; a good one is copied to {@code .bak}, a broken one to {@code .broken} and read from {@code .bak}. */
	public static <T> Result<T> read(Path path, Parser<T> parser) {
		if (!Files.isRegularFile(path)) {
			return new Result<>(null, null);
		}
		String problem;
		try {
			T value = parse(path, parser);
			if (value != null) {
				copy(path, beside(path, ".bak"));
				return new Result<>(value, null);
			}
			problem = "the file is empty";
		} catch (IOException | JsonParseException | IllegalStateException e) {
			problem = String.valueOf(e.getMessage());
		}
		copy(path, beside(path, ".broken"));
		T before = null;
		Path backup = beside(path, ".bak");
		if (Files.isRegularFile(backup)) {
			try {
				before = parse(backup, parser);
			} catch (IOException | JsonParseException | IllegalStateException e) {
				RngDropFxClient.LOGGER.warn("Could not read {} either", backup, e);
			}
		}
		RngDropFxClient.LOGGER.error("Could not read {} ({}). It is kept as {}.broken; {}", path, problem, path.getFileName(),
				before == null ? "starting empty" : "the copy of the last start is used");
		return new Result<>(before, problem);
	}

	private static <T> T parse(Path path, Parser<T> parser) throws IOException {
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			return parser.parse(reader);
		}
	}

	private static void copy(Path from, Path to) {
		try {
			// First next to it: a copy that breaks off must not replace a whole one.
			Path temp = beside(to, ".tmp");
			Files.copy(from, temp, StandardCopyOption.REPLACE_EXISTING);
			Files.move(temp, to, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not copy {} to {}", from, to, e);
		}
	}
}
