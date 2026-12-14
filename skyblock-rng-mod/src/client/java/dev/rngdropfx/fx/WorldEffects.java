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
 * Particles around the player. They only exist on your own client; the server and other
 * players see nothing. Rarer tiers add more layers: a helix, a ring in the rarity colour,
 * a totem fountain, fireworks above the head and a portal column.
 */
final class WorldEffects {
	private static final Random RANDOM = new Random();

	private WorldEffects() {
	}

	static void tick(Minecraft minecraft, DropEvent event, int tick) {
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
		ParticleOptions accent = event.category().particle();

		// Opening burst.
		if (tick == 0) {
			int count = 10 * tierLevel;
			for (int i = 0; i < count; i++) {
				double[] dir = randomDirection();
				double speed = 0.15 + RANDOM.nextDouble() * 0.2;
				level.addParticle(ParticleTypes.FIREWORK, x, y + 1.0, z, dir[0] * speed, Math.abs(dir[1]) * speed, dir[2] * speed);
				level.addParticle(accent, x + dir[0] * 0.6, y + 1.0 + dir[1] * 0.6, z + dir[2] * 0.6, 0.0, 0.02, 0.0);
			}
		}

		// Double helix around the player.
		double angle = tick * 0.45;
		double height = y + 0.1 + (tick % 30) * 0.075;
		for (int strand = 0; strand < 2; strand++) {
			double a = angle + strand * Math.PI;
			level.addParticle(ParticleTypes.END_ROD, x + Math.cos(a) * 1.1, height, z + Math.sin(a) * 1.1, 0.0, 0.01, 0.0);
			level.addParticle(accent, x + Math.cos(a + 0.4) * 1.1, height, z + Math.sin(a + 0.4) * 1.1, 0.0, 0.02, 0.0);
		}

		// Growing ring in the colour of the item.
		if (tick % 4 == 0) {
			DustParticleOptions dust = new DustParticleOptions(event.itemColor(), 1.4F);
			double radius = 0.6 + (tick % 20) * 0.08;
			for (int i = 0; i < 14; i++) {
				double a = Math.PI * 2.0 * i / 14.0;
				level.addParticle(dust, x + Math.cos(a) * radius, y + 0.15, z + Math.sin(a) * radius, 0.0, 0.0, 0.0);
			}
		}

		// Totem fountain from "CRAZY RARE" on.
		if (tierLevel >= 3 && tick < 14) {
			for (int i = 0; i < 6; i++) {
				double vx = (RANDOM.nextDouble() - 0.5) * 0.5;
				double vz = (RANDOM.nextDouble() - 0.5) * 0.5;
				level.addParticle(ParticleTypes.TOTEM_OF_UNDYING, x, y + 0.5, z, vx, 0.45 + RANDOM.nextDouble() * 0.35, vz);
			}
		}

		// Fireworks above the head from "PRAY RNGESUS" on.
		if (tierLevel >= 4 && tick % 6 == 0) {
			double fx = x + (RANDOM.nextDouble() - 0.5) * 3.0;
			double fy = y + 3.0 + RANDOM.nextDouble() * 1.5;
			double fz = z + (RANDOM.nextDouble() - 0.5) * 3.0;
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
				level.addParticle(ParticleTypes.REVERSE_PORTAL, x + Math.cos(a) * r, y + RANDOM.nextDouble() * 2.2, z + Math.sin(a) * r, 0.0, 0.05, 0.0);
			}
			if (tick % 2 == 0) {
				level.addParticle(ParticleTypes.GLOW, x + (RANDOM.nextDouble() - 0.5) * 2.0, y + 2.2, z + (RANDOM.nextDouble() - 0.5) * 2.0, 0.0, 0.05, 0.0);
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
