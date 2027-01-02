package dev.rngdropfx.gui;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import dev.rngdropfx.gui.Rows.Row;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.stats.Trophies;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import dev.rngdropfx.ui.UiFont;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The rows of the start page: numbers, the newest drops, and tiles that lead to the pages used most. */
final class HomeRows {
	private static final int PAD_X = Rows.PAD_X;
	private static final int PAD_Y = Rows.PAD_Y;

	private HomeRows() {
	}

	/** A number with what it counts. */
	record Figure(String label, Supplier<String> value, int color) {
	}

	/** Large numbers side by side. */
	static final class Figures extends Row {
		private final List<Figure> figures;
		private final String[] values;
		private long readAt;

		Figures(String title, List<Figure> figures) {
			super(title, String.join(" ", figures.stream().map(Figure::label).toList()));
			this.figures = figures;
			this.values = new String[figures.size()];
		}

		private int columns(int width) {
			return width < 300 ? 2 : figures.size();
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			int rows = (figures.size() + columns(width) - 1) / columns(width);
			return PAD_Y * 2 + rows * 36 - 4;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			long now = System.nanoTime();
			if (values[0] == null || now - readAt > 1_000_000_000L) {
				// The album is counted for this: once a second is plenty.
				readAt = now;
				for (int i = 0; i < values.length; i++) {
					values[i] = figures.get(i).value().get();
				}
			}
			Font font = ui.font();
			int columns = columns(w);
			float width = (w - PAD_X * 2) / (float) columns;
			for (int i = 0; i < values.length; i++) {
				int left = x + PAD_X + Math.round(i % columns * width);
				int top = y + PAD_Y + i / columns * 36;
				Figure figure = figures.get(i);
				UiDraw.roundRect(graphics, left, top + 2, left + 2, top + 29, 1, Theme.argb(0.9F, figure.color()));
				Component value = UiFont.title(font, values[i]);
				graphics.text(font, value, left + 8, top + 4, Theme.argb(1.0F, Theme.mix(Theme.TEXT, figure.color(), 0.18F)), false);
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, figure.label(), Math.round(width) - 12), left + 8, top + 20, Theme.argb(1.0F, Theme.TEXT_MUTED));
			}
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** The newest drops of the album as small cards; a click opens the album. */
	static final class Newest extends Row {
		private static final int TILE = 34;
		private static final int GAP = 6;
		private final Runnable open;
		private final float[] hovers = new float[24];
		private List<Trophies.Trophy> newest = List.of();
		private int version = -1;

		Newest(String title, Runnable open) {
			super(title, Component.translatable("rngdropfx.home.no_drops").getString());
			this.open = open;
		}

		private List<Trophies.Trophy> newest() {
			if (version != Trophies.version()) {
				version = Trophies.version();
				newest = Trophies.all().stream().filter(trophy -> !trophy.manual && trophy.item != null && !trophy.item.isBlank())
						.sorted((a, b) -> Long.compare(b.time, a.time)).limit(hovers.length).toList();
			}
			return newest;
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			return newest().isEmpty() ? PAD_Y * 2 + 9 : PAD_Y * 2 + TILE + 2;
		}

		private int at(double mouseX, double mouseY) {
			int count = Math.min(newest().size(), (w - PAD_X * 2 + GAP) / (TILE + GAP));
			int index = (int) Math.floor((mouseX - x - PAD_X) / (TILE + GAP));
			boolean inside = index >= 0 && index < count && mouseX < x + PAD_X + index * (TILE + GAP) + TILE && mouseY >= y + PAD_Y && mouseY < y + PAD_Y + TILE;
			return inside ? index : -1;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			if (newest().isEmpty()) {
				UiDraw.text(graphics, ui.font(), UiDraw.ellipsize(ui.font(), description, w - PAD_X * 2), x + PAD_X, y + PAD_Y, Theme.argb(1.0F, Theme.TEXT_MUTED));
				return;
			}
			int count = Math.min(newest.size(), (w - PAD_X * 2 + GAP) / (TILE + GAP));
			int under = hovered ? at(mouseX, mouseY) : -1;
			for (int i = 0; i < count; i++) {
				Trophies.Trophy trophy = newest.get(i);
				hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 16.0F);
				int left = x + PAD_X + i * (TILE + GAP);
				int top = y + PAD_Y + 1 - Math.round(hovers[i] * 2.0F);
				int color = trophy.color & 0xFFFFFF;
				UiDraw.panel(graphics, left, top, left + TILE, top + TILE, 6, Theme.argb(1.0F, Theme.mix(0x0B0F1B, color, 0.10F + 0.10F * hovers[i])),
						Theme.argb(1.0F, Theme.mix(Theme.LINE_STRONG, color, 0.45F + 0.4F * hovers[i])));
				UiDraw.sheen(graphics, left + 1, top + TILE / 2, left + TILE - 1, top + TILE - 1, 5, Theme.argb(0.22F, color), false);
				ItemImages.draw(graphics, trophy.item, TrophyShelf.fallback(trophy), left + TILE / 2.0F, top + TILE / 2.0F, 22.0F);
				if (under == i) {
					ui.tooltip(Component.literal(trophy.item).withColor(color), mouseX, mouseY);
				}
			}
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			if (at(mouseX, mouseY) < 0) {
				return false;
			}
			ui.clickSound(1.1F);
			open.run();
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return at(mouseX, mouseY) >= 0;
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	/** A way to another page. */
	record Way(String label, String text, ItemStack icon, int color, Runnable open) {
	}

	/** Ways to other pages as tiles with an icon. */
	static final class Ways extends Row {
		private static final int HEIGHT = 36;
		private static final int GAP = 6;
		private final Supplier<List<Way>> maker;
		private List<Way> ways;
		private final float[] hovers = new float[16];

		Ways(String title, Supplier<List<Way>> maker) {
			super(title, "");
			this.maker = maker;
		}

		private List<Way> ways() {
			return ways == null ? ways = maker.get() : ways;
		}

		@Override
		String searchText() {
			// The pages themselves are found already.
			return "";
		}

		private static int columns(int width) {
			return Math.max(1, Math.min(3, (width - PAD_X * 2 + GAP) / (118 + GAP)));
		}

		@Override
		int height(RngMenuScreen ui, int width) {
			int rows = (ways().size() + columns(width) - 1) / columns(width);
			return PAD_Y * 2 + 2 + rows * (HEIGHT + GAP) - GAP;
		}

		@Override
		String problem(RngMenuScreen ui, int width) {
			int room = (width - PAD_X * 2 + GAP) / columns(width) - GAP - 38;
			for (Way way : ways()) {
				if (ui.font().width(way.label()) > room) {
					return "the tile " + way.label() + " is wider than " + room;
				}
			}
			return null;
		}

		private int at(double mouseX, double mouseY) {
			int columns = columns(w);
			float width = (w - PAD_X * 2 + GAP) / (float) columns;
			for (int i = 0; i < ways().size(); i++) {
				float left = x + PAD_X + i % columns * width;
				int top = y + PAD_Y + 1 + i / columns * (HEIGHT + GAP);
				if (mouseX >= left && mouseX < left + width - GAP && mouseY >= top && mouseY < top + HEIGHT) {
					return i;
				}
			}
			return -1;
		}

		@Override
		void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
			Font font = ui.font();
			int columns = columns(w);
			float width = (w - PAD_X * 2 + GAP) / (float) columns;
			int under = hovered ? at(mouseX, mouseY) : -1;
			for (int i = 0; i < ways().size(); i++) {
				Way way = ways.get(i);
				hovers[i] = UiDraw.approach(hovers[i], under == i ? 1.0F : 0.0F, ui.dt(), 14.0F);
				float hover = hovers[i];
				int left = Math.round(x + PAD_X + i % columns * width);
				int right = Math.round(x + PAD_X + (i % columns + 1) * width) - GAP;
				int top = y + PAD_Y + 1 + i / columns * (HEIGHT + GAP) - Math.round(hover * 2.0F);
				if (hover > 0.01F) {
					UiDraw.shadow(graphics, left, top, right, top + HEIGHT, 6, 0.5F * hover);
				}
				UiDraw.panel(graphics, left, top, right, top + HEIGHT, 6, Theme.argb(1.0F, Theme.mix(0x0E1322, way.color(), 0.05F + 0.10F * hover)),
						Theme.argb(1.0F, Theme.mix(Theme.LINE_STRONG, way.color(), 0.15F + 0.6F * hover)));
				// The colour of the page shines in from the side of its icon.
				Paint.fillAcross(graphics, left + 1, top + 2, left + 1 + (right - left) * 0.6F, top + HEIGHT - 2, Theme.argb(0.16F + 0.14F * hover, way.color()),
						Theme.argb(0.0F, way.color()));
				UiDraw.roundRect(graphics, left + 7, top + 7, left + 29, top + 29, 5, Theme.argb(0.30F + 0.2F * hover, way.color()));
				if (way.icon().isEmpty()) {
					UiDraw.circle(graphics, left + 18.0F, top + 18.0F, 4.0F, Theme.argb(1.0F, way.color()));
				} else {
					graphics.item(way.icon(), left + 10, top + 10);
				}
				int room = right - left - 38;
				graphics.text(font, UiFont.bold(font, way.label()), left + 35, top + 8, Theme.argb(1.0F, Theme.TEXT), false);
				UiDraw.text(graphics, font, UiDraw.ellipsize(font, way.text(), room), left + 35, top + 20, Theme.argb(1.0F, Theme.TEXT_MUTED));
			}
		}

		@Override
		boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
			int index = at(mouseX, mouseY);
			if (index < 0 || button != 0) {
				return false;
			}
			ui.clickSound(1.1F);
			ways().get(index).open().run();
			return true;
		}

		@Override
		boolean clickableAt(double mouseX, double mouseY) {
			return at(mouseX, mouseY) >= 0;
		}

		@Override
		boolean highlights() {
			return false;
		}
	}

	static String number(long value) {
		return String.format(Locale.ROOT, "%,d", value).replace(',', '.');
	}
}
