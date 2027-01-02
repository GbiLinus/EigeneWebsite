package dev.rngdropfx.users;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import com.google.gson.JsonObject;

import net.minecraft.util.Signer;
import net.minecraft.world.entity.player.ProfileKeyPair;
import net.minecraft.world.entity.player.ProfilePublicKey;

/**
 * A card that proves whose it is. Mojang gives every account a key for signed chat and signs that key together with the
 * account's id; the game keeps the private half. The card is signed with it, so the list can check, without a password and
 * without a login, that a card comes from the account it names, and nobody can publish a look for somebody else. What is
 * signed starts with its purpose: it is good for nothing but this list.
 */
public final class SignedCard {
	static final String PUBLISH = "rngdropfx-card-v1\n";
	static final String REMOVE = "rngdropfx-remove-v1\n";

	private SignedCard() {
	}

	/** The request that publishes this card. */
	public static String publish(UserCard card, ProfileKeyPair keys) {
		return request(PUBLISH, card.json().toString(), keys);
	}

	/** The request that takes the card of this account off the list. */
	public static String remove(String id, long time, ProfileKeyPair keys) {
		JsonObject what = new JsonObject();
		what.addProperty("id", id);
		what.addProperty("t", time);
		return request(REMOVE, what.toString(), keys);
	}

	private static String request(String purpose, String text, ProfileKeyPair keys) {
		ProfilePublicKey.Data data = keys.publicKey().data();
		JsonObject key = new JsonObject();
		key.addProperty("expires", data.expiresAt().toEpochMilli());
		key.addProperty("key", Base64.getEncoder().encodeToString(data.key().getEncoded()));
		key.addProperty("signature", Base64.getEncoder().encodeToString(data.keySignature()));
		JsonObject out = new JsonObject();
		// As text and not as an object: what is checked has to be what was signed, letter by letter.
		out.addProperty("card", text);
		out.add("key", key);
		out.addProperty("signature", Base64.getEncoder().encodeToString(
				Signer.from(keys.privateKey(), "SHA256withRSA").sign((purpose + text).getBytes(StandardCharsets.UTF_8))));
		return out.toString();
	}
}
