package dev.rngdropfx.chat;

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

	private static final TextLook PLAIN = new TextLook(ICE, TextFx.Effect.NONE, TextFx.Motion.NONE, 1.0F, false, false, false);
	private static final TextLook RED = new TextLook(new int[] {0xFF0000}, TextFx.Effect.NONE, TextFx.Motion.NONE, 1.0F, false, false, false);

	/** The colour of every letter; -1 for none. */
	private static List<Integer> colors(Component line) {
		List<Integer> colors = new ArrayList<>();
		line.visit((Style style, String text) -> {
			for (int i = 0; i < text.length(); i++) {
				TextColor color = style.getColor();
				colors.add(color == null ? -1 : color.getValue());
			}
			return Optional.empty();
		}, Style.EMPTY);
		return colors;
	}

	private static Component styled(Component line, TextLook name, TextLook rank, TextLook level) {
		return NameStyle.apply(line, "Lost_Linus", new NameStyle.Looks(name, rank, level, rank == name, "", ""));
	}

	@Test
	void theNameWithWhatStandsBeforeIt() {
		String text = "[96] [MVP+] Lost_Linus: how do you make your name that way";
		NameStyle.Place place = NameStyle.places(text, "Lost_Linus").getFirst();
		assertEquals("[96]", text.substring(place.level(), place.levelEnd()));
		assertEquals("[MVP+] Lost_Linus", text.substring(place.rank(), place.end()));
		assertEquals("Lost_Linus", text.substring(place.name(), place.end()));
		// An emblem between the two, no rank, nothing at all.
		place = NameStyle.places("Party > [283] \u2654 [MVP++] Lost_Linus", "Lost_Linus").getFirst();
		assertEquals(8, place.level());
		assertTrue(place.rank() > 0);
		place = NameStyle.places("[283] Lost_Linus", "Lost_Linus").getFirst();
		assertEquals(0, place.level());
		assertEquals(-1, place.rank());
		place = NameStyle.places("[NPC] Kat: hi Lost_Linus", "Lost_Linus").getFirst();
		assertEquals(-1, place.level());
		assertEquals(-1, place.rank());
	}

	@Test
	void wholeNamesOnly() {
		assertTrue(NameStyle.places("[VIP] Lost_Linus2: hi", "Lost_Linus").isEmpty());
		assertTrue(NameStyle.places("xLost_Linus joined", "Lost_Linus").isEmpty());
		// A death line, and a mention by someone else: both are you.
		assertEquals(1, NameStyle.places("Lost_Linus was killed by Riftstalker Bloodfiend V.", "Lost_Linus").size());
		assertEquals(2, NameStyle.places("[MVP++] Lost_Linus: hi Lost_Linus", "Lost_Linus").size());
	}

	@Test
	void theGradientRunsFromFirstToLastColour() {
		assertEquals(ICE[0], TextLook.colorAt(ICE, 0.0F));
		assertEquals(ICE[1], TextLook.colorAt(ICE, 0.5F));
		assertEquals(ICE[2], TextLook.colorAt(ICE, 1.0F));
		assertNotEquals(TextLook.colorAt(null, 0.0F), TextLook.colorAt(null, 0.5F));
	}

	@Test
	void onlyTheNameChangesColourAndTheTextStays() {
		Component line = Component.empty()
				.append(Component.literal("[MVP").withColor(0x55FFFF))
				.append(Component.literal("+").withColor(0xFF55FF))
				.append(Component.literal("] Lost_Linus").withColor(0x55FFFF))
				.append(Component.literal(": hello").withColor(0xFFFFFF));
		Component styled = styled(line, PLAIN, PLAIN, null);
		assertEquals(line.getString(), styled.getString());
		List<Integer> colors = colors(styled);
		// "[MVP+] Lost_Linus" is 17 letters: from dark blue to white.
		assertEquals(ICE[0], colors.get(0));
		assertEquals(ICE[2], colors.get(16));
		// ": hello" keeps its white.
		assertEquals(0xFFFFFF, colors.get(17));
		assertEquals(0xFFFFFF, colors.get(colors.size() - 1));
	}

	@Test
	void everyPartCanHaveALookOfItsOwn() {
		Component line = Component.literal("[283] [MVP+] Lost_Linus").withColor(0x55FFFF);
		List<Integer> colors = colors(styled(line, PLAIN, RED, null));
		// The level stays, the rank is red, the gradient begins with the name.
		assertEquals(0x55FFFF, colors.get(1));
		assertEquals(0xFF0000, colors.get(6));
		assertEquals(0xFF0000, colors.get(11));
		assertEquals(ICE[0], colors.get(13));
		colors = colors(styled(line, PLAIN, null, RED));
		assertEquals(0xFF0000, colors.get(0));
		assertEquals(0x55FFFF, colors.get(6));
	}

	@Test
	void signsStandBesideTheFirstName() {
		Component line = Component.literal("[MVP+] Lost_Linus: hi Lost_Linus").withColor(0x55FFFF);
		Component styled = NameStyle.apply(line, "Lost_Linus", new NameStyle.Looks(PLAIN, PLAIN, null, true, "\u2605", "\u2764"));
		assertEquals("[MVP+] \u2605 Lost_Linus \u2764: hi Lost_Linus", styled.getString());
	}

	@Test
	void aLineWithoutTheNameIsTheSameObject() {
		Component line = Component.literal("[MVP+] ZenithW0lf: i mean yeah but");
		assertSame(line, styled(line, PLAIN, PLAIN, PLAIN));
	}

	@Test
	void boldWhenAskedFor() {
		TextLook look = new TextLook(ICE, TextFx.Effect.NONE, TextFx.Motion.NONE, 1.0F, true, false, false);
		boolean[] bold = {false, true};
		styled(Component.literal("Lost_Linus joined."), look, null, null).visit((Style style, String text) -> {
			bold[0] |= text.equals("L") && style.isBold();
			bold[1] &= !text.equals(" joined.") || !style.isBold();
			return Optional.empty();
		}, Style.EMPTY);
		assertTrue(bold[0] && bold[1]);
	}
}
