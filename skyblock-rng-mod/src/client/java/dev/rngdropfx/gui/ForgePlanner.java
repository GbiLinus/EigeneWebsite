package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.forge.ForgePlan;
import dev.rngdropfx.forge.ForgePlans;
import dev.rngdropfx.forge.ForgeProfit;
import dev.rngdropfx.forge.ForgeRecipes;
import dev.rngdropfx.forge.ForgeReminder;
import dev.rngdropfx.forge.ForgeState;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The forge planner: pick something the Forge makes and see what goes into it, what has to be forged on the way and which
 * base resources all of that takes. Items in the inventory count by themselves, others are ticked or typed in; a click on
 * a price looks the item up on the market.
 */
final class ForgePlanner extends Rows.Row {
	private static final int PAD = Rows.PAD_X;
	private static final int GOLD = 0xF5C542;
	private static final int TILE = 24;
	private static final int SUGGESTIONS = 7;

	/** Something that can be clicked; the action gets the mouse button. */
	private record Hit(int x, int y, int w, int h, IntConsumer action) {
		boolean contains(double mouseX, double mouseY) {
			return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
		}
	}

	private final TextInput search = new TextInput(40, codePoint -> codePoint >= 32 && codePoint != 127, text -> {
	});
	/** How many of the open item the player has outside the inventory. */
	private final TextInput amount = new TextInput(9, codePoint -> codePoint >= '0' && codePoint <= '9', this::typed);
	private final List<Hit> hits = new ArrayList<>();
	private final Map<String, Float> hovers = new HashMap<>();
	/** The list and item whose amount is typed in ("base:STARFALL"), or null. */
	private String open;
	private int searchLeft;
	private int amountLeft;

	// The pass under way: null graphics while only the height is worked out.
	private GuiGraphicsExtractor graphics;
	private RngMenuScreen ui;
	private Font font;
	private int mouseX;
	private int mouseY;
	private boolean over;

	ForgePlanner(String title) {
		super(title, "");
		search.onSubmit = () -> {
			List<ForgeRecipes.Recipe> found = found();
			if (!found.isEmpty()) {
				pick(found.getFirst());
			}
		};
	}

	private static String tr(String key, Object... args) {
		return ForgePanel.tr("rngdropfx.forge_plan." + key, args);
	}

	@Override
	String searchText() {
		return super.searchText() + " " + tr("search_words");
	}

	@Override
	TextInput input() {
		return search;
	}

	@Override
	boolean highlights() {
		return false;
	}

	private void typed(String text) {
		if (open != null) {
			ForgePlans.store(open.substring(open.indexOf(':') + 1), text.isEmpty() ? 0L : Long.parseLong(text));
			ui.changed();
		}
	}

	/** The recipes with every word of the search in their name. */
	private List<ForgeRecipes.Recipe> found() {
		String[] words = search.value().trim().toLowerCase(Locale.ROOT).split("\\s+");
		List<ForgeRecipes.Recipe> found = new ArrayList<>();
		if (words[0].isEmpty()) {
			return found;
		}
		for (ForgeRecipes.Recipe recipe : ForgeRecipes.all()) {
			String name = recipe.name().toLowerCase(Locale.ROOT);
			boolean all = true;
			for (String word : words) {
				all &= name.contains(word);
			}
			if (all && found.size() < SUGGESTIONS) {
				found.add(recipe);
			}
		}
		return found;
	}

	/** For the automated client test and the button of the Forge's list. */
	void pick(ForgeRecipes.Recipe recipe) {
		ForgePlans.open(recipe);
		search.setValue("");
		open = null;
		if (ui != null) {
			ui.changed();
		}
	}

	/** For the automated client test: a point on a row that lies whole in the page's window, or null. */
	int[] rowPoint() {
		for (Hit hit : hits) {
			if (hit.w() > w / 2 && hit.h() >= TILE && ui.visible(hit.y() - 60, hit.y() - 59) && ui.visible(hit.y() + 60, hit.y() + 61)) {
				return new int[] {hit.x() + hit.w() / 2, hit.y() + 8};
			}
		}
		return null;
	}

	// ----- Layout: one pass that measures, and draws if there is something to draw on -----

	@Override
	int height(RngMenuScreen ui, int width) {
		this.ui = ui;
		this.font = ui.font();
		this.graphics = null;
		return pass(0, 0, width);
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		this.ui = ui;
		this.font = ui.font();
		this.graphics = graphics;
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		this.over = hovered;
		hits.clear();
		pass(x, y, w);
		this.graphics = null;
	}

	private boolean inside(int left, int top, int width, int height) {
		return over && mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + height;
	}

	private float hover(String key, boolean on) {
		float value = UiDraw.approach(hovers.getOrDefault(key, 0.0F), on ? 1.0F : 0.0F, ui.dt(), 16.0F);
		if (value < 0.004F && !on) {
			hovers.remove(key);
			return 0.0F;
		}
		hovers.put(key, value);
		return value;
	}

	private void hit(int left, int top, int width, int height, IntConsumer action) {
		hits.add(new Hit(left, top, width, height, action));
	}

	private void text(String text, int left, int top, int color) {
		if (graphics != null) {
			UiDraw.text(graphics, font, text, left, top, Theme.argb(1.0F, color));
		}
	}

	private int wrapped(String text, int left, int top, int width, int color) {
		for (String line : Rows.wrap(font, text, width, 6)) {
			text(line, left, top, color);
			top += 10;
		}
		return top;
	}

	/** Buttons side by side, in the next line where there is no room. */
	private final class Flow {
		private final int left;
		private final int right;
		private int at;
		private int top;

		private Flow(int left, int right, int top) {
			this.left = left;
			this.right = right;
			this.at = left;
			this.top = top;
		}

		private void add(String label, int color, boolean on, IntConsumer action) {
			int width = font.width(label) + 12;
			if (at + width > right && at > left) {
				at = left;
				top += 18;
			}
			if (graphics != null) {
				float hover = hover("flow:" + label, inside(at, top, width, 15));
				UiDraw.panel(graphics, at, top, at + width, top + 15, 7,
						Theme.argb(1.0F, Theme.mix(Theme.TILE, color, on ? 0.38F + 0.1F * hover : 0.08F + 0.12F * hover)),
						Theme.argb(1.0F, on ? color : Theme.mix(Theme.LINE_STRONG, color, 0.3F + 0.4F * hover)));
				text(label, at + 6, top + 4, on ? 0xFFFFFF : Theme.mix(Theme.TEXT_SUB, color, 0.45F));
				hit(at, top, width, 15, action);
			}
			at += width + 4;
		}

		private int bottom() {
			return top + 15;
		}
	}

	private int pass(int left, int top, int width) {
		int from = top;
		left += PAD;
		int right = left + width - PAD * 2;
		if (graphics != null) {
			search.x = left;
			search.y = top + 7;
			search.width = right - left;
			search.height = 17;
			searchLeft = search.render(graphics, font, ui.palette(), ui.dt(), over && search.contains(mouseX, mouseY), tr("placeholder"), "", false, true);
		}
		top += 30;
		List<ForgeRecipes.Recipe> found = found();
		for (ForgeRecipes.Recipe recipe : found) {
			top = suggestion(recipe, left, top, right);
		}
		if (found.isEmpty() && !search.value().isBlank()) {
			top = wrapped(ForgePanel.tr("rngdropfx.forge.none"), left, top, right - left, Theme.TEXT_MUTED) + 4;
		}
		ForgePlan.Result plan = ForgePlans.result();
		if (plan == null) {
			top = wrapped(tr("intro.1"), left, top + 2, right - left, Theme.TEXT);
			return wrapped(tr("intro.2"), left, top + 2, right - left, Theme.TEXT_MUTED) + 8 - from;
		}
		top = header(plan, left, top + 2, right);
		top = list("direct", plan.direct(), plan, left, top, right);
		if (!plan.forge().isEmpty()) {
			top = list("forge", plan.forge(), plan, left, top, right);
		}
		top = list("base", plan.base(), plan, left, top, right);
		return wrapped(tr("note"), left, top + 4, right - left, Theme.TEXT_FAINT) + 8 - from;
	}

	private int suggestion(ForgeRecipes.Recipe recipe, int left, int top, int right) {
		if (graphics != null) {
			float hover = hover("s:" + recipe.id(), inside(left, top, right - left, 17));
			UiDraw.panel(graphics, left, top, right, top + 17, 4, Theme.argb(1.0F, Theme.mix(Theme.TILE, ForgeReminder.COLOR, 0.04F + 0.14F * hover)),
					Theme.argb(1.0F, Theme.mix(Theme.LINE, ForgeReminder.COLOR, 0.1F + 0.5F * hover)));
			ItemImages.draw(graphics, recipe.name(), ForgeReminder.fallback(), left + 11.0F, top + 8.5F, 13.0F);
			String group = ForgePanel.tr(recipe.group().translationKey());
			int room = right - left - 28 - font.width(group) - 8;
			text(UiDraw.ellipsize(font, recipe.name(), room), left + 22, top + 5, Theme.TEXT);
			text(group, right - 6 - font.width(group), top + 5, Theme.TEXT_MUTED);
			hit(left, top, right - left, 17, button -> pick(recipe));
		}
		return top + 19;
	}

	/** The item with its progress, what is still missing in coins and time, and what it starts from. */
	private int header(ForgePlan.Result plan, int left, int top, int right) {
		ForgeRecipes.Recipe recipe = plan.recipe();
		boolean all = plan.base().stream().allMatch(piece -> piece.done() || piece.id().equals(ForgeRecipes.COINS));
		int color = all ? Theme.SUCCESS : ForgeReminder.COLOR;
		String percent = Math.round((all ? 1.0F : plan.progress()) * 100.0F) + "%";
		if (graphics != null) {
			ItemImages.draw(graphics, recipe.name(), ForgeReminder.fallback(), left + 13.0F, top + 13.0F, 24.0F);
			String name = (plan.count() > 1 ? plan.count() + "× " : "") + recipe.name();
			text(UiDraw.ellipsize(font, name, right - left - 40 - font.width(percent)), left + 32, top + 3, Theme.TEXT);
			text(percent, right - font.width(percent), top + 3, color);
			UiDraw.roundRect(graphics, left + 32, top + 17, right, top + 21, 2, Theme.argb(1.0F, Theme.LINE_STRONG));
			int filled = Math.round((right - left - 32) * (all ? 1.0F : plan.progress()));
			if (filled > 3) {
				UiDraw.roundRect(graphics, left + 32, top + 17, left + 32 + filled, top + 21, 2, Theme.argb(1.0F, color));
			}
		}
		top += 30;
		double coins = 0.0;
		boolean loading = false;
		for (ForgePlan.Piece piece : plan.base()) {
			double each = piece.done() ? 0.0 : ForgePlans.price(piece.id(), piece.name(), ForgePanel.market());
			loading |= each < 0.0;
			coins += Math.max(0.0, each) * piece.missing();
		}
		String cost = coins > 0.0 || !loading ? ForgePanel.coins(coins) + (loading ? " …" : "") : "…";
		top = wrapped(tr("cost", cost), left, top, right - left, GOLD);
		int slots = ForgeState.unlocked();
		String time = slots > 1 ? tr("time_slots", ForgeReminder.length(plan.time(slots)), slots) : tr("time", ForgeReminder.length(plan.work()));
		top = wrapped(time, left, top + 1, right - left, Theme.TEXT_SUB);
		int hotm = plan.forge().stream().filter(piece -> !piece.done()).mapToInt(piece -> piece.recipe().hotm()).reduce(recipe.hotm(), Math::max);
		String needs = ForgePanel.tr("rngdropfx.forge.hotm", hotm);
		String also = recipe.alsoNeeds();
		top = wrapped(also.isEmpty() ? needs : needs + " · " + ForgePanel.tr("rngdropfx.forge.also", also), left, top + 1, right - left, Theme.TEXT_MUTED) + 4;

		List<ForgeRecipes.Recipe> starts = ForgePlan.starts(recipe);
		if (!starts.isEmpty()) {
			top = wrapped(tr("start"), left, top, right - left, Theme.TEXT_SUB) + 2;
			Flow flow = new Flow(left, right, top);
			for (ForgeRecipes.Recipe start : starts) {
				flow.add(start.name(), ForgeReminder.COLOR, start.id().equals(plan.start()), button -> start(start.id()));
			}
			flow.add(tr("scratch"), ForgeReminder.COLOR, plan.start() == null, button -> start(ForgePlan.SCRATCH));
			top = flow.bottom() + 6;
		}
		Flow flow = new Flow(left, right, top);
		flow.add("−", 0x6C8CFF, false, button -> count(-1));
		flow.add(plan.count() + "×", 0x6C8CFF, true, button -> count(1));
		flow.add("+", 0x6C8CFF, false, button -> count(1));
		RngConfig config = RngConfig.get();
		flow.add(ForgePanel.tr(config.forgeBuyOrders ? "rngdropfx.forge.buy_order" : "rngdropfx.forge.buy_now"), 0x79D65A, true, button -> {
			config.forgeBuyOrders = !config.forgeBuyOrders;
			ui.changed();
		});
		flow.add(tr(config.forgePlanHud ? "pinned" : "pin"), 0x22D3EE, config.forgePlanHud, button -> {
			config.forgePlanHud = !config.forgePlanHud;
			ui.changed();
		});
		if (!config.forgePlanHave.isEmpty()) {
			flow.add(tr("clear"), Theme.WARNING, false, button -> {
				config.forgePlanHave.clear();
				open = null;
				ForgePlans.changed();
				ui.changed();
			});
		}
		flow.add(tr("remove"), Theme.DANGER, false, button -> pick(null));
		return flow.bottom() + 8;
	}

	private void start(String id) {
		ForgePlans.start(id);
		ui.changed();
	}

	private void count(int by) {
		ForgePlans.count(RngConfig.get().forgePlanCountValue() + by);
		ui.changed();
	}

	private int list(String key, List<ForgePlan.Piece> pieces, ForgePlan.Result plan, int left, int top, int right) {
		top = wrapped(tr("list." + key), left, top + 2, right - left, Theme.mix(ForgeReminder.COLOR, 0xFFFFFF, 0.35F)) + 2;
		for (ForgePlan.Piece piece : pieces) {
			top = tile(key, piece, plan, left, top, right);
		}
		return top + 4;
	}

	/** What stands below an item's name: what it is forged of, or what a base resource is crafted from. */
	private static String below(String list, ForgePlan.Piece piece, ForgePlan.Result plan) {
		if (piece.id().equals(plan.start())) {
			return tr("is_start");
		}
		long count = piece.done() ? piece.needed() : piece.missing();
		if (list.equals("direct")) {
			return tr(piece.recipe() != null ? "forged" : "base");
		}
		List<String> parts = new ArrayList<>();
		if (piece.recipe() != null) {
			for (ForgeRecipes.Need need : piece.recipe().needs()) {
				boolean coins = need.id().equals(ForgeRecipes.COINS);
				long total = need.count() * count;
				parts.add(coins ? ForgePanel.coins(total) + " " + ForgePanel.tr("rngdropfx.forge.coins") : ProfitTable.count(total) + " " + need.name());
			}
			return tr("from", String.join(" + ", parts)) + " · " + count + "× "
					+ ForgeReminder.length(ForgeProfit.millis(piece.recipe(), ForgeProfit.Settings.current()));
		}
		for (ForgeRecipes.Need raw : ForgePlan.raw(piece.id(), count)) {
			parts.add("= " + ProfitTable.count(raw.count()) + " " + raw.name());
		}
		return String.join(" ", parts);
	}

	private int tile(String list, ForgePlan.Piece piece, ForgePlan.Result plan, int left, int top, int right) {
		String key = list + ":" + piece.id();
		boolean coins = piece.id().equals(ForgeRecipes.COINS);
		boolean given = piece.id().equals(plan.start());
		boolean isOpen = key.equals(open) && !coins && !given;
		int textLeft = left + 40;
		String below = below(list, piece, plan);
		List<String> lines = below.isEmpty() ? List.of() : Rows.wrap(font, below, right - 7 - textLeft, 5);
		int height = Math.max(TILE, 14 + lines.size() * 10 + 3) + (isOpen ? 21 : 0);
		if (graphics != null && ui.visible(top, top + height)) {
			boolean done = piece.done();
			int tone = done ? Theme.SUCCESS : ForgeReminder.COLOR;
			float hover = hover(key, inside(left, top, right - left, height) && !coins && !given);
			UiDraw.panel(graphics, left, top, right, top + height, 5, Theme.argb(1.0F, Theme.mix(Theme.TILE, tone, (done ? 0.1F : 0.02F) + 0.06F * hover)),
					Theme.argb(1.0F, Theme.mix(Theme.LINE, tone, (done || isOpen ? 0.45F : 0.1F) + 0.3F * hover)));
			if (!coins) {
				UiDraw.circle(graphics, left + 10.0F, top + 12.0F, 5.0F, Theme.argb(1.0F, done ? Theme.SUCCESS : Theme.LINE_STRONG));
				UiDraw.circle(graphics, left + 10.0F, top + 12.0F, done ? 2.0F : 4.0F, Theme.argb(1.0F, done ? 0xFFFFFF : Theme.TILE));
				ItemImages.draw(graphics, piece.name(), ForgeReminder.fallback(), left + 28.0F, top + 12.0F, 16.0F);
			}
			double each = coins || given || list.equals("direct") && piece.recipe() != null ? 0.0
					: ForgePlans.price(piece.id(), piece.name(), ForgePanel.market());
			String price = each < 0.0 ? "…" : each > 0.0 ? ForgePanel.coins(each * (done ? piece.needed() : piece.missing())) : "";
			String count = coins ? ForgePanel.coins(piece.needed()) : ProfitTable.count(piece.have()) + "/" + ProfitTable.count(piece.needed());
			int priceLeft = right - 7 - font.width(price);
			int countLeft = (price.isEmpty() ? right - 7 : priceLeft - 8) - font.width(count);
			text(price, priceLeft, top + 4, inside(priceLeft - 3, top, font.width(price) + 8, 14) ? 0xFFFFFF : GOLD);
			text(count, countLeft, top + 4, done ? Theme.SUCCESS : piece.have() > 0L ? 0xFFFFFF : Theme.TEXT_SUB);
			String name = coins ? ForgePanel.tr("rngdropfx.forge.coins") : piece.name();
			String shown = UiDraw.ellipsize(font, name, countLeft - textLeft - 6);
			text(shown, textLeft, top + 4, Theme.TEXT);
			if (!shown.equals(name) && inside(textLeft, top, countLeft - textLeft, 14)) {
				ui.tooltip(Component.literal(name), mouseX, mouseY);
			}
			for (int i = 0; i < lines.size(); i++) {
				text(lines.get(i), textLeft, top + 14 + i * 10, Theme.TEXT_MUTED);
			}
			if (isOpen) {
				String label = tr("stored");
				int labelWidth = Math.min(font.width(label), right - textLeft - 76);
				amount.x = textLeft + labelWidth + 6;
				amount.y = top + height - 19;
				amount.width = 64;
				amount.height = 15;
				text(UiDraw.ellipsize(font, label, labelWidth), textLeft, top + height - 15, Theme.TEXT_SUB);
				amountLeft = amount.render(graphics, font, ui.palette(), ui.dt(), amount.contains(mouseX, mouseY), "0", "", false, false);
			}
			if (!coins && !given) {
				if (!price.isEmpty()) {
					hit(priceLeft - 3, top, right - priceLeft + 3, 14, button -> ForgePanel.Board.lookUp(piece.id(), piece.name()));
				}
				hit(left, top, 19, TILE, button -> {
					ForgePlans.toggle(piece);
					open = null;
					ui.changed();
				});
				hit(left, top, right - left, height, button -> openAmount(isOpen ? null : key, piece.id()));
			}
		}
		return top + height + 2;
	}

	private void openAmount(String key, String id) {
		open = key;
		if (key == null) {
			ui.focus(null);
			return;
		}
		int stored = ForgePlans.stored(id);
		amount.setValue(stored == 0 ? "" : String.valueOf(stored));
		ui.focus(amount);
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		return search.contains(mouseX, mouseY) || hits.stream().anyMatch(hit -> hit.contains(mouseX, mouseY));
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		this.ui = ui;
		if (search.contains(mouseX, mouseY)) {
			search.click(ui.font(), mouseX, searchLeft);
			ui.focus(search);
			return true;
		}
		if (open != null && amount.contains(mouseX, mouseY)) {
			amount.click(ui.font(), mouseX, amountLeft);
			ui.focus(amount);
			return true;
		}
		for (Hit hit : List.copyOf(hits)) {
			if (hit.contains(mouseX, mouseY)) {
				hit.action().accept(button);
				ui.clickSound(1.1F);
				return true;
			}
		}
		return false;
	}
}
