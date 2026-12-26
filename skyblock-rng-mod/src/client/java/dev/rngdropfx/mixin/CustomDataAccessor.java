package dev.rngdropfx.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The data an item carries, without the copy the game makes for everyone who asks; see {@code items/ItemData}. */
@Mixin(CustomData.class)
public interface CustomDataAccessor {
	@Accessor("tag")
	CompoundTag rngdropfx$tag();
}
