package dev.rngdropfx.items;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The texture of a full block, for drops that are blocks (an Enchanted Diamond Block is a diamond block
 * underneath): the block's particle texture, which for most solid blocks is the texture of every side.
 * The texture is read from the loaded resource packs, so a pack that re-textures the block shows here too.
 */
final class BlockFaces {
	private BlockFaces() {
	}

	/** The block as a cube, or null if the item is not a full, solid, still (not animated) block. */
	static ItemImages.Cube cube(ItemStack stack) {
		if (stack == null || !(stack.getItem() instanceof BlockItem blockItem)) {
			return null;
		}
		BlockState state = blockItem.getBlock().defaultBlockState();
		if (!state.canOcclude() || !state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
			return null;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.getModelManager() == null) {
			return null;
		}
		try {
			TextureAtlasSprite sprite = minecraft.getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite();
			if (sprite == null || sprite.contents().isAnimated()) {
				return null;
			}
			Identifier name = sprite.contents().name();
			if (name.getPath().startsWith("missingno")) {
				return null;
			}
			Identifier texture = Identifier.fromNamespaceAndPath(name.getNamespace(), "textures/" + name.getPath() + ".png");
			return new ItemImages.Cube(texture, sprite.contents().width(), sprite.contents().height(), false);
		} catch (RuntimeException e) {
			return null;
		}
	}
}
