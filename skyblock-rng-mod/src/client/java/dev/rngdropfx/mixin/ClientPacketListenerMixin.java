package dev.rngdropfx.mixin;

import dev.rngdropfx.hud.NetStats;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands the server's ping answers and time updates to the stats HUD; changes nothing else. */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	/** Runs on the network thread, as the answer arrives: that is the most exact ping. */
	@Inject(method = "handlePongResponse", at = @At("HEAD"))
	private void rngdropfx$pong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
		NetStats.onPong(packet.time());
	}

	/** At the end, so it runs once, on the game thread, after the game took the new time. */
	@Inject(method = "handleSetTime", at = @At("TAIL"))
	private void rngdropfx$time(ClientboundSetTimePacket packet, CallbackInfo ci) {
		NetStats.onTime(packet.gameTime());
	}
}
