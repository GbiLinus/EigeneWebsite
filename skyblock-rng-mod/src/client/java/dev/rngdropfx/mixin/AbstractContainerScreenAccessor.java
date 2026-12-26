package dev.rngdropfx.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a chest screen draws its window, for the Bazaar guard's frame around a button. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int rngdropfx$leftPos();

	@Accessor("topPos")
	int rngdropfx$topPos();
}
