package dev.rngdropfx.mixin;

import dev.rngdropfx.chat.TextFx;
import net.minecraft.network.chat.TextColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** A text colour can carry the mark of a moving letter; copies of a style keep it, because they share the colour. */
@Mixin(TextColor.class)
abstract class TextColorMixin implements TextFx.Carrier {
	@Unique
	private TextFx.Letter rngdropfx$letter;

	@Override
	public TextFx.Letter rngdropfx$letter() {
		return rngdropfx$letter;
	}

	@Override
	public void rngdropfx$mark(TextFx.Letter letter) {
		rngdropfx$letter = letter;
	}
}
