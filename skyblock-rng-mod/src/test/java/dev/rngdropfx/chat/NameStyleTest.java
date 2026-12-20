package dev.rngdropfx.chat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

class NameStyleTest {
	private static final int[] ICE = {0x2B5BD7, 0x8FA8DA, 0xF4F7FF};

	@Test
	void theNameWithItsRank() {
		String text = "[96] [MVP+] Lost_Linus: how do you make your name that way";
		List<int[]> ranges = NameStyle.ranges(text, "Lost_Linus", true);
		assertEquals(1, ranges.size());
		assertEquals("[MVP+] Lost_Linus", text.substring(ranges.get(0)[0], ranges.get(0)[1]));
		List<int[]> nameOnly = NameStyle.ranges(text, "Lost_Linus", false);
		assertEquals("Lost_Linus", text.substring(nameOnly.get(0)[0], nameOnly.get(0)[1]));
	}

	@Test
	void wholeNamesOnly() {
		assertTrue(NameStyle.ranges("[VIP] Lost_Linus2: hi", "Lost_Linus", true).isEmpty());
		assertTrue(NameStyle.ranges("xLost_Linus joined", "Lost_Linus", true).isEmpty());
		// A death line, and a mention by someone else: both are you.
		assertEquals(1, NameStyle.ranges("Lost_Linus was killed by Riftstalker Bloodfiend V.", "Lost_Linus", true).size());
		assertEquals(2, NameStyle.ranges("[MVP++] Lost_Linus: hi Lost_Linus", "Lost_Linus", true).size());
	}

	@Test
	void theGradientRunsFromFirstToLastColour() {
		assertEquals(ICE[0], NameStyle.colorAt(ICE, 0.0F));
		assertEquals(ICE[1], NameStyle.colorAt(ICE, 0.5F));
		assertEquals(ICE[2], NameStyle.colorAt(ICE, 1.0F));
		assertNotEquals(NameStyle.colorAt(null, 0.0F), NameStyle.colorAt(null, 0.5F));
	}

	@Test
	void onlyTheNameChangesColourAndTheTextStays() {
		Component line = Component.empty()
				.append(Component.literal("[MVP").withColor(0x55FFFF))
				.append(Component.literal("+").withColor(0xFF55FF))
				.append(Component.literal("] Lost_Linus").withColor(0x55FFFF))
				.append(Component.literal(": hello").withColor(0xFFFFFF));
		Component styled = NameStyle.apply(line, "Lost_Linus", ICE, true, false);
		assertEquals(line.getString(), styled.getString());
		List<Integer> colors = new ArrayList<>();
		styled.visit((Style style, String text) -> {
			for (int i = 0; i < text.length(); i++) {
				TextColor color = style.getColor();
				colors.add(color == null ? -1 : color.getValue());
			}
			return Optional.empty();
		}, Style.EMPTY);
		// "[MVP+] Lost_Linus" is 17 letters: from dark blue to white.
		assertEquals(ICE[0], colors.get(0));
		assertEquals(ICE[2], colors.get(16));
		// ": hello" keeps its white.
		assertEquals(0xFFFFFF, colors.get(17));
		assertEquals(0xFFFFFF, colors.get(colors.size() - 1));
	}

	@Test
	void aLineWithoutTheNameIsTheSameObject() {
		Component line = Component.literal("[MVP+] ZenithW0lf: i mean yeah but");
		assertSame(line, NameStyle.apply(line, "Lost_Linus", ICE, true, false));
	}

	@Test
	void boldWhenAskedFor() {
		Component styled = NameStyle.apply(Component.literal("Lost_Linus joined."), "Lost_Linus", ICE, false, true);
		boolean[] bold = {false};
		styled.visit((Style style, String text) -> {
			if (text.equals("L")) {
				bold[0] = style.isBold();
			}
			return Optional.empty();
		}, Style.EMPTY);
		assertTrue(bold[0]);
		assertArrayEquals(new int[] {0, 10}, NameStyle.ranges("Lost_Linus joined.", "Lost_Linus", false).get(0));
	}
}
