package dev.rngdropfx.fx;

import dev.rngdropfx.config.AnimationKind;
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
			case PHOENIX -> Atlas.prepare("phoenix", "fire");
			case PLINKO, SLOTS -> Atlas.prepare("casino");
			case SCATHA -> Atlas.prepare("cave", "fire");
			case REVENANT, TIKI -> Atlas.prepare("fire");
			default -> {
			}
		}
	}
}
