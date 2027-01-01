package dev.rngdropfx.gametest;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import dev.rngdropfx.chat.NameStyle;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.users.ModUsers;
import dev.rngdropfx.users.UserCard;
import dev.rngdropfx.users.UserSync;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.ProfileKeyPair;
import net.minecraft.world.entity.player.ProfilePublicKey;

/**
 * Players with the mod, with a small list on this computer: the list is loaded, the own card goes there only after a yes and
 * away after a no, and names get their signs and looks in the chat, the tab list and over heads. Part of the client test;
 * alone with {@code -Drngdropfx.usercheck=true}. With {@code -Drngdropfx.userserver=<address>} the real function is used
 * instead; the public key that stands for Mojang's is then written to {@code users-test-key.txt} in the game's folder.
 */
public final class UsersCheck implements FabricClientGameTest {
	/** What the list says about others: one with a look, and one called like an everyday word. */
	private static final String OTHERS = "{\"v\":1,\"id\":\"" + "a".repeat(32) + "\",\"name\":\"Miner_Max\",\"t\":1,\"look\":{\"name\":{\"c\":\"#FF5C8A #FFC83D\",\"e\":\"WAVE\",\"m\":\"WAVY\"},\"rank\":\"name\",\"after\":\"★\"}},"
			+ "{\"v\":1,\"id\":\"" + "b".repeat(32) + "\",\"name\":\"Bank\",\"t\":1}";
	private static volatile String ownCard = "";
	private static final AtomicInteger NOT_CHANGED = new AtomicInteger();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Boolean.getBoolean("rngdropfx.usercheck")) {
			return;
		}
		context.runOnClient(client -> {
			RngConfig.get().onlyOnHypixel = false;
			client.options.guiScale().set(2);
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(6);
			run(context, world);
		}
	}

	static void run(ClientGameTestContext context, TestSingleplayerContext world) {
		String real = System.getProperty("rngdropfx.userserver", "");
		HttpServer server = null;
		try {
			ProfileKeyPair key = key(context.computeOnClient(client -> client.getUser().getProfileId()), context.computeOnClient(client -> client.gameDirectory.toPath()), !real.isEmpty());
			if (real.isEmpty()) {
				server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
				server.createContext("/", UsersCheck::answer);
				server.start();
			}
			String address = real.isEmpty() ? "http://127.0.0.1:" + server.getAddress().getPort() : real;
			check(context, world, key, address, real.isEmpty());
		} catch (IOException | GeneralSecurityException e) {
			throw new AssertionError("no list for the test", e);
		} finally {
			if (server != null) {
				server.stop(0);
			}
			context.runOnClient(client -> {
				RngConfig config = RngConfig.get();
				config.userServer = "";
				config.userShare = false;
				config.userAsked = true;
				config.nameLook.on = false;
				ModUsers.setListed(java.util.List.of());
			});
		}
	}

	private static void check(ClientGameTestContext context, TestSingleplayerContext world, ProfileKeyPair key, String address, boolean here) {
		String own = context.computeOnClient(client -> client.getUser().getName());
		world.getServer().runCommand("gamemode creative @a");
		world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0");
		context.runOnClient(client -> {
			client.gui.setScreen(null);
			client.gui.hud.getChat().clearMessages(false);
			RngConfig config = RngConfig.get();
			config.userTags = true;
			config.userLooks = true;
			config.userShare = false;
			config.userAsked = false;
			config.internetAccess = true;
			config.userServer = address;
			config.nameLook.on = true;
			config.nameLook.colors = "#2B5BD7 #8FA8DA #F4F7FF";
			UserSync.INSTANCE.useKey(key);
			UserSync.INSTANCE.hurry();
		});
		until(context, 200, "the list was not loaded", () -> UserSync.INSTANCE.state() == UserSync.State.GOOD);
		if (here) {
			check(context, context.computeOnClient(client -> ModUsers.listed()) == 2, "the list has the wrong players");
		}
		// Asked once, and nothing is sent without a yes.
		until(context, 300, "the player was not asked", () -> RngConfig.get().userAsked);
		context.waitTicks(30);
		context.takeScreenshot("rngdropfx-95-users-ask");
		check(context, !context.computeOnClient(client -> UserSync.INSTANCE.published()) && ownCard.isEmpty(), "a card was sent without a yes");

		command(context, "rngfx users on");
		until(context, 200, "the card did not get on the list: " + context.computeOnClient(client -> UserSync.INSTANCE.problem()), () -> UserSync.INSTANCE.published());
		if (here) {
			UserCard sent = UserCard.read(JsonParser.parseString(ownCard));
			check(context, sent != null && sent.name().equals(own) && sent.looks() != null, "the wrong card was sent: " + ownCard);
		}

		// Names in the chat, over a head and in the tab list.
		world.getServer().runCommand("tellraw @a [{\"text\":\"[283] \",\"color\":\"gray\"},{\"text\":\"[MVP+] Miner_Max\",\"color\":\"aqua\"},{\"text\":\": Miner_Max here, hi " + own + "\",\"color\":\"white\"}]");
		world.getServer().runCommand("tellraw @a [{\"text\":\"[MVP+] " + own + "\",\"color\":\"aqua\"},{\"text\":\": hi\",\"color\":\"white\"}]");
		world.getServer().runCommand("tellraw @a [{\"text\":\"Bank: 500,000 coins\",\"color\":\"gold\"}]");
		world.getServer().runCommand("execute as @a at @s run summon minecraft:armor_stand ~ ~ ~4 {CustomName:\"Miner_Max\",CustomNameVisible:true,NoGravity:true}");
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(10);
		if (here) {
			String tab = context.computeOnClient(client -> client.gui.hud.getTabList().getNameForDisplay(new PlayerInfo(new GameProfile(UUID.randomUUID(), "Miner_Max"), false)).getString());
			check(context, tab.startsWith("Miner_Max ★ ") && tab.length() == "Miner_Max ★ ".length() + 1, "the tab list shows \"" + tab + "\"");
		}
		String tab = context.computeOnClient(client -> client.gui.hud.getTabList().getNameForDisplay(client.player.connection.getPlayerInfo(client.player.getUUID())).getString());
		check(context, tab.length() == own.length() + 2, "the own name has no sign in the tab list: \"" + tab + "\"");
		context.takeScreenshot("rngdropfx-95-users-chat");
		context.runOnClient(client -> {
			RngConfig.get().ownNameTag = true;
			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		});
		context.getInput().holdKey(options -> options.keyPlayerList);
		context.waitTicks(10);
		context.takeScreenshot("rngdropfx-95-users-tab");
		context.getInput().releaseKey(options -> options.keyPlayerList);
		context.runOnClient(client -> {
			RngConfig.get().ownNameTag = false;
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		world.getServer().runCommand("kill @e[type=minecraft:armor_stand]");

		// The page, with a friend's code. A changed look waits until the player is done with it, then goes out.
		String friend = new UserCard("c".repeat(32), "Freund_1", new NameStyle.Looks(RngConfig.get().maxLook.look(), null, null, false, "", ""), 1L).code();
		command(context, "rngfx users add " + friend);
		check(context, context.computeOnClient(client -> ModUsers.friends().size() == 1 && ModUsers.find("Freund_1") != null), "the friend's code was not taken in");
		command(context, "rngfx users");
		context.waitTicks(12);
		check(context, context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "the command did not open the page");
		context.takeScreenshot("rngdropfx-96-users-menu");
		context.getInput().setCursorPos(760, 420);
		context.getInput().scroll(-8);
		context.waitTicks(14);
		context.takeScreenshot("rngdropfx-96-users-menu-1");
		context.runOnClient(client -> {
			client.gui.screen().onClose();
			ModUsers.removeFriend(ModUsers.friends().getFirst());
			RngConfig.get().nameLook.effect = "CHROMA";
		});
		context.waitTicks(40);
		check(context, !ownCard.contains("CHROMA"), "a look that is still being changed was sent");
		context.runOnClient(client -> UserSync.INSTANCE.hurry());
		context.waitTicks(40);
		check(context, !here || ownCard.contains("CHROMA"), "the changed look was not sent");
		context.runOnClient(client -> UserSync.INSTANCE.hurry());
		context.waitTicks(40);
		check(context, !here || NOT_CHANGED.get() > 0, "the same list was downloaded again");

		String sentCard = ownCard;
		command(context, "rngfx users off");
		until(context, 200, "the card is still on the list", () -> !UserSync.INSTANCE.published());
		check(context, ownCard.isEmpty(), "the list still has the card");
		if (here) {
			// A card that another instance of the game sent stays, until the player says no here as well.
			ownCard = sentCard;
			context.runOnClient(client -> UserSync.INSTANCE.hurry());
			until(context, 200, "the card of another instance did not come back", () -> ModUsers.listed() == 3);
			context.waitTicks(60);
			check(context, !ownCard.isEmpty(), "the card of another instance was taken off the list without a word");
			command(context, "rngfx users off");
			until(context, 200, "the card of another instance is still on the list", () -> ownCard.isEmpty());
		}
	}

	// ----- The list on this computer -----

	private static synchronized void answer(HttpExchange exchange) throws IOException {
		byte[] body = exchange.getRequestBody().readAllBytes();
		String page = exchange.getRequestURI().getPath();
		if (page.equals("/cards")) {
			String list = "{\"cards\":[" + OTHERS + (ownCard.isEmpty() ? "" : "," + ownCard) + "]}";
			String tag = "\"" + Integer.toHexString(list.hashCode()) + "\"";
			exchange.getResponseHeaders().set("ETag", tag);
			if (tag.equals(exchange.getRequestHeaders().getFirst("If-None-Match"))) {
				NOT_CHANGED.incrementAndGet();
				exchange.sendResponseHeaders(304, -1);
			} else {
				byte[] out = list.getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, out.length);
				exchange.getResponseBody().write(out);
			}
		} else {
			JsonObject request = JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject();
			ownCard = page.equals("/card") ? request.get("card").getAsString() : "";
			exchange.sendResponseHeaders(200, 2);
			exchange.getResponseBody().write("{}".getBytes(StandardCharsets.UTF_8));
		}
		exchange.close();
	}

	/** A key as Mojang gives it to an account, from somebody who stands for Mojang here. */
	private static ProfileKeyPair key(UUID id, Path folder, boolean tell) throws GeneralSecurityException, IOException {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		KeyPair mojang = generator.generateKeyPair();
		KeyPair own = generator.generateKeyPair();
		Instant expires = Instant.ofEpochMilli(System.currentTimeMillis() + 48 * 3600_000L);
		byte[] encoded = own.getPublic().getEncoded();
		Signature signature = Signature.getInstance("SHA1withRSA");
		signature.initSign(mojang.getPrivate());
		signature.update(java.nio.ByteBuffer.allocate(24 + encoded.length).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits())
				.putLong(expires.toEpochMilli()).put(encoded).array());
		if (tell) {
			Files.writeString(folder.resolve("users-test-key.txt"), Base64.getEncoder().encodeToString(mojang.getPublic().getEncoded()));
		}
		return new ProfileKeyPair(own.getPrivate(), new ProfilePublicKey(new ProfilePublicKey.Data(expires, own.getPublic(), signature.sign())), expires);
	}

	// ----- Helpers -----

	private static void command(ClientGameTestContext context, String command) {
		context.runOnClient(client -> client.player.connection.sendCommand(command));
		context.waitTicks(3);
	}

	private static void until(ClientGameTestContext context, int ticks, String message, BooleanSupplier done) {
		for (int i = 0; i < ticks; i += 5) {
			if (context.computeOnClient(client -> done.getAsBoolean())) {
				return;
			}
			context.waitTicks(5);
		}
		check(context, false, message);
	}

	private static void check(ClientGameTestContext context, boolean fine, String message) {
		if (!fine) {
			context.takeScreenshot("rngdropfx-95-users-failed");
			System.err.println("USERS: " + message);
			throw new AssertionError(message);
		}
	}
}
