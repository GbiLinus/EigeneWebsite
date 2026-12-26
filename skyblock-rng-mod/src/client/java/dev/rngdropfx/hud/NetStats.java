package dev.rngdropfx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

/**
 * Ping and server tick rate for the stats HUD.
 *
 * <p>Ping: every two seconds, while the HUD shows it, the game's own ping request goes to the server
 * (the one the debug screen's network chart sends); the server answers at once and the round trip is
 * the ping. If no answer comes, the latency the server lists for the player in the player list is used.
 *
 * <p>Tick rate: see {@link TickRateMeter}, fed with the server's time updates.
 */
public final class NetStats {
	private static final long PING_EVERY_MILLIS = 2000L;
	/** An answer older than this no longer counts. */
	private static final long PING_STALE_MILLIS = 10_000L;

	private static final TickRateMeter TICKS = new TickRateMeter();
	private static volatile long lastPongAt;
	private static volatile float smoothedPing = -1.0F;
	private static long lastSent;

	private NetStats() {
	}

	/** Each client tick: sends a ping request now and then, only while the ping is shown. */
	public static void tick(Minecraft minecraft, boolean wantPing) {
		ClientPacketListener connection = minecraft.getConnection();
		if (!wantPing || connection == null || minecraft.player == null) {
			return;
		}
		long now = Util.getMillis();
		if (now - lastSent >= PING_EVERY_MILLIS) {
			lastSent = now;
			connection.send(new ServerboundPingRequestPacket(now));
		}
	}

	/** The server answered a ping request sent at {@code sentAt} ({@link Util#getMillis()}); may run on the network thread. */
	public static void onPong(long sentAt) {
		long now = Util.getMillis();
		long roundTrip = now - sentAt;
		if (roundTrip < 0L || roundTrip > 60_000L) {
			return;
		}
		float previous = smoothedPing;
		boolean fresh = previous < 0.0F || now - lastPongAt > PING_STALE_MILLIS;
		smoothedPing = fresh ? roundTrip : previous * 0.6F + roundTrip * 0.4F;
		lastPongAt = now;
	}

	/** The server sent its game time. */
	public static void onTime(long gameTime) {
		TICKS.onTime(gameTime, System.nanoTime());
	}

	/** Ping in milliseconds, or -1 if it is not known. */
	public static int ping(Minecraft minecraft) {
		if (smoothedPing >= 0.0F && Util.getMillis() - lastPongAt < PING_STALE_MILLIS) {
			return Math.round(smoothedPing);
		}
		ClientPacketListener connection = minecraft.getConnection();
		if (connection != null && minecraft.player != null) {
			PlayerInfo info = connection.getPlayerInfo(minecraft.player.getUUID());
			if (info != null && info.getLatency() > 0) {
				return info.getLatency();
			}
		}
		return -1;
	}

	/** Server ticks per second, or NaN while it is not known yet. */
	public static float tps() {
		return TICKS.tps(System.nanoTime());
	}

	/** A new world or server: the old numbers say nothing about it. */
	public static void reset() {
		TICKS.reset();
		smoothedPing = -1.0F;
		lastPongAt = 0L;
		lastSent = 0L;
	}
}
