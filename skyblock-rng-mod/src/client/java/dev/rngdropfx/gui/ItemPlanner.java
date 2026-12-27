package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.TotemReveal;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.ItemPrices;
import dev.rngdropfx.items.ItemUpgrades;
import dev.rngdropfx.items.SkyblockItem;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.profit.ProfitTable;
import dev.rngdropfx.tools.CommandKeys;
import dev.rngdropfx.tools.Enchants;
import dev.rngdropfx.tools.ItemPlans;
import dev.rngdropfx.tools.MaxEnchants;
import dev.rngdropfx.tools.MaxPlan;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The item planner: read the item in the hand or look one up, and see everything it needs to be maxed with
 * what each step costs, what is done and what is the cheapest next step. Each step can be ticked off, left
 * out or, where several fit, changed to another option; a click on a price looks the item up on the market.
 */
final class ItemPlanner extends Rows.Row {
	private static final int PAD = Rows.PAD_X;
	private static final int GAP = 4;
	private static final int SUGGESTION = 17;
	/** Steps with a picture, and the slim lines of the enchantments. */
	private static final int TILE = 26;
	private static final int LINE = 15;
	private static final int HEADER = 74;
	/** How often a plan is added up again while nothing changes: prices come in one after the other. */
	private static final long REFRESH_MS = 400L;

	private enum Filter {
		ALL, OPEN, PRICE
	}

	/** A suggestion: an item, or a whole item type. */
	private record Suggestion(String id, String name, String type, int color) {
	}

	/** Something that can be clicked; the action gets the mouse button. */
	private record Hit(int x, int y, int w, int h, IntConsumer action) {
		boolean contains(double mouseX, double mouseY) {
			return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
		}
	}

	private final TextInput input;
	private List<Suggestion> suggestions = List.of();
	private final List<Hit> hits = new ArrayList<>();
	private final Map<String, Float> hovers = new HashMap<>();
	private final Map<String, ItemStack> typeIcons = new HashMap<>();
	private Filter filter = Filter.ALL;
	/** The step whose options are open, or null. */
	private String openStep;
	private int textLeft;
	private String message;
	private int messageColor;
	private long messageAt;
	private long deleteArmedAt;
	private float shownProgress;
	private String progressOf;

	private ItemPlans.Plan summaryOf;
	private ItemPlans.Summary summary;
	private int summaryVersion = -1;
	private long summaryAt;

	// The pass under way: null graphics while only the height is worked out.
	private GuiGraphicsExtractor graphics;
	private RngMenuScreen ui;
	private Font font;
	private int mouseX;
	private int mouseY;
	private boolean over;

	ItemPlanner(String title) {
		super(title, "");
		this.input = new TextInput(40, codePoint -> codePoint >= 32 && codePoint != 127, this::search);
		this.input.onSubmit = () -> {
			if (!suggestions.isEmpty()) {
				open(suggestions.get(0));
			}
		};
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	@Override
	String searchText() {
		return (super.searchText() + " item plan planer max maxen maxed upgrade enchant enchantment verzauberung sterne stars gemstone edelstein reforge preis"
				+ " waffe weapon rüstung armor bohrer drill").toLowerCase(Locale.ROOT);
	}

	@Override
	TextInput input() {
		return input;
	}

	@Override
	boolean highlights() {
		return false;
	}

	// ----- Looking up -----

	private void search(String query) {
		List<Suggestion> found = new ArrayList<>();
		String lower = query.trim().toLowerCase(Locale.ROOT);
		if (!lower.isEmpty()) {
			for (String type : Enchants.types()) {
				String name = typeName(type);
				if (type.toLowerCase(Locale.ROOT).startsWith(lower) || name.toLowerCase(Locale.ROOT).startsWith(lower)) {
					found.add(new Suggestion(MaxPlan.TYPE + type, name, type, Theme.TEXT));
				}
			}
			for (SkyblockItem item : SkyblockItemIndex.search(query, 7, MaxPlan::covers)) {
				found.add(new Suggestion(item.id(), item.name(), typeOf(item), rarity(item.tier())));
			}
		}
		suggestions = found.size() > 7 ? List.copyOf(found.subList(0, 7)) : found;
	}

	private void open(Suggestion suggestion) {
		ItemPlans.open(suggestion.id(), suggestion.name());
		input.setValue("");
		suggestions = List.of();
		openStep = null;
	}

	private static String typeOf(SkyblockItem item) {
		String type = Enchants.typeOf(item.category());
		return type == null ? item.category() : type;
	}

	/** "FISHING_ROD" in the player's language. */
	static String typeName(String type) {
		String key = "rngdropfx.enchants.type." + type.toLowerCase(Locale.ROOT);
		String name = tr(key);
		return name.equals(key) ? type.replace('_', ' ') : name;
	}

	private ItemStack typeIcon(String type) {
		return typeIcons.computeIfAbsent(type, key -> Stacks.of(switch (key) {
			case "SWORD", "LONGSWORD" -> Items.DIAMOND_SWORD;
			case "BOW" -> Items.BOW;
			case "AXE" -> Items.DIAMOND_AXE;
			case "PICKAXE" -> Items.DIAMOND_PICKAXE;
			case "DRILL" -> Items.PRISMARINE_SHARD;
			case "FISHING_ROD", "FISHING_WEAPON" -> Items.FISHING_ROD;
			case "SHOVEL" -> Items.DIAMOND_SHOVEL;
			case "FARMING_TOOL" -> Items.DIAMOND_HOE;
			case "SHEARS" -> Items.SHEARS;
			case "HELMET", "CARNIVAL_MASK" -> Items.DIAMOND_HELMET;
			case "CHESTPLATE" -> Items.DIAMOND_CHESTPLATE;
			case "LEGGINGS" -> Items.DIAMOND_LEGGINGS;
			case "BOOTS" -> Items.DIAMOND_BOOTS;
			case "WAND" -> Items.STICK;
			case "ACCESSORY" -> Items.EMERALD;
			case "ANVIL" -> Items.ANVIL;
			case "STAR" -> Items.NETHER_STAR;
			default -> Items.ENCHANTED_BOOK;
		}));
	}

	/** The colour of a rarity, as in the game's item names. */
	static int rarity(String tier) {
		return switch (tier == null ? "" : tier) {
			case "UNCOMMON" -> 0x55FF55;
			case "RARE" -> 0x6F7CFF;
			case "EPIC" -> 0xC04DFF;
			case "LEGENDARY" -> 0xFFAA00;
			case "MYTHIC" -> 0xFF55FF;
			case "DIVINE" -> 0x55FFFF;
			case "SPECIAL", "VERY_SPECIAL", "ULTIMATE" -> 0xFF5555;
			default -> 0xE8E8EE;
		};
	}

	private static final List<String> RARITIES = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE");

	/** The rarity the item has now: one higher with a Recombobulator. */
	private static String tier(SkyblockItem item, ItemPlans.Plan plan) {
		int index = RARITIES.indexOf(item.tier());
		boolean raised = plan.have.getOrDefault("recomb", 0) > 0;
		return raised && index >= 0 && index + 1 < RARITIES.size() ? RARITIES.get(index + 1) : item.tier();
	}

	private void readHand() {
		Minecraft minecraft = Minecraft.getInstance();
		ItemPlans.Read result = minecraft.player == null ? ItemPlans.Read.NO_ITEM : ItemPlans.read(minecraft.player.getMainHandItem());
		say(tr("rngdropfx.plan.read." + result.name().toLowerCase(Locale.ROOT)), result == ItemPlans.Read.DONE ? Theme.SUCCESS : Theme.WARNING);
		openStep = null;
		input.setValue("");
		suggestions = List.of();
	}

	private void say(String text, int color) {
		message = text;
		messageColor = color;
		messageAt = System.currentTimeMillis();
	}

	// ----- Adding up -----

	private ItemPlans.Summary summary(ItemPlans.Plan plan) {
		long now = System.currentTimeMillis();
		int version = ItemPlans.version() * 31 + SkyblockItemIndex.version();
		if (plan != summaryOf || version != summaryVersion || now - summaryAt > REFRESH_MS) {
			summaryOf = plan;
			summaryVersion = version;
			summaryAt = now;
			summary = ItemPlans.summary(plan, ItemPlans.MARKET);
		}
		return summary;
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

	/** A button; returns its width. */
	private int button(String label, int left, int top, int height, boolean primary, IntConsumer action) {
		int width = font.width(label) + 14;
		if (graphics != null) {
			Rows.drawButton(graphics, font, ui.palette(), left, top, width, height, label, primary, hover("b" + label, inside(left, top, width, height)));
			hit(left, top, width, height, action);
		}
		return width;
	}

	private void text(String text, int left, int top, int color) {
		if (graphics != null) {
			UiDraw.text(graphics, font, text, left, top, Theme.argb(1.0F, color));
		}
	}

	private int pass(int left, int top, int width) {
		int from = top;
		int inner = width - PAD * 2;
		// Look an item up, or take the one in the hand.
		String hand = tr("rngdropfx.plan.from_hand");
		int handWidth = font.width(hand) + 14;
		if (graphics != null) {
			input.x = left + PAD;
			input.y = top + 7;
			input.width = inner - handWidth - 6;
			input.height = 17;
			textLeft = input.render(graphics, font, ui.palette(), ui.dt(), over && input.contains(mouseX, mouseY), tr("rngdropfx.plan.placeholder"), "", false,
					true);
		}
		button(hand, left + PAD + inner - handWidth, top + 7, 17, true, button -> readHand());
		top += 30;
		if (message != null && System.currentTimeMillis() - messageAt < 5000L) {
			if (graphics != null) {
				UiDraw.circle(graphics, left + PAD + 3.0F, top + 4.0F, 2.5F, Theme.argb(1.0F, messageColor));
			}
			for (String line : Rows.wrap(font, message, inner - 12, 4)) {
				text(line, left + PAD + 10, top, Theme.TEXT_SUB);
				top += 11;
			}
			top += 2;
		}
		top = suggestions(left, top, inner);
		top = chips(left, top, inner);

		ItemPlans.Plan plan = ItemPlans.selected();
		if (plan == null) {
			for (int i = 1; i <= 3; i++) {
				for (String line : Rows.wrap(font, tr("rngdropfx.plan.intro." + i), inner - 12, 8)) {
					text(line, left + PAD + 10, top, i == 1 ? Theme.TEXT : Theme.TEXT_MUTED);
					top += 11;
				}
				top += 3;
			}
			return top + 6 - from;
		}
		SkyblockItem item = ItemPlans.item(plan);
		ItemPlans.Summary sum = item == null ? null : summary(plan);
		if (sum == null) {
			text(tr("rngdropfx.plan.loading"), left + PAD, top + 2, Theme.TEXT_MUTED);
			return top + 18 - from;
		}
		header(plan, item, sum, left + PAD, top, inner);
		top += HEADER + 6;
		top = nextSteps(plan, sum, left + PAD, top, inner);
		top = filterBar(sum, left + PAD, top, inner);
		top = steps(plan, sum, left + PAD, top, inner);
		return top + 6 - from;
	}

	private int suggestions(int left, int top, int inner) {
		for (int i = 0; i < suggestions.size(); i++) {
			Suggestion suggestion = suggestions.get(i);
			if (graphics != null) {
				int rowY = top + i * SUGGESTION;
				if (inside(left + PAD - 4, rowY, inner + 8, SUGGESTION)) {
					UiDraw.roundRect(graphics, left + PAD - 4, rowY, left + PAD + inner + 4, rowY + SUGGESTION - 1, 3, Theme.argb(0.8F, Theme.HOVER));
				}
				if (suggestion.id().startsWith(MaxPlan.TYPE)) {
					graphics.item(typeIcon(suggestion.type()), left + PAD, rowY);
				} else {
					ItemImages.draw(graphics, suggestion.name(), typeIcon(suggestion.type()), left + PAD + 8.0F, rowY + 8.0F, 14.0F);
				}
				String type = suggestion.id().startsWith(MaxPlan.TYPE) ? tr("rngdropfx.plan.whole_type") : typeName(suggestion.type());
				text(UiDraw.ellipsize(font, suggestion.name(), inner - 34 - font.width(type)), left + PAD + 22, rowY + 4, suggestion.color());
				text(type, left + PAD + inner - font.width(type), rowY + 4, Theme.TEXT_FAINT);
				hit(left + PAD - 4, rowY, inner + 8, SUGGESTION, button -> open(suggestion));
			}
		}
		return top + (suggestions.isEmpty() ? 0 : suggestions.size() * SUGGESTION + 4);
	}

	/** The kept plans as chips with their picture. */
	private int chips(int left, int top, int inner) {
		List<ItemPlans.Plan> plans = ItemPlans.all();
		if (plans.isEmpty()) {
			return top;
		}
		ItemPlans.Plan selected = ItemPlans.selected();
		int chipX = left + PAD;
		int end = left + PAD + inner;
		for (ItemPlans.Plan plan : plans) {
			String name = UiDraw.ellipsize(font, plan.name, 96);
			int width = font.width(name) + 28;
			if (chipX + width > end && chipX > left + PAD) {
				chipX = left + PAD;
				top += 21;
			}
			if (graphics != null) {
				boolean on = plan == selected;
				float hover = hover("chip" + plan.id, inside(chipX, top, width, 18));
				int accent = ui.palette().accent();
				UiDraw.panel(graphics, chipX, top, chipX + width, top + 18, 5,
						Theme.argb(1.0F, on ? Theme.mix(Theme.TILE, accent, 0.28F) : Theme.mix(Theme.BG, Theme.HOVER, hover)),
						Theme.argb(1.0F, on ? accent : Theme.mix(Theme.LINE, accent, hover * 0.5F)));
				icon(plan, chipX + 11.0F, top + 9.0F, 14.0F);
				text(name, chipX + 21, top + 5, on ? Theme.TEXT : Theme.TEXT_SUB);
				hit(chipX, top, width, 18, button -> {
					ItemPlans.select(plan);
					openStep = null;
				});
			}
			chipX += width + 4;
		}
		return top + 24;
	}

	private void icon(ItemPlans.Plan plan, float cx, float cy, float size) {
		if (plan.item.startsWith(MaxPlan.TYPE)) {
			ItemImages.draw(graphics, null, typeIcon(plan.item.substring(MaxPlan.TYPE.length())), cx, cy, size);
		} else {
			SkyblockItem item = ItemPlans.item(plan);
			ItemImages.draw(graphics, plan.name, typeIcon(item == null ? "" : typeOf(item)), cx, cy, size);
		}
	}

	// ----- The item -----

	private void header(ItemPlans.Plan plan, SkyblockItem item, ItemPlans.Summary sum, int left, int top, int inner) {
		if (graphics == null) {
			return;
		}
		String tier = tier(item, plan);
		int color = rarity(tier);
		int accent = ui.palette().accent();
		int right = left + inner;
		UiDraw.panel(graphics, left, top, right, top + HEADER, 6, Theme.argb(1.0F, Theme.BG), Theme.argb(1.0F, Theme.mix(Theme.LINE, color, 0.35F)));
		// The item itself, solid and turning, on a stage in its rarity's colour.
		int stage = HEADER - 8;
		Paint.fillGradient(graphics, left + 4, top + 4, left + 4 + stage, top + HEADER - 4, Theme.argb(0.05F, color), Theme.argb(0.30F, color));
		UiDraw.roundBorder(graphics, left + 4, top + 4, left + 4 + stage, top + HEADER - 4, 4, Theme.argb(0.55F, color));
		float cx = left + 4 + stage / 2.0F;
		float cy = top + HEADER / 2.0F;
		for (int i = 4; i >= 1; i--) {
			UiDraw.circle(graphics, cx, cy, 6.0F * i, Theme.argb(0.05F, color));
		}
		boolean type = plan.item.startsWith(MaxPlan.TYPE);
		String typeId = type ? plan.item.substring(MaxPlan.TYPE.length()) : typeOf(item);
		float bob = (float) Math.sin(ui.time() * 1.7F) * 1.5F;
		TotemReveal.body(graphics, type ? null : plan.name, typeIcon(typeId), cx, cy + bob, 42.0F, ui.time() * 1.1F, 0.0F, 1.0F, 0);

		int textX = left + stage + 14;
		int room = right - 8 - textX;
		// Buttons at the top right: keep or delete, on screen, shopping list.
		int buttonX = right - 6;
		boolean draft = ItemPlans.isDraft(plan);
		boolean armed = System.currentTimeMillis() - deleteArmedAt < 3000L;
		String delete = draft ? tr("rngdropfx.plan.keep") : armed ? tr("rngdropfx.plan.delete_sure") : tr("rngdropfx.plan.delete");
		buttonX -= font.width(delete) + 14;
		button(delete, buttonX, top + 6, 15, draft, button -> {
			if (draft) {
				if (!ItemPlans.keep(plan)) {
					say(tr("rngdropfx.plan.read.full"), Theme.WARNING);
				}
			} else if (armed) {
				ItemPlans.remove(plan);
				deleteArmedAt = 0L;
			} else {
				deleteArmedAt = System.currentTimeMillis();
			}
		});
		if (!draft) {
			boolean pinned = ItemPlans.pinned();
			String pin = tr(pinned ? "rngdropfx.plan.pinned" : "rngdropfx.plan.pin");
			buttonX -= font.width(pin) + 18;
			button(pin, buttonX, top + 6, 15, pinned, button -> ItemPlans.setPinned(!pinned));
			if (inside(buttonX, top + 6, font.width(pin) + 14, 15)) {
				ui.tooltip(Component.translatable("rngdropfx.plan.pin.tip"), mouseX, mouseY);
			}
		}

		text(UiDraw.ellipsize(font, plan.name, buttonX - textX - 6), textX, top + 9, color);
		StringBuilder sub = new StringBuilder(type ? tr("rngdropfx.plan.whole_type") : typeName(typeId));
		if (!type && !tier.isEmpty()) {
			sub.append("  ·  ").append(tier.charAt(0)).append(tier.substring(1).toLowerCase(Locale.ROOT).replace('_', ' '));
		}
		String read = plan.uuid.isEmpty() ? "" : "  ·  " + tr("rngdropfx.plan.from_item");
		if (font.width(sub + read) <= room) {
			sub.append(read);
		}
		text(UiDraw.ellipsize(font, sub.toString(), room), textX, top + 24, Theme.TEXT_MUTED);

		// How far it is.
		float target = sum.progress();
		if (!plan.id.equals(progressOf)) {
			progressOf = plan.id;
			shownProgress = 0.0F;
		}
		shownProgress = UiDraw.approach(shownProgress, target, ui.dt(), 7.0F);
		boolean maxed = sum.counted() > 0 && sum.done() == sum.counted();
		int barTop = top + 38;
		UiDraw.roundRect(graphics, textX, barTop, right - 8, barTop + 7, 3, Theme.argb(1.0F, Theme.LINE_STRONG));
		int filled = Math.round(room * shownProgress);
		if (filled > 3) {
			int from = maxed ? Theme.SUCCESS : accent;
			UiDraw.roundRect(graphics, textX, barTop, textX + filled, barTop + 7, 3, Theme.argb(1.0F, from));
			Paint.fill(graphics, textX + 2, barTop + 1, textX + filled - 2, barTop + 2, Theme.argb(0.35F, 0xFFFFFF));
			if (!maxed && filled > 14) {
				// A light runs along the bar.
				float run = (ui.time() * 0.45F) % 1.4F;
				int glint = textX + Math.round(run * filled);
				if (glint < textX + filled - 5) {
					Paint.fill(graphics, glint, barTop + 1, glint + 4, barTop + 6, Theme.argb(0.25F, 0xFFFFFF));
				}
			}
		}
		String steps = tr("rngdropfx.plan.progress", Math.round(target * 100.0F), sum.done(), sum.counted());
		String missing = maxed ? tr("rngdropfx.plan.maxed") : tr("rngdropfx.plan.missing", cost(sum.coins(), sum.loading(), sum.unknown()));
		// Beside each other, or one under the other in a narrow page.
		boolean under = font.width(steps) + 10 + font.width(missing) > room;
		int missingX = under ? textX : right - 8 - font.width(missing);
		int missingTop = under ? top + 58 : top + 52;
		text(steps, textX, under ? top + 48 : top + 52, maxed ? Theme.SUCCESS : Theme.TEXT_SUB);
		// What is missing, and the list to take shopping.
		if (!maxed) {
			boolean hovered = inside(missingX - 4, missingTop - 4, font.width(missing) + 8, 16);
			text(missing, missingX, missingTop, hovered ? Theme.TEXT : 0xF5C542);
			if (hovered) {
				List<Component> lines = new ArrayList<>();
				lines.add(line(tr("rngdropfx.plan.shopping"), 0xFFFFFF));
				List<MaxPlan.Buy> buys = sum.shopping();
				for (int i = 0; i < Math.min(14, buys.size()); i++) {
					lines.add(buyLine(buys.get(i)));
				}
				if (buys.size() > 14) {
					lines.add(line(tr("rngdropfx.plan.more", buys.size() - 14), Theme.TEXT_MUTED));
				}
				lines.add(line(tr("rngdropfx.plan.copy_hint"), Theme.INFO));
				ui.tooltipLines(lines, mouseX, mouseY);
			}
			hit(missingX - 4, missingTop - 4, font.width(missing) + 8, 16, button -> copyShopping(plan, sum));
		} else {
			text(missing, missingX, missingTop, Theme.SUCCESS);
		}
	}

	private void copyShopping(ItemPlans.Plan plan, ItemPlans.Summary sum) {
		StringBuilder text = new StringBuilder(plan.name).append('\n');
		for (MaxPlan.Buy buy : sum.shopping()) {
			text.append(buy.amount()).append("x ").append(MaxPlan.nameOf(buy.id()));
			if (buy.each() > 0.0) {
				text.append(" - ").append(ProfitTable.coins(Math.round(buy.total())));
			}
			text.append('\n');
		}
		Minecraft.getInstance().keyboardHandler.setClipboard(text.toString());
		say(tr("rngdropfx.plan.copied"), Theme.SUCCESS);
	}

	private static String cost(double coins, boolean loading, boolean unknown) {
		if (coins <= 0.0) {
			return loading ? "…" : unknown ? "?" : "0";
		}
		return ProfitTable.coins(Math.round(coins)) + (loading ? " …" : unknown ? "+" : "");
	}

	private static Component line(String text, int color) {
		return Component.literal(text).withColor(color);
	}

	private static Component buyLine(MaxPlan.Buy buy) {
		String amount = buy.id().equals(ItemUpgrades.COINS) ? tr("rngdropfx.plan.fee") : (buy.amount() > 1 ? buy.amount() + "× " : "") + MaxPlan.nameOf(buy.id());
		String price = buy.each() < 0.0 ? "…" : buy.each() == 0.0 ? tr("rngdropfx.plan.no_price") : ProfitTable.coins(Math.round(buy.total()));
		return Component.literal(amount).withColor(Theme.TEXT_SUB).append(Component.literal("  " + price).withColor(buy.each() > 0.0 ? 0xF5C542 : Theme.TEXT_MUTED));
	}

	// ----- The cheapest next steps -----

	private int nextSteps(ItemPlans.Plan plan, ItemPlans.Summary sum, int left, int top, int inner) {
		if (sum.cheapest().isEmpty()) {
			return top;
		}
		String label = tr("rngdropfx.plan.next");
		text(label, left, top + 5, Theme.TEXT_MUTED);
		int nextX = left + font.width(label) + 6;
		for (MaxPlan.Step step : sum.cheapest().subList(0, Math.min(4, sum.cheapest().size()))) {
			String name = name(step);
			String price = ProfitTable.coins(Math.round(sum.prices().get(step.key).coins()));
			int width = font.width(name) + font.width(price) + 17;
			if (nextX + width > left + inner) {
				break;
			}
			if (graphics != null) {
				boolean hovered = inside(nextX, top, width, 17);
				float hover = hover("next" + step.key, hovered);
				UiDraw.panel(graphics, nextX, top, nextX + width, top + 17, 4, Theme.argb(1.0F, Theme.mix(Theme.BG, Theme.HOVER, hover)),
						Theme.argb(1.0F, Theme.mix(Theme.LINE, ui.palette().accent(), hover * 0.6F)));
				text(name, nextX + 6, top + 5, Theme.TEXT);
				text(price, nextX + 11 + font.width(name), top + 5, 0xF5C542);
				if (hovered) {
					tooltip(plan, step, sum, true);
				}
				hit(nextX, top, width, 17, button -> lookUp(sum.prices().get(step.key)));
			}
			nextX += width + 4;
		}
		return top + 23;
	}

	private int filterBar(ItemPlans.Summary sum, int left, int top, int inner) {
		int buttonX = left;
		for (Filter candidate : Filter.values()) {
			String label = tr("rngdropfx.plan.filter." + candidate.name().toLowerCase(Locale.ROOT));
			buttonX += button(label, buttonX, top, 15, filter == candidate, button -> filter = candidate) + 4;
		}
		String help = tr("rngdropfx.plan.help");
		if (left + inner - font.width(help) > buttonX + 4) {
			text(help, left + inner - font.width(help), top + 4, Theme.TEXT_FAINT);
		}
		return top + 21;
	}

	// ----- The steps -----

	private int steps(ItemPlans.Plan plan, ItemPlans.Summary sum, int left, int top, int inner) {
		if (filter == Filter.PRICE) {
			List<MaxPlan.Step> priced = new ArrayList<>(sum.cheapest());
			for (MaxPlan.Step step : sum.steps()) {
				if (sum.prices().containsKey(step.key) && !priced.contains(step)) {
					priced.add(step);
				}
			}
			top = heading(tr("rngdropfx.plan.by_price"), "", left, top, inner);
			return cells(plan, sum, priced, false, left, top, inner);
		}
		Map<MaxPlan.Group, List<MaxPlan.Step>> groups = new EnumMap<>(MaxPlan.Group.class);
		for (MaxPlan.Step step : sum.steps()) {
			groups.computeIfAbsent(step.group, key -> new ArrayList<>()).add(step);
		}
		boolean any = false;
		for (Map.Entry<MaxPlan.Group, List<MaxPlan.Step>> group : groups.entrySet()) {
			int counted = 0;
			int done = 0;
			double coins = 0.0;
			boolean loading = false;
			boolean unknown = false;
			List<MaxPlan.Step> shown = new ArrayList<>();
			for (MaxPlan.Step step : group.getValue()) {
				boolean skipped = ItemPlans.skipped(plan, step);
				boolean finished = step.have(plan.have) >= step.need;
				if (!skipped) {
					counted++;
					done += finished ? 1 : 0;
					MaxPlan.Price price = sum.prices().get(step.key);
					if (price != null) {
						coins += price.coins();
						loading |= price.loading();
						unknown |= price.unknown();
					}
				}
				if (filter == Filter.ALL || !skipped && !finished) {
					shown.add(step);
				}
			}
			if (shown.isEmpty()) {
				continue;
			}
			any = true;
			String right = done + "/" + counted + (done < counted ? "  ·  " + cost(coins, loading, unknown) : "");
			top = heading(tr("rngdropfx.plan.group." + group.getKey().name().toLowerCase(Locale.ROOT)), right, left, top, inner);
			top = cells(plan, sum, shown, group.getKey() == MaxPlan.Group.ENCHANTS, left, top, inner);
		}
		if (!any) {
			text(tr("rngdropfx.plan.nothing_open"), left, top + 2, Theme.SUCCESS);
			top += 16;
		}
		return top;
	}

	private int heading(String label, String right, int left, int top, int inner) {
		if (graphics != null) {
			UiDraw.label(graphics, font, label, left, top + 2, Theme.argb(1.0F, ui.palette().text()));
			int from = left + UiDraw.labelWidth(font, label) + 7;
			int to = left + inner - font.width(right) - (right.isEmpty() ? 0 : 6);
			Paint.fill(graphics, from, top + 6, to, top + 7, Theme.argb(1.0F, Theme.LINE));
			text(right, left + inner - font.width(right), top + 2, Theme.TEXT_MUTED);
		}
		return top + 15;
	}

	private int cells(ItemPlans.Plan plan, ItemPlans.Summary sum, List<MaxPlan.Step> steps, boolean slim, int left, int top, int inner) {
		int columns = inner >= 520 ? 3 : inner >= 270 ? 2 : 1;
		int cell = (inner - GAP * (columns - 1)) / columns;
		int height = slim ? LINE : TILE;
		for (int i = 0; i < steps.size(); i += columns) {
			MaxPlan.Step opened = null;
			for (int column = 0; column < columns && i + column < steps.size(); column++) {
				MaxPlan.Step step = steps.get(i + column);
				if (step.key.equals(openStep) && !step.options.isEmpty()) {
					opened = step;
				}
				if (graphics != null && ui.visible(top, top + height)) {
					step(plan, sum, step, slim, left + column * (cell + GAP), top, cell, height);
				}
			}
			top += height + (slim ? 2 : GAP);
			if (opened != null) {
				top = options(plan, opened, left, top, inner);
			}
		}
		return top + 6;
	}

	/** What a step is called: enchantments and gemstones by name, stars and the like in the player's language. */
	static String name(MaxPlan.Step step) {
		return step.translated ? tr(step.name) : step.name;
	}

	private static String level(MaxPlan.Step step, int have) {
		if (step.enchant != null) {
			return have > 0 && have < step.need ? Enchants.roman(have) + " › " + step.enchant.roman() : step.enchant.roman();
		}
		return step.need > 1 && !step.key.startsWith("gem:") ? Math.min(have, step.need) + "/" + step.need : "";
	}

	private void step(ItemPlans.Plan plan, ItemPlans.Summary sum, MaxPlan.Step step, boolean slim, int left, int top, int width, int height) {
		int have = step.have(plan.have);
		boolean done = have >= step.need;
		boolean skipped = ItemPlans.skipped(plan, step);
		boolean hovered = inside(left, top, width, height);
		float hover = hover("s" + step.key, hovered);
		int accent = ui.palette().accent();
		int frame = done ? Theme.mix(Theme.LINE, Theme.SUCCESS, 0.45F) : Theme.LINE;
		int fill = done ? Theme.mix(Theme.BG, Theme.SUCCESS, 0.10F) : Theme.BG;
		UiDraw.panel(graphics, left, top, left + width, top + height, 4, Theme.argb(skipped ? 0.4F : 1.0F, Theme.mix(fill, Theme.HOVER, hover * 0.8F)),
				Theme.argb(skipped ? 0.4F : 1.0F, Theme.mix(frame, accent, hover * 0.5F)));

		// The tick: empty, half full while under way, full when done.
		int box = left + 5;
		int boxTop = top + height / 2 - 5;
		int tick = done ? Theme.SUCCESS : Theme.LINE_STRONG;
		UiDraw.roundRect(graphics, box, boxTop, box + 10, boxTop + 10, 2, Theme.argb(skipped ? 0.4F : 1.0F, tick));
		if (done) {
			UiDraw.text(graphics, font, "✔", box + 2, boxTop + 1, 0xFFFFFFFF);
		} else if (skipped) {
			Paint.fill(graphics, box + 2, boxTop + 4, box + 8, boxTop + 6, Theme.argb(0.6F, Theme.TEXT_MUTED));
		} else {
			UiDraw.roundRect(graphics, box + 1, boxTop + 1, box + 9, boxTop + 9, 1, Theme.argb(1.0F, Theme.BG_DEEP));
			if (have > 0) {
				int part = Math.max(2, 8 * have / step.need);
				Paint.fill(graphics, box + 1, boxTop + 9 - part, box + 9, boxTop + 9, Theme.argb(0.8F, accent));
			}
		}
		int textX = box + 15;
		if (!slim) {
			if (step.icon != null) {
				icon(step.icon, textX + 8.0F, top + height / 2.0F, 16.0F, skipped);
			} else {
				graphics.item(typeIcon("BOOK"), textX, top + height / 2 - 8);
			}
			textX += 21;
		}

		// What it costs, at the right.
		MaxPlan.Price price = sum.prices().get(step.key);
		String shown = "";
		int priceColor = Theme.TEXT_MUTED;
		if (skipped && !done) {
			shown = tr("rngdropfx.plan.skipped");
			priceColor = Theme.TEXT_FAINT;
		} else if (price != null) {
			if (price.buys().isEmpty()) {
				shown = tr(step.enchant == null ? "rngdropfx.plan.free" : step.enchant.note().equals("grows") ? "rngdropfx.plan.grows" : "rngdropfx.plan.table");
			} else {
				shown = cost(price.coins(), price.loading(), price.unknown());
				priceColor = price.coins() > 0.0 ? 0xF5C542 : Theme.TEXT_MUTED;
			}
		}
		int priceWidth = font.width(shown);
		int priceX = left + width - 6 - priceWidth;
		boolean overPrice = hovered && price != null && !price.buys().isEmpty() && mouseX >= priceX - 4;
		String level = level(step, have);
		boolean choice = !step.options.isEmpty();
		int nameRoom = (slim ? priceX - 5 : left + width - 6) - textX - (choice ? 10 : 0);
		int color = skipped ? Theme.TEXT_FAINT : done ? Theme.TEXT_MUTED : Theme.TEXT;
		int levelColor = skipped ? Theme.TEXT_FAINT : done ? Theme.SUCCESS : have > 0 ? Theme.WARNING : 0xF2C94C;
		int line = top + 4;
		String name = name(step);
		int nameEnd;
		if (slim) {
			String cut = UiDraw.ellipsize(font, name, nameRoom - font.width(level) - 4);
			if (done && !skipped && MaxEnchants.Mode.parse(RngConfig.get().maxEnchants) != MaxEnchants.Mode.OFF) {
				// Maxed: in the colours it has in the item's own tooltip.
				Component shining = MaxEnchants.color(Component.literal(cut + " " + level), null, top / LINE, MaxEnchants.seconds(), RngConfig.get());
				graphics.text(font, shining, textX, line, Theme.argb(1.0F, color), false);
			} else {
				text(cut, textX, line, color);
				text(level, textX + font.width(cut) + 4, line, levelColor);
			}
			nameEnd = textX + font.width(cut) + 4 + font.width(level);
			text(shown, priceX, line, overPrice ? Theme.TEXT : priceColor);
		} else {
			String below = level.isEmpty() ? gemLevel(step, have) : level;
			if (below.isEmpty()) {
				// Nothing to say under the name: one line in the middle.
				line = top + 9;
				nameRoom -= priceWidth + 5;
			}
			String cut = UiDraw.ellipsize(font, name, nameRoom);
			text(cut, textX, line, color);
			nameEnd = textX + font.width(cut);
			text(below, textX, top + 15, levelColor);
			text(shown, priceX, below.isEmpty() ? line : top + 15, overPrice ? Theme.TEXT : priceColor);
			if (step.need > 1 && step.need <= 15 && !done && !skipped) {
				// One mark per book, star or level.
				int marks = textX + font.width(below) + 5;
				int size = step.need > 10 ? 2 : 3;
				if (marks + step.need * (size + 1) < priceX - 4) {
					for (int i = 0; i < step.need; i++) {
						Paint.fill(graphics, marks + i * (size + 1), top + 17, marks + i * (size + 1) + size, top + 20,
								Theme.argb(1.0F, i < have ? accent : Theme.LINE_STRONG));
					}
				}
			}
		}
		if (skipped && !done) {
			Paint.fill(graphics, textX, line + 4, Math.min(nameEnd, textX + nameRoom), line + 5, Theme.argb(0.6F, Theme.TEXT_FAINT));
		}
		if (choice) {
			boolean overArrow = hovered && mouseX >= nameEnd && mouseX < nameEnd + 13 && mouseY >= line - 4 && mouseY < line + 11;
			text(step.key.equals(openStep) ? "▴" : "▾", nameEnd + 4, line, overArrow ? Theme.TEXT : accent);
			hit(nameEnd, line - 4, 13, 15, button -> openStep = step.key.equals(openStep) ? null : step.key);
		}
		if (price != null && !price.buys().isEmpty() && !skipped) {
			hit(priceX - 4, top, priceWidth + 10, height, button -> {
				if (button == 1) {
					ItemPlans.setSkipped(plan, step, true);
				} else {
					lookUp(price);
				}
			});
		}
		hit(left, top, width, height, button -> {
			if (button == 1) {
				ItemPlans.setSkipped(plan, step, !ItemPlans.skipped(plan, step));
			} else if (Minecraft.getInstance().hasShiftDown()) {
				ItemPlans.advance(plan, step);
			} else {
				ItemPlans.toggle(plan, step);
			}
		});
		if (hovered) {
			tooltip(plan, step, sum, overPrice);
		}
	}

	/** Under a gemstone: whether its slot is open. */
	private static String gemLevel(MaxPlan.Step step, int have) {
		if (!step.key.startsWith("gem:") || step.need < 2 || have >= step.need) {
			return "";
		}
		return tr(have > 0 ? "rngdropfx.plan.slot_open" : "rngdropfx.plan.slot_closed");
	}

	private void icon(String id, float cx, float cy, float size, boolean faint) {
		if (id.equals("ANVIL") || id.startsWith("ESSENCE_")) {
			graphics.item(typeIcon(id.equals("ANVIL") ? id : "STAR"), Math.round(cx - 8.0F), Math.round(cy - 8.0F));
		} else {
			ItemImages.draw(graphics, MaxPlan.nameOf(id), typeIcon("BOOK"), cx, cy, size);
		}
		if (faint) {
			Paint.fill(graphics, Math.round(cx - size / 2.0F), Math.round(cy - size / 2.0F), Math.round(cx + size / 2.0F), Math.round(cy + size / 2.0F),
					Theme.argb(0.6F, Theme.BG));
		}
	}

	/** The options of a step as chips over the whole width. */
	private int options(ItemPlans.Plan plan, MaxPlan.Step step, int left, int top, int inner) {
		int chipX = left + 6;
		int chipY = top + 5;
		List<int[]> places = new ArrayList<>();
		for (MaxPlan.Option option : step.options) {
			int width = font.width(option.name()) + 12;
			if (chipX + width > left + inner - 6 && chipX > left + 6) {
				chipX = left + 6;
				chipY += 18;
			}
			places.add(new int[] {chipX, chipY, width});
			chipX += width + 4;
		}
		int bottom = chipY + 20;
		if (graphics != null) {
			UiDraw.panel(graphics, left, top, left + inner, bottom, 4, Theme.argb(1.0F, Theme.BG_DEEP), Theme.argb(1.0F, Theme.mix(Theme.LINE, ui.palette().accent(), 0.4F)));
			for (int i = 0; i < places.size(); i++) {
				MaxPlan.Option option = step.options.get(i);
				int[] place = places.get(i);
				Rows.drawButton(graphics, font, ui.palette(), place[0], place[1], place[2], 15, option.name(), option.equals(step.option),
						hover("o" + step.key + option.id(), inside(place[0], place[1], place[2], 15)));
				hit(place[0], place[1], place[2], 15, button -> {
					ItemPlans.choose(plan, step, option);
					openStep = null;
				});
			}
		}
		return bottom + GAP;
	}

	private void tooltip(ItemPlans.Plan plan, MaxPlan.Step step, ItemPlans.Summary sum, boolean overPrice) {
		int have = step.have(plan.have);
		boolean done = have >= step.need;
		boolean skipped = ItemPlans.skipped(plan, step);
		List<Component> lines = new ArrayList<>();
		String goal = step.enchant != null ? " " + step.enchant.roman() : step.need > 1 && !step.key.startsWith("gem:") ? " ×" + step.need : "";
		lines.add(line(name(step) + goal, 0xFFFFFF));
		if (done) {
			lines.add(line(tr("rngdropfx.plan.tip.done"), Theme.SUCCESS));
		} else if (skipped) {
			lines.add(line(tr("rngdropfx.plan.tip.skipped"), Theme.TEXT_MUTED));
		} else if (have > 0) {
			lines.add(line(tr("rngdropfx.plan.tip.now", step.enchant != null ? Enchants.roman(have) : have + "/" + step.need), Theme.WARNING));
		}
		if (step.enchant != null) {
			if (!step.enchant.note().isEmpty()) {
				lines.add(line(tr("rngdropfx.enchants.note." + step.enchant.note()), Theme.INFO));
			}
			List<String> conflicts = Enchants.excludes(step.enchant.id());
			if (!conflicts.isEmpty()) {
				List<String> names = new ArrayList<>();
				conflicts.forEach(id -> names.add(Enchants.name(id)));
				lines.add(line(tr("rngdropfx.plan.tip.conflict", String.join(", ", names)), Theme.INFO));
			}
		}
		MaxPlan.Price price = sum.prices().get(step.key);
		if (price != null) {
			for (MaxPlan.Buy buy : price.buys()) {
				lines.add(buyLine(buy));
			}
			if (price.buys().size() > 1) {
				lines.add(line(tr("rngdropfx.plan.tip.total", cost(price.coins(), price.loading(), price.unknown())), 0xF5C542));
			}
		}
		if (overPrice && price != null && command(price) != null) {
			lines.add(Component.translatable("rngdropfx.plan.tip.look_up", "/" + command(price)).withStyle(ChatFormatting.AQUA));
		} else {
			lines.add(line(tr("rngdropfx.plan.tip.keys"), Theme.TEXT_FAINT));
		}
		ui.tooltipLines(lines, mouseX, mouseY);
	}

	/** The command that shows the first thing to buy on its market, or null. */
	private static String command(MaxPlan.Price price) {
		for (MaxPlan.Buy buy : price.buys()) {
			if (!buy.id().equals(ItemUpgrades.COINS)) {
				boolean auction = ItemPrices.quote(buy.id(), null).market() == ItemPrices.Market.AUCTION;
				return (auction ? "ahs " : "bz ") + MaxPlan.nameOf(buy.id());
			}
		}
		return null;
	}

	/** One command per click, as if typed. */
	private void lookUp(MaxPlan.Price price) {
		String command = price == null ? null : command(price);
		if (command != null) {
			CommandKeys.send(Minecraft.getInstance(), command);
		}
	}

	// ----- Clicks -----

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		if (input.contains(mouseX, mouseY)) {
			input.click(ui.font(), mouseX, textLeft);
			ui.focus(input);
			return true;
		}
		for (Hit hit : hits) {
			if (hit.contains(mouseX, mouseY)) {
				ui.clickSound(button == 1 ? 0.8F : 1.1F);
				hit.action().accept(button);
				return true;
			}
		}
		return false;
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		if (input.contains(mouseX, mouseY)) {
			return true;
		}
		for (Hit hit : hits) {
			if (hit.contains(mouseX, mouseY)) {
				return true;
			}
		}
		return false;
	}

	// ----- For the automated client test -----

	/** Looks an item up by name and returns how many steps its plan has. */
	int lookUp(String name) {
		search(name);
		for (Suggestion suggestion : suggestions) {
			if (suggestion.name().equalsIgnoreCase(name)) {
				open(suggestion);
				break;
			}
		}
		ItemPlans.Plan plan = ItemPlans.selected();
		ItemPlans.Summary sum = plan == null || !plan.name.equalsIgnoreCase(name) ? null : ItemPlans.summary(plan, ItemPlans.MARKET);
		return sum == null ? 0 : sum.steps().size();
	}

	void openOptions(String key) {
		openStep = key;
	}
}
