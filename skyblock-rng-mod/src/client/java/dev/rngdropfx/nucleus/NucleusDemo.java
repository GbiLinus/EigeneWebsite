package dev.rngdropfx.nucleus;

import java.util.ArrayList;
import java.util.List;

/** A made-up but realistic Crystal Nucleus loot bundle for the test buttons and commands. */
public final class NucleusDemo {
	private NucleusDemo() {
	}

	/**
	 * @param jackpot null for no jackpot, otherwise the jackpot item, e.g. "Divan's Alloy" or "Jade Dye"
	 */
	public static List<NucleusReward> rewards(String jackpot) {
		List<NucleusReward> rewards = new ArrayList<>();
		add(rewards, "Fine Ruby Gemstone", 1, 0x5555FF);
		add(rewards, "Fine Amethyst Gemstone", 1, 0x5555FF);
		add(rewards, "Fine Jade Gemstone", 1, 0x5555FF);
		add(rewards, "Fine Amber Gemstone", 1, 0x5555FF);
		add(rewards, "Fine Sapphire Gemstone", 1, 0x5555FF);
		add(rewards, "Fine Topaz Gemstone", 1, 0x5555FF);
		add(rewards, "Flawed Amber Gemstone", 40, 0x55FF55);
		add(rewards, "Flawed Topaz Gemstone", 6, 0x55FF55);
		add(rewards, "Oil Barrel", 1, 0x55FF55);
		add(rewards, "Bob-omb", 20, 0x5555FF);
		add(rewards, "Pickonimbus 2000", 1, 0xAA00AA);
		add(rewards, "Jaderald", 1, 0xAA00AA);
		add(rewards, "Helix Fossil", 1, 0xFFAA00);
		add(rewards, "Wishing Compass", 3, 0x55FF55);
		add(rewards, "Gold Essence", 10, 0xFFAA00);
		add(rewards, "Ruby Crystal", 1, 0xFFAA00);
		add(rewards, "Treasurite", 10, 0xAA00AA);
		add(rewards, "Flawless Sapphire Gemstone", 1, 0xAA00AA);
		add(rewards, "Gemstone Powder", 4325, 0xFF55FF);
		if (jackpot != null && !jackpot.isBlank()) {
			add(rewards, jackpot, 1, 0xFFAA00);
		}
		return rewards;
	}

	private static void add(List<NucleusReward> rewards, String name, int count, int color) {
		rewards.add(new NucleusReward(name, count, color, NucleusLoot.ring(name, count, color)));
	}
}
