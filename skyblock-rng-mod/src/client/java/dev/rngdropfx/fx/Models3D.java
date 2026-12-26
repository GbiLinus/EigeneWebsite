package dev.rngdropfx.fx;

import dev.rngdropfx.items.Stacks;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.level.Level;

/**
 * Real 3D models in a scene: your own player and an Enderman, drawn with the game's entity
 * renderers into the HUD, the way the inventory draws you. Every frame takes a fresh render state,
 * which the scene then poses (where it looks, how it swings, how it walks) before drawing it.
 */
final class Models3D {
	/** Id of the stand-in Enderman: below every id the server hands out, so it never meets a real entity. */
	private static final int ENDERMAN_ID = -7_000_001;
	private static EnderMan enderman;

	private Models3D() {
	}

	/** Reads the classes of the Enderman without making one: a client that has not met one yet reads them at its first film. */
	static void warmUp() {
		EnderMan.class.getDeclaredClasses();
		EnderMan.class.getDeclaredMethods();
	}

	/**
	 * You as a render state, standing upright, lit fully and looking at the camera; null outside a
	 * world. With an empty main hand you hold a diamond sword, so a swing always shows a blade.
	 */
	static HumanoidRenderState player(Minecraft minecraft) {
		return player(minecraft, Items.DIAMOND_SWORD);
	}

	/** You as a render state, as above; with an empty main hand you hold {@code tool}. */
	static HumanoidRenderState player(Minecraft minecraft, net.minecraft.world.item.Item tool) {
		Player player = minecraft.player;
		if (player == null) {
			return null;
		}
		HumanoidRenderState state = extract(minecraft, player) instanceof HumanoidRenderState humanoid ? humanoid : null;
		if (state == null) {
			return null;
		}
		reset(state);
		if (player.getMainHandItem().isEmpty()) {
			ItemStack sword = Stacks.of(tool);
			boolean right = state.mainArm != HumanoidArm.LEFT;
			ItemStackRenderState hand = right ? state.rightHandItemState : state.leftHandItemState;
			minecraft.getItemModelResolver().updateForLiving(hand, sword,
					right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, player);
			if (right) {
				state.rightHandItemStack = sword;
				state.rightArmPose = HumanoidModel.ArmPose.ITEM;
			} else {
				state.leftHandItemStack = sword;
				state.leftArmPose = HumanoidModel.ArmPose.ITEM;
			}
		}
		return state;
	}

	/** An Enderman as a render state; null outside a world. */
	static EndermanRenderState enderman(Minecraft minecraft) {
		Level level = minecraft.level;
		if (level == null) {
			return null;
		}
		if (enderman == null || enderman.level() != level) {
			enderman = EntityTypes.ENDERMAN.create(level, EntitySpawnReason.LOAD);
			if (enderman == null) {
				return null;
			}
			// The renderer asks for the id (for the held item); a fresh entity has none yet.
			enderman.setId(ENDERMAN_ID);
		}
		if (!(extract(minecraft, enderman) instanceof EndermanRenderState state)) {
			return null;
		}
		reset(state);
		state.isCreepy = false;
		return state;
	}

	private static EntityRenderState extract(Minecraft minecraft, Entity entity) {
		try {
			return minecraft.getEntityRenderDispatcher().getRenderer(entity).createRenderState(entity, 1.0F);
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** Takes away everything of the real world: shadow, name, fire, sneaking, sleeping, darkness. */
	private static void reset(HumanoidRenderState state) {
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.nameTag = null;
		state.scoreText = null;
		state.leashStates = null;
		state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
		state.displayFireAnimation = false;
		state.isInvisible = false;
		state.isDiscrete = false;
		state.pose = Pose.STANDING;
		state.isCrouching = false;
		state.isFallFlying = false;
		state.isVisuallySwimming = false;
		state.swimAmount = 0.0F;
		state.isPassenger = false;
		state.isUsingItem = false;
		state.isAutoSpinAttack = false;
		state.isUpsideDown = false;
		state.isFullyFrozen = false;
		state.isInWater = false;
		state.isInvisibleToPlayer = false;
		state.bedOrientation = null;
		state.deathTime = 0.0F;
		state.hasRedOverlay = false;
		state.bodyRot = 180.0F;
		state.yRot = 0.0F;
		state.xRot = 0.0F;
		state.walkAnimationPos = 0.0F;
		state.walkAnimationSpeed = 0.0F;
		state.attackTime = 0.0F;
		state.attackArm = state.mainArm;
		state.swingAnimationType = SwingAnimationType.WHACK;
	}

	/** Poses the arm that holds the weapon. */
	static void mainArm(HumanoidRenderState state, HumanoidModel.ArmPose pose) {
		if (state.mainArm == HumanoidArm.LEFT) {
			state.leftArmPose = pose;
		} else {
			state.rightArmPose = pose;
		}
	}

	/**
	 * Draws a model that stands in the camera's world: its feet at ({@code x}, {@code y}, {@code z}), turned to
	 * {@code facing} (see {@link Camera3D#facing}) and leaning forwards by {@code lean} radians around its pivot.
	 * The pose must be on the stage, see {@link SceneFrame#push}.
	 */
	static void stand(GuiGraphicsExtractor graphics, Camera3D camera, LivingEntityRenderState state, float x, float y, float z,
			float facing, float lean, float pivot, float reach) {
		float[] p = new float[3];
		camera.project(x, y + pivot, z, p);
		draw(graphics, state, p[0], p[1], camera.zoom * p[2], camera.modelRotation(facing, lean), pivot, reach);
	}

	/**
	 * Draws a model so that the point {@code pivot} blocks above its feet lands on ({@code x}, {@code y})
	 * of the current pose.
	 *
	 * @param unitsPerBlock  size of a block, in units of the current pose
	 * @param yaw            turn around the upright axis in radians: 0 faces the camera, +π/2 faces right
	 * @param pitch          tilt towards the camera; negative looks down on the model from above
	 * @param roll           turn in the screen plane, for a model that tumbles through the air
	 * @param reach          blocks around the pivot that must stay visible (the model is cut off beyond)
	 */
	static void draw(GuiGraphicsExtractor graphics, LivingEntityRenderState state, float x, float y, float unitsPerBlock, float yaw,
			float pitch, float roll, float pivot, float reach) {
		draw(graphics, state, x, y, unitsPerBlock, new Quaternionf().rotateZ((float) Math.PI + roll).rotateX(pitch).rotateY(yaw), pivot, reach);
	}

	/**
	 * Draws a model turned by {@code rotation}, which maps the model's own space (y up, its face towards
	 * -z) onto the screen (x right, y down, z towards the viewer after the renderer's flip); see
	 * {@link Camera3D#modelRotation}.
	 */
	static void draw(GuiGraphicsExtractor graphics, LivingEntityRenderState state, float unitX, float unitY, float unitsPerBlock,
			Quaternionf rotation, float pivot, float reach) {
		// The game draws a model at a place on the screen and does not look at the pose.
		Matrix3x2f pose = graphics.pose();
		Vector2f place = pose.transformPosition(unitX, unitY, new Vector2f());
		float x = place.x;
		float y = place.y;
		float pixelsPerBlock = unitsPerBlock * (float) Math.hypot(pose.m00, pose.m01);
		if (state == null || pixelsPerBlock < 0.5F) {
			return;
		}
		int half = (int) Math.ceil(reach * pixelsPerBlock) + 2;
		int centerX = Math.round(x);
		int centerY = Math.round(y);
		// Where the pivot ends up after the turn, so the model turns around it and not around its feet.
		Vector3f lifted = rotation.transform(new Vector3f(0.0F, pivot, 0.0F));
		Vector3f translation = new Vector3f((x - centerX) / pixelsPerBlock - lifted.x, (y - centerY) / pixelsPerBlock - lifted.y, -lifted.z);
		graphics.entity(state, pixelsPerBlock, translation, rotation, new Quaternionf(), centerX - half, centerY - half, centerX + half, centerY + half);
		FilmStage.afterModel();
	}
}
