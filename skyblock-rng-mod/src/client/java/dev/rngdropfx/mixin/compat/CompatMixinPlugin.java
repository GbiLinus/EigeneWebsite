package dev.rngdropfx.mixin.compat;

import java.util.List;
import java.util.Set;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Leaves the mixins into another mod out when that mod is not there, so the log stays free of missing classes. */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
	private boolean iconographic;

	@Override
	public void onLoad(String mixinPackage) {
		iconographic = FabricLoader.getInstance().isModLoaded("iconographic");
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		return iconographic || !mixinClassName.contains("Iconographic");
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
