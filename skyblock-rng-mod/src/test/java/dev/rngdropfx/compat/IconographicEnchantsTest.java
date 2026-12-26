package dev.rngdropfx.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.rngdropfx.config.RngConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.Test;

class IconographicEnchantsTest {
	/** An enchantment built like Iconographic does it: the name, a gap, a plate in pieces, the level on it, the plate's end. */
	private static Component enchant() {
		return Component.literal("Smite").withColor(0x459BFF).append(Component.literal("\uE917"))
				.append(Component.literal("\uE900\uE910\uE903\uE913").withColor(0xFF9000)
						.append(Component.literal("VII").withStyle(Style.EMPTY.withColor(0xFFFFFF).withShadowColor(0xBF3F3F3F)))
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
		Component painted = IconographicEnchants.paint(enchant(), index -> 0x100000 + index, true, at);
		assertEquals(enchant().getString(), painted.getString());
		List<Piece> pieces = pieces(painted);
		assertEquals(new Piece("S", 0x100000 + 10, true), pieces.getFirst());
		assertEquals(new Piece("e", 0x100000 + 14, true), pieces.get(4));
		// The plate goes on where the name ended, and keeps its width.
		assertEquals(new Piece("\uE900", 0x100000 + 15, false), pieces.get(6));
		assertEquals(new Piece("VII", 0xFFFFFF, false), pieces.get(10));
		assertEquals(new Piece("\uE905", 0x100000 + 18, false), pieces.get(11));
		assertEquals(18, at[0]);
	}

	@Test
	void leavesThemAloneIfTurnedOff() {
		RngConfig config = RngConfig.get();
		String mode = config.maxEnchants;
		boolean ultimates = config.maxEnchantsUltimate;
		try {
			Component enchant = enchant();
			config.maxEnchants = "OFF";
			assertSame(enchant, IconographicEnchants.maxed(enchant, false));
			config.maxEnchants = "RAINBOW";
			config.maxEnchantsUltimate = false;
			assertSame(enchant, IconographicEnchants.maxed(enchant, true));
			assertEquals(enchant.getString(), IconographicEnchants.maxed(enchant, false).getString());
		} finally {
			config.maxEnchants = mode;
			config.maxEnchantsUltimate = ultimates;
		}
	}
}
