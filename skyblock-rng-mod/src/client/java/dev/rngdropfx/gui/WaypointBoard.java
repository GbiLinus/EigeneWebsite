package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import dev.rngdropfx.waypoints.Regions;
import dev.rngdropfx.waypoints.Route;
import dev.rngdropfx.waypoints.RouteCode;
import dev.rngdropfx.waypoints.Waypoint;
import dev.rngdropfx.waypoints.WaypointGuide;
import dev.rngdropfx.waypoints.Waypoints;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The player's routes: buttons for a new one or one from the clipboard, then each route as a card with its region, a switch
 * and, folded out, what it is like and its points, which can be named, moved and taken away.
 */
final class WaypointBoard extends Rows.Row {
	private static final int TOP = 26;
	private static final int HEADER = 22;
	private static final int CHIP = 16;
	private static final int CHIP_GAP = 4;
	private static final int POINT = 14;
	private static final int GAP = 6;
	private static final long SAID = 5000L;
	private static final long ARMED = 3000L;
	/** The points' name starts here, behind the number. */
	private static final int NAME_LEFT = 38;

	/** One button or swatch of a card, from the card's left top. */
	private record Chip(String key, int x, int y, int w, String label, boolean lit, int swatch, String tip, Runnable act) {
		boolean contains(double px, double py) {
			return px >= x && px < x + w && py >= y && py < y + CHIP;
		}
	}

	private final TextInput input;
	private String editing = "";
	/** The point whose name is being written; -1 for the name of the route. */
	private int editingPoint = -1;
	private int inputLeft;
	private boolean hereOnly;
	/** The route whose region is being chosen. */
	private String picking = "";
	private String deleteArmed = "";
	private long deleteArmedAt;
	private String said = "";
	private boolean saidWell;
	private long saidAt;
	private RngMenuScreen owner;
	private final Map<String, Float> hovers = new HashMap<>();
	private final int[][] buttons = new int[3][3];

	WaypointBoard(String title) {
		super(title, "");
		input = new TextInput(Waypoints.NAME, codePoint -> codePoint >= 32 && codePoint != 127 && codePoint != '§', this::typed);
		input.onSubmit = this::submit;
	}

	private static String tr(String key, Object... args) {
		return Component.translatable("rngdropfx.waypoints." + key, args).getString();
	}

	@Override
	String searchText() {
		StringBuilder text = new StringBuilder(super.searchText()).append(" waypoint wegpunkt route strecke mining koordinaten coordinates import");
		for (Route route : Waypoints.all()) {
			text.append(' ').append(route.name.toLowerCase(Locale.ROOT)).append(' ').append(Regions.name(route.region).toLowerCase(Locale.ROOT));
		}
		return text.toString();
	}

	@Override
	TextInput input() {
		return input;
	}

	@Override
	boolean highlights() {
		return false;
	}

	private List<Route> routes() {
		if (!hereOnly) {
			return Waypoints.all();
		}
		WaypointGuide guide = WaypointGuide.INSTANCE;
		return Waypoints.all().stream().filter(route -> route.region.equals(guide.region())).toList();
	}

	// ----- Layout -----

	@Override
	int height(RngMenuScreen ui, int width) {
		int height = TOP + (saying() ? 14 : 0);
		List<Route> routes = routes();
		if (routes.isEmpty()) {
			return height + Rows.wrap(ui.font(), emptyText(), width - 2 * Rows.PAD_X, 4).size() * 10 + 10;
		}
		for (Route route : routes) {
			height += cardHeight(ui.font(), route, width - 8) + GAP;
		}
		return height + 2;
	}

	private String emptyText() {
		return tr(hereOnly && !Waypoints.all().isEmpty() ? "none_here" : "none");
	}

	private boolean saying() {
		return !said.isEmpty() && System.currentTimeMillis() - saidAt < SAID;
	}

	private void say(boolean well, String text) {
		said = text;
		saidWell = well;
		saidAt = System.currentTimeMillis();
	}

	private int cardHeight(Font font, Route route, int width) {
		if (!route.open) {
			return HEADER;
		}
		return pointsTop(chips(font, route, width)) + Math.max(1, route.points.size()) * POINT + 5;
	}

	private static int pointsTop(List<Chip> chips) {
		return chips.getLast().y + CHIP + 6;
	}

	/** Everything that can be set about a folded out route, in as many lines as it needs. */
	private List<Chip> chips(Font font, Route route, int width) {
		WaypointGuide guide = WaypointGuide.INSTANCE;
		boolean here = route.belongsTo(guide.region(), guide.zone());
		List<Chip> out = new ArrayList<>();
		chip(out, font, width, "region", tr("region", Regions.name(route.region)), route.id.equals(picking), tr("region.tip"), () -> picking = route.id.equals(picking) ? "" : route.id);
		if (route.id.equals(picking)) {
			for (String region : Regions.choices(route.region)) {
				chip(out, font, width, "region:" + region, Regions.name(region), region.equals(route.region), "", () -> {
					route.zone = region.equals(route.region) ? route.zone : "";
					route.region = region;
					picking = "";
					Waypoints.changed();
				});
			}
			line(out);
		}
		// The part of the region: only the one you stand in can be named.
		boolean inRegion = route.region.equals(guide.region()) && !guide.zone().isEmpty();
		if (!route.zone.isEmpty() || inRegion) {
			chip(out, font, width, "zone", route.zone.isEmpty() ? tr("zone.all") : tr("zone.only", route.zone), !route.zone.isEmpty(),
					route.zone.isEmpty() ? tr("zone.tip", guide.zone()) : tr("zone.off_tip"), () -> {
						route.zone = route.zone.isEmpty() ? guide.zone() : "";
						Waypoints.changed();
					});
		}
		chip(out, font, width, "numbered", tr(route.numbered ? "numbered" : "places"), route.numbered, tr("numbered.tip"), () -> {
			route.numbered = !route.numbered;
			Waypoints.changed();
		});
		if (route.numbered) {
			chip(out, font, width, "loop", tr(route.loop ? "loop" : "one_way"), route.loop, tr("loop.tip"), () -> {
				route.loop = !route.loop;
				Waypoints.changed();
			});
		}
		if (out.getLast().x + out.getLast().w + Route.COLORS.length * (CHIP + CHIP_GAP) > width - 8) {
			line(out);
		}
		for (int color : Route.COLORS) {
			place(out, width, CHIP, "color" + color, "", color == route.color, color, "", () -> {
				route.color = color;
				Waypoints.changed();
			});
		}
		line(out);
		if (here) {
			chip(out, font, width, "put", tr("put"), false, tr("put.tip"), () -> {
				guide.choose(route);
				Component result = guide.put(Minecraft.getInstance(), "");
				say(true, result.getString());
			});
			boolean recording = guide.recording() == route;
			chip(out, font, width, "record", tr(recording ? "record_stop" : "record"), recording, tr("record.tip"), () -> say(true, guide.toggleRecording(route).getString()));
		}
		if (!route.points.isEmpty()) {
			chip(out, font, width, "copy", tr("copy"), false, tr("copy.tip"), () -> {
				Minecraft.getInstance().keyboardHandler.setClipboard(RouteCode.export(route));
				say(true, tr("copied", route.name));
			});
		}
		if (route.numbered && route.points.size() > 1) {
			chip(out, font, width, "turn", tr("turn"), false, tr("turn.tip"), () -> {
				java.util.Collections.reverse(route.points);
				Waypoints.changed();
			});
		}
		if (out.getLast().w == 0) {
			out.removeLast();
		}
		return out;
	}

	private static void chip(List<Chip> out, Font font, int width, String key, String label, boolean lit, String tip, Runnable act) {
		place(out, width, Math.min(width - 16, font.width(label) + 12), key, label, lit, -1, tip, act);
	}

	private static void place(List<Chip> out, int width, int w, String key, String label, boolean lit, int swatch, String tip, Runnable act) {
		int x = 8;
		int y = HEADER + 3;
		if (!out.isEmpty()) {
			Chip last = out.getLast();
			x = last.w == 0 ? 8 : last.x + last.w + CHIP_GAP;
			y = last.w == 0 ? last.y + CHIP + CHIP_GAP : last.y;
			if (last.w == 0) {
				out.removeLast();
			} else if (x + w > width - 8) {
				x = 8;
				y += CHIP + CHIP_GAP;
			}
		}
		out.add(new Chip(key, x, y, w, label, lit, swatch, tip, act));
	}

	/** What comes next starts a new line. */
	private static void line(List<Chip> out) {
		out.add(new Chip("", 8, out.getLast().y, 0, "", false, -1, "", null));
	}

	// ----- Drawing -----

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		owner = ui;
		Font font = ui.font();
		String[] labels = {tr("new"), tr("import"), tr(hereOnly ? "filter_here" : "filter_all")};
		int buttonX = x + Rows.PAD_X;
		for (int i = 0; i < labels.length; i++) {
			int width = Rows.buttonWidth(font, labels[i]);
			if (i == 2) {
				buttonX = Math.max(buttonX, x + w - Rows.PAD_X - width);
			}
			buttons[i] = new int[] {buttonX, y + 5, width};
			boolean over = hovered && overButton(i, mouseX, mouseY);
			Rows.drawButton(graphics, font, ui.palette(), buttonX, y + 5, width, 16, labels[i], i == 0, hover("button" + i, over, ui));
			if (over && i == 1) {
				ui.tooltip(Component.translatable("rngdropfx.waypoints.import.tip"), mouseX, mouseY);
			}
			buttonX += width + CHIP_GAP;
		}
		int top = y + TOP;
		if (saying()) {
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, said, w - 2 * Rows.PAD_X), x + Rows.PAD_X, top + 1, Theme.argb(1.0F, saidWell ? Theme.SUCCESS : Theme.WARNING));
			top += 14;
		}
		List<Route> routes = routes();
		if (routes.isEmpty()) {
			for (String line : Rows.wrap(font, emptyText(), w - 2 * Rows.PAD_X, 4)) {
				UiDraw.text(graphics, font, line, x + Rows.PAD_X, top + 4, Theme.argb(1.0F, Theme.TEXT_MUTED));
				top += 10;
			}
		}
		boolean inputShown = false;
		for (Route route : routes) {
			int height = cardHeight(font, route, w - 8);
			if (top < ui.height && top + height > 0) {
				inputShown |= card(graphics, ui, font, route, top, height, mouseX, mouseY, hovered);
			}
			top += height + GAP;
		}
		if (!inputShown && input.isFocused()) {
			ui.focus(null);
		}
	}

	/** @return true if the text field stands in this card */
	private boolean card(GuiGraphicsExtractor graphics, RngMenuScreen ui, Font font, Route route, int top, int height, int mouseX, int mouseY, boolean hovered) {
		WaypointGuide guide = WaypointGuide.INSTANCE;
		int left = x + 4;
		int right = x + w - 4;
		boolean here = route.shownIn(guide.region(), guide.zone());
		UiDraw.panel(graphics, left, top, right, top + height, 5, Theme.argb(1.0F, Theme.TILE), Theme.argb(1.0F, Theme.LINE));
		UiDraw.roundRect(graphics, left, top + 4, left + 2, top + HEADER - 4, 1, Theme.argb(route.shown ? 1.0F : 0.35F, route.color));
		boolean overHeader = hovered && mouseX >= left && mouseX < right && mouseY >= top && mouseY < top + HEADER;
		float open = UiDraw.approach(hovers.getOrDefault("open" + route.id, route.open ? 1.0F : 0.0F), route.open ? 1.0F : 0.0F, ui.dt(), 16.0F);
		hovers.put("open" + route.id, open);
		RngMenuScreen.foldArrow(graphics, left + 7, top + 8, open, Theme.argb(1.0F, overHeader && mouseX < left + 36 ? Theme.TEXT : Theme.TEXT_MUTED));
		graphics.item(Stacks.of(Regions.icon(route.region)), left + 17, top + 3);

		int deleteX = right - 16;
		int switchX = deleteX - 32;
		String count = tr(route.points.size() == 1 ? "point" : "points", route.points.size());
		int countX = switchX - 8 - font.width(count);
		String place = Regions.name(route.region) + (route.zone.isEmpty() ? "" : " · " + route.zone);
		int room = countX - (left + 37) - 8;
		int placeWidth = font.width(place) + 10;
		boolean showPlace = room - placeWidth > Math.min(90, font.width(route.name));
		int placeX = countX - 8 - font.width(place);
		int nameRoom = showPlace ? placeX - 12 - (left + 37) : room;
		boolean inputShown = false;
		if (route.id.equals(editing) && editingPoint < 0 && input.isFocused()) {
			inputShown = true;
			field(graphics, ui, font, left + 35, top + 3, Math.max(60, nameRoom + 2), route.name);
		} else {
			boolean overName = overHeader && mouseX >= left + 36 && mouseX < left + 37 + nameRoom;
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, route.name, nameRoom), left + 37, top + 7,
					Theme.argb(1.0F, !route.shown ? Theme.TEXT_FAINT : overName ? ui.palette().text() : Theme.TEXT));
		}
		if (showPlace) {
			UiDraw.circle(graphics, placeX - 5.0F, top + 11.0F, 2.0F, Theme.argb(1.0F, here ? Theme.SUCCESS : Regions.color(route.region)));
			UiDraw.text(graphics, font, place, placeX, top + 7, Theme.argb(1.0F, here ? Theme.SUCCESS : Theme.TEXT_MUTED));
		}
		UiDraw.text(graphics, font, count, countX, top + 7, Theme.argb(1.0F, Theme.TEXT_MUTED));
		float on = UiDraw.approach(hovers.getOrDefault("on" + route.id, route.shown ? 1.0F : 0.0F), route.shown ? 1.0F : 0.0F, ui.dt(), 18.0F);
		hovers.put("on" + route.id, on);
		boolean overSwitch = overHeader && mouseX >= switchX - 2 && mouseX < switchX + 26;
		Rows.drawSwitch(graphics, ui.palette(), switchX, top + 5, 24, 12, on, hover("switch" + route.id, overSwitch, ui));
		boolean overDelete = overHeader && mouseX >= deleteX;
		boolean armed = armed(route);
		UiDraw.text(graphics, font, "✕", deleteX + 3, top + 7, Theme.argb(1.0F, armed ? Theme.DANGER : overDelete ? Theme.TEXT : Theme.TEXT_FAINT));
		if (overDelete) {
			ui.tooltip(Component.translatable(armed ? "rngdropfx.waypoints.delete_sure" : "rngdropfx.waypoints.delete"), mouseX, mouseY);
		}
		if (!route.open) {
			return inputShown;
		}

		List<Chip> chips = chips(font, route, w - 8);
		for (Chip chip : chips) {
			boolean over = hovered && chip.contains(mouseX - left, mouseY - top);
			float hover = hover(route.id + chip.key, over, ui);
			if (chip.swatch >= 0) {
				int inset = chip.lit ? 1 : 3;
				if (chip.lit || hover > 0.01F) {
					UiDraw.roundBorder(graphics, left + chip.x, top + chip.y, left + chip.x + chip.w, top + chip.y + CHIP, 4, Theme.argb(chip.lit ? 1.0F : hover * 0.6F, 0xFFFFFF));
				}
				UiDraw.roundRect(graphics, left + chip.x + inset + 1, top + chip.y + inset + 1, left + chip.x + chip.w - inset - 1, top + chip.y + CHIP - inset - 1, 3,
						Theme.argb(1.0F, chip.swatch));
			} else {
				Rows.drawButton(graphics, font, ui.palette(), left + chip.x, top + chip.y, chip.w, CHIP, chip.label, chip.lit, hover);
			}
			if (over && !chip.tip.isEmpty()) {
				ui.tooltip(Component.literal(chip.tip), mouseX, mouseY);
			}
		}

		int rowY = top + pointsTop(chips);
		Paint.fill(graphics, left + 8, rowY - 3, right - 8, rowY - 2, Theme.argb(1.0F, Theme.LINE));
		if (route.points.isEmpty()) {
			String key = dev.rngdropfx.RngDropFxClient.waypointKeyName();
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, key.isEmpty() ? tr("empty") : tr("empty_key", key), right - left - 20), left + 10, rowY + 3, Theme.argb(1.0F, Theme.TEXT_FAINT));
			return inputShown;
		}
		int next = here && route.numbered ? guide.next(route) : -1;
		for (int i = 0; i < route.points.size(); i++, rowY += POINT) {
			if (rowY + POINT < 0 || rowY > ui.height) {
				continue;
			}
			inputShown |= pointRow(graphics, ui, font, route, i, rowY, i == next, mouseX, mouseY, hovered);
		}
		return inputShown;
	}

	private boolean pointRow(GuiGraphicsExtractor graphics, RngMenuScreen ui, Font font, Route route, int index, int rowY, boolean next, int mouseX, int mouseY, boolean hovered) {
		int left = x + 4;
		int right = x + w - 4;
		Waypoint point = route.points.get(index);
		boolean over = hovered && mouseX >= left && mouseX < right && mouseY >= rowY && mouseY < rowY + POINT;
		if (over || next) {
			Paint.fill(graphics, left + 2, rowY, right - 2, rowY + POINT, over ? Theme.argb(0.6F, Theme.HOVER) : Theme.argb(0.12F, route.color));
		}
		String number = route.numbered ? String.valueOf(index + 1) : "•";
		int tile = Math.max(18, font.width(number) + 8);
		UiDraw.roundRect(graphics, left + 8, rowY + 1, left + 8 + tile, rowY + POINT - 1, 3, Theme.argb(next ? 1.0F : 0.28F, route.color));
		UiDraw.text(graphics, font, number, left + 8 + (tile - font.width(number)) / 2, rowY + 3,
				Theme.argb(1.0F, next ? Theme.luminance(route.color) > 0.45F ? 0x0B0F18 : 0xFFFFFF : Theme.TEXT));
		String spot = point.x + " " + point.y + " " + point.z;
		int spotX = right - 52 - font.width(spot);
		int nameX = left + NAME_LEFT;
		boolean inputShown = false;
		if (route.id.equals(editing) && editingPoint == index && input.isFocused()) {
			inputShown = true;
			field(graphics, ui, font, nameX - 4, rowY - 1, Math.max(50, spotX - nameX - 4), tr("name"));
		} else {
			boolean overName = over && mouseX >= nameX && mouseX < spotX;
			String name = point.name.isEmpty() ? over ? tr("name") : "" : point.name;
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, name, spotX - nameX - 8), nameX, rowY + 3,
					Theme.argb(1.0F, point.name.isEmpty() ? Theme.TEXT_FAINT : overName ? ui.palette().text() : Theme.TEXT_SUB));
		}
		UiDraw.text(graphics, font, spot, spotX, rowY + 3, Theme.argb(1.0F, Theme.TEXT_MUTED));
		if (over) {
			String[] signs = {"▴", "▾", "×"};
			for (int i = 0; i < signs.length; i++) {
				boolean can = i == 2 || i == 0 && index > 0 || i == 1 && index < route.points.size() - 1;
				boolean overSign = signAt(mouseX) == i;
				UiDraw.text(graphics, font, signs[i], right - 44 + i * 14, rowY + 3, Theme.argb(can ? 1.0F : 0.3F, overSign && can ? i == 2 ? Theme.DANGER : Theme.TEXT : Theme.TEXT_FAINT));
			}
		}
		return inputShown;
	}

	/** Up, down or away: which of the three signs at the end of a point's line is here; -1 for none. */
	private int signAt(double mouseX) {
		int in = (int) Math.floor((mouseX - (x + w - 4 - 48)) / 14.0);
		return in >= 0 && in < 3 ? in : -1;
	}

	private void field(GuiGraphicsExtractor graphics, RngMenuScreen ui, Font font, int left, int top, int width, String placeholder) {
		input.x = left;
		input.y = top;
		input.width = width;
		input.height = 15;
		inputLeft = input.render(graphics, font, ui.palette(), ui.dt(), true, placeholder, "", false, false);
	}

	private float hover(String key, boolean over, RngMenuScreen ui) {
		float value = UiDraw.approach(hovers.getOrDefault(key, 0.0F), over ? 1.0F : 0.0F, ui.dt(), 16.0F);
		hovers.put(key, value);
		return value;
	}

	private boolean armed(Route route) {
		return route.id.equals(deleteArmed) && System.currentTimeMillis() - deleteArmedAt < ARMED;
	}

	// ----- Writing -----

	private void edit(RngMenuScreen ui, Route route, int point) {
		editing = route.id;
		editingPoint = point;
		input.setValue(point < 0 ? route.name : route.points.get(point).name);
		ui.focus(input);
	}

	/** Names are taken over letter by letter: closing the menu loses nothing. */
	private void typed(String text) {
		Route route = Waypoints.find(editing);
		if (route == null) {
			return;
		}
		if (editingPoint >= 0 && editingPoint < route.points.size()) {
			route.points.get(editingPoint).name = text.trim();
		} else if (editingPoint < 0 && !text.isBlank()) {
			route.name = text.trim();
		}
		Waypoints.changed();
	}

	/** Enter goes on to the name of the next point. */
	private void submit() {
		Route route = Waypoints.find(editing);
		if (route != null && owner != null && editingPoint >= 0 && editingPoint + 1 < route.points.size()) {
			edit(owner, route, editingPoint + 1);
		}
	}

	// ----- Clicks -----

	private boolean overButton(int index, double mouseX, double mouseY) {
		int[] box = buttons[index];
		return mouseX >= box[0] && mouseX < box[0] + box[2] && mouseY >= box[1] && mouseY < box[1] + 16;
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		return mouseY >= y && mouseY < y + h && (mouseY >= y + TOP || overButton(0, mouseX, mouseY) || overButton(1, mouseX, mouseY) || overButton(2, mouseX, mouseY));
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		owner = ui;
		if (input.isFocused() && input.contains(mouseX, mouseY)) {
			input.click(ui.font(), mouseX, inputLeft);
			return true;
		}
		if (overButton(0, mouseX, mouseY)) {
			ui.clickSound(1.2F);
			add(ui);
			return true;
		}
		if (overButton(1, mouseX, mouseY)) {
			ui.clickSound(1.1F);
			take(Minecraft.getInstance().keyboardHandler.getClipboard());
			return true;
		}
		if (overButton(2, mouseX, mouseY)) {
			hereOnly = !hereOnly;
			ui.clickSound(1.0F);
			return true;
		}
		int top = y + TOP + (saying() ? 14 : 0);
		for (Route route : routes()) {
			int height = cardHeight(ui.font(), route, w - 8);
			if (mouseY >= top && mouseY < top + height) {
				clickCard(ui, route, mouseX, mouseY - top);
				return true;
			}
			top += height + GAP;
		}
		return false;
	}

	private void clickCard(RngMenuScreen ui, Route route, double mouseX, double down) {
		int left = x + 4;
		int right = x + w - 4;
		if (down < HEADER) {
			if (mouseX >= right - 16) {
				if (armed(route)) {
					Waypoints.delete(route);
					deleteArmed = "";
					ui.clickSound(0.7F);
				} else {
					deleteArmed = route.id;
					deleteArmedAt = System.currentTimeMillis();
					ui.clickSound(0.9F);
				}
			} else if (mouseX >= right - 50) {
				route.shown = !route.shown;
				Waypoints.changed();
				ui.clickSound(route.shown ? 1.15F : 0.9F);
			} else if (mouseX >= left + 36 && route.open) {
				edit(ui, route, -1);
			} else {
				route.open = !route.open;
				WaypointGuide.INSTANCE.choose(route);
				Waypoints.changed();
				ui.clickSound(1.0F);
			}
			return;
		}
		List<Chip> chips = chips(ui.font(), route, w - 8);
		for (Chip chip : chips) {
			if (chip.contains(mouseX - left, down)) {
				ui.clickSound(1.05F);
				chip.act.run();
				return;
			}
		}
		int index = (int) Math.floor((down - pointsTop(chips)) / POINT);
		if (index < 0 || index >= route.points.size()) {
			return;
		}
		switch (signAt(mouseX)) {
			case 0 -> Waypoints.movePoint(route, index, index - 1);
			case 1 -> Waypoints.movePoint(route, index, index + 1);
			case 2 -> {
				ui.focus(null);
				Waypoints.removePoint(route, index);
			}
			default -> {
				edit(ui, route, index);
				return;
			}
		}
		ui.clickSound(0.95F);
	}

	/** A new route for the region you are in; where that is not known, for one to be chosen. */
	private void add(RngMenuScreen ui) {
		WaypointGuide guide = WaypointGuide.INSTANCE;
		boolean known = !guide.region().isEmpty();
		Route route = guide.create(known ? guide.region() : Regions.choices("").getFirst());
		if (route == null) {
			say(false, tr("say.too_many"));
			return;
		}
		hereOnly &= known;
		picking = known ? "" : route.id;
		edit(ui, route, -1);
	}

	/** Takes in a route from a text. */
	void take(String text) {
		String region = WaypointGuide.INSTANCE.region();
		Route read = RouteCode.read(text, tr("imported_name"), region.isEmpty() ? Regions.choices("").getFirst() : region);
		if (read == null) {
			say(false, tr("import_failed"));
			return;
		}
		if (Waypoints.add(read) == null) {
			say(false, tr("say.too_many"));
			return;
		}
		hereOnly &= read.region.equals(region);
		read.open = read.points.size() <= 40;
		say(true, tr("imported", read.name, read.points.size(), Regions.name(read.region)));
	}
}
