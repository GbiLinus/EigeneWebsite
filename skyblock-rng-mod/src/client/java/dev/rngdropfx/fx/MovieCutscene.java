package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * MovieMode: the cutscene as a short film. Cinemascope bars and a fade to black, two title
 * cards ("RNGesus presents", "a film by &lt;player&gt;"), a 3-2-1 film leader, a hard cut to the
 * world where the camera circles the player while the item rises and lands with an
 * anamorphic lens flare, then end credits that stop on "THE END" and a fade back into the
 * game. Film grain, a vignette and a warm grade lie over the picture, and the game's HUD
 * is hidden for the length of the film.
 * <p>
 * The schedule lives in {@link MovieTimeline}; the reveal itself is drawn by {@link Cutscene}.
 */
final class MovieCutscene implements HudAnimation {
	private static final Atlas.Sprite STREAK = Atlas.sprite("streak");
	private static final String DIRECTOR = "RNGesus";
	private static final String PRODUCER = "RNG Drop FX";
	/** Film grain changes 24 times a second, like the frames of a film. */
	private static final float GRAIN_FPS = 24.0F;
	/** The ground of the title cards and the credits: the sky after dusk, no black hole in the film. */
	private static final int NIGHT_HIGH = 0x171434;
	private static final int NIGHT_LOW = 0x2A1D4C;
	private static final int LEADER_BACKGROUND = 0x26231E;
	private static final int LEADER_SWEEP = 0x48433A;
	private static final int LEADER_LINES = 0xD8D0BE;
	private static final int PAPER = 0xF2EEE6;
	private static final int CAPTION = 0xA9A398;
	/** The credits melody: semitones above the base note, one every {@link #NOTE_STEP} seconds. */
	private static final int[] MELODY = {0, 4, 7, 12, 11, 7, 4, 2, 0, 4, 7, 9, 7, 4, 0};
	private static final float NOTE_STEP = 0.42F;

	/** One block of the credits; {@code price} marks the box office line, whose value is the drop's price as it is now. */
	private record Credit(String label, String value, int color, float scale, boolean bold, boolean item, boolean price) {
		Credit(String label, String value, int color, float scale, boolean bold, boolean item) {
			this(label, value, color, scale, bold, item, false);
		}
	}

	private final DropEvent event;
	private final int dropNumber;
	private final MovieTimeline timeline;
	private final Cutscene scene;
	private final long seed;
	private final boolean useCamera;
	private final boolean hideHud;
	private final boolean filmLook;
	private final boolean playSounds;
	private final boolean skipOnDamage;

	private long startNanos;
	private SoundScheduler sounds;
	private String playerName = "";
	private List<Credit> credits;

	private boolean cameraStarted;
	private boolean cameraDone;
	/** The view before the film, if the film changed it. */
	private CameraType previousCamera;
	private final boolean preview;
	/** The film plays on a dark stage that covers the world. */
	private boolean fullscreen;
	private int lastHurtTime;
	private int lastCard = -1;
	private int lastCount;
	private boolean revealCue;
	private boolean impactCue;
	private boolean endCue;
	private int nextNote;
	private int worldTicks;

	MovieCutscene(DropEvent event, int dropNumber, RngConfig config) {
		this(event, dropNumber, config, false);
	}

	/**
	 * @param preview true in the menu preview: the film plays in a small frame, so it leaves the camera,
	 *                the HUD and the world alone, and damage does not end it
	 */
	MovieCutscene(DropEvent event, int dropNumber, RngConfig config, boolean preview) {
		this.preview = preview;
		this.event = event;
		this.dropNumber = dropNumber;
		float multiplier = config.durationMultiplierValue();
		this.timeline = new MovieTimeline(config.movieIntro, config.movieCredits, event.tier() == DropTier.RNGESUS_INCARNATE, multiplier);
		this.fullscreen = config.isFullscreen(AnimationKind.MOVIE);
		this.scene = new Cutscene(event, dropNumber, multiplier, preview, fullscreen);
		this.startNanos = SceneTime.nanos();
		this.seed = startNanos ^ event.itemName().hashCode() * 31L;
		// On the dark stage the world is hidden, so the camera stays where it is.
		this.useCamera = config.movieCamera && !preview && !fullscreen;
		this.hideHud = config.movieHideHud && !preview;
		this.filmLook = config.movieFilmLook;
		this.playSounds = config.sounds;
		this.skipOnDamage = config.movieSkipOnDamage && !preview;
	}

	private float elapsed() {
		return (SceneTime.nanos() - startNanos) / 1.0E9F;
	}

	private void jumpTo(float seconds) {
		startNanos = SceneTime.nanos() - (long) (seconds * 1.0E9);
	}

	// ----- Life cycle -----

	@Override
	public void setFullscreen(boolean on) {
		fullscreen = on;
		scene.setFullscreen(on);
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.MOVIE;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		// The film starts when it is shown, not when it was queued.
		startNanos = SceneTime.nanos();
		LocalPlayer player = minecraft.player;
		if (player != null) {
			playerName = player.getName().getString();
			lastHurtTime = player.hurtTime;
		}
		if (playerName.isBlank()) {
			playerName = tr("rngdropfx.movie.you");
		}
		if (!preview) {
			MovieHud.setHidden(hideHud);
		}
		if (playSounds && timeline.hasIntro()) {
			// The lights go down.
			SoundScheduler.playNow(minecraft, SoundEvents.BEACON_DEACTIVATE, 0.7F, 0.6F);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = elapsed();
		LocalPlayer player = minecraft.player;
		if (player != null) {
			// A hit or death ends the film at once, so nobody fights without HUD.
			int hurt = player.hurtTime;
			if (skipOnDamage && (hurt > lastHurtTime || player.isDeadOrDying())) {
				skip();
				t = elapsed();
			}
			lastHurtTime = hurt;
		}
		if (!preview) {
			MovieHud.setHidden(hideHud && timeline.hudHidden(t));
		}
		updateCamera(minecraft, player, t);
		if (playSounds) {
			cues(minecraft, t);
		}
		MovieTimeline.Phase phase = timeline.phaseAt(t);
		if (!preview && (worldTicks > 0 || phase == MovieTimeline.Phase.REVEAL && t >= timeline.impactAt())) {
			// Around the player: the film camera looks at the player from outside.
			WorldEffects.tick(minecraft, event, worldTicks++, 0.0);
		}
	}

	@Override
	public boolean isFinished() {
		return elapsed() >= timeline.end();
	}

	@Override
	public void hurry() {
		float t = elapsed();
		float next = timeline.hurry(t);
		if (next != t) {
			jumpTo(next);
		}
	}

	@Override
	public boolean skip() {
		float t = elapsed();
		float next = timeline.skip(t);
		if (next != t) {
			jumpTo(next);
		}
		return true;
	}

	@Override
	public String phase() {
		return timeline.phaseAt(elapsed()).name();
	}

	@Override
	public float progress() {
		return FxMath.clamp01(elapsed() / timeline.end());
	}

	@Override
	public void end(Minecraft minecraft) {
		if (preview) {
			// A real film may run at the same time: leave its HUD and camera alone.
			return;
		}
		MovieHud.setHidden(false);
		restoreCamera(minecraft);
		MovieCamera.stop();
	}

	private void updateCamera(Minecraft minecraft, LocalPlayer player, float t) {
		if (!useCamera || player == null) {
			return;
		}
		boolean wanted = timeline.cameraActive(t);
		if (wanted && !cameraStarted) {
			cameraStarted = true;
			CameraType current = minecraft.options.getCameraType();
			if (current.isFirstPerson()) {
				previousCamera = current;
				minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
			MovieCamera.start(player.getYRot());
		} else if (!wanted && cameraStarted) {
			restoreCamera(minecraft);
		}
	}

	private void restoreCamera(Minecraft minecraft) {
		if (!cameraStarted || cameraDone) {
			return;
		}
		cameraDone = true;
		MovieCamera.stop();
		// Only undo our own change: if the player switched the view meanwhile, keep theirs.
		if (previousCamera != null && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
			minecraft.options.setCameraType(previousCamera);
		}
		previousCamera = null;
	}

	// ----- Sound track -----

	private void cues(Minecraft minecraft, float t) {
		MovieTimeline.Phase phase = timeline.phaseAt(t);
		int card = timeline.titleCardAt(t);
		if (card >= 0 && card != lastCard) {
			lastCard = card;
			// A deep "dun" under every title card.
			play(minecraft, SoundEvents.NOTE_BLOCK_BASS.value(), 0.5F, 1.0F);
			play(minecraft, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 0.5F, 0.45F);
		}
		int count = timeline.countdownNumber(t);
		if (count > 0 && count != lastCount) {
			lastCount = count;
			// Projector tick and the beep of the film leader.
			play(minecraft, SoundEvents.NOTE_BLOCK_HAT.value(), 0.8F, 0.7F);
			play(minecraft, SoundEvents.NOTE_BLOCK_BIT.value(), count == 1 ? 2.0F : 1.5F, 0.35F);
		}
		if (phase == MovieTimeline.Phase.REVEAL) {
			if (!revealCue) {
				revealCue = true;
				if (timeline.hasIntro()) {
					play(minecraft, SoundEvents.ENDER_EYE_LAUNCH, 0.6F, 0.8F);
				}
			}
			if (!impactCue && t >= timeline.impactAt() - 0.06F) {
				impactCue = true;
				play(minecraft, SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 0.3F);
				if (sounds != null) {
					// The totem and the fanfare of the hardest advancements.
					SoundScheduler.playTotemReveal(minecraft);
				}
			}
		}
		if (phase == MovieTimeline.Phase.CREDITS) {
			if (timeline.creditsProgress(t) < 1.0F) {
				int due = (int) ((t - timeline.creditsStart() - 0.3F) / NOTE_STEP);
				if (due >= nextNote && due < MELODY.length) {
					// Only the newest note, so a lag spike never plays a chord of old notes.
					nextNote = due + 1;
					float pitch = (float) Math.min(2.0, 0.6 * Math.pow(2.0, MELODY[due] / 12.0));
					play(minecraft, SoundEvents.NOTE_BLOCK_HARP.value(), pitch, 0.55F);
					if (due % 4 == 0) {
						play(minecraft, SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.6F);
					}
				}
			} else if (!endCue) {
				endCue = true;
				play(minecraft, SoundEvents.NOTE_BLOCK_BELL.value(), 0.8F, 0.7F);
				play(minecraft, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2F, 0.6F);
				play(minecraft, SoundEvents.NOTE_BLOCK_HARP.value(), 0.6F, 0.6F);
			}
		}
	}

	private static void play(Minecraft minecraft, SoundEvent sound, float pitch, float volume) {
		SoundScheduler.playNow(minecraft, sound, pitch, volume);
	}

	// ----- Picture -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = elapsed();
		MovieTimeline.Phase phase = timeline.phaseAt(t);
		if (phase == MovieTimeline.Phase.DONE) {
			return;
		}
		RngConfig config = RngConfig.get();
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		// The footer and the skip hint stand where the bars are, whether these are drawn or not.
		int lane = MovieTimeline.barHeight(width, height);
		int fullBar = Math.round(SceneFrame.bar(lane));
		int bar = Math.round(fullBar * FxMath.easeOutCubic(timeline.bars(t)));
		int top = fullBar;
		int bottom = height - fullBar;
		DropTier tier = event.tier();
		int accent = tier == DropTier.RNGESUS_INCARNATE ? FxMath.hsv(t * 0.3F, 0.8F, 1.0F) : tier.color();
		float centerY = height * 0.44F + config.hudYOffset * 0.5F;

		if (fullscreen) {
			FullscreenStage.draw(graphics, FxMath.easeOutCubic(timeline.bars(t)), accent, t);
		}
		if (phase == MovieTimeline.Phase.REVEAL) {
			float local = t - timeline.revealStart();
			scene.drawScene(graphics, font, confetti, local, timeline.revealLength(), fullBar);
			float outro = FxMath.clamp01((timeline.revealLength() - local) / MovieTimeline.REVEAL_OUTRO);
			drawLensFlare(graphics, width, height, centerY, local, outro, accent);
		}
		boolean creditsVisible = timeline.hasCredits()
				&& (phase == MovieTimeline.Phase.CREDITS || phase == MovieTimeline.Phase.FINALE && t < timeline.blackAt());
		if (creditsVisible) {
			drawCredits(graphics, font, width, top, bottom, t);
		}

		if (filmLook && phase != MovieTimeline.Phase.TITLE && phase != MovieTimeline.Phase.COUNTDOWN) {
			drawGrade(graphics, width, top, bottom);
		}

		float black = timeline.blackness(t);
		if (black > 0.002F) {
			night(graphics, width, 0, height, black, accent);
		}
		if (phase == MovieTimeline.Phase.TITLE) {
			drawTitleCard(graphics, font, width, top, bottom, t);
		} else if (phase == MovieTimeline.Phase.COUNTDOWN) {
			drawLeader(graphics, font, width, top, bottom, t);
		} else if (phase == MovieTimeline.Phase.REVEAL && timeline.hasIntro()) {
			// The hard cut from the leader to the world: one bright frame.
			float since = t - timeline.revealStart();
			if (since < 0.18F) {
				Paint.fill(graphics, 0, top, width, bottom, FxMath.argb(0.4F * (1.0F - since / 0.18F), 0xFFFFFF));
			}
		}

		if (filmLook) {
			boolean onBlack = phase == MovieTimeline.Phase.TITLE || black > 0.6F;
			drawGrain(graphics, width, top, bottom, t, onBlack);
		}

		if (bar > 0) {
			// Bars last, so rays, sparkles and grain never spill into them.
			Paint.fill(graphics, 0, 0, width, bar, 0xFF000000);
			Paint.fill(graphics, 0, height - bar, width, height, 0xFF000000);
			if (Theme.hudThemed()) {
				float edge = 0.35F * timeline.bars(t) * (1.0F - black);
				UiDraw.glowLine(graphics, 0, width, bar, edge, Theme.accent());
				UiDraw.glowLine(graphics, 0, width, height - bar - 1, edge, Theme.accent());
			}
		}
		if (phase == MovieTimeline.Phase.REVEAL) {
			drawFooter(graphics, font, width, height, lane, accent);
		}
		drawSkipHint(graphics, font, width, lane, t);
	}

	/** The ground for everything that is only text: a sky after dusk with a touch of the drop's colour in the middle. */
	private static void night(GuiGraphicsExtractor graphics, int width, int top, int bottom, float alpha, int accent) {
		Paint.fillGradient(graphics, 0, top, width, bottom, FxMath.argb(alpha, NIGHT_HIGH), FxMath.argb(alpha, FxMath.mix(NIGHT_LOW, accent, 0.10F)));
		Shapes.light(graphics, width / 2.0F, (top + bottom) / 2.0F, 0.75F * (bottom - top), FxMath.argb(0.20F * alpha, accent));
	}

	/** An anamorphic lens flare at the moment of impact: a long horizontal streak with a blue tint and a few ghosts. */
	private static void drawLensFlare(GuiGraphicsExtractor graphics, int width, int height, float centerY, float local, float outro, int accent) {
		float after = local - MovieTimeline.IMPACT;
		if (after < 0.0F) {
			return;
		}
		float burst = (float) Math.exp(-after * 2.0F);
		float glow = 0.2F * FxMath.clamp01(after / 0.5F) * (0.7F + 0.3F * FxMath.pulse(local, 1.7F));
		float strength = (0.95F * burst + glow) * outro;
		if (strength < 0.01F) {
			return;
		}
		int cy = Math.round(centerY);
		int cx = width / 2;
		int blue = FxMath.mix(0x5FA8FF, accent, 0.3F);
		float reach = width * (0.3F + 0.45F * FxMath.clamp01(strength));
		float thick = height * 0.02F * (0.6F + strength);
		Paint.light(graphics, STREAK, cx - reach * 1.25F, cy - thick * 2.2F, cx + reach * 1.25F, cy + thick * 2.2F, FxMath.argb(strength * 0.6F, blue));
		Paint.light(graphics, STREAK, cx - reach, cy - thick, cx + reach, cy + thick, FxMath.argb(Math.min(1.0F, strength), 0xFFFFFF));
		Shapes.light(graphics, cx, cy, height * 0.42F * burst + height * 0.1F, FxMath.argb(0.55F * strength, blue));
		// Ghosts: soft discs along the streak, the way real lenses reflect a bright light.
		float unit = height / 360.0F;
		float[] positions = {-0.62F, -0.34F, 0.21F, 0.47F, 0.8F};
		float[] radii = {11.0F, 4.5F, 7.0F, 15.0F, 5.0F};
		for (int i = 0; i < positions.length; i++) {
			float x = cx + positions[i] * width * 0.5F;
			float y = cy + positions[i] * 10.0F * unit;
			int ghost = i % 2 == 0 ? blue : accent;
			Shapes.disc(graphics, x, y, radii[i] * unit, FxMath.argb(strength * 0.07F, ghost));
			Shapes.ring(graphics, x, y, radii[i] * unit, 0.8F * unit, FxMath.argb(strength * 0.12F, ghost));
		}
	}

	/** Two title cards on the night sky with wide letter spacing, a slow push-in and a little flicker. */
	private void drawTitleCard(GuiGraphicsExtractor graphics, Font font, int width, int top, int bottom, float t) {
		int card = timeline.titleCardAt(t);
		if (card < 0) {
			return;
		}
		float progress = timeline.titleCardProgress(t);
		float fade = Math.min(FxMath.clamp01(progress / 0.26F), FxMath.clamp01((1.0F - progress) / 0.26F));
		Random frame = new Random(seed * 17L + (long) (t * GRAIN_FPS));
		float alpha = fade * (0.9F + 0.1F * frame.nextFloat());
		if (alpha <= 0.01F) {
			return;
		}
		float push = 1.0F + 0.06F * progress;
		float cx = width / 2.0F;
		float cy = (top + bottom) / 2.0F;
		String big;
		String small;
		boolean smallFirst;
		if (card == 0) {
			big = DIRECTOR.toUpperCase(Locale.ROOT);
			small = tr("rngdropfx.movie.presents").toUpperCase(Locale.ROOT);
			smallFirst = false;
		} else {
			small = tr("rngdropfx.movie.film_by").toUpperCase(Locale.ROOT);
			big = playerName;
			smallFirst = true;
		}
		float bigScale = 2.2F * push;
		float smallScale = 1.0F * push;
		float bigHeight = font.lineHeight * bigScale;
		float smallHeight = font.lineHeight * smallScale;
		float gap = 7.0F * push;
		float total = bigHeight + gap + smallHeight;
		float y = cy - total / 2.0F;
		int bigColor = FxMath.argb(alpha, PAPER);
		int smallColor = FxMath.argb(alpha * 0.85F, CAPTION);
		float smallY = smallFirst ? y : y + bigHeight + gap;
		float bigY = smallFirst ? y + smallHeight + gap : y;
		drawSpaced(graphics, font, big, cx, bigY, bigScale, 3, true, bigColor, width - 24);
		float smallWidth = drawSpaced(graphics, font, small, cx, smallY, smallScale, 2, false, smallColor, width - 24);
		// Thin rules left and right of the small line.
		int ruleY = Math.round(smallY + smallHeight / 2.0F - 1.0F);
		int ruleLength = Math.round(28.0F * push);
		int ruleGap = Math.round(smallWidth / 2.0F + 8.0F);
		int ruleColor = FxMath.argb(alpha * 0.5F, CAPTION);
		Paint.fill(graphics, Math.round(cx) - ruleGap - ruleLength, ruleY, Math.round(cx) - ruleGap, ruleY + 1, ruleColor);
		Paint.fill(graphics, Math.round(cx) + ruleGap, ruleY, Math.round(cx) + ruleGap + ruleLength, ruleY + 1, ruleColor);
	}

	/** The classic film leader: cross hairs, two rings, a turning sweep and a big number. */
	private void drawLeader(GuiGraphicsExtractor graphics, Font font, int width, int top, int bottom, float t) {
		int number = timeline.countdownNumber(t);
		if (number <= 0) {
			return;
		}
		float sweep = timeline.countdownSweep(t);
		Paint.fill(graphics, 0, top, width, bottom, FxMath.argb(1.0F, LEADER_BACKGROUND));
		float cx = width / 2.0F;
		float cy = (top + bottom) / 2.0F;
		float radius = Math.min(bottom - top, width) * 0.36F;
		drawSector(graphics, cx, cy, radius, sweep, FxMath.argb(1.0F, LEADER_SWEEP));
		int lines = FxMath.argb(0.55F, LEADER_LINES);
		Paint.fill(graphics, 0, Math.round(cy), width, Math.round(cy) + 1, lines);
		Paint.fill(graphics, Math.round(cx), top, Math.round(cx) + 1, bottom, lines);
		drawRing(graphics, cx, cy, radius, radius - 2.0F, FxMath.argb(0.95F, LEADER_LINES));
		drawRing(graphics, cx, cy, radius * 0.8F, radius * 0.8F - 1.0F, FxMath.argb(0.7F, LEADER_LINES));
		// Small corner marks, as printed on real leaders.
		int mark = Math.max(6, Math.round(radius * 0.12F));
		int inset = Math.round(radius * 0.25F);
		int left = Math.round(cx - radius - inset);
		int right = Math.round(cx + radius + inset);
		int up = top + 8;
		int down = bottom - 9;
		if (left > mark) {
			Paint.fill(graphics, left, up, left + mark, up + 1, lines);
			Paint.fill(graphics, left, up, left + 1, up + mark, lines);
			Paint.fill(graphics, right - mark, up, right, up + 1, lines);
			Paint.fill(graphics, right - 1, up, right, up + mark, lines);
			Paint.fill(graphics, left, down, left + mark, down + 1, lines);
			Paint.fill(graphics, left, down - mark + 1, left + 1, down + 1, lines);
			Paint.fill(graphics, right - mark, down, right, down + 1, lines);
			Paint.fill(graphics, right - 1, down - mark + 1, right, down + 1, lines);
		}
		Component digit = Component.literal(Integer.toString(number)).withStyle(ChatFormatting.BOLD);
		float scale = radius * 1.05F / font.lineHeight;
		float digitWidth = font.width(digit) * scale;
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx - digitWidth / 2.0F + scale * 0.5F, cy - (font.lineHeight - 2) * scale / 2.0F);
		graphics.pose().scale(scale, scale);
		graphics.text(font, digit, 0, 0, FxMath.argb(1.0F, 0xEDE6D6), false);
		graphics.pose().popMatrix();
		// A bright frame whenever the number changes.
		if (sweep < 0.06F) {
			Paint.fill(graphics, 0, top, width, bottom, FxMath.argb(0.22F * (1.0F - sweep / 0.06F), 0xFFFFFF));
		}
	}

	/** End credits that roll up between the bars and stop with "THE END" in the middle. */
	private void drawCredits(GuiGraphicsExtractor graphics, Font font, int width, int top, int bottom, float t) {
		if (credits == null) {
			credits = buildCredits();
		}
		float fadeIn = FxMath.clamp01((t - timeline.creditsStart()) / 0.8F);
		Paint.fillGradient(graphics, 0, top, width, bottom, FxMath.argb(0.80F * fadeIn, NIGHT_HIGH), FxMath.argb(0.80F * fadeIn, NIGHT_LOW));

		float cx = width / 2.0F;
		float labelGap = 4.0F;
		float blockGap = 15.0F;
		float iconSize = Math.min(40.0F, (bottom - top) * 0.22F);
		// First pass: the height of every block, to know where "THE END" sits.
		float cursor = 0.0F;
		float[] offsets = new float[credits.size()];
		for (int i = 0; i < credits.size(); i++) {
			Credit credit = credits.get(i);
			offsets[i] = cursor;
			cursor += blockHeight(font, credit, labelGap, iconSize) + blockGap;
		}
		float endScale = 3.0F;
		float endOffset = cursor + (bottom - top) * 0.22F;
		float endHeight = font.lineHeight * endScale;

		float progress = timeline.creditsProgress(t);
		float middle = (top + bottom) / 2.0F;
		float startY = bottom + 6.0F;
		float finalY = middle - endOffset - endHeight / 2.0F;
		float originY = startY + (finalY - startY) * progress;

		graphics.enableScissor(0, top, width, bottom);
		try {
			drawCreditLines(graphics, font, width, top, bottom, t, cx, labelGap, iconSize, offsets, originY, endOffset, endScale, endHeight, fadeIn);
		} finally {
			// Never leave the clip area set, even if a line fails to draw.
			graphics.disableScissor();
		}
	}

	private void drawCreditLines(GuiGraphicsExtractor graphics, Font font, int width, int top, int bottom, float t, float cx, float labelGap,
			float iconSize, float[] offsets, float originY, float endOffset, float endScale, float endHeight, float fadeIn) {
		for (int i = 0; i < credits.size(); i++) {
			Credit credit = credits.get(i);
			float y = originY + offsets[i];
			float blockHeight = blockHeight(font, credit, labelGap, iconSize);
			if (y > bottom || y + blockHeight < top) {
				continue;
			}
			float alpha = edgeFade(y + blockHeight / 2.0F, top, bottom) * fadeIn;
			if (alpha <= 0.01F) {
				continue;
			}
			if (credit.item()) {
				ItemImages.draw(graphics, event.itemName(), event.category().icon(), cx, y + iconSize / 2.0F, iconSize);
				y += iconSize + 6.0F;
			}
			if (!credit.label().isEmpty()) {
				drawSpaced(graphics, font, credit.label().toUpperCase(Locale.ROOT), cx, y, 1.0F, 2, false, FxMath.argb(alpha * 0.85F, CAPTION), width - 24);
				y += font.lineHeight + labelGap;
			}
			String value = credit.value();
			int color = credit.color();
			if (credit.price()) {
				PriceTag.Line price = PriceTag.line(event);
				value = price == null ? "" : price.text();
				color = price == null ? color : price.color();
			}
			drawSpaced(graphics, font, value, cx, y, credit.scale(), credit.scale() >= 1.5F ? 1 : 0, credit.bold(),
					FxMath.argb(alpha, color), width - 24);
		}
		float endY = originY + endOffset;
		float endAlpha = edgeFade(endY + endHeight / 2.0F, top, bottom) * fadeIn;
		if (endAlpha > 0.01F) {
			String theEnd = tr("rngdropfx.movie.the_end").toUpperCase(Locale.ROOT);
			float spread = 4.0F + 2.0F * FxMath.clamp01((t - timeline.creditsStart()) / Math.max(0.1F, timeline.finaleStart() - timeline.creditsStart()));
			drawSpaced(graphics, font, theEnd, cx, endY, endScale, Math.round(spread), true, FxMath.argb(endAlpha, PAPER), width - 24);
			UiDraw.glowLine(graphics, Math.round(cx - width * 0.18F), Math.round(cx + width * 0.18F), Math.round(endY + endHeight + 6.0F),
					endAlpha * 0.6F, event.tier() == DropTier.RNGESUS_INCARNATE ? FxMath.hsv(t * 0.3F, 0.7F, 1.0F) : event.tier().color());
		}
	}

	private static float blockHeight(Font font, Credit credit, float labelGap, float iconSize) {
		float height = font.lineHeight * credit.scale();
		if (!credit.label().isEmpty()) {
			height += font.lineHeight + labelGap;
		}
		if (credit.item()) {
			height += iconSize + 6.0F;
		}
		return height;
	}

	/** Lines fade out just before they reach a bar. */
	private static float edgeFade(float y, int top, int bottom) {
		float edge = 22.0F;
		return FxMath.clamp01((y - top) / edge) * FxMath.clamp01((bottom - y) / edge);
	}

	private List<Credit> buildCredits() {
		DropTier tier = event.tier();
		String tierName = tr(tier.translationKey());
		int tierColor = tier == DropTier.RNGESUS_INCARNATE ? 0xFF55FF : tier.color();
		// One star per tier level (Rare = 1 ... RNGesus Incarnate = 5). Not bold: bold stars smear.
		String stars = "★".repeat(tier.level());
		List<Credit> list = new ArrayList<>();
		String item = event.itemName().isEmpty() ? tierName : event.itemName();
		list.add(new Credit("", item, event.itemColor() == 0 ? PAPER : event.itemColor(), 2.0F, true, true));
		list.add(new Credit(tr("rngdropfx.movie.credit.rarity"), stars + "  " + tierName, tierColor, 1.2F, false, false));
		list.add(new Credit(tr("rngdropfx.movie.credit.starring"), playerName, PAPER, 1.6F, true, false));
		list.add(new Credit(tr("rngdropfx.movie.credit.location"), tr(event.category().translationKey()),
				FxMath.mix(event.category().color(), 0xFFFFFF, 0.35F), 1.2F, true, false));
		list.add(new Credit(tr("rngdropfx.movie.credit.director"), DIRECTOR, PAPER, 1.2F, true, false));
		if (!event.bonus().isEmpty()) {
			list.add(new Credit(tr("rngdropfx.movie.credit.bonus"), event.bonus(), 0x55FFFF, 1.0F, false, false));
		}
		if (PriceTag.line(event) != null) {
			list.add(new Credit(tr("rngdropfx.movie.credit.box_office"), "", PriceTag.GOLD, 1.2F, true, false, true));
		}
		list.add(new Credit(tr("rngdropfx.movie.credit.drop"), dropNumber + "×", PAPER, 1.2F, true, false));
		list.add(new Credit(tr("rngdropfx.movie.credit.produced"), PRODUCER, Theme.palette().text(), 1.0F, false, false));
		list.add(new Credit("", tr("rngdropfx.movie.credit.disclaimer"), 0x8C8A84, 1.0F, false, false));
		return List.copyOf(list);
	}

	/** A warm film grade and a vignette over the picture. */
	private static void drawGrade(GuiGraphicsExtractor graphics, int width, int top, int bottom) {
		int height = bottom - top;
		if (height <= 0) {
			return;
		}
		Paint.fill(graphics, 0, top, width, bottom, FxMath.argb(0.07F, 0x2E1C0A));
		int edge = Math.round(height * 0.22F);
		Paint.fillGradient(graphics, 0, top, width, top + edge, FxMath.argb(0.38F, 0x000000), FxMath.argb(0.0F, 0x000000));
		Paint.fillGradient(graphics, 0, bottom - edge, width, bottom, FxMath.argb(0.0F, 0x000000), FxMath.argb(0.38F, 0x000000));
		int steps = 14;
		float side = width * 0.16F;
		for (int i = 0; i < steps; i++) {
			float k = 1.0F - (float) i / steps;
			int color = FxMath.argb(0.09F * k * k, 0x000000);
			int from = Math.round(i * side / steps);
			int to = Math.round((i + 1) * side / steps);
			// Strips overlap towards the edge, so the darkness adds up there.
			Paint.fill(graphics, 0, top, to, bottom, color);
			Paint.fill(graphics, width - to, top, width, bottom, color);
			if (from == to) {
				break;
			}
		}
	}

	/** Film grain that changes 24 times a second, dust specks and now and then a scratch. */
	private void drawGrain(GuiGraphicsExtractor graphics, int width, int top, int bottom, float t, boolean onBlack) {
		int height = bottom - top;
		if (height <= 0 || width <= 0) {
			return;
		}
		Random random = new Random(seed * 31L + (long) (t * GRAIN_FPS));
		int count = Math.min(900, 120 + width * height / 700);
		for (int i = 0; i < count; i++) {
			int x = random.nextInt(width);
			int y = top + random.nextInt(height);
			boolean light = random.nextBoolean();
			float alpha = (onBlack ? 0.05F : 0.04F) + random.nextFloat() * 0.08F;
			Paint.fill(graphics, x, y, x + 1, y + 1, FxMath.argb(alpha, light ? 0xFFFFFF : 0x000000));
		}
		if (random.nextFloat() < (onBlack ? 0.55F : 0.22F)) {
			int specks = 1 + random.nextInt(3);
			for (int i = 0; i < specks; i++) {
				int x = random.nextInt(width);
				int y = top + random.nextInt(height);
				int w = 1 + random.nextInt(2);
				int h = 1 + random.nextInt(3);
				Paint.fill(graphics, x, y, x + w, y + h, FxMath.argb(onBlack ? 0.45F : 0.25F, onBlack ? 0xD8D0C0 : 0x141210));
			}
		}
		if (random.nextFloat() < (onBlack ? 0.12F : 0.04F)) {
			int x = random.nextInt(width);
			Paint.fill(graphics, x, top, x + 1, bottom, FxMath.argb(onBlack ? 0.14F : 0.08F, 0xFFFFFF));
		}
	}

	/** Tier and drop number in the bottom bar, once the item name is complete. */
	private void drawFooter(GuiGraphicsExtractor graphics, Font font, int width, int height, int bar, int accent) {
		float visible = scene.footerVisible();
		if (visible <= 0.02F || bar < font.lineHeight + 4) {
			return;
		}
		String footer = scene.footerText();
		DropTier tier = event.tier();
		int color = FxMath.mix(tier == DropTier.RNGESUS_INCARNATE ? accent : tier.color(), 0xFFFFFF, 0.25F);
		int y = height - bar / 2 - font.lineHeight / 2;
		graphics.text(font, footer, Math.round(width / 2.0F - font.width(footer) / 2.0F), y, FxMath.argb(visible, color), true);
	}

	private void drawSkipHint(GuiGraphicsExtractor graphics, Font font, int width, int bar, float t) {
		String key = preview ? "" : RngDropFxClient.skipKeyName();
		if (key.isEmpty() || bar < font.lineHeight + 4 || t >= timeline.finaleStart()) {
			return;
		}
		String hint = tr("rngdropfx.movie.skip", key);
		int x = width - font.width(hint) - 8;
		int y = bar / 2 - font.lineHeight / 2;
		UiDraw.text(graphics, font, hint, x, y, FxMath.argb(0.55F * timeline.bars(t), 0x8A8A94));
	}

	// ----- Helpers -----

	/**
	 * Draws text centred at {@code centerX} with extra space between the letters; scales it down
	 * if it would be wider than {@code maxWidth}.
	 *
	 * @return the width that was drawn
	 */
	private static float drawSpaced(GuiGraphicsExtractor graphics, Font font, String text, float centerX, float y, float scale, int spacing,
			boolean bold, int argb, int maxWidth) {
		if (text.isEmpty() || (argb >>> 24) <= 3) {
			return 0.0F;
		}
		List<Component> chars = new ArrayList<>();
		int raw = 0;
		for (int i = 0; i < text.length(); ) {
			int codePoint = text.codePointAt(i);
			i += Character.charCount(codePoint);
			Component ch = Component.literal(new String(Character.toChars(codePoint)));
			if (bold) {
				ch = ch.copy().withStyle(ChatFormatting.BOLD);
			}
			chars.add(ch);
			raw += font.width(ch);
		}
		raw += spacing * Math.max(0, chars.size() - 1);
		float fit = raw * scale > maxWidth ? maxWidth / (float) raw : scale;
		float drawn = raw * fit;
		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX - drawn / 2.0F, y);
		graphics.pose().scale(fit, fit);
		int cursor = 0;
		for (Component ch : chars) {
			graphics.text(font, ch, cursor, 0, argb, false);
			cursor += font.width(ch) + spacing;
		}
		graphics.pose().popMatrix();
		return drawn;
	}

	/** A ring as horizontal spans, one per row. */
	private static void drawRing(GuiGraphicsExtractor graphics, float cx, float cy, float outer, float inner, int argb) {
		int top = (int) Math.floor(cy - outer);
		int bottom = (int) Math.ceil(cy + outer);
		for (int y = top; y < bottom; y++) {
			float dy = y + 0.5F - cy;
			float outerHalf = (float) Math.sqrt(Math.max(0.0F, outer * outer - dy * dy));
			if (outerHalf <= 0.0F) {
				continue;
			}
			float innerHalf = Math.abs(dy) < inner ? (float) Math.sqrt(Math.max(0.0F, inner * inner - dy * dy)) : 0.0F;
			int outerLeft = Math.round(cx - outerHalf);
			int outerRight = Math.round(cx + outerHalf);
			int innerLeft = Math.round(cx - innerHalf);
			int innerRight = Math.round(cx + innerHalf);
			if (innerHalf <= 0.0F || innerRight <= innerLeft) {
				Paint.fill(graphics, outerLeft, y, outerRight, y + 1, argb);
			} else {
				Paint.fill(graphics, outerLeft, y, Math.max(outerLeft + 1, innerLeft), y + 1, argb);
				Paint.fill(graphics, Math.min(outerRight - 1, innerRight), y, outerRight, y + 1, argb);
			}
		}
	}

	/** The sweep of the leader: a circle sector from the top, clockwise. */
	private static void drawSector(GuiGraphicsExtractor graphics, float cx, float cy, float radius, float sweep, int argb) {
		if (sweep <= 0.0F) {
			return;
		}
		double limit = Math.min(1.0F, sweep) * Math.PI * 2.0;
		int top = (int) Math.floor(cy - radius);
		int bottom = (int) Math.ceil(cy + radius);
		for (int y = top; y < bottom; y++) {
			double dy = y + 0.5 - cy;
			double half = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
			double[] spans = FxMath.sectorRow(dy, half, limit);
			for (int s = 0; s < 4; s += 2) {
				int from = (int) Math.round(cx + spans[s]);
				int to = (int) Math.round(cx + spans[s + 1]);
				if (to > from) {
					Paint.fill(graphics, from, y, to, y + 1, argb);
				}
			}
		}
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}
}
