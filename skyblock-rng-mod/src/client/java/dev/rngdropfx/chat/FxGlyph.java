package dev.rngdropfx.chat;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Style;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** A letter drawn larger or smaller about its own middle. */
public record FxGlyph(TextRenderable.Styled glyph, float scale) implements TextRenderable.Styled {
	@Override
	public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
		float x = (glyph.left() + glyph.right()) / 2.0F;
		float y = (glyph.top() + glyph.bottom()) / 2.0F;
		glyph.render(new Matrix4f(pose).translate(x, y, 0.0F).scale(scale, scale, 1.0F).translate(-x, -y, 0.0F), buffer, light, flat);
	}

	@Override
	public RenderType renderType(Font.DisplayMode mode) {
		return glyph.renderType(mode);
	}

	@Override
	public GpuTextureView textureView() {
		return glyph.textureView();
	}

	@Override
	public RenderPipeline guiPipeline() {
		return glyph.guiPipeline();
	}

	@Override
	public float left() {
		return middleX() - (middleX() - glyph.left()) * scale;
	}

	@Override
	public float top() {
		return middleY() - (middleY() - glyph.top()) * scale;
	}

	@Override
	public float right() {
		return middleX() + (glyph.right() - middleX()) * scale;
	}

	@Override
	public float bottom() {
		return middleY() + (glyph.bottom() - middleY()) * scale;
	}

	private float middleX() {
		return (glyph.left() + glyph.right()) / 2.0F;
	}

	private float middleY() {
		return (glyph.top() + glyph.bottom()) / 2.0F;
	}

	@Override
	public Style style() {
		return glyph.style();
	}
}
