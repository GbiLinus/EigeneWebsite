package dev.rngdropfx.fx;

import java.util.Random;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Particles for a drop. They only exist on your own client; the server and other
 * players see nothing. Rarer tiers add more layers: a helix, a ring in the rarity colour,
 * a totem fountain, fireworks and a portal column.
 *
 * <p>The show happens a few blocks in front of the player, so in first person it is in view
 * instead of covering the camera. Only the ring stays around the player's feet.
 */
final class WorldEffects {
	private static final Random RANDOM = new Random();
	/** How far in front of the player the effects are centred, in blocks. */
	private static final double FRONT_DISTANCE = 3.0;

	private WorldEffects() {
	}

	static void tick(Minecraft minecraft, DropEvent event, int tick) {
		tick(minecraft, event, tick, FRONT_DISTANCE);
	}

	/**
	 * @param frontDistance how far in front of the player the effects happen; 0 puts them around
	 *                      the player, for a film whose camera looks at the player from outside
	 */
	static void tick(Minecraft minecraft, DropEvent event, int tick, double frontDistance) {
		if (!RngConfig.get().worldParticles) {
			return;
		}
		ClientLevel level = minecraft.level;
		LocalPlayer player = minecraft.player;
		if (level == null || player == null) {
			return;
		}
		int tierLevel = event.tier().level();
		int activeTicks = 20 + 12 * tierLevel;
		if (tick > activeTicks) {
			return;
		}

		double x = player.getX();
		double y = player.getY();
		double z = player.getZ();
		// Point in front of the player, at ground level. Yaw 0 looks towards +Z.
		double yaw = Math.toRadians(player.getYRot());
		double cx = x - Math.sin(yaw) * frontDistance;
		double cz = z + Math.cos(yaw) * frontDistance;
		ParticleOptions accent = event.category().particle();

		// Opening burst.
		if (tick == 0) {
			int count = 10 * tierLevel;
			for (int i = 0; i < count; i++) {
				double[] dir = randomDirection();
				double speed = 0.15 + RANDOM.nextDouble() * 0.2;
				level.addParticle(ParticleTypes.FIREWORK, cx, y + 1.3, cz, dir[0] * speed, dir[1] * speed, dir[2] * speed);
				level.addParticle(accent, cx + dir[0] * 0.6, y + 1.3 + dir[1] * 0.6, cz + dir[2] * 0.6, 0.0, 0.02, 0.0);
			}
		}

		// Double helix.
		double angle = tick * 0.45;
		double height = y + 0.1 + (tick % 30) * 0.075;
		for (int strand = 0; strand < 2; strand++) {
			double a = angle + strand * Math.PI;
			level.addParticle(ParticleTypes.END_ROD, cx + Math.cos(a) * 0.9, height, cz + Math.sin(a) * 0.9, 0.0, 0.01, 0.0);
			level.addParticle(accent, cx + Math.cos(a + 0.4) * 0.9, height, cz + Math.sin(a + 0.4) * 0.9, 0.0, 0.02, 0.0);
		}

		// Growing ring in the colour of the item, around the player's feet.
		if (tick % 4 == 0) {
			DustParticleOptions dust = new DustParticleOptions(event.itemColor(), 1.4F);
			double radius = 1.2 + (tick % 20) * 0.08;
			for (int i = 0; i < 16; i++) {
				double a = Math.PI * 2.0 * i / 16.0;
				level.addParticle(dust, x + Math.cos(a) * radius, y + 0.15, z + Math.sin(a) * radius, 0.0, 0.0, 0.0);
			}
		}

		// Totem fountain from "CRAZY RARE" on.
		if (tierLevel >= 3 && tick < 14) {
			for (int i = 0; i < 6; i++) {
				double vx = (RANDOM.nextDouble() - 0.5) * 0.5;
				double vz = (RANDOM.nextDouble() - 0.5) * 0.5;
				level.addParticle(ParticleTypes.TOTEM_OF_UNDYING, cx, y + 0.3, cz, vx, 0.45 + RANDOM.nextDouble() * 0.35, vz);
			}
		}

		// Fireworks in the sky from "PRAY RNGESUS" on.
		if (tierLevel >= 4 && tick % 6 == 0) {
			double fx = cx + (RANDOM.nextDouble() - 0.5) * 3.0;
			double fy = y + 3.5 + RANDOM.nextDouble() * 1.5;
			double fz = cz + (RANDOM.nextDouble() - 0.5) * 3.0;
			for (int i = 0; i < 16; i++) {
				double[] dir = randomDirection();
				level.addParticle(ParticleTypes.FIREWORK, fx, fy, fz, dir[0] * 0.18, dir[1] * 0.18, dir[2] * 0.18);
			}
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, fx, fy, fz, 0.0, 0.0, 0.0);
		}

		// Portal column and glow for "RNGESUS INCARNATE".
		if (tierLevel >= 5) {
			for (int i = 0; i < 4; i++) {
				double a = RANDOM.nextDouble() * Math.PI * 2.0;
				double r = RANDOM.nextDouble() * 0.5;
				level.addParticle(ParticleTypes.REVERSE_PORTAL, cx + Math.cos(a) * r, y + RANDOM.nextDouble() * 2.2, cz + Math.sin(a) * r, 0.0, 0.05, 0.0);
			}
			if (tick % 2 == 0) {
				level.addParticle(ParticleTypes.GLOW, cx + (RANDOM.nextDouble() - 0.5) * 2.0, y + 2.2, cz + (RANDOM.nextDouble() - 0.5) * 2.0, 0.0, 0.05, 0.0);
			}
		}
	}

	private static double[] randomDirection() {
		double theta = RANDOM.nextDouble() * Math.PI * 2.0;
		double cosPhi = RANDOM.nextDouble() * 2.0 - 1.0;
		double sinPhi = Math.sqrt(1.0 - cosPhi * cosPhi);
		return new double[] {Math.cos(theta) * sinPhi, cosPhi, Math.sin(theta) * sinPhi};
	}
}
