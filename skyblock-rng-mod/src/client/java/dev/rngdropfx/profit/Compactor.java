package dev.rngdropfx.profit;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.rngdropfx.RngDropFxClient;

/**
 * Knows what a Personal Compactor makes of what, so one find never counts twice: once as 160 coal and once more as the
 * enchanted coal made of it. Compactors work inside the sacks, so their sack line says "+1 Enchanted Coal" and "-160
 * Coal". Whatever came in lately may have been made of other items; when those leave, they became it.
 *
 * <p>Several steps can happen within one line. Then the item in the middle does not show: 25,600 coal leave, one
 * enchanted block of coal comes.
 */
public final class Compactor {
	/** A sack line sums up at most 30 seconds, and may come a moment late. */
	static final long WINDOW_MS = 45_000L;
	private static final String FILE = "/assets/rngdropfx/compactor.txt";

	/** One {@code out} takes {@code per} of {@code in}. */
	private record Recipe(String out, String in, double per) {
	}

	/** So many items became {@code out}, which takes {@code per} of them each. */
	record Used(String out, double per, double amount) {
	}

	/** What something that came in must have used up, if a compactor made it. */
	private static final class Need {
		private final Recipe recipe;
		private final long at;
		private double left;

		private Need(Recipe recipe, double left, long at) {
			this.recipe = recipe;
			this.left = left;
			this.at = at;
		}
	}

	private static final Map<String, List<Recipe>> BY_IN = new HashMap<>();
	private static final Map<String, List<Recipe>> BY_OUT = new HashMap<>();

	static {
		try (InputStream in = Compactor.class.getResourceAsStream(FILE);
				BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
			for (String line = reader.readLine(); line != null; line = reader.readLine()) {
				String[] parts = line.trim().split(" ");
				if (parts.length != 4 || line.startsWith("#")) {
					continue;
				}
				Recipe recipe = new Recipe(parts[0], parts[2], Double.parseDouble(parts[3]) / Double.parseDouble(parts[1]));
				BY_OUT.computeIfAbsent(recipe.out(), k -> new ArrayList<>()).add(recipe);
				BY_IN.computeIfAbsent(recipe.in(), k -> new ArrayList<>()).add(recipe);
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("Could not read what compactors make", e);
		}
	}

	private final List<Need> needs = new ArrayList<>();

	/** How many steps an item is away from what is found: 0 coal, 1 enchanted coal, 2 the enchanted block. */
	static int tier(String key) {
		int tier = 0;
		for (Recipe recipe : BY_OUT.getOrDefault(key, List.of())) {
			tier = Math.max(tier, 1 + tier(recipe.in()));
		}
		return tier;
	}

	/** The items one of these is made of. */
	static List<String> madeOf(String key) {
		return BY_OUT.getOrDefault(key, List.of()).stream().map(Recipe::in).toList();
	}

	/** Of what and how many an item is made, e.g. 160 Enchanted Diamonds for the block; {@code null} if nothing makes it. */
	public static Map.Entry<String, Double> recipe(String key) {
		List<Recipe> recipes = BY_OUT.getOrDefault(key, List.of());
		return recipes.isEmpty() ? null : Map.entry(recipes.getFirst().in(), recipes.getFirst().per());
	}

	/** So many of an item came in. */
	void cameIn(String key, long count, long now) {
		needs.removeIf(need -> now - need.at > WINDOW_MS || need.left < 0.001);
		for (Recipe recipe : BY_OUT.getOrDefault(key, List.of())) {
			needs.add(new Need(recipe, count * recipe.per(), now));
		}
	}

	/** So many of an item left: those that became something that came in lately, and what. The highest tier has to be asked first. */
	List<Used> left(String key, long count, long now) {
		needs.removeIf(need -> now - need.at > WINDOW_MS || need.left < 0.001);
		return take(key, count);
	}

	private List<Used> take(String key, double count) {
		List<Used> used = new ArrayList<>();
		double open = count;
		for (Need need : needs) {
			if (open > 0.001 && need.recipe.in().equals(key) && need.left > 0.0) {
				double taken = Math.min(open, need.left);
				need.left -= taken;
				open -= taken;
				used.add(new Used(need.recipe.out(), need.recipe.per(), taken));
			}
		}
		for (Recipe recipe : BY_IN.getOrDefault(key, List.of())) {
			if (open <= 0.001) {
				break;
			}
			// It became this, which was made into something else before anyone saw it.
			for (Used further : take(recipe.out(), open / recipe.per())) {
				double taken = further.amount() * recipe.per();
				open -= taken;
				used.add(new Used(further.out(), further.per() * recipe.per(), taken));
			}
		}
		return used;
	}

	void clear() {
		needs.clear();
	}
}
