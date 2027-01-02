package dev.rngdropfx.fx;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Atlas;

/** Which baked picture sheets each scene draws from, so they can be read before it starts. */
final class Sheets {
	private Sheets() {
	}

	/** Reads the sheets of a scene in the background. */
	static void prepare(AnimationKind kind) {
		switch (kind) {
			case DYE -> Atlas.prepare("paint", "slosh");
			case CRASH -> Atlas.prepare("dragon", "fire");
			case PLINKO -> Atlas.prepare("casino", "plinko");
			case SLOTS -> Atlas.prepare("casino");
			case SCATHA -> {
				Atlas.prepare("scatha", "smoke");
				ScathaAnimation.prepare();
			}
			case VOIDGLOOM -> {
				// The puffs of dust are on the sheet of the fire.
				switch (RngConfig.get().voidgloomStyleValue()) {
					case ANIME -> Atlas.prepare("anime", "fire");
					case CINEMA -> Atlas.prepare("cinema", "smoke", "voidfire");
					case CLASSIC -> {
					}
				}
			}
			case REVENANT -> {
				Atlas.prepare("revenant", "paint", "smoke");
				RevenantAnimation.prepare();
			}
			case TARANTULA -> TarantulaAnimation.prepare();
			case INFERNO -> InfernoFire.prepare();
			case TIKI -> Atlas.prepare("fire", "smoke", "tiki");
			default -> {
			}
		}
	}
}
