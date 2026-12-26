package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import dev.rngdropfx.config.DropSound;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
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
	/** Ticks added to every sound scheduled while a delayed jingle is being laid out. */
	private int offset;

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
		pending.add(new Scheduled(now + offset + delayTicks, sound, pitch, volume));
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
	 * The sound of every scene's reveal, in the chosen {@link DropSound}: a totem going off, and under it a
	 * chord (crystal, arcade, orchestra) or the fanfare of the hardest advancements (classic). The totem
	 * slider sets the first, the fanfare slider the second.
	 */
	static void playTotemReveal(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		float totem = config.totemSoundVolumeValue();
		float fanfare = config.fanfareVolumeValue();
		play(minecraft, SoundEvents.TOTEM_USE, 1.0F, 0.55F * totem);
		switch (config.dropSoundValue()) {
			case CLASSIC -> play(minecraft, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, fanfare);
			case CRYSTAL -> {
				play(minecraft, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9F, 0.9F * fanfare);
				playChord(minecraft, SoundEvents.NOTE_BLOCK_BELL.value(), 0.5F, new int[] {0, 4, 7, 12}, 0.5F * fanfare);
				play(minecraft, SoundEvents.PLAYER_LEVELUP, 1.25F, 0.35F * fanfare);
				SHARED.sparkle(3, SoundEvents.NOTE_BLOCK_CHIME.value(), new float[] {2.0F, 1.682F, 1.498F, 2.0F}, 2, 0.32F * fanfare);
				SHARED.at(6, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.2F, 0.45F * fanfare);
			}
			case ARCADE -> {
				play(minecraft, SoundEvents.PLAYER_LEVELUP, 1.0F, 0.5F * fanfare);
				playChord(minecraft, SoundEvents.NOTE_BLOCK_BIT.value(), 1.0F, new int[] {0, 4, 7, 12}, 0.4F * fanfare);
				SHARED.arpeggio(3, SoundEvents.NOTE_BLOCK_BIT.value(), 1.0F, new int[] {12, 16, 19, 24}, 1, 0.4F * fanfare);
			}
			case ORCHESTRA -> {
				playChord(minecraft, SoundEvents.NOTE_BLOCK_TRUMPET.value(), 0.5F, new int[] {0, 4, 7}, 0.45F * fanfare);
				playChord(minecraft, SoundEvents.NOTE_BLOCK_HARP.value(), 0.5F, new int[] {0, 4, 7, 12}, 0.5F * fanfare);
				play(minecraft, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.6F, 0.8F * fanfare);
				play(minecraft, SoundEvents.NOTE_BLOCK_BELL.value(), 1.26F, 0.4F * fanfare);
				SHARED.arpeggio(3, SoundEvents.NOTE_BLOCK_HARP.value(), 0.5F, new int[] {12, 16, 19, 24}, 1, 0.4F * fanfare);
			}
		}
	}

	/** Sounds that outlive the call that started them, like the reveal's tail; ticked by the animation manager. */
	private static final SoundScheduler SHARED = new SoundScheduler();

	static void tickShared(Minecraft minecraft) {
		SHARED.tick(minecraft);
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

	/** {@code base} raised by {@code semitones}, inside the range the game plays. */
	static float note(float base, int semitones) {
		return Math.max(0.5F, Math.min(2.0F, base * (float) Math.pow(2.0, semitones / 12.0)));
	}

	/** Plays the notes of {@code semitones} one after another, {@code step} ticks apart. */
	private void arpeggio(int delayTicks, SoundEvent sound, float basePitch, int[] semitones, int step, float volume) {
		for (int i = 0; i < semitones.length; i++) {
			at(delayTicks + i * step, sound, note(basePitch, semitones[i]), volume);
		}
	}

	/** Plays the notes of {@code semitones} together. */
	private void chord(int delayTicks, SoundEvent sound, float basePitch, int[] semitones, float volume) {
		for (int semitone : semitones) {
			at(delayTicks, sound, note(basePitch, semitone), volume);
		}
	}

	private static void playChord(Minecraft minecraft, SoundEvent sound, float basePitch, int[] semitones, float volume) {
		for (int semitone : semitones) {
			play(minecraft, sound, note(basePitch, semitone), volume);
		}
	}

	/**
	 * A rise: the notes one tick apart, getting louder from {@code from} to {@code to}. The build-up before
	 * the hit.
	 */
	private void riser(int delayTicks, SoundEvent sound, float basePitch, int[] semitones, int step, float from, float to) {
		for (int i = 0; i < semitones.length; i++) {
			float volume = from + (to - from) * i / Math.max(1, semitones.length - 1);
			at(delayTicks + i * step, sound, note(basePitch, semitones[i]), volume);
		}
	}

	/** High notes that fade out, {@code step} ticks apart: the glitter after the hit. */
	private void sparkle(int delayTicks, SoundEvent sound, float[] pitches, int step, float volume) {
		for (int i = 0; i < pitches.length; i++) {
			at(delayTicks + i * step, sound, pitches[i], volume * (1.0F - 0.6F * i / Math.max(1, pitches.length)));
		}
	}

	/** A drum roll that swells: one hit a tick, louder towards its end. */
	private void roll(int delayTicks, int ticks, float from, float to) {
		SoundEvent snare = SoundEvents.NOTE_BLOCK_SNARE.value();
		for (int i = 0; i < ticks; i++) {
			at(delayTicks + i, snare, 0.9F + 0.2F * (i % 2), from + (to - from) * i / Math.max(1, ticks - 1));
		}
	}

	private static final int[] SCALE_UP = {0, 2, 4, 5, 7, 9, 11, 12, 14, 16, 17, 19, 21, 23, 24};

	private static int[] scale(int notes) {
		return java.util.Arrays.copyOf(SCALE_UP, Math.min(notes, SCALE_UP.length));
	}

	void playFor(DropEvent event) {
		playFor(event.tier(), event.category().sound());
	}

	/**
	 * The jingle of a tier, started so that its hit, the loud moment after the build-up, comes
	 * {@code hitInTicks} ticks from now: a scene lets the sound land on its own reveal. If the build-up is
	 * longer than that, it starts right away.
	 */
	void playFor(DropTier tier, SoundEvent accent, int hitInTicks) {
		// The classic jingles start at once, as they always did.
		offset = RngConfig.get().dropSoundValue() == DropSound.CLASSIC ? 0 : Math.max(0, hitInTicks - hitTicks(tier));
		try {
			playFor(tier, accent);
		} finally {
			offset = 0;
		}
	}

	/** Ticks from the start of a tier's jingle in the chosen style to its hit. */
	static int hitTicks(DropTier tier) {
		return switch (RngConfig.get().dropSoundValue()) {
			case CLASSIC -> 0;
			case CRYSTAL -> switch (tier) {
				case RARE -> 0;
				case VERY_RARE -> 5;
				case CRAZY_RARE -> 12;
				case PRAY_RNGESUS -> 17;
				case RNGESUS_INCARNATE -> 19;
			};
			case ARCADE -> switch (tier) {
				case RARE -> 0;
				case VERY_RARE -> 6;
				case CRAZY_RARE -> 10;
				case PRAY_RNGESUS, RNGESUS_INCARNATE -> 18;
			};
			case ORCHESTRA -> switch (tier) {
				case RARE -> 0;
				case VERY_RARE -> 5;
				case CRAZY_RARE -> 11;
				case PRAY_RNGESUS -> 17;
				case RNGESUS_INCARNATE -> 19;
			};
		};
	}

	/** The jingle of a tier in the chosen {@link DropSound}, with {@code accent}, the category's own sound. */
	void playFor(DropTier tier, SoundEvent accent) {
		switch (RngConfig.get().dropSoundValue()) {
			case CLASSIC -> classic(tier, accent);
			case CRYSTAL -> crystal(tier, accent);
			case ARCADE -> arcade(tier, accent);
			case ORCHESTRA -> orchestra(tier, accent);
		}
	}

	/**
	 * Crystal: the more rare, the longer the rise of chimes before the hit. Every hit is a short silence
	 * after the rise, then a bell chord on a ringing amethyst, with a low thump from the second-highest tier
	 * on, and high chimes that fade out.
	 */
	private void crystal(DropTier tier, SoundEvent accent) {
		SoundEvent chime = SoundEvents.NOTE_BLOCK_CHIME.value();
		SoundEvent bell = SoundEvents.NOTE_BLOCK_BELL.value();
		SoundEvent bass = SoundEvents.NOTE_BLOCK_BASS.value();
		SoundEvent drum = SoundEvents.NOTE_BLOCK_BASEDRUM.value();
		switch (tier) {
			case RARE -> {
				at(0, SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, 0.9F);
				at(0, chime, 1.0F, 0.55F);
				at(2, chime, note(1.0F, 7), 0.5F);
				at(4, bell, 2.0F, 0.3F);
				at(5, accent, 1.0F, 0.35F);
			}
			case VERY_RARE -> {
				riser(0, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, new int[] {0, 4, 7}, 1, 0.45F, 0.75F);
				at(5, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 0.9F);
				chord(5, bell, 0.75F, new int[] {0, 4, 7}, 0.5F);
				at(5, chime, note(1.0F, 4), 0.45F);
				at(5, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.4F, 0.35F);
				sparkle(8, chime, new float[] {2.0F, 1.498F, 1.888F}, 2, 0.3F);
				at(9, accent, 1.0F, 0.45F);
			}
			case CRAZY_RARE -> {
				at(0, SoundEvents.BEACON_POWER_SELECT, 1.5F, 0.45F);
				riser(0, chime, 0.5F, scale(10), 1, 0.25F, 0.7F);
				at(12, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, 1.0F);
				chord(12, bell, 0.6F, new int[] {0, 4, 7, 12}, 0.6F);
				at(12, bass, 0.6F, 0.8F);
				at(12, SoundEvents.PLAYER_LEVELUP, 1.6F, 0.45F);
				at(12, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0F, 0.5F);
				at(14, accent, 1.0F, 0.55F);
				at(15, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.2F, 0.6F);
				sparkle(15, chime, new float[] {2.0F, 1.682F, 1.782F, 2.0F}, 2, 0.32F);
			}
			case PRAY_RNGESUS -> {
				at(0, SoundEvents.BEACON_ACTIVATE, 1.3F, 0.6F);
				at(0, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2F, 0.4F);
				riser(0, chime, 0.5F, scale(14), 1, 0.2F, 0.8F);
				at(8, SoundEvents.END_PORTAL_FRAME_FILL, 1.3F, 0.5F);
				at(17, SoundEvents.TOTEM_USE, 1.0F, 0.55F);
				at(17, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7F, 1.0F);
				chord(17, bell, 0.5F, new int[] {0, 4, 7, 12, 16}, 0.7F);
				at(17, bass, 0.5F, 1.0F);
				at(17, drum, 0.6F, 0.9F);
				at(17, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 0.7F);
				at(19, accent, 1.0F, 0.7F);
				at(20, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 0.7F);
				sparkle(20, chime, new float[] {2.0F, 1.498F, 1.26F, 1.0F, 0.749F}, 2, 0.4F);
				at(24, SoundEvents.BELL_RESONATE, 1.2F, 0.45F);
				at(30, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.3F, 0.5F);
			}
			case RNGESUS_INCARNATE -> {
				at(0, SoundEvents.BEACON_ACTIVATE, 1.0F, 0.7F);
				at(0, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9F, 0.5F);
				at(0, SoundEvents.CONDUIT_ACTIVATE, 1.2F, 0.5F);
				riser(0, chime, 0.5F, scale(15), 1, 0.2F, 0.9F);
				riser(1, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, new int[] {0, 3, 7, 10, 12, 15, 19}, 2, 0.3F, 0.7F);
				at(10, SoundEvents.END_PORTAL_FRAME_FILL, 1.1F, 0.6F);
				at(19, SoundEvents.END_PORTAL_SPAWN, 1.3F, 0.45F);
				at(19, SoundEvents.TOTEM_USE, 0.9F, 0.6F);
				at(19, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6F, 1.0F);
				chord(19, bell, 0.5F, new int[] {0, 4, 7, 12, 16, 19}, 0.75F);
				at(19, bass, 0.5F, 1.0F);
				at(19, drum, 0.5F, 1.0F);
				at(19, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.9F, 0.8F);
				at(21, accent, 1.0F, 0.8F);
				sparkle(22, chime, new float[] {2.0F, 1.782F, 1.498F, 1.335F, 1.0F, 2.0F}, 2, 0.4F);
				at(23, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.6F);
				at(26, SoundEvents.BELL_RESONATE, 1.0F, 0.55F);
				for (int i = 0; i < 4; i++) {
					at(26 + i * 6, i % 2 == 0 ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.FIREWORK_ROCKET_BLAST, 0.9F + 0.1F * i, 0.6F);
				}
				at(28, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 0.7F);
				at(38, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.2F, 0.6F);
			}
		}
	}

	/** Arcade: chiptune runs on the bit note block, a drum under the hit, a short victory loop for the top tiers. */
	private void arcade(DropTier tier, SoundEvent accent) {
		SoundEvent bit = SoundEvents.NOTE_BLOCK_BIT.value();
		SoundEvent bass = SoundEvents.NOTE_BLOCK_BASS.value();
		SoundEvent drum = SoundEvents.NOTE_BLOCK_BASEDRUM.value();
		SoundEvent hat = SoundEvents.NOTE_BLOCK_HAT.value();
		switch (tier) {
			case RARE -> {
				arpeggio(0, bit, 1.0F, new int[] {0, 7, 12}, 1, 0.6F);
				at(4, accent, 1.0F, 0.35F);
			}
			case VERY_RARE -> {
				arpeggio(0, bit, 0.8F, new int[] {0, 4, 7, 12}, 1, 0.55F);
				chord(6, bit, 0.8F, new int[] {12, 16, 19}, 0.4F);
				at(6, hat, 1.0F, 0.5F);
				at(8, accent, 1.0F, 0.45F);
			}
			case CRAZY_RARE -> {
				riser(0, bit, 0.6F, scale(8), 1, 0.35F, 0.6F);
				arpeggio(10, bit, 0.6F, new int[] {12, 16, 19, 24}, 1, 0.6F);
				at(10, bass, 0.6F, 0.8F);
				at(10, drum, 0.7F, 0.8F);
				arpeggio(15, bit, 0.6F, new int[] {24, 24, 24}, 2, 0.45F);
				at(13, accent, 1.0F, 0.55F);
			}
			case PRAY_RNGESUS -> {
				for (int i = 0; i < 10; i++) {
					at(i, hat, 1.0F + 0.05F * i, 0.2F + 0.05F * i);
				}
				riser(0, bit, 0.5F, scale(15), 1, 0.3F, 0.65F);
				chord(18, bit, 1.0F, new int[] {0, 4, 7, 12}, 0.45F);
				at(18, bass, 0.5F, 1.0F);
				at(18, drum, 0.6F, 1.0F);
				at(18, SoundEvents.PLAYER_LEVELUP, 1.0F, 0.6F);
				arpeggio(21, bit, 1.0F, new int[] {0, 4, 7, 12, 7, 12, 16, 19}, 1, 0.5F);
				at(21, accent, 1.0F, 0.7F);
				at(24, drum, 0.6F, 0.7F);
			}
			case RNGESUS_INCARNATE -> {
				for (int i = 0; i < 14; i++) {
					at(i, hat, 1.0F + 0.04F * i, 0.2F + 0.04F * i);
				}
				riser(0, bit, 0.5F, scale(15), 1, 0.3F, 0.7F);
				at(8, SoundEvents.BEACON_ACTIVATE, 1.4F, 0.5F);
				chord(18, bit, 1.0F, new int[] {0, 4, 7, 12}, 0.5F);
				at(18, bass, 0.5F, 1.0F);
				at(18, drum, 0.5F, 1.0F);
				at(18, SoundEvents.PLAYER_LEVELUP, 1.0F, 0.7F);
				at(18, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 0.6F);
				int[] loop = {0, 4, 7, 12, 7, 4, 12, 16, 19, 24};
				arpeggio(21, bit, 1.0F, loop, 1, 0.5F);
				arpeggio(32, bit, 1.0F, loop, 1, 0.45F);
				for (int i = 0; i < 6; i++) {
					at(21 + i * 4, drum, 0.6F, 0.6F);
				}
				at(22, accent, 1.0F, 0.8F);
				at(30, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 0.7F);
			}
		}
	}

	/**
	 * Orchestra: harp and flute for the low tiers; from the middle tier on a drum roll that swells into a
	 * chord of brass, harp, bell and timpani, and for the top tiers a closing cadence.
	 */
	private void orchestra(DropTier tier, SoundEvent accent) {
		SoundEvent harp = SoundEvents.NOTE_BLOCK_HARP.value();
		SoundEvent flute = SoundEvents.NOTE_BLOCK_FLUTE.value();
		SoundEvent bell = SoundEvents.NOTE_BLOCK_BELL.value();
		SoundEvent trumpet = SoundEvents.NOTE_BLOCK_TRUMPET.value();
		SoundEvent bass = SoundEvents.NOTE_BLOCK_BASS.value();
		SoundEvent drum = SoundEvents.NOTE_BLOCK_BASEDRUM.value();
		switch (tier) {
			case RARE -> {
				arpeggio(0, harp, 0.8F, new int[] {0, 4, 7}, 1, 0.6F);
				at(3, flute, note(0.8F, 12), 0.45F);
				at(5, accent, 1.0F, 0.35F);
			}
			case VERY_RARE -> {
				roll(0, 4, 0.2F, 0.5F);
				chord(5, harp, 0.7F, new int[] {0, 4, 7, 12}, 0.55F);
				at(5, flute, note(0.7F, 12), 0.45F);
				at(5, bell, note(0.7F, 16), 0.35F);
				at(5, drum, 0.7F, 0.7F);
				arpeggio(8, harp, 0.7F, new int[] {12, 16, 19, 24}, 1, 0.4F);
				at(9, accent, 1.0F, 0.45F);
			}
			case CRAZY_RARE -> {
				roll(0, 10, 0.15F, 0.65F);
				chord(11, trumpet, 0.6F, new int[] {0, 4, 7}, 0.5F);
				chord(11, harp, 0.6F, new int[] {0, 4, 7, 12, 16}, 0.55F);
				chord(11, flute, 0.6F, new int[] {12, 19}, 0.4F);
				at(11, bell, note(0.6F, 24), 0.35F);
				at(11, bass, 0.6F, 0.8F);
				at(11, drum, 0.6F, 0.9F);
				arpeggio(14, harp, 0.6F, new int[] {12, 16, 19, 24}, 1, 0.4F);
				at(13, accent, 1.0F, 0.55F);
				at(16, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.1F, 0.5F);
			}
			case PRAY_RNGESUS -> {
				roll(0, 15, 0.1F, 0.75F);
				for (int i = 0; i < 4; i++) {
					at(i * 4, drum, 0.55F, 0.35F + 0.1F * i);
				}
				chord(17, trumpet, 0.5F, new int[] {0, 4, 7, 12}, 0.55F);
				chord(17, harp, 0.5F, new int[] {0, 4, 7, 12, 16}, 0.55F);
				chord(17, flute, 0.5F, new int[] {12, 16, 19}, 0.4F);
				at(17, bell, note(0.5F, 24), 0.4F);
				at(17, bass, 0.5F, 1.0F);
				at(17, drum, 0.5F, 1.0F);
				at(17, SoundEvents.TOTEM_USE, 1.0F, 0.45F);
				at(19, accent, 1.0F, 0.7F);
				// The cadence: the chord a fourth up, then home.
				chord(23, trumpet, 0.5F, new int[] {5, 9, 12}, 0.45F);
				chord(23, harp, 0.5F, new int[] {5, 9, 12, 17}, 0.45F);
				chord(27, trumpet, 0.5F, new int[] {0, 4, 7, 12}, 0.55F);
				chord(27, harp, 0.5F, new int[] {0, 4, 7, 12, 16, 19}, 0.5F);
				at(27, bell, note(0.5F, 24), 0.4F);
				at(27, drum, 0.5F, 0.9F);
				at(27, bass, 0.5F, 0.9F);
				at(29, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 0.6F);
			}
			case RNGESUS_INCARNATE -> {
				roll(0, 17, 0.1F, 0.85F);
				for (int i = 0; i < 5; i++) {
					at(i * 4, drum, 0.5F, 0.35F + 0.1F * i);
				}
				at(6, SoundEvents.BEACON_ACTIVATE, 1.2F, 0.5F);
				chord(19, trumpet, 0.5F, new int[] {0, 4, 7, 12}, 0.6F);
				chord(19, harp, 0.5F, new int[] {0, 4, 7, 12, 16, 19}, 0.55F);
				chord(19, flute, 0.5F, new int[] {12, 16, 19}, 0.45F);
				at(19, bell, note(0.5F, 24), 0.45F);
				at(19, bass, 0.5F, 1.0F);
				at(19, drum, 0.5F, 1.0F);
				at(19, SoundEvents.TOTEM_USE, 0.9F, 0.5F);
				at(19, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.9F, 0.7F);
				at(21, accent, 1.0F, 0.8F);
				chord(25, trumpet, 0.5F, new int[] {5, 9, 12}, 0.5F);
				chord(25, harp, 0.5F, new int[] {5, 9, 12, 17}, 0.45F);
				chord(29, trumpet, 0.5F, new int[] {7, 11, 14}, 0.5F);
				chord(29, harp, 0.5F, new int[] {7, 11, 14, 19}, 0.45F);
				chord(33, trumpet, 0.5F, new int[] {0, 4, 7, 12}, 0.6F);
				chord(33, harp, 0.5F, new int[] {0, 4, 7, 12, 16, 19, 24}, 0.5F);
				at(33, bell, note(0.5F, 24), 0.45F);
				at(33, drum, 0.5F, 1.0F);
				at(33, bass, 0.5F, 1.0F);
				at(33, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.5F);
				for (int i = 0; i < 3; i++) {
					at(36 + i * 6, i % 2 == 0 ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.FIREWORK_ROCKET_BLAST, 0.9F + 0.1F * i, 0.6F);
				}
				at(40, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 0.7F);
			}
		}
	}

	/** Classic: the note-block jingles of the first versions. */
	private void classic(DropTier tier, SoundEvent accent) {
		SoundEvent pling = SoundEvents.NOTE_BLOCK_PLING.value();
		SoundEvent bell = SoundEvents.NOTE_BLOCK_BELL.value();
		SoundEvent chime = SoundEvents.NOTE_BLOCK_CHIME.value();

		switch (tier) {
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
