package dev.rngdropfx.fx;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;

/** A piece of music, heard everywhere at the same loudness, that fades out at the end of its time or when told to. */
class MusicClip extends AbstractTickableSoundInstance {
	private static final int FADE_TICKS = 16;

	private final boolean direct;
	private final float loudness;
	private final int lifeTicks;
	private int age;
	private int fadeStart = -1;
	private int fadeTicks = FADE_TICKS;
	private boolean tape;

	/**
	 * @param sound     the sound event, or the file {@code sounds/<name>.ogg}
	 * @param direct    plays the file: nobody has to declare a sound event for it
	 * @param lifeTicks when it has faded out; below 0 for the end of the file
	 */
	MusicClip(Identifier sound, boolean direct, float loudness, int lifeTicks) {
		super(SoundEvent.createVariableRangeEvent(sound), SoundSource.UI, SoundInstance.createUnseededRandom());
		this.direct = direct;
		this.loudness = loudness;
		this.lifeTicks = lifeTicks;
		this.volume = loudness;
		this.pitch = 1.0F;
		this.relative = true;
		this.attenuation = SoundInstance.Attenuation.NONE;
	}

	/** Plays one of the mod's own files, as loud as the mod's sounds; null if they are off or it could not be played. */
	static MusicClip play(Minecraft minecraft, String name) {
		RngConfig config = RngConfig.get();
		if (!config.sounds) {
			return null;
		}
		MusicClip clip = new MusicClip(Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, name), true, Math.min(1.0F, config.soundVolumeValue()), -1);
		try {
			minecraft.getSoundManager().play(clip);
			return clip;
		} catch (RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Could not play {}", name, e);
			return null;
		}
	}

	@Override
	public WeighedSoundEvents resolve(SoundManager manager) {
		if (!direct) {
			return super.resolve(manager);
		}
		sound = new Sound(getIdentifier(), ConstantFloat.of(1.0F), ConstantFloat.of(1.0F), 1, Sound.Type.FILE, true, false, 16);
		WeighedSoundEvents event = new WeighedSoundEvents(getIdentifier(), null);
		event.addSound(sound);
		return event;
	}

	/** Fades the music out over a moment, then stops it. */
	void fadeOut() {
		fadeOut(FADE_TICKS);
	}

	void fadeOut(int ticks) {
		if (fadeStart < 0) {
			fadeStart = age;
			fadeTicks = Math.max(1, ticks);
		}
	}

	/** The same, but it runs down like a tape whose player lost its power. */
	void runDown() {
		tape = true;
		fadeOut();
	}

	@Override
	public void tick() {
		age++;
		if (lifeTicks > 0 && age >= lifeTicks - FADE_TICKS) {
			fadeOut();
		}
		if (fadeStart >= 0) {
			float left = 1.0F - (age - fadeStart) / (float) fadeTicks;
			volume = loudness * Math.max(0.0F, tape ? Math.min(1.0F, 1.6F * left) : left);
			if (tape) {
				pitch = 0.5F + 0.5F * Math.max(0.0F, left);
			}
			if (left <= 0.0F) {
				stop();
			}
		}
	}
}
