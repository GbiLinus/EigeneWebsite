package dev.rngdropfx.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** What was set up to version 7.0 looks the same afterwards. */
class OldLooksTest {
	private static RngConfig read(String json) {
		RngConfig config = new Gson().fromJson(json, RngConfig.class);
		config.repairValues();
		return config;
	}

	@Test
	void theNameKeepsItsGradient() {
		RngConfig config = read("{\"nameStyle\":true,\"nameStylePreset\":\"FIRE\",\"nameStyleRank\":false,\"nameStyleBold\":true}");
		assertTrue(config.nameLook.on && config.nameLook.bold);
		assertEquals("#D7261E #FF8A00 #FFE36E", config.nameLook.colors);
		assertEquals("PLAIN", config.nameRank);
		config = read("{\"nameStyle\":true,\"nameStylePreset\":\"CUSTOM\",\"nameStyleFrom\":\"#112233\",\"nameStyleTo\":\"#445566\",\"nameStyleRank\":true}");
		assertEquals("#112233 #445566", config.nameLook.colors);
		assertEquals("NAME", config.nameRank);
	}

	@Test
	void maxedEnchantmentsKeepTheirLook() {
		RngConfig config = read("{\"maxEnchants\":\"SHINE\",\"maxEnchantsColor\":\"#FF5C5C\",\"maxEnchantsSpeed\":2.0}");
		assertEquals("SHINE", config.maxLook.effect);
		assertEquals("#FF5C5C", config.maxLook.colors);
		assertEquals(2.0F, config.maxLook.speed);
		assertFalse(read("{\"maxEnchants\":\"OFF\"}").maxLook.on);
		assertEquals("NONE", read("{\"maxEnchants\":\"COLOR\"}").maxLook.effect);
		assertEquals("CHROMA", read("{}").maxLook.effect);
	}

	@Test
	void theInfernoFilmStartsWithTheSmallDropsUnlessYouChoseOtherwise() {
		assertEquals(dev.rngdropfx.detect.DropTier.RARE, read("{}").infernoMinTierValue());
		assertEquals(dev.rngdropfx.detect.DropTier.RARE, read("{\"infernoMinTier\":\"CRAZY_RARE\"}").infernoMinTierValue());
		assertEquals(dev.rngdropfx.detect.DropTier.PRAY_RNGESUS, read("{\"infernoMinTier\":\"PRAY_RNGESUS\"}").infernoMinTierValue());
		assertEquals(dev.rngdropfx.detect.DropTier.CRAZY_RARE, read("{\"infernoFrom\":\"CRAZY_RARE\"}").infernoMinTierValue());
	}

	@Test
	void theOldSettingsAreGoneOnceRead() {
		RngConfig config = read("{\"nameStyle\":true,\"nameStylePreset\":\"FIRE\",\"maxEnchants\":\"OFF\"}");
		JsonObject written = new Gson().toJsonTree(config).getAsJsonObject();
		for (String key : OldLooks.KEYS) {
			assertFalse(written.has(key), key);
		}
		// Changed since, and read again: the new settings count.
		config.nameLook.colors = "#123456";
		assertEquals("#123456", read(new Gson().toJson(config)).nameLook.colors);
	}

	@Test
	void aCodeOfAnOlderVersionStillWorks() {
		JsonObject code = JsonParser.parseString("{\"nameStyle\":true,\"maxEnchants\":\"COLOR\",\"maxEnchantsColor\":\"#4FE3FF\"}").getAsJsonObject();
		RngConfig built = SettingsCode.build(code, new RngConfig());
		assertTrue(built.nameLook.on);
		assertEquals("#4FE3FF", built.maxLook.colors);
		assertEquals("NONE", built.maxLook.effect);
	}

	@Test
	void newLooksTravelInACode() {
		RngConfig config = new RngConfig();
		config.nearLook.effect = "PULSE";
		config.nearLook.colors = "RAINBOW";
		SettingsCode.Decoded decoded = SettingsCode.decode(SettingsCode.export(config));
		RngConfig built = SettingsCode.build(decoded.settings(), new RngConfig());
		assertEquals("PULSE", built.nearLook.effect);
		assertEquals("RAINBOW", built.nearLook.colors);
	}
}
