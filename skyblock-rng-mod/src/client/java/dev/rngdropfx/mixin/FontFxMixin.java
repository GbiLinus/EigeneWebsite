package dev.rngdropfx.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.rngdropfx.chat.FxGlyph;
import dev.rngdropfx.chat.TextFx;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Asks for the colour and the place of every marked letter at the moment it is drawn (see {@link TextFx}). For all
 * other text it is one look at the colour. Where a letter stands does not change how wide the text is.
 */
@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
abstract class FontFxMixin {
	@Unique
	private static final String ACCEPT = "accept(ILnet/minecraft/network/chat/Style;Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;)Z";
	@Unique
	private static final String CREATE = "Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;createGlyph(FFIILnet/minecraft/network/chat/Style;FF)Lnet/minecraft/client/gui/font/TextRenderable$Styled;";

	@Unique
	private float rngdropfx$right;
	@Unique
	private float rngdropfx$down;
	@Unique
	private float rngdropfx$scale = 1.0F;

	@ModifyVariable(method = ACCEPT, at = @At("HEAD"), argsOnly = true, require = 0)
	private Style rngdropfx$look(Style style) {
		TextFx.Letter letter = TextFx.letterOf(style);
		if (letter == null) {
			rngdropfx$right = 0.0F;
			rngdropfx$down = 0.0F;
			rngdropfx$scale = 1.0F;
			return style;
		}
		float seconds = TextFx.seconds();
		rngdropfx$right = TextFx.shiftX(letter, seconds);
		rngdropfx$down = TextFx.shiftY(letter, seconds);
		rngdropfx$scale = TextFx.scale(letter, seconds);
		return style.withColor(TextFx.shown(letter, seconds));
	}

	@ModifyArg(method = ACCEPT, at = @At(value = "INVOKE", target = CREATE), index = 0, require = 0)
	private float rngdropfx$right(float x) {
		return x + rngdropfx$right;
	}

	@ModifyArg(method = ACCEPT, at = @At(value = "INVOKE", target = CREATE), index = 1, require = 0)
	private float rngdropfx$down(float y) {
		return y + rngdropfx$down;
	}

	@ModifyExpressionValue(method = ACCEPT, at = @At(value = "INVOKE", target = CREATE), require = 0)
	private TextRenderable.Styled rngdropfx$size(TextRenderable.Styled glyph) {
		return glyph == null || rngdropfx$scale == 1.0F ? glyph : new FxGlyph(glyph, rngdropfx$scale);
	}
}
