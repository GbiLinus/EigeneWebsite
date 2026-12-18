package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;

/**
 * An original phonk-style beat for the Tiki tower, played on note blocks: a cowbell riff, an 808 on
 * the bass note block, kick, snare and hi-hat. Eighth notes of 0.15 s, so a bar of eight steps lasts
 * 1.2 s, as long as one row of the tower. The first bar is the intro: cowbell and hats only; the
 * drums and the bass drop in with the second.
 *
 * <p>Plain arithmetic without Minecraft classes, so it is unit tested.
 */
final class TikiBeat {
	/** Seconds per step (an eighth note). */
	static final float STEP = 0.15F;
	static final int STEPS_PER_BAR = 8;

	enum Voice {
		KICK, SNARE, HAT, BASS, COWBELL
	}

	/** One note: the instrument, its pitch in note-block semitones (0 to 24, 12 is the middle) and how loud. */
	record Note(Voice voice, int semitone, float volume) {
	}

	/** Two bars of cowbell riff and 808; -1 is a rest. */
	private static final int[] COWBELL = {19, -1, 19, 22, -1, 19, 17, -1, 19, -1, 19, 24, -1, 22, 19, 17};
	private static final int[] BASS = {7, -1, -1, 7, -1, -1, 10, -1, 5, -1, -1, 5, -1, -1, 3, -1};

	private TikiBeat() {
	}

	/** The notes of a step, counted from the start of the beat. */
	static List<Note> at(int step) {
		List<Note> notes = new ArrayList<>();
		if (step < 0) {
			return notes;
		}
		int loop = step % COWBELL.length;
		int inBar = step % STEPS_PER_BAR;
		boolean intro = step < STEPS_PER_BAR;
		if (COWBELL[loop] >= 0) {
			notes.add(new Note(Voice.COWBELL, COWBELL[loop], intro ? 0.45F : 0.6F));
		}
		notes.add(new Note(Voice.HAT, 12, inBar % 2 == 0 ? 0.32F : 0.18F));
		if (intro) {
			return notes;
		}
		if (inBar == 0 || inBar == 3 || (loop == 14)) {
			notes.add(new Note(Voice.KICK, 6, 0.9F));
		}
		if (inBar == 4) {
			notes.add(new Note(Voice.SNARE, 12, 0.8F));
		}
		if (BASS[loop] >= 0) {
			notes.add(new Note(Voice.BASS, BASS[loop], 0.85F));
		}
		return notes;
	}

	/** Note-block pitch of a semitone, 0.5 to 2. */
	static float pitch(int semitone) {
		return (float) Math.pow(2.0, (Math.max(0, Math.min(24, semitone)) - 12) / 12.0);
	}

	/** True if a step starts with the kick: the stage pulses on it. */
	static boolean kick(int step) {
		for (Note note : at(step)) {
			if (note.voice() == Voice.KICK) {
				return true;
			}
		}
		return false;
	}
}
