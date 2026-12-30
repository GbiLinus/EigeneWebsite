package dev.rngdropfx.loot;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.rngdropfx.Guard;
import dev.rngdropfx.RngDropFxClient;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Draws the white box around loot on the ground: a cube of sixteen pixels a side that pops up, hovers and turns like an
 * item, shivers now and then, and in the end bursts into eight smaller cubes that let the item out. It hides behind blocks
 * like anything else in the world.
 */
public final class LootBoxRenderer {
	private static final RenderStateDataKey<LootBoxes.Look> LOOK = RenderStateDataKey.create(() -> "rngdropfx loot box");
	private static final Identifier BOX = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "textures/entity/loot_box.png");
	private static final Identifier GLOW = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "textures/entity/loot_glow.png");
	private static final int BRIGHT = 0xF000F0;
	/** Half the edge of the box, in blocks. */
	private static final float HALF = 0.31F;

	private LootBoxRenderer() {
	}

	/** Notes on the picture of an entity that it is drawn as a box or not at all. */
	public static void extract(Entity entity, EntityRenderState state, float partialTick) {
		LootBoxes.Look[] look = new LootBoxes.Look[1];
		if (state == null || !Guard.run("loot boxes", () -> look[0] = LootBoxes.INSTANCE.look(entity, partialTick))) {
			return;
		}
		if (look[0] != null || state.getData(LOOK) != null) {
			state.setData(LOOK, look[0]);
		}
	}

	/** @return true if the entity itself is not to be drawn */
	public static boolean submit(EntityRenderState state, double x, double y, double z, PoseStack poseStack, SubmitNodeCollector collector) {
		LootBoxes.Look look = state.getData(LOOK);
		if (look == null) {
			return false;
		}
		if (!look.box()) {
			return true;
		}
		float age = look.ageSeconds() + look.seed() * 7.0F;
		float open = look.opening();
		poseStack.pushPose();
		poseStack.translate(x, y + look.height() + Mth.sin(age * 2.1F) * 0.045F, z);
		// Every two seconds it shivers: something is in there.
		float beat = age % 2.2F;
		float shiver = open == 0.0F && beat < 0.45F ? Mth.sin(beat * 42.0F) * 7.0F * (1.0F - beat / 0.45F) : 0.0F;
		poseStack.mulPose(Axis.YP.rotationDegrees(age * 48.0F));
		poseStack.mulPose(Axis.ZP.rotationDegrees(shiver));
		if (open == 0.0F) {
			float size = HALF * pop(look.ageSeconds() * 1000.0F / GroundLoot.APPEARS);
			collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(BOX), (pose, out) -> cube(pose, out, 0.0F, 0.0F, 0.0F, size, 0.0F, 0.0F, 1.0F, 0xFFFFFFFF));
			float halo = size * (1.13F + 0.035F * Mth.sin(age * 4.0F));
			collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GLOW), (pose, out) -> cube(pose, out, 0.0F, 0.0F, 0.0F, halo, 0.0F, 0.0F, 1.0F, 0x38FFFFFF));
		} else {
			burst(poseStack, collector, open);
		}
		poseStack.popPose();
		return open == 0.0F;
	}

	/** Eight cubes fly apart and shrink, and a flash of light goes out from the middle. */
	private static void burst(PoseStack poseStack, SubmitNodeCollector collector, float open) {
		float out = 1.0F - (1.0F - open) * (1.0F - open);
		float half = HALF * 0.5F * (1.0F - open * open);
		for (int i = 0; i < 8; i++) {
			float sx = (i & 1) == 0 ? -1.0F : 1.0F;
			float sy = (i & 2) == 0 ? -1.0F : 1.0F;
			float sz = (i & 4) == 0 ? -1.0F : 1.0F;
			float way = HALF * 0.5F + out * 0.62F;
			float u = (i & 1) * 0.5F;
			float v = (i >> 1 & 1) * 0.5F;
			poseStack.pushPose();
			poseStack.translate(sx * way, sy * way * 0.8F + out * 0.25F - open * open * 0.35F, sz * way);
			poseStack.mulPose(Axis.YP.rotationDegrees(sx * open * 200.0F));
			poseStack.mulPose(Axis.XP.rotationDegrees(sz * open * 160.0F));
			collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(BOX), (pose, vertices) -> cube(pose, vertices, 0.0F, 0.0F, 0.0F, half, u, v, 0.5F, 0xFFFFFFFF));
			poseStack.popPose();
		}
		int alpha = Math.round(190.0F * (1.0F - open) * (1.0F - open));
		if (alpha > 2) {
			float flash = HALF * (1.0F + out * 1.1F);
			collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GLOW), (pose, vertices) -> cube(pose, vertices, 0.0F, 0.0F, 0.0F, flash, 0.0F, 0.0F, 1.0F, alpha << 24 | 0xFFFFFF));
		}
	}

	/** From nothing a little beyond its size and back. */
	static float pop(float t) {
		if (t >= 1.0F) {
			return 1.0F;
		}
		float back = Math.max(0.0F, t) - 1.0F;
		return 1.0F + 2.7F * back * back * back + 1.7F * back * back;
	}

	/** A cube around a point; every side shows the same part of the picture. */
	private static void cube(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float h, float u, float v, float part, int color) {
		side(pose, out, x, y, z, h, 0, 0, 1, 1, 0, 0, 0, 1, 0, u, v, part, color);
		side(pose, out, x, y, z, h, 0, 0, -1, -1, 0, 0, 0, 1, 0, u, v, part, color);
		side(pose, out, x, y, z, h, 1, 0, 0, 0, 0, -1, 0, 1, 0, u, v, part, color);
		side(pose, out, x, y, z, h, -1, 0, 0, 0, 0, 1, 0, 1, 0, u, v, part, color);
		side(pose, out, x, y, z, h, 0, 1, 0, 1, 0, 0, 0, 0, -1, u, v, part, color);
		side(pose, out, x, y, z, h, 0, -1, 0, 1, 0, 0, 0, 0, 1, u, v, part, color);
	}

	/** The box shines by itself: its sides differ only so much that the edges can be seen, not as much as the light of the world makes them. */
	private static int shade(int color, int nx, int ny) {
		int light = ny > 0 ? 255 : ny < 0 ? 200 : nx != 0 ? 232 : 244;
		return color & 0xFF000000 | light << 16 | light << 8 | Math.min(255, light + 6);
	}

	/** One side: n points out of the cube, r to the right on the picture, t to its top. */
	private static void side(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float h, int nx, int ny, int nz, int rx, int ry, int rz, int tx,
			int ty, int tz, float u, float v, float part, int color) {
		for (int i = 0; i < 4; i++) {
			int r = i == 1 || i == 2 ? 1 : -1;
			int t = i >= 2 ? 1 : -1;
			out.addVertex(pose, x + (nx + r * rx + t * tx) * h, y + (ny + r * ry + t * ty) * h, z + (nz + r * rz + t * tz) * h).setColor(shade(color, nx, ny))
					.setUv(u + (r > 0 ? part : 0.0F), v + (t > 0 ? 0.0F : part)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT)
					.setNormal(0.0F, 1.0F, 0.0F);
		}
	}
}
