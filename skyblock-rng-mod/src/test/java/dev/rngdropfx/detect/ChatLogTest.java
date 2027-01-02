package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

class ChatLogTest {
	@Test
	void dropLinesAreCandidatesPlayerChatIsNot() {
		assertTrue(ChatLog.isCandidate("RARE DROP! Foul Flesh (+57% ✯ Magic Find)"));
		assertTrue(ChatLog.isCandidate("PET DROP! Scatha (+120% ✯ Magic Find)"));
		assertTrue(ChatLog.isCandidate("Wow! Steve found a Phoenix pet!"));
		assertTrue(ChatLog.isCandidate("GREAT CATCH! You found a Tiki Mask."));
		assertTrue(ChatLog.isCandidate("CRYSTAL NUCLEUS LOOT BUNDLE"));
		// A colon after the drop word is part of the line, not a chat name.
		assertTrue(ChatLog.isCandidate("RARE REWARD! Steve found: Necron's Handle"));
		assertFalse(ChatLog.isCandidate("[MVP+] Steve: RARE DROP! Necron's Handle"));
		assertFalse(ChatLog.isCandidate("Party > [VIP] Alex: did anyone get a drop?"));
		assertFalse(ChatLog.isCandidate("You are now in the Hub."));
		assertFalse(ChatLog.isCandidate(""));
		assertFalse(ChatLog.isCandidate(null));
	}

	@Test
	void legacyCodesReplayTheColours() {
		Component line = Component.empty()
				.append(Component.literal("CRAZY RARE DROP! ").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFF55FF)).withBold(true)))
				.append(Component.literal("Judgement Core").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFFAA00))))
				.append(Component.literal(" (+245% ✯ Magic Find)").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x50FAFA))));
		assertEquals("&d&lCRAZY RARE DROP! &6Judgement Core&b (+245% ✯ Magic Find)", ChatLog.legacy(line));
		// Parts inside a bold part are bold too, as in the game.
		Component nested = Component.literal("A ").withStyle(Style.EMPTY.withBold(true)).append(Component.literal("B"));
		assertEquals("&f&lA B", ChatLog.legacy(nested));
		// Old section-sign codes inside the text become & codes too.
		assertEquals("&f&6Gold", ChatLog.legacy(Component.literal("§6Gold")));
	}

	@Test
	void nearestChatColour() {
		assertEquals('6', ChatLog.nearest(0xFFAA00));
		assertEquals('b', ChatLog.nearest(0x50F8F0));
		assertEquals('0', ChatLog.nearest(0x050505));
		assertEquals('f', ChatLog.nearest(0xF0F0F0));
	}

	@Test
	void entryHasTimeOutcomeTextAndReplayLine() {
		DropEvent event = new DropEvent(DropTier.CRAZY_RARE, DropCategory.SLAYER_VOIDGLOOM, "CRAZY RARE DROP!", "Judgement Core", 0xFFAA00, "+245%",
				"CRAZY RARE DROP! Judgement Core");
		String entry = ChatLog.entry(LocalDateTime.of(2026, 12, 16, 12, 1, 33), ChatLog.Outcome.DETECTED, "CRAZY RARE DROP! Judgement Core",
				"&d&lCRAZY RARE DROP! &6Judgement Core", event);
		assertEquals("2026-12-16 12:01:33  detected  CRAZY_RARE SLAYER_VOIDGLOOM \"Judgement Core\"\n"
				+ "    CRAZY RARE DROP! Judgement Core\n"
				+ "    /rngfx simulate &d&lCRAZY RARE DROP! &6Judgement Core\n", entry);
		String missed = ChatLog.entry(LocalDateTime.of(2026, 12, 16, 12, 2, 0), ChatLog.Outcome.NOT_DETECTED, "ODD DROP! Thing", "&aODD DROP! Thing",
				null);
		assertTrue(missed.startsWith("2026-12-16 12:02:00  not detected\n"));
	}
}
