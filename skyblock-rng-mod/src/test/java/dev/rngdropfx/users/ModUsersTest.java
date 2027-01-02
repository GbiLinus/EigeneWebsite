package dev.rngdropfx.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.rngdropfx.chat.NameStyle;
import dev.rngdropfx.chat.TextFx;
import dev.rngdropfx.chat.TextLook;
import dev.rngdropfx.config.Packed;
import dev.rngdropfx.config.RngConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.util.SignatureValidator;
import net.minecraft.world.entity.player.ProfileKeyPair;
import net.minecraft.world.entity.player.ProfilePublicKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What players with the mod know of each other, and how it shows. */
class ModUsersTest {
	private static final UUID ID = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
	private static final TextLook LOOK = new TextLook(new int[] {0xFF0000, 0x0000FF}, TextFx.Effect.PULSE, TextFx.Motion.WAVY, 1.5F, true, false, true);

	@TempDir
	Path folder;

	@BeforeEach
	void fresh() {
		ModUsers.useFile(folder.resolve("friends.json"));
	}

	@AfterEach
	void back() {
		ModUsers.useFile(null);
	}

	private static UserCard card(String name, long time) {
		return new UserCard(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString().replace("-", ""), name,
				new NameStyle.Looks(LOOK, LOOK, null, true, "", "\u2605"), time);
	}

	private static String shown(String line, String where, RngConfig config) {
		return ModUsers.style(Component.literal(line), where, config, true).getString();
	}

	@Test
	void aCardSurvivesItsCode() {
		RngConfig config = new RngConfig();
		config.nameLook.on = true;
		config.nameLook.colors = "#112233 #445566";
		config.nameLook.effect = "SPARKLE";
		config.nameLook.speed = 0.5F;
		config.nameRank = "OWN";
		config.nameLevel = "NAME";
		config.nameSymbolAfter = NameStyle.SYMBOLS.get(1);
		UserCard card = UserCard.own(ID, "Lost_Linus", config, 1234L);
		assertEquals("0123456789abcdef0123456789abcdef", card.id());
		UserCard read = UserCard.ofCode("  " + card.code().replace("-", "-\n") + " ");
		assertEquals(card, read);
		assertTrue(card.same(read));
		assertTrue(card.same(new UserCard(card.id(), card.name(), card.looks(), 99L)));

		config.nameLook.on = false;
		UserCard plain = UserCard.own(ID, "Lost_Linus", config, 1234L);
		assertNull(plain.looks());
		assertEquals(plain, UserCard.ofCode(plain.code()));
		assertFalse(plain.same(card));
	}

	@Test
	void aCardOfSomebodyElseCannotCarryAnythingElse() {
		assertNull(UserCard.ofCode(null));
		assertNull(UserCard.ofCode("RNGWP1-abc"));
		assertNull(UserCard.ofCode("RNGME1-abc"));
		assertNull(UserCard.ofCode("RNGME1-" + Packed.pack("[1]")));
		String id = "\"id\":\"0123456789abcdef0123456789abcdef\"";
		assertNull(UserCard.read(JsonParser.parseString("{" + id + ",\"name\":\"two words\"}")));
		assertNull(UserCard.read(JsonParser.parseString("{" + id + ",\"name\":\"\u00a7cRed\"}")));
		assertNull(UserCard.read(JsonParser.parseString("{" + id + ",\"name\":\"SeventeenLetters1\"}")));
		assertNull(UserCard.read(JsonParser.parseString("{\"id\":\"1\",\"name\":\"Good\"}")));
		assertNull(UserCard.read(JsonParser.parseString("{" + id + ",\"name\":{}}")));
		// Unknown effects, far too fast, and a sign that is a text: all put right or left out.
		UserCard odd = UserCard.read(JsonParser.parseString("{" + id + ",\"name\":\"Good\",\"look\":{\"name\":{\"c\":\"#FF0000 nonsense\",\"e\":\"BOOM\",\"s\":1e9},"
				+ "\"rank\":7,\"before\":\"buy my coins\",\"after\":[]}}"));
		assertNotNull(odd);
		assertEquals(TextFx.Effect.NONE, odd.looks().name().effect());
		assertEquals(3.0F, odd.looks().name().speed());
		assertNull(odd.looks().rank());
		assertEquals("", odd.looks().before() + odd.looks().after());
	}

	@Test
	void theSignStandsBehindTheNameOfWhoeverSpeaks() {
		ModUsers.setListed(List.of(card("Miner_Max", 1L), card("Bank", 1L)));
		RngConfig config = new RngConfig();
		String line = "[283] [MVP+] Miner_Max: hi Miner_Max";
		assertEquals("[283] [MVP+] Miner_Max \u2605 " + ModUsers.SIGN + ": hi Miner_Max", shown(line, "[283] [MVP+] Miner_Max", config));
		config.userLooks = false;
		assertEquals("[283] [MVP+] Miner_Max " + ModUsers.SIGN + ": hi Miner_Max", shown(line, "[283] [MVP+] Miner_Max", config));
		config.userTags = false;
		config.userLooks = true;
		Component styled = ModUsers.style(Component.literal(line), "[283] [MVP+] Miner_Max", config, false);
		assertEquals("[283] [MVP+] Miner_Max \u2605: hi Miner_Max", styled.getString());
		int[] red = {0};
		styled.visit((style, text) -> {
			red[0] += style.getColor() != null && style.getColor().getValue() == 0xFF0000 ? 1 : 0;
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		assertTrue(red[0] > 0, "nothing is in the first colour of the look");
	}

	@Test
	void everydayWordsAreNoNames() {
		ModUsers.setListed(List.of(card("Bank", 1L), card("Kat", 1L), card("Technoblade", 1L), card("MinerMax", 1L)));
		RngConfig config = new RngConfig();
		config.userLooks = false;
		for (String line : List.of("Bank: 500,000 coins", "You have 5 coins in your Bank", "[NPC] Kat: hello", "xMinerMax joined", "MinerMax2 joined")) {
			assertEquals(line, shown(line, line, config), line);
		}
		String sign = " " + ModUsers.SIGN;
		assertEquals("[VIP] Bank" + sign + " joined", shown("[VIP] Bank joined", "[VIP] Bank joined", config));
		assertEquals("[12] Bank" + sign, shown("[12] Bank", "[12] Bank", config));
		assertEquals("Party > Technoblade" + sign, shown("Party > Technoblade", "Party > Technoblade", config));
		assertEquals("MinerMax" + sign + " joined the lobby!", shown("MinerMax joined the lobby!", "MinerMax joined the lobby!", config));
		assertTrue(ModUsers.everyday("Mage"));
		assertFalse(ModUsers.everyday("mAge"));
	}

	@Test
	void theListKnowsBetterThanAFriendsCode() {
		UserCard old = new UserCard(card("Miner_Max", 1L).id(), "Miner_Max", null, 1L);
		assertTrue(ModUsers.addFriend(old));
		assertSame(old, ModUsers.find("Miner_Max"));
		UserCard listed = card("Miner_Max", 5L);
		ModUsers.setListed(List.of(listed, new UserCard("f".repeat(32), "Miner_Max", null, 2L)));
		assertSame(listed, ModUsers.find("Miner_Max"));
		ModUsers.setListed(List.of());
		assertSame(old, ModUsers.find("Miner_Max"));
		ModUsers.removeFriend(old);
		assertNull(ModUsers.find("Miner_Max"));
	}

	@Test
	void friendsAreKept() {
		UserCard friend = card("Miner_Max", 1L);
		assertTrue(ModUsers.addFriend(friend));
		UserCard newer = new UserCard(friend.id(), "Miner_Max", null, 2L);
		assertTrue(ModUsers.addFriend(newer));
		ModUsers.useFile(folder.resolve("friends.json"));
		assertEquals(List.of(newer), ModUsers.friends());
		for (int i = ModUsers.friends().size(); i < ModUsers.MAX_FRIENDS; i++) {
			assertTrue(ModUsers.addFriend(card("Friend_" + i, 1L)));
		}
		assertFalse(ModUsers.addFriend(card("One_more", 1L)));
	}

	/** What the list checks: the card word for word, signed for this purpose with the key of the account. */
	@Test
	void aRequestProvesWhoseItIs() throws Exception {
		KeyPair pair = KeyPairGenerator.getInstance("RSA").generateKeyPair();
		ProfileKeyPair keys = new ProfileKeyPair(pair.getPrivate(),
				new ProfilePublicKey(new ProfilePublicKey.Data(Instant.ofEpochMilli(2_000_000L), pair.getPublic(), new byte[] {1, 2, 3})), Instant.ofEpochMilli(1_000_000L));
		UserCard card = card("Miner_Max", 77L);
		JsonObject request = JsonParser.parseString(SignedCard.publish(card, keys)).getAsJsonObject();
		String text = request.get("card").getAsString();
		assertEquals(card, UserCard.read(JsonParser.parseString(text)));
		assertEquals(2_000_000L, request.getAsJsonObject("key").get("expires").getAsLong());
		assertTrue(signed(pair, "rngdropfx-card-v1\n" + text, request));
		assertFalse(signed(pair, "rngdropfx-remove-v1\n" + text, request));

		request = JsonParser.parseString(SignedCard.remove(card.id(), 88L, keys)).getAsJsonObject();
		assertTrue(signed(pair, "rngdropfx-remove-v1\n{\"id\":\"" + card.id() + "\",\"t\":88}", request));
	}

	/** The same requests the server's own test takes in: what the game calls a good key has to be one there, and the other way round. */
	@Test
	void theServerReadsWhatTheGameWrites() throws Exception {
		JsonObject fixture = JsonParser.parseString(java.nio.file.Files.readString(Path.of("server/test/fixture.json"))).getAsJsonObject();
		java.security.KeyFactory rsa = java.security.KeyFactory.getInstance("RSA");
		SignatureValidator mojang = SignatureValidator.from(rsa.generatePublic(new java.security.spec.X509EncodedKeySpec(Base64.getDecoder().decode(fixture.get("mojang").getAsString()))), "SHA1withRSA");
		for (String name : List.of("publish", "remove")) {
			JsonObject key = fixture.getAsJsonObject(name).getAsJsonObject("key");
			ProfilePublicKey.Data data = new ProfilePublicKey.Data(Instant.ofEpochMilli(key.get("expires").getAsLong()),
					rsa.generatePublic(new java.security.spec.X509EncodedKeySpec(Base64.getDecoder().decode(key.get("key").getAsString()))), Base64.getDecoder().decode(key.get("signature").getAsString()));
			assertNotNull(ProfilePublicKey.createValidated(mojang, ID, data));
		}
		assertEquals(card("Miner_Max", 0L).looks(), UserCard.read(JsonParser.parseString(fixture.getAsJsonObject("publish").get("card").getAsString())).looks());
	}

	private static boolean signed(KeyPair pair, String text, JsonObject request) throws Exception {
		Signature check = Signature.getInstance("SHA256withRSA");
		check.initVerify(pair.getPublic());
		check.update(text.getBytes(StandardCharsets.UTF_8));
		return check.verify(Base64.getDecoder().decode(request.get("signature").getAsString()));
	}
}
