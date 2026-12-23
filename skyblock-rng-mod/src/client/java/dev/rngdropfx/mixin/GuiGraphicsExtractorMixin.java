package dev.rngdropfx.mixin;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.cursor.CursorType;
import dev.rngdropfx.ui.OwnCursor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game chooses the pointer's shape once everything else of the frame is drawn: the moment to draw our own. */
@Mixin(GuiGraphicsExtractor.class)
abstract class GuiGraphicsExtractorMixin {
	@Shadow
	private CursorType pendingCursor;

	@Inject(method = "applyCursor", at = @At("HEAD"), require = 0)
	private void rngdropfx$ownCursor(Window window, CallbackInfo info) {
		OwnCursor.onFrame((GuiGraphicsExtractor) (Object) this, window, pendingCursor);
	}
}
