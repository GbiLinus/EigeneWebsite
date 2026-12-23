package dev.rngdropfx.tools;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import dev.rngdropfx.RngDropFxClient;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Checklists: lists of steps for a run or anything else, e.g. the five crystals of a Nucleus run, each step
 * ticked off by hand. Made from a template or empty, and stored as
 * {@code config/rngdropfx-checklists.json}.
 */
public final class Checklists {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String FILE_NAME = "rngdropfx-checklists.json";
	public static final int MAX_LISTS = 30;
	public static final int MAX_STEPS = 40;

	/** One step of a list. */
	public static final class Step {
		public String text;
		public boolean done;

		Step(String text) {
			this.text = text;
		}
	}

	/** One list. */
	public static final class Checklist {
		public String id;
		public String title;
		/** The template it was made from, for its icon: nucleus or empty; in older lists also drill, weapon or armor. */
		public String template;
		public boolean collapsed;
		public List<Step> steps = new ArrayList<>();

		public int doneCount() {
			int count = 0;
			for (Step step : steps) {
				if (step.done) {
					count++;
				}
			}
			return count;
		}
	}

	/**
	 * The templates, with how many steps each has; the step texts come from the language file. Lists for a drill, a
	 * weapon or armour made before the item planner took over are kept.
	 */
	public enum Template {
		NUCLEUS(6), EMPTY(0);

		private final int steps;

		Template(int steps) {
			this.steps = steps;
		}

		public String id() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		public int steps() {
			return steps;
		}
	}

	private static final class Data {
		List<Checklist> lists = new ArrayList<>();
	}

	private static Data data = new Data();
	private static boolean loaded;
	private static int version;
	/** Where the lists are stored; tests point it elsewhere. */
	static Path file = null;

	private Checklists() {
	}

	private static Path path() {
		return file != null ? file : FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	private static void ensureLoaded() {
		if (loaded) {
			return;
		}
		loaded = true;
		Path path = path();
		if (!Files.exists(path)) {
			return;
		}
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			Data read = GSON.fromJson(reader, Data.class);
			data = read == null || read.lists == null ? new Data() : read;
		} catch (IOException | JsonParseException e) {
			RngDropFxClient.LOGGER.error("Could not read {}, the checklists start empty", path, e);
			data = new Data();
		}
		data.lists.removeIf(list -> list == null || list.id == null);
		for (Checklist list : data.lists) {
			if (list.steps == null) {
				list.steps = new ArrayList<>();
			}
			list.steps.removeIf(step -> step == null || step.text == null);
		}
	}

	private static void save() {
		version++;
		Path path = path();
		try {
			Files.createDirectories(path.getParent());
			Path temp = path.resolveSibling(path.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
				GSON.toJson(data, writer);
			}
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			RngDropFxClient.LOGGER.error("Could not save {}", path, e);
		}
	}

	/** Goes up with every change. */
	public static synchronized int version() {
		ensureLoaded();
		return version;
	}

	public static synchronized List<Checklist> all() {
		ensureLoaded();
		return new ArrayList<>(data.lists);
	}

	/**
	 * Makes a list from a template.
	 *
	 * @param text turns a language key into text, e.g. "rngdropfx.checklist.drill.1"
	 * @return the new list, or null if there are too many
	 */
	public static synchronized Checklist create(Template template, Function<String, String> text) {
		ensureLoaded();
		if (data.lists.size() >= MAX_LISTS) {
			return null;
		}
		Checklist list = new Checklist();
		list.id = UUID.randomUUID().toString();
		list.template = template.id();
		list.title = text.apply("rngdropfx.checklist.template." + template.id());
		for (int i = 1; i <= template.steps(); i++) {
			list.steps.add(new Step(text.apply("rngdropfx.checklist." + template.id() + "." + i)));
		}
		data.lists.add(0, list);
		save();
		return list;
	}

	private static Checklist find(String id) {
		for (Checklist list : data.lists) {
			if (list.id.equals(id)) {
				return list;
			}
		}
		return null;
	}

	public static synchronized void toggle(String id, int step) {
		ensureLoaded();
		Checklist list = find(id);
		if (list != null && step >= 0 && step < list.steps.size()) {
			list.steps.get(step).done = !list.steps.get(step).done;
			save();
		}
	}

	/** Adds a step at the end; blank text and full lists are ignored. */
	public static synchronized boolean addStep(String id, String text) {
		ensureLoaded();
		Checklist list = find(id);
		String trimmed = text == null ? "" : text.trim();
		if (list == null || trimmed.isEmpty() || list.steps.size() >= MAX_STEPS) {
			return false;
		}
		list.steps.add(new Step(trimmed.length() > 80 ? trimmed.substring(0, 80) : trimmed));
		save();
		return true;
	}

	public static synchronized void removeStep(String id, int step) {
		ensureLoaded();
		Checklist list = find(id);
		if (list != null && step >= 0 && step < list.steps.size()) {
			list.steps.remove(step);
			save();
		}
	}

	public static synchronized void rename(String id, String title) {
		ensureLoaded();
		Checklist list = find(id);
		String trimmed = title == null ? "" : title.trim();
		if (list != null && !trimmed.isEmpty()) {
			list.title = trimmed.length() > 40 ? trimmed.substring(0, 40) : trimmed;
			save();
		}
	}

	public static synchronized void setCollapsed(String id, boolean collapsed) {
		ensureLoaded();
		Checklist list = find(id);
		if (list != null) {
			list.collapsed = collapsed;
			save();
		}
	}

	/** Unticks every step, to start the list again (e.g. for the next Nucleus run). */
	public static synchronized void reset(String id) {
		ensureLoaded();
		Checklist list = find(id);
		if (list != null) {
			for (Step step : list.steps) {
				step.done = false;
			}
			save();
		}
	}

	public static synchronized void delete(String id) {
		ensureLoaded();
		if (data.lists.removeIf(list -> list.id.equals(id))) {
			save();
		}
	}

	/** For tests: forget what is loaded and read from this file. */
	static synchronized void useFile(Path path) {
		file = path;
		loaded = false;
		data = new Data();
	}
}
