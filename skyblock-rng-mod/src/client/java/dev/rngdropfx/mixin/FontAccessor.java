package dev.rngdropfx.mixin;

import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the game's font gets its letters from. */
@Mixin(Font.class)
public interface FontAccessor {
	@Accessor("provider")
	Font.Provider rngdropfx$provider();
}
