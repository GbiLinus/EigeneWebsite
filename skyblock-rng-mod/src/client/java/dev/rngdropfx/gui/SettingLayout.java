package dev.rngdropfx.gui;

import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;

import dev.rngdropfx.ui.Lines;

/**
 * Where the title, the description and the control of a setting stand in its row, seen from the row's top. The texts are
 * always shown whole: where a wide control leaves them too little room, it gives way.
 *
 * @param title the title, in one line or two
 * @param text the description, line by line
 */
record SettingLayout(Place place, List<String> title, List<String> text, int height, int titleTop, int textTop, int controlTop) {
	enum Place {
		/** The control on the right, half way down, and all texts beside it. */
		BESIDE,
		/** The control on the right of the title, and the description under both over the whole width. */
		BESIDE_TITLE,
		/** The texts over the whole width, and the control under them. */
		UNDER
	}

	/** Between two lines of text, from top to top. */
	static final int LINE = 10;
	/** Between a text and the control on its right. */
	static final int GAP = 14;
	/** Between the texts and a control under them. */
	private static final int GAP_UNDER = 6;
	/** A description of up to this many lines stands beside its control. */
	private static final int MOST_BESIDE = 3;
	/** More lines than any description needs in the narrowest window. */
	private static final int MOST = 12;

	/**
	 * @param measure how wide a text is
	 * @param texts everything the description can say, so the control does not move away under the player's mouse when a
	 *        click changes the description
	 * @param text what it says now
	 * @param width of the row
	 * @param control width of the control in one piece
	 * @param controlHeight how high the control is if it may be so wide at most; asked once, for the room it gets
	 */
	static SettingLayout of(ToIntFunction<String> measure, String title, List<String> texts, String text, int width, int control,
			IntUnaryOperator controlHeight) {
		int room = room(width);
		int beside = room - control - GAP;
		List<String> titles = Lines.wrap(measure, title, beside, 2);
		Place place = Place.UNDER;
		if (beside > 0 && Lines.whole(title, titles)) {
			boolean allFit = texts.stream().allMatch(one -> Lines.whole(one, Lines.wrap(measure, one, beside, MOST_BESIDE)));
			place = allFit ? Place.BESIDE : Place.BESIDE_TITLE;
		}
		if (place == Place.UNDER) {
			titles = Lines.wrap(measure, title, room, 2);
		}
		List<String> lines = Lines.wrap(measure, text, place == Place.BESIDE ? beside : room, MOST);
		int titleHeight = Math.max(1, titles.size()) * LINE - 1;
		int textHeight = lines.size() * LINE - 1;
		int high = controlHeight.applyAsInt(place == Place.UNDER ? room : control);
		return switch (place) {
			case BESIDE -> {
				int texted = titleHeight + (lines.isEmpty() ? 0 : 3 + textHeight);
				int height = Math.max(texted, high) + Rows.PAD_Y * 2 + (lines.isEmpty() ? 2 : 0);
				int titleTop = lines.isEmpty() ? (height - titleHeight + 1) / 2 : Rows.PAD_Y;
				yield new SettingLayout(place, titles, lines, height, titleTop, titleTop + titleHeight + 3, (height - high) / 2);
			}
			case BESIDE_TITLE -> {
				int head = Math.max(titleHeight, high);
				int textTop = Rows.PAD_Y + head + 4;
				yield new SettingLayout(place, titles, lines, textTop + textHeight + Rows.PAD_Y, Rows.PAD_Y + (head - titleHeight + 1) / 2, textTop,
						Rows.PAD_Y + (head - high) / 2);
			}
			case UNDER -> {
				int textTop = Rows.PAD_Y + titleHeight + 3;
				int controlTop = (lines.isEmpty() ? Rows.PAD_Y + titleHeight : textTop + textHeight) + GAP_UNDER;
				yield new SettingLayout(place, titles, lines, controlTop + high + Rows.PAD_Y, Rows.PAD_Y, textTop, controlTop);
			}
		};
	}

	/** How wide the texts and the control of a row may be. */
	static int room(int width) {
		return width - Rows.PAD_X * 2;
	}
}
