package dev.rngdropfx.users;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.LongConsumer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dev.rngdropfx.Guard;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.BackgroundWriter;
import dev.rngdropfx.config.KeptFile;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.items.Net;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.entity.player.ProfileKeyPair;

/**
 * Keeps the list of players with this mod up to date. The whole list is downloaded now and then, so its server never learns
 * whom you meet; your own card is sent only if you switched that on, and taken off the list when you switch it off again.
 * Hypixel has no part in any of this.
 */
public final class UserSync {
	public static final UserSync INSTANCE = new UserSync();
	/** The mod's own list. */
	public static final String ADDRESS = "";
	private static final long MINUTE = 60_000L;
	private static final long EVERY = 10 * MINUTE;
	/** The list forgets players who do not show up for a month; whoever plays sends their card again long before that. */
	private static final long SEND_AGAIN = 3 * 24 * 60 * MINUTE;
	/** Settings are still being changed: the card waits until they have been left alone this long. */
	private static final long SETTLE = 15_000L;
	private static final long[] RETRY = {MINUTE, 5 * MINUTE, 30 * MINUTE};

	/** How it stands with the list, for the menu. */
	public enum State {
		/** There is no list, or the mod may not use the internet. */
		NONE, WAITING, GOOD, FAILED
	}

	/** What is remembered between two starts of the game. */
	private static final class Saved {
		/** The address all of this is about. */
		String address = "";
		/** The list, as it was downloaded, and the mark of that version. */
		JsonArray cards = new JsonArray();
		String tag = "";
		/** The card on the list and when it was sent; null for none. */
		JsonObject sent;
		long sentAt;
	}

	private Saved saved;
	private long nextLoad;
	private int loadFailures;
	private boolean loading;
	private volatile State state = State.NONE;
	private long nextSend;
	private int sendFailures;
	private boolean sending;
	private volatile String problem = "";
	/** Your card as it should be on the list, and since when; 0 if there is nothing to wait for. */
	private UserCard wanted;
	private long wantedSince;
	/**
	 * The player has just said no: a card that another instance of the game sent goes as well. An instance that was never asked
	 * leaves such a card alone.
	 */
	private boolean withdraw;
	/** The key of the account, as the game itself uses it for signed chat; offline accounts have none. */
	private Function<Minecraft, CompletableFuture<Optional<ProfileKeyPair>>> keys = minecraft -> minecraft.getProfileKeyPairManager().prepareKeyPair();

	private UserSync() {
	}

	/** Where the list is; empty if there is none. */
	public static String address() {
		RngConfig config = RngConfig.get();
		String address = config.userServer.isBlank() ? ADDRESS : config.userServer.trim();
		if (!config.internetAccess || !address.startsWith("https://") && !address.startsWith("http://127.0.0.1:")) {
			return "";
		}
		return address.endsWith("/") ? address.substring(0, address.length() - 1) : address;
	}

	public State state() {
		return address().isEmpty() ? State.NONE : state;
	}

	/** Whether your card is on the list. */
	public boolean published() {
		return saved != null && saved.sent != null;
	}

	/** Why your card is not on the list although it should be: the end of a language key, or empty. */
	public String problem() {
		return problem;
	}

	/** Once a second while you play. */
	public void tick(Minecraft minecraft) {
		String address = address();
		if (address.isEmpty() || minecraft.player == null) {
			return;
		}
		long now = System.currentTimeMillis();
		Saved saved = saved(address);
		RngConfig config = RngConfig.get();
		if (!loading && now >= nextLoad && (config.userTags || config.userLooks)) {
			load(minecraft, address, saved);
		}
		if (!config.userAsked && state == State.GOOD && minecraft.player.tickCount > 200) {
			ask(minecraft, config);
		}
		User user = minecraft.getUser();
		if (user == null || sending) {
			return;
		}
		if (!config.userShare) {
			wanted = null;
			String id = user.getProfileId().toString().replace("-", "");
			if ((saved.sent != null || withdraw && ModUsers.isListed(id)) && now >= nextSend) {
				remove(minecraft, address, saved, saved.sent != null && saved.sent.has("id") ? saved.sent.get("id").getAsString() : id, now);
			}
			return;
		}
		UserCard own = UserCard.own(user.getProfileId(), user.getName(), config, now);
		if (!own.same(wanted)) {
			wantedSince = wanted == null ? 0L : now;
			nextSend = wanted == null ? nextSend : 0L;
			sendFailures = 0;
			wanted = own;
		}
		boolean known = saved.sent != null && own.same(UserCard.read(saved.sent)) && now - saved.sentAt < SEND_AGAIN;
		if (!known && now >= nextSend && now - wantedSince >= SETTLE) {
			publish(minecraft, address, saved, own);
		}
	}

	/** Loads the list now, and sends the card at once if it has changed. */
	public void hurry() {
		nextLoad = 0L;
		nextSend = 0L;
		wantedSince = 0L;
		loadFailures = 0;
		sendFailures = 0;
	}

	/** The player's answer, from the menu, the chat or a command. */
	public void share(boolean on) {
		RngConfig config = RngConfig.get();
		config.userShare = on;
		config.userAsked = true;
		RngConfig.save();
		withdraw = !on;
		hurry();
	}

	/** For tests, where the account has no key. */
	public void useKey(ProfileKeyPair key) {
		keys = minecraft -> CompletableFuture.completedFuture(Optional.of(key));
	}

	// ----- The list -----

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("rngdropfx-users.json");
	}

	private Saved saved(String address) {
		if (saved == null || !saved.address.equals(address)) {
			Saved read = saved == null ? KeptFile.read(path(), UserSync::parse).value() : null;
			saved = read != null && read.address.equals(address) ? read : new Saved();
			saved.address = address;
			nextLoad = 0L;
			state = State.WAITING;
			ModUsers.setListed(ModUsers.readAll(saved.cards));
		}
		return saved;
	}

	private static Saved parse(java.io.Reader reader) {
		JsonElement json = JsonParser.parseReader(reader);
		if (!json.isJsonObject()) {
			return null;
		}
		JsonObject from = json.getAsJsonObject();
		Saved out = new Saved();
		out.address = from.has("address") ? from.get("address").getAsString() : "";
		out.cards = from.get("cards") instanceof JsonArray cards ? cards : new JsonArray();
		out.tag = from.has("tag") ? from.get("tag").getAsString() : "";
		out.sent = from.get("sent") instanceof JsonObject sent ? sent : null;
		out.sentAt = from.has("sentAt") ? from.get("sentAt").getAsLong() : 0L;
		return out;
	}

	private static void save(Saved saved) {
		JsonObject out = new JsonObject();
		out.addProperty("address", saved.address);
		out.addProperty("tag", saved.tag);
		if (saved.sent != null) {
			out.add("sent", saved.sent);
			out.addProperty("sentAt", saved.sentAt);
		}
		out.add("cards", saved.cards);
		BackgroundWriter.write(path(), out.toString());
	}

	/** The cards of an answer of the server; null if it is no list. */
	static JsonArray cards(byte[] body) {
		try {
			return JsonParser.parseString(new String(body, StandardCharsets.UTF_8)) instanceof JsonObject answer && answer.get("cards") instanceof JsonArray cards ? cards : null;
		} catch (JsonParseException e) {
			return null;
		}
	}

	private void load(Minecraft minecraft, String address, Saved saved) {
		loading = true;
		String tag = saved.tag;
		Net.EXECUTOR.execute(() -> {
			JsonArray cards = null;
			List<UserCard> read = null;
			String newTag = "";
			boolean fine = false;
			try {
				Net.Answer answer = Net.getIfChanged(address + "/cards", tag);
				fine = answer.status() == 304 && !tag.isEmpty();
				if (answer.status() == 200) {
					cards = cards(answer.body());
					read = cards == null ? null : ModUsers.readAll(cards);
					newTag = answer.tag();
					fine = cards != null;
				}
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.debug("Could not load the list of players with this mod", e);
			}
			boolean good = fine;
			JsonArray got = cards;
			List<UserCard> users = read;
			String mark = newTag;
			minecraft.execute(() -> Guard.run("players with the mod", () -> {
				loading = false;
				long now = System.currentTimeMillis();
				state = good ? State.GOOD : State.FAILED;
				nextLoad = now + (good ? EVERY : RETRY[Math.min(loadFailures, RETRY.length - 1)]);
				loadFailures = good ? 0 : loadFailures + 1;
				if (users != null) {
					saved.cards = got;
					saved.tag = mark;
					ModUsers.setListed(users);
					save(saved);
				}
			}));
		});
	}

	// ----- Your own card -----

	/** Once, and never again: that the list exists. Nothing is sent before the player says yes. */
	private static void ask(Minecraft minecraft, RngConfig config) {
		config.userAsked = true;
		RngConfig.save();
		if (config.userShare) {
			return;
		}
		minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal("[RNG FX] ").withStyle(ChatFormatting.GOLD)
				.append(Component.translatable("rngdropfx.users.ask").withStyle(ChatFormatting.WHITE)).append(" ")
				.append(answer("rngdropfx.users.ask.yes", "rngdropfx.users.ask.yes.tip", "/rngfx users on", ChatFormatting.GREEN)).append(" ")
				.append(answer("rngdropfx.users.ask.more", "rngdropfx.users.privacy", "/rngfx users", ChatFormatting.AQUA)));
	}

	private static Component answer(String key, String tip, String command, ChatFormatting color) {
		return Component.literal("[").append(Component.translatable(key)).append("]").withStyle(style -> style.withColor(color)
				.withClickEvent(new ClickEvent.RunCommand(command)).withHoverEvent(new HoverEvent.ShowText(Component.translatable(tip))));
	}

	private void publish(Minecraft minecraft, String address, Saved saved, UserCard card) {
		send(minecraft, address + "/card", keys -> SignedCard.publish(card, keys), now -> {
			saved.sent = card.json();
			saved.sentAt = now;
			save(saved);
			// So that you see yourself on the list at once.
			nextLoad = 0L;
		});
	}

	private void remove(Minecraft minecraft, String address, Saved saved, String id, long time) {
		send(minecraft, address + "/remove", key -> SignedCard.remove(id, time, key), now -> {
			saved.sent = null;
			withdraw = false;
			save(saved);
			// The list here still has the card until it is loaded again.
			nextLoad = 0L;
			nextSend = now + MINUTE;
		});
	}

	private void send(Minecraft minecraft, String url, Function<ProfileKeyPair, String> request, LongConsumer done) {
		sending = true;
		keys.apply(minecraft).handle((found, failure) -> failure == null ? found : Optional.<ProfileKeyPair>empty()).thenAcceptAsync(key -> {
			String wrong = "";
			try {
				if (key.isEmpty()) {
					wrong = "no_key";
				} else {
					int status = Net.post(url, request.apply(key.get())).status();
					wrong = status == 200 ? "" : status == 403 ? "refused" : "unreachable";
					if (status != 200) {
						RngDropFxClient.LOGGER.warn("The list of players with this mod answered with {}", status);
					}
				}
			} catch (IOException | RuntimeException e) {
				wrong = "unreachable";
				RngDropFxClient.LOGGER.debug("Could not reach the list of players with this mod", e);
			}
			String result = wrong;
			minecraft.execute(() -> Guard.run("players with the mod", () -> {
				sending = false;
				long now = System.currentTimeMillis();
				problem = result;
				if (result.isEmpty()) {
					sendFailures = 0;
					done.accept(now);
				} else {
					nextSend = now + RETRY[Math.min(sendFailures, RETRY.length - 1)];
					sendFailures++;
				}
			}));
		}, Net.EXECUTOR);
	}
}
