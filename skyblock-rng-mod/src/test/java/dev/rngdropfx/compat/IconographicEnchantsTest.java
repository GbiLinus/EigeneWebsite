package dev.rngdropfx.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.rngdropfx.chat.LookSettings;
import dev.rngdropfx.chat.TextFx;
import dev.rngdropfx.chat.TextLook;
import dev.rngdropfx.config.RngConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.Test;

class IconographicEnchantsTest {
	/** An enchantment built like Iconographic does it: the name, a gap, a plate in pieces, the level on it, the plate's end. */
	private static Component enchant() {
		return enchant("VII");
	}

	private static Component enchant(String level) {
		return Component.literal("Smite").withColor(0x459BFF).append(Component.literal("\uE917"))
				.append(Component.literal("\uE900\uE910\uE903\uE913").withColor(0xFF9000)
						.append(Component.literal(level).withStyle(Style.EMPTY.withColor(0xFFFFFF).withShadowColor(0xBF3F3F3F)))
						.append(Component.literal("\uE905\uE910")));
	}

	private record Piece(String text, int color, boolean bold) {
	}

	private static List<Piece> pieces(Component component) {
		List<Piece> pieces = new ArrayList<>();
		component.visit((style, text) -> {
			TextColor color = style.getColor();
			pieces.add(new Piece(text, color == null ? -1 : color.getValue(), style.isBold()));
			return Optional.empty();
		}, Style.EMPTY);
		return pieces;
	}

	@Test
	void coloursNamesAndPlatesButNotTheLevel() {
		int[] at = {10};
		TextLook look = new TextLook(new int[] {0x102030}, TextFx.Effect.NONE, TextFx.Motion.NONE, 1.0F, true, false, false);
		Component painted = IconographicEnchants.paint(enchant(), look, at);
		assertEquals(enchant().getString(), painted.getString());
		List<Piece> pieces = pieces(painted);
		assertEquals(new Piece("S", 0x102030, true), pieces.getFirst());
		assertEquals(new Piece("e", 0x102030, true), pieces.get(4));
		// The plate keeps its width.
		assertEquals(new Piece("\uE900", 0x102030, false), pieces.get(6));
		assertEquals(new Piece("VII", 0xFFFFFF, false), pieces.get(10));
		assertEquals(new Piece("\uE905", 0x102030, false), pieces.get(11));
		assertEquals(18, at[0]);
	}

	@Test
	void findsTheNameBetweenThePlates() {
		assertEquals("Cleave", IconographicEnchants.name("Cleave\uE900V\uE905", 5));
		assertEquals("Giant Killer", IconographicEnchants.name("\uE900\uE901Giant Killer\uE902\uE903VI\uE905", 6));
		assertEquals("Vicious", IconographicEnchants.name("\uE900V\uE901i\uE901c\uE901i\uE901o\uE901u\uE901s \uE902IV", 4));
		assertEquals("Sharpness", IconographicEnchants.name("Sharpness 6", 6));
	}

	@Test
	void everyLevelHasItsOwnLook() {
		RngConfig config = RngConfig.get();
		LookSettings max = config.maxLook;
		LookSettings near = config.nearLook;
		boolean ultimates = config.maxEnchantsUltimate;
		try {
			IconographicEnchants.begin("SWORD");
			Component enchant = enchant();
			config.maxLook = new LookSettings(false, "#112233", TextFx.Effect.NONE);
			config.nearLook = new LookSettings(true, "#445566", TextFx.Effect.NONE);
			assertSame(enchant, IconographicEnchants.shown(enchant, 7, true, false));
			assertEquals(0x445566, pieces(IconographicEnchants.shown(enchant("VI"), 6, false, false)).getFirst().color());
			assertSame(enchant, IconographicEnchants.shown(enchant, 5, false, false));
			config.maxLook.on = true;
			assertEquals(0x112233, pieces(IconographicEnchants.shown(enchant, 7, true, false)).getFirst().color());
			config.maxEnchantsUltimate = false;
			assertSame(enchant, IconographicEnchants.shown(enchant, 7, true, true));
		} finally {
			config.maxLook = max;
			config.nearLook = near;
			config.maxEnchantsUltimate = ultimates;
		}
	}
}
