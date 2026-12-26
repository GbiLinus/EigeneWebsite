package dev.rngdropfx.fx;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/**
 * The music of the Tiki tower. The mod brings an original piece of its own, written by {@code music/tiki_lagoon.py}. A
 * resource pack of the player's own replaces it with a song: the file
 * {@code assets/rngdropfx/sounds/tiki_tiki.ogg} is enough, a sound event {@code rngdropfx:tiki_tiki} works too.
 *
 * <p>The song of a pack also plays for a few seconds when a Wiki Tiki is fished up. Everything starts from its beginning
 * and fades out instead of stopping hard.
 */
public final class TikiSong {
	/** The song of a resource pack: its sound event and the file it is in. */
	static final Identifier SOUND = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "tiki_tiki");
	/** The mod's own music. */
	private static final Identifier OWN = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "tiki_lagoon");
	/** How long the song plays when a Wiki Tiki is fished up. */
	public static final float CATCH_SECONDS = 5.0F;
	/** An Ogg file begins with a page whose first packet names the codec. */
	private static final int HEADER = 64;

	/** Whose music plays. */
	public enum Source {
		/** The mod's own. */
		OWN,
		/** A resource pack's file. */
		FILE,
		/** A resource pack's sound event, which names a file of its own. */
		EVENT,
		/** The mod's own, because the pack's file is no Ogg Vorbis file. */
		BROKEN;

		boolean fromPack() {
			return this == FILE || this == EVENT;
		}
	}

	private static Clip playing;

	private TikiSong() {
	}

	/** Where the music would come from now: from a resource pack if one brings a song that can be played. */
	public static Source source(Minecraft minecraft) {
		try {
			Optional<Resource> file = minecraft.getResourceManager().getResource(Sound.SOUND_LISTER.idToFile(SOUND));
			if (file.isPresent()) {
				try (InputStream in = file.get().open()) {
					return isVorbis(in.readNBytes(HEADER)) ? Source.FILE : Source.BROKEN;
				}
			}
			WeighedSoundEvents event = minecraft.getSoundManager().getSoundEvent(SOUND);
			return event != null && event.getWeight() > 0 ? Source.EVENT : Source.OWN;
		} catch (IOException | RuntimeException e) {
			return Source.OWN;
		}
	}

	/** Whether a file that begins like this is Ogg Vorbis, the only format the game plays. */
	static boolean isVorbis(byte[] header) {
		String text = new String(header, StandardCharsets.ISO_8859_1);
		return text.startsWith("OggS") && text.contains("\u0001vorbis");
	}

	/** True if a resource pack brings a song that can be played. */
	public static boolean available(Minecraft minecraft) {
		return source(minecraft).fromPack();
	}

	/** Whose music is playing now, or null for none. Used by the automated client test. */
	public static Source nowPlaying() {
		return playing == null || playing.isStopped() ? null : playing.from;
	}

	/** A Wiki Tiki was fished up: a few seconds of the song, if the switch is on and a pack brings it. */
	public static void onCatch(Minecraft minecraft) {
		RngConfig config = RngConfig.get();
		if (config.sounds && config.tikiSong && available(minecraft)) {
			play(minecraft, CATCH_SECONDS);
		}
	}

	/**
	 * Starts the music from the beginning, for {@code seconds} (0 or less: until {@link MusicClip#fadeOut}): the song of a
	 * resource pack if the player wants it, else the mod's own. What is still playing fades out first.
	 *
	 * @return the clip, or null if it could not be played
	 */
	static Clip play(Minecraft minecraft, float seconds) {
		if (playing != null && !playing.isStopped()) {
			playing.fadeOut();
		}
		float volume = Math.min(1.0F, RngConfig.get().soundVolumeValue());
		Source from = RngConfig.get().tikiSong ? source(minecraft) : Source.OWN;
		if (from == Source.BROKEN) {
			RngDropFxClient.LOGGER.warn("The Tiki song of the resource pack is no Ogg Vorbis file; the tower plays its own music");
		}
		Clip clip = new Clip(from, volume, seconds <= 0.0F ? -1 : Math.round(seconds * 20.0F));
		try {
			minecraft.getSoundManager().play(clip);
		} catch (RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not play the music of the Tiki tower", e);
			return null;
		}
		playing = clip;
		return clip;
	}

	/** The music, which knows whose it is. */
	static final class Clip extends MusicClip {
		private final Source from;

		private Clip(Source from, float loudness, int lifeTicks) {
			super(from.fromPack() ? SOUND : OWN, from != Source.EVENT, loudness, lifeTicks);
			this.from = from;
		}

		/** Whether it is the mod's own music, whose beat the film knows. */
		boolean own() {
			return !from.fromPack();
		}
	}
}
