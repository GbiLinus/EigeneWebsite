package dev.rngdropfx.detect;

import java.util.Locale;

/**
 * How rare a drop is. Every tier has its own animation strength, length and colour.
 * The order of the constants matters: a later constant is always the rarer one.
 */
public enum DropTier {
	RARE(0xFFAA00, 3_500L),
	VERY_RARE(0xAA55FF, 4_500L),
	CRAZY_RARE(0xFF55FF, 5_500L),
	PRAY_RNGESUS(0xFF5555, 7_000L),
	RNGESUS_INCARNATE(0xFFD700, 9_000L);

	private final int color;
	private final long baseDurationMs;

	DropTier(int color, long baseDurationMs) {
		this.color = color;
		this.baseDurationMs = baseDurationMs;
	}

	/** RGB colour without alpha. */
	public int color() {
		return color;
	}

	public long baseDurationMs() {
		return baseDurationMs;
	}

	/** 1 (RARE) to 5 (RNGESUS_INCARNATE). */
	public int level() {
		return ordinal() + 1;
	}

	public boolean atLeast(DropTier other) {
		return ordinal() >= other.ordinal();
	}

	public String translationKey() {
		return "rngdropfx.tier." + name().toLowerCase(Locale.ROOT);
	}

	public static DropTier max(DropTier a, DropTier b) {
		if (a == null) {
			return b;
		}
		if (b == null) {
			return a;
		}
		return a.ordinal() >= b.ordinal() ? a : b;
	}

	/**
	 * Lenient parser for config values and command arguments.
	 * Accepts the constant name in any case, spaces or dashes instead of underscores,
	 * the numbers 1 to 5 and a few common aliases. Returns {@code fallback} for anything else.
	 */
	public static DropTier parse(String value, DropTier fallback) {
		if (value == null) {
			return fallback;
		}
		String key = value.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
		if (key.isEmpty()) {
			return fallback;
		}
		switch (key) {
			case "1":
				return RARE;
			case "2":
				return VERY_RARE;
			case "3":
				return CRAZY_RARE;
			case "4":
			case "PRAY":
			case "PRAY_TO_RNGESUS":
				return PRAY_RNGESUS;
			case "5":
			case "RNGESUS":
			case "INCARNATE":
			case "INSANE":
				return RNGESUS_INCARNATE;
			case "CRAZY":
			case "EXTRAORDINARY":
				return CRAZY_RARE;
			case "VERY":
				return VERY_RARE;
			default:
				break;
		}
		for (DropTier tier : values()) {
			if (tier.name().equals(key)) {
				return tier;
			}
		}
		return fallback;
	}
}
