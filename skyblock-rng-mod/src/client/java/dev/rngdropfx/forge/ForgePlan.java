package dev.rngdropfx.forge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import dev.rngdropfx.forge.ForgeRecipes.Group;
import dev.rngdropfx.forge.ForgeRecipes.Need;
import dev.rngdropfx.forge.ForgeRecipes.Recipe;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.profit.Compactor;

/**
 * Everything one item of the Forge needs, down to what is not forged: the DR-X655 out of a DR-X555 takes 10 Mithril Plates
 * and 5 Refined Diamonds, the plates' Golden Plates take 10 more, and the 15 of them are 30 Enchanted Diamond Blocks.
 * What the player already has is taken off where it is needed, with everything that would have gone into it.
 */
public final class ForgePlan {
	/** What an upgrade can start from when the player has none of its older versions. */
	public static final String SCRATCH = "-";
	public static final int MAX_COUNT = 64;

	/**
	 * One item of the plan.
	 *
	 * @param recipe how it is forged, or null for a base resource
	 * @param needed how many the plan takes
	 * @param have   how many of those the player has
	 */
	public record Piece(String id, String name, Recipe recipe, long needed, long have) {
		public long missing() {
			return needed - have;
		}

		public boolean done() {
			return missing() <= 0L;
		}
	}

	/**
	 * @param start    the older version the upgrade begins with, or null
	 * @param direct   what goes into the item itself
	 * @param forge    what has to be forged on the way, in the order it can be forged
	 * @param base     what is not forged: to mine, craft or buy
	 * @param work     the time of everything still to forge, one after the other
	 * @param chain    the time of the longest row of steps that wait for each other
	 * @param progress how much of the base resources is no longer missing, from 0 to 1; each counts the same
	 */
	public record Result(Recipe recipe, int count, String start, List<Piece> direct, List<Piece> forge, List<Piece> base, long work, long chain,
			float progress) {
		/** The least time with so many slots of the Forge: neither shorter than the longest row nor than the work shared out. */
		public long time(int slots) {
			return Math.max(chain, work / Math.max(1, slots));
		}
	}

	private static Map<String, Recipe> byId;

	private ForgePlan() {
	}

	/** The recipe that makes an item, or null. */
	public static synchronized Recipe recipe(String id) {
		if (byId == null) {
			Map<String, Recipe> recipes = new HashMap<>();
			for (Recipe recipe : ForgeRecipes.all()) {
				recipes.put(recipe.id(), recipe);
			}
			byId = recipes;
		}
		return byId.get(id);
	}

	/** The item a recipe upgrades (the DR-X555 for the DR-X655), or null if it makes something new. */
	public static Recipe older(Recipe recipe) {
		if (recipe.group() != Group.TOOLS && recipe.group() != Group.GEAR && recipe.group() != Group.DRILL_PARTS && recipe.group() != Group.OTHER) {
			return null;
		}
		for (Need need : recipe.needs()) {
			Recipe made = need.count() == 1 ? recipe(need.id()) : null;
			if (made != null && made.group() == recipe.group()) {
				return made;
			}
		}
		return null;
	}

	/** Every older version of an item, the last one first. */
	public static List<Recipe> starts(Recipe recipe) {
		List<Recipe> starts = new ArrayList<>();
		for (Recipe older = older(recipe); older != null; older = older(older)) {
			starts.add(older);
		}
		return starts;
	}

	/** The version an upgrade begins with: the one picked if it is one, none for {@link #SCRATCH}, else the last. */
	public static Recipe start(Recipe recipe, String picked) {
		if (SCRATCH.equals(picked)) {
			return null;
		}
		List<Recipe> starts = starts(recipe);
		for (Recipe start : starts) {
			if (start.id().equals(picked)) {
				return start;
			}
		}
		return starts.isEmpty() ? null : starts.getFirst();
	}

	/**
	 * @param picked   the older version the player has, {@link #SCRATCH} for none, or null for the last one
	 * @param stock    how many of each item the player has
	 */
	public static Result of(Recipe recipe, int count, String picked, Map<String, Long> stock, ForgeProfit.Settings settings) {
		Recipe start = start(recipe, picked);
		// Every item stands behind all that need it, so what is needed is complete when its turn comes.
		List<String> order = new ArrayList<>();
		Map<String, String> names = new HashMap<>();
		visit(recipe, start, new HashSet<>(), order, names);
		Map<String, Long> needed = new HashMap<>();
		needed.put(recipe.id(), (long) count);
		Map<String, Piece> pieces = new HashMap<>();
		List<Piece> forge = new ArrayList<>();
		List<Piece> base = new ArrayList<>();
		long work = 0L;
		for (String id : order.reversed()) {
			boolean goal = id.equals(recipe.id());
			long need = needed.getOrDefault(id, 0L);
			boolean given = start != null && id.equals(start.id());
			long have = goal ? 0L : given ? need : Math.min(need, Math.max(0L, stock.getOrDefault(id, 0L)));
			Recipe made = given ? null : recipe(id);
			Piece piece = new Piece(id, goal ? recipe.name() : names.get(id), made, need, have);
			pieces.put(id, piece);
			if (made != null) {
				work += piece.missing() * ForgeProfit.millis(made, settings);
				for (Need part : made.needs()) {
					needed.merge(part.id(), piece.missing() * part.count(), Long::sum);
				}
			}
			if (need > 0L && !goal && !given) {
				(made != null ? forge : base).add(piece);
			}
		}
		List<Piece> direct = new ArrayList<>();
		for (Need need : recipe.needs()) {
			Piece piece = pieces.get(need.id());
			long total = (long) need.count() * count;
			direct.add(new Piece(need.id(), need.name(), piece.recipe(), total, Math.min(total, piece.have())));
		}
		double sum = 0.0;
		int counted = 0;
		if (!stock.isEmpty()) {
			for (Piece piece : of(recipe, count, picked, Map.of(), settings).base()) {
				if (!piece.id().equals(ForgeRecipes.COINS)) {
					sum += 1.0 - (double) pieces.get(piece.id()).missing() / piece.needed();
					counted++;
				}
			}
		}
		return new Result(recipe, count, start == null ? null : start.id(), List.copyOf(direct), List.copyOf(forge.reversed()), List.copyOf(base), work,
				chain(recipe, pieces, new HashMap<>(), settings), counted == 0 ? 0.0F : (float) (sum / counted));
	}

	/** Puts an item behind everything it is made of. */
	private static void visit(Recipe recipe, Recipe start, Set<String> seen, List<String> order, Map<String, String> names) {
		seen.add(recipe.id());
		for (Need need : recipe.needs()) {
			names.putIfAbsent(need.id(), need.name());
			if (seen.contains(need.id())) {
				continue;
			}
			Recipe made = start != null && need.id().equals(start.id()) ? null : recipe(need.id());
			if (made != null) {
				visit(made, start, seen, order, names);
			} else {
				seen.add(need.id());
				order.add(need.id());
			}
		}
		order.add(recipe.id());
	}

	/** How long the longest row of steps takes that must wait for each other. */
	private static long chain(Recipe recipe, Map<String, Piece> pieces, Map<String, Long> known, ForgeProfit.Settings settings) {
		Long before = known.get(recipe.id());
		if (before != null) {
			return before;
		}
		long longest = 0L;
		for (Need need : recipe.needs()) {
			Piece piece = pieces.get(need.id());
			if (piece.recipe() != null && !piece.done()) {
				longest = Math.max(longest, chain(piece.recipe(), pieces, known, settings));
			}
		}
		long all = longest + ForgeProfit.millis(recipe, settings);
		known.put(recipe.id(), all);
		return all;
	}

	/** What a base resource is crafted from, step by step: 30 blocks, 4,800 Enchanted Diamonds, 768,000 Diamonds. */
	public static List<Need> raw(String id, long count) {
		List<Need> steps = new ArrayList<>();
		String at = id;
		double amount = count;
		while (steps.size() < 4) {
			// Flawless gemstones are the one step no compactor does.
			Map.Entry<String, Double> made = at.startsWith("FLAWLESS_") && at.endsWith("_GEM") ? Map.entry("FINE_" + at.substring(9), 80.0) : Compactor.recipe(at);
			if (made == null) {
				break;
			}
			at = made.getKey();
			amount *= made.getValue();
			steps.add(new Need(at, name(at), (int) Math.min(Integer.MAX_VALUE, Math.round(amount))));
		}
		return steps;
	}

	/** An item's name; as long as the item list is not there, made out of its ID. */
	static String name(String id) {
		SkyblockItem item = SkyblockItemIndex.byId(id);
		if (item != null) {
			return ForgeRecipes.plain(item.name());
		}
		if (id.equals("INK_SACK:4")) {
			return "Lapis Lazuli";
		}
		StringBuilder name = new StringBuilder();
		for (String word : id.replaceAll("_GEM$", "_GEMSTONE").toLowerCase(Locale.ROOT).split("_")) {
			if (!word.isEmpty()) {
				name.append(name.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
			}
		}
		return name.toString();
	}
}
