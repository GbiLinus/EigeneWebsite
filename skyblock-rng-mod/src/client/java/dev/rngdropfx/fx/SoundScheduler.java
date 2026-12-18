package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Plays the jingle of a drop: a few sounds spread over the next ticks, bigger for rarer tiers,
 * plus the accent sound of the category. All sounds are UI sounds: only you hear them,
 * and they follow the game's own volume sliders.
 */
final class SoundScheduler {
	private record Scheduled(int tick, SoundEvent sound, float pitch, float volume) {
	}

	private final List<Scheduled> pending = new ArrayList<>();
	private int now;

	void tick(Minecraft minecraft) {
		now++;
		if (pending.isEmpty()) {
			return;
		}
		Iterator<Scheduled> iterator = pending.iterator();
		while (iterator.hasNext()) {
			Scheduled scheduled = iterator.next();
			if (scheduled.tick() <= now) {
				iterator.remove();
				play(minecraft, scheduled.sound(), scheduled.pitch(), scheduled.volume());
			}
		}
	}

	void clear() {
		pending.clear();
	}

	private void at(int delayTicks, SoundEvent sound, float pitch, float volume) {
		pending.add(new Scheduled(now + delayTicks, sound, pitch, volume));
	}

	/** Schedules one sound; 0 ticks plays it on the next tick. */
	void schedule(int delayTicks, SoundEvent sound, float pitch, float volume) {
		at(delayTicks, sound, pitch, volume);
	}

	/** Plays a sound right away. */
	static void playNow(Minecraft minecraft, SoundEvent sound, float pitch, float volume) {
		play(minecraft, sound, pitch, volume);
	}

	/**
	 * The sound of every scene's reveal: a totem going off, and under it the fanfare of the hardest
	 * advancements, the challenges.
	 */
	static void playTotemReveal(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		play(minecraft, SoundEvents.TOTEM_USE, 1.0F, 0.55F * config.totemSoundVolumeValue());
		play(minecraft, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, config.fanfareVolumeValue());
	}

	/** The fanfare when a ball lands in the jackpot slot of the Plinko board. */
	void playJackpot() {
		SoundEvent chime = SoundEvents.NOTE_BLOCK_CHIME.value();
		at(0, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.9F);
		at(0, SoundEvents.TOTEM_USE, 1.2F, 0.5F);
		arpeggio(2, chime, 0.6F, new int[] {0, 4, 7, 12, 16, 19, 24}, 2, 1.0F);
		for (int i = 0; i < 4; i++) {
			at(6 + i * 5, i % 2 == 0 ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.FIREWORK_ROCKET_BLAST, 0.9F + 0.1F * i, 0.7F);
		}
		at(24, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 0.8F);
	}

	/** Plays the notes of {@code semitones} one after another, {@code step} ticks apart. */
	private void arpeggio(int delayTicks, SoundEvent sound, float basePitch, int[] semitones, int step, float volume) {
		for (int i = 0; i < semitones.length; i++) {
			float pitch = basePitch * (float) Math.pow(2.0, semitones[i] / 12.0);
			at(delayTicks + i * step, sound, Math.min(pitch, 2.0F), volume);
		}
	}

	void playFor(DropEvent event) {
		SoundEvent accent = event.category().sound();
		SoundEvent pling = SoundEvents.NOTE_BLOCK_PLING.value();
		SoundEvent bell = SoundEvents.NOTE_BLOCK_BELL.value();
		SoundEvent chime = SoundEvents.NOTE_BLOCK_CHIME.value();

		switch (event.tier()) {
			case RARE -> {
				at(0, pling, 1.0F, 0.8F);
				at(3, pling, 1.5F, 0.8F);
				at(0, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F, 0.5F);
				at(5, accent, 1.0F, 0.4F);
			}
			case VERY_RARE -> {
				at(0, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.0F);
				arpeggio(0, pling, 0.8F, new int[] {0, 4, 7, 12}, 2, 0.9F);
				at(9, accent, 1.0F, 0.5F);
			}
			case CRAZY_RARE -> {
				at(0, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.7F);
				arpeggio(2, bell, 0.8F, new int[] {0, 4, 7, 12, 16}, 2, 0.9F);
				at(6, accent, 1.0F, 0.6F);
				at(12, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 0.8F);
			}
			case PRAY_RNGESUS -> {
				at(0, SoundEvents.TOTEM_USE, 1.0F, 0.6F);
				at(2, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 0.8F);
				at(4, SoundEvents.BEACON_ACTIVATE, 1.2F, 0.8F);
				arpeggio(4, chime, 0.7F, new int[] {0, 4, 7, 12, 16, 19}, 2, 1.0F);
				at(8, accent, 1.0F, 0.7F);
				at(10, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.2F, 0.6F);
				at(14, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.7F);
			}
			case RNGESUS_INCARNATE -> {
				at(0, SoundEvents.END_PORTAL_SPAWN, 1.0F, 0.55F);
				at(4, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 0.9F);
				arpeggio(6, chime, 0.5F, new int[] {0, 4, 7, 12, 16, 19, 24}, 2, 1.0F);
				at(8, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.8F);
				at(10, accent, 1.0F, 0.8F);
				for (int i = 0; i < 5; i++) {
					SoundEvent blast = i % 2 == 0 ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.FIREWORK_ROCKET_BLAST;
					at(12 + i * 6, blast, 0.9F + 0.1F * i, 0.7F);
				}
				at(20, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 0.8F);
				at(24, SoundEvents.BELL_RESONATE, 1.0F, 0.6F);
				at(34, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.2F, 0.7F);
			}
		}
	}

	private static void play(Minecraft minecraft, SoundEvent sound, float pitch, float volume) {
		float scaled = volume * RngConfig.get().soundVolumeValue();
		if (scaled <= 0.0F) {
			return;
		}
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, Math.min(scaled, 2.0F)));
	}
}
