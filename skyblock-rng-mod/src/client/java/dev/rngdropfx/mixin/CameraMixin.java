package dev.rngdropfx.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.rngdropfx.fx.MovieCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Lets a MovieMode film circle the camera around the player. Only active while a film runs
 * and the game is in a third-person view; otherwise the camera is left exactly as the game
 * set it.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private Entity entity;
	@Shadow
	private boolean detached;
	@Shadow
	private float eyeHeight;
	@Shadow
	private float eyeHeightOld;

	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void move(float zoom, float dy, float dx);

	@Shadow
	private float getMaxZoom(float maxZoom) {
		throw new AssertionError("Mixin shadow");
	}

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void rngdropfx$movieOrbit(float partialTick, CallbackInfo info) {
		if (!MovieCamera.isActive() || !detached || entity == null || entity != Minecraft.getInstance().player) {
			return;
		}
		// Same pivot as the game: the interpolated eye position of the player.
		double x = Mth.lerp(partialTick, entity.xo, entity.getX());
		double y = Mth.lerp(partialTick, entity.yo, entity.getY()) + Mth.lerp(partialTick, eyeHeightOld, eyeHeight);
		double z = Mth.lerp(partialTick, entity.zo, entity.getZ());
		setPosition(x, y, z);
		setRotation(MovieCamera.yaw(), MovieCamera.pitch());
		// getMaxZoom shortens the distance in front of walls, exactly like the normal third-person view.
		move(-getMaxZoom(MovieCamera.distance()), 0.0F, 0.0F);
		// Frame the shot: turn a little past the player, without moving the camera.
		setRotation(MovieCamera.lookYaw(), MovieCamera.lookPitch());
	}
}
