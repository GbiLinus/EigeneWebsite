package dev.rngdropfx.fx;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * The Tiki Tiki song. The mod does not ship any music: a resource pack of the player's own brings
 * it, as the sound event {@code rngdropfx:tiki_tiki} with the file
 * {@code assets/rngdropfx/sounds/tiki_tiki.ogg}. Without it nothing plays here, and the Tiki tower
 * keeps its own note-block beat.
 *
 * <p>The song starts from its beginning every time: for a few seconds when a Wiki Tiki is fished
 * up, and its intro when the Tiki tower begins. It fades out instead of stopping hard.
 */
public final class TikiSong {
	static final Identifier SOUND = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "tiki_tiki");
	private static final Identifier FILE = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "sounds/tiki_tiki.ogg");
	/** How long the song plays when a Wiki Tiki is fished up. */
	public static final float CATCH_SECONDS = 5.0F;
	private static final int FADE_TICKS = 16;

	private static Clip playing;

	private TikiSong() {
	}

	/** True if a resource pack brings the song. */
	public static boolean available(Minecraft minecraft) {
		try {
			return minecraft.getSoundManager().getSoundEvent(SOUND) != null && minecraft.getResourceManager().getResource(FILE).isPresent();
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** A Wiki Tiki was fished up: a few seconds of the song, if the switch is on and a pack brings it. */
	public static void onCatch(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		if (config.sounds && config.tikiSong) {
			play(minecraft, CATCH_SECONDS);
		}
	}

	/**
	 * Starts the song from the beginning, for {@code seconds} (0 or less: until {@link Clip#fadeOut}).
	 * A song that is still playing fades out first.
	 *
	 * @return the clip, or null if no pack brings the song
	 */
	static Clip play(Minecraft minecraft, float seconds) {
		if (!available(minecraft)) {
			return null;
		}
		if (playing != null && !playing.isStopped()) {
			playing.fadeOut();
		}
		float volume = Math.min(1.0F, RngConfig.get().soundVolumeValue());
		Clip clip = new Clip(volume, seconds <= 0.0F ? -1 : Math.round(seconds * 20.0F));
		try {
			minecraft.getSoundManager().play(clip);
		} catch (RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not play the Tiki Tiki song", e);
			return null;
		}
		playing = clip;
		return clip;
	}

	/** The song, heard everywhere at the same loudness, that fades out at the end of its time or when told to. */
	static final class Clip extends AbstractTickableSoundInstance {
		private final float loudness;
		private final int lifeTicks;
		private int age;
		private int fadeStart = -1;

		private Clip(float loudness, int lifeTicks) {
			super(SoundEvent.createVariableRangeEvent(SOUND), SoundSource.UI, SoundInstance.createUnseededRandom());
			this.loudness = loudness;
			this.lifeTicks = lifeTicks;
			this.volume = loudness;
			this.pitch = 1.0F;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
		}

		/** Fades the song out over a moment, then stops it. */
		void fadeOut() {
			if (fadeStart < 0) {
				fadeStart = age;
			}
		}

		@Override
		public void tick() {
			age++;
			if (lifeTicks > 0 && fadeStart < 0 && age >= lifeTicks - FADE_TICKS) {
				fadeStart = age;
			}
			if (fadeStart >= 0) {
				float left = 1.0F - (age - fadeStart) / (float) FADE_TICKS;
				volume = loudness * Math.max(0.0F, left);
				if (left <= 0.0F) {
					stop();
				}
			}
		}
	}
}
