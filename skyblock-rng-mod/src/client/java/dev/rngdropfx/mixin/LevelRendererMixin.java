package dev.rngdropfx.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import dev.rngdropfx.fx.WorldBehind;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Leaves out the passes that draw the world while a film covers the whole screen. Only the drawing: the chunks that the
 * game builds, sends to the graphics card and looks through in the same method go on. If another mod changes this place,
 * the world is simply drawn as always.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@WrapWithCondition(method = "render", require = 0, at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;execute(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;"
					+ "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder$Inspector;)V"))
	private boolean rngdropfx$behindFilm(FrameGraphBuilder passes, GraphicsResourceAllocator resources, FrameGraphBuilder.Inspector inspector) {
		return WorldBehind.wanted();
	}
}
