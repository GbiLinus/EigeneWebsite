package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.WikiTiki;
import dev.rngdropfx.fx.Boxes3D.Basis;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A Wiki Tiki drop as a film in the bayou, cut to an original note-block phonk beat. The water of a lagoon boils, and with
 * the first kick of the drum the Wiki Tiki comes up: a tower of old wood with its head on top. In it stand four rows of four
 * blocks, one row per drop: Bobbin' Scriptures, Troubled Bubble, Tiki Mask and, at the top, the Aquamarine Dye. In every
 * row a light runs over the blocks and stops on one, which turns round and shows a carved mask. The first mask sets the eye
 * colour; you climb only if the next mask has the same eyes, which then shoot a beam from mask to mask and light the row's
 * fires. At the top the aura must match too. The drop decides the deal (see {@link TikiTower}), so the tower ends exactly
 * where your drop is.
 *
 * <p>Shot on painted sets, see {@link PlateShot} and {@code blender/bayou.py}, and filmed on the {@link CinemaStage}. The
 * light of every row's fires is a picture of its own that goes on top of the set. A resource pack of the player's own can
 * replace the beat with the Tiki Tiki song, see {@link TikiSong}.
 */
final class TikiAnimation implements HudAnimation {
	private static final float IN = 0.35F;
	/** Two bars of the beat until the first row; the tower comes up with the second. */
	private static final float FIRST_ROW = 2.4F;
	private static final float RISE = 1.2F;
	private static final float RISING = 0.62F;
	private static final float ROAR = 1.9F;
	private static final float ROW = 1.2F;
	private static final float MISSED = 1.8F;
	private static final float FINALE = 1.8F;
	/** Inside a row: the light stops, the block has turned, the verdict. */
	private static final float LAND = 0.6F;
	private static final float OPEN = 0.72F;
	private static final float VERDICT = 0.9F;
	/** How long the camera takes to be swung up to the next row, before and after the cut. */
	private static final float SWING_OUT = 0.13F;
	private static final float SWING_IN = 0.24F;
	/** In the finale: the light has run up the tower, the head opens its mouth. */
	private static final float CHAIN = 0.55F;

	private static final float W = SceneFrame.WIDTH;
	private static final float H = SceneFrame.HEIGHT;
	private static final float BARS = 11.0F;
	private static final int ACCENT = 0xFFB03A;
	private static final int AQUAMARINE = 0x4FE6C8;
	private static final int FIRELIGHT = 0xFFA04A;
	private static final int MATCH = 0x7CFF8A;
	private static final int MISS = 0xFF5A4A;
	private static final int[] FIREFLIES = {0xC8F050, 0xFFC860, 0x7CF0C0};
	private static final int[] FIREBALLS = {0xFFB050, 0xFF7A30, 0xFFE08A};

	// ----- The tower, in blocks; the same numbers as in blender/bayou.py -----

	private static final float SIZE = 1.4F;
	private static final float STEP = 1.75F;
	private static final float FLOOR = 1.15F;
	private static final float STOREY = 2.25F;
	private static final float BLOCK_Z = 0.18F - SIZE * 0.375F;
	private static final float HALF = 4.1F;
	private static final float TOP = FLOOR + 4.0F * STOREY;
	private static final float HEAD_PIXEL = 0.165F;
	private static final float HEAD_Y = TOP + 0.05F + 14.0F * HEAD_PIXEL;
	private static final float HEAD_Z = -1.35F;
	private static final float BOWL_X = HALF + 0.72F;
	private static final float BOWL_Y = 0.80F;
	private static final float BOWL_Z = 0.30F;
	/** The front of its foot in the water. */
	private static final float FOOT_Z = 0.95F;
	private static final float PI = (float) Math.PI;

	private static final String LAGOON = "tiki_wide";
	private static final Atlas.Sprite TOWER = Atlas.sprite("tower");
	private static final Atlas.Sprite TOWER_FIRE = Atlas.sprite("tower_fire");
	private static final Atlas.Sprite STREAK = Atlas.sprite("streak");
	private static final Atlas.Flipbook SMOKE = Atlas.book("smoke");

	private static final ItemStack[] ROW_FALLBACKS = {new ItemStack(Items.BOOK), new ItemStack(Items.HEART_OF_THE_SEA),
			new ItemStack(Items.CARVED_PUMPKIN), new ItemStack(Items.PRISMARINE_CRYSTALS)};

	private final DropEvent event;
	private final int dropNumber;
	private final int level;
	private final TikiTower tower;
	private final SceneClock clock;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	/** The parts of the film: the first row, the finale (or -1), the reveal. */
	private final int firstRow;
	private final int finale;
	private final int reveal;
	/** The painted sets it needs: only the rows it climbs. */
	private final String[] sets;
	/** Which mask is carved on which block. */
	private final String[][] faces = new String[TikiTower.ROWS][TikiTower.BOXES];
	private long askedNanos;
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack fallback;
	private TikiSong.Clip song;

	private int beatStep;
	private boolean beatStopped;
	private int bubbles;
	private boolean risen;
	private boolean roared;
	private boolean chained;
	private boolean opened;
	private final int[] hops = new int[TikiTower.ROWS];
	private final boolean[] landed = new boolean[TikiTower.ROWS];
	private final boolean[] turned = new boolean[TikiTower.ROWS];
	private final boolean[] judged = new boolean[TikiTower.ROWS];
	private boolean revealed;

	/**
	 * @param level how high the tower goes, from {@link WikiTiki#level}: 1 to 4
	 */
	TikiAnimation(DropEvent event, int dropNumber, int level, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.level = Math.max(1, Math.min(TikiTower.ROWS, level));
		long seed = SceneTime.nanos() ^ ((long) dropNumber << 20) ^ event.itemName().hashCode();
		this.tower = TikiTower.deal(this.level, seed);
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.TIKI);
		boolean dye = this.level == TikiTower.ROWS;
		List<String> names = new ArrayList<>(List.of("IN", "INTRO"));
		List<Float> lengths = new ArrayList<>(List.of(IN, FIRST_ROW - IN));
		this.firstRow = names.size();
		for (int row = 0; row < tower.rowsPlayed; row++) {
			names.add("ROW" + (row + 1));
			lengths.add(tower.climbs(row) ? ROW : MISSED);
		}
		this.finale = dye ? names.size() : -1;
		if (dye) {
			names.add("FINALE");
			lengths.add(FINALE);
		}
		this.reveal = names.size();
		names.add("REVEAL");
		lengths.add(dye ? 3.4F : 2.8F);
		names.add("OUTRO");
		lengths.add(0.5F);
		float[] seconds = new float[lengths.size()];
		for (int i = 0; i < seconds.length; i++) {
			seconds[i] = lengths.get(i);
		}
		this.clock = new SceneClock(names.toArray(new String[0]), seconds, reveal, 2.0F);
		List<String> plates = new ArrayList<>(List.of(LAGOON));
		for (int row = 0; row < tower.rowsPlayed; row++) {
			plates.add(plate(row));
			plates.add(fires(row));
		}
		this.sets = plates.toArray(new String[0]);
		int salt = (int) (seed ^ seed >>> 32);
		for (int row = 0; row < TikiTower.ROWS; row++) {
			// Every row has all four, in another order.
			int turn = Math.floorMod(salt >> row * 3, TikiTower.BOXES);
			boolean back = (salt >> 16 + row & 1) == 1;
			for (int box = 0; box < TikiTower.BOXES; box++) {
				faces[row][box] = TikiMasks.FACES.get(Math.floorMod(turn + (back ? -box : box), TikiMasks.FACES.size()));
			}
		}
	}

	private static String plate(int row) {
		return "tiki_row" + (row + 1);
	}

	private static String fires(int row) {
		return "tiki_fire" + (row + 1);
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.TIKI;
	}

	/** How high the tower goes. Used by the automated client test. */
	int level() {
		return level;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
	}

	/** Seconds since row {@code row} began; negative before it, or for a row that is never played. */
	private float sinceRow(int row, float t) {
		return row >= tower.rowsPlayed ? -1.0F : clock.since(firstRow + row, t);
	}

	/** The row that fails, or -1 if you reach the Dye. */
	private int missRow() {
		return level >= TikiTower.ROWS ? -1 : level;
	}

	/** True while the beat runs: until a row is missed, or to the end of the reveal for the Dye. */
	private boolean beatOn(float t) {
		if (clock.partAt(t) > reveal) {
			return false;
		}
		int miss = missRow();
		return miss < 0 || sinceRow(miss, t) < VERDICT;
	}

	// ----- Running it -----

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.askedNanos = SceneTime.nanos();
		this.fallback = event.category().icon().copy();
		PlateShot.prepare(AnimationKind.TIKI, sets);
		roll(minecraft);
	}

	/** The camera rolls once the sets are there. */
	private void roll(Minecraft minecraft) {
		if (startNanos >= 0L || !PlateShot.ready(askedNanos, sets)) {
			return;
		}
		startNanos = SceneTime.nanos();
		RngConfig config = RngConfig.get();
		if (config.sounds && config.tikiSong) {
			// A resource pack brings the song: its intro replaces the note-block beat.
			song = TikiSong.play(minecraft, 0.0F);
		}
	}

	@Override
	public void end(Minecraft minecraft) {
		stopSong();
	}

	private void stopSong() {
		if (song != null) {
			song.fadeOut();
			song = null;
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		roll(minecraft);
		if (startNanos < 0L) {
			return;
		}
		float t = time();
		RngConfig config = RngConfig.get();
		if (!beatOn(t)) {
			if (!beatStopped) {
				beatStopped = true;
				stopSong();
			}
		} else if (config.sounds && song == null) {
			int step = (int) Math.floor(t / TikiBeat.STEP);
			while (beatStep <= step) {
				for (TikiBeat.Note note : TikiBeat.at(beatStep)) {
					SoundScheduler.playNow(minecraft, voice(note.voice()), TikiBeat.pitch(note.semitone()), note.volume());
				}
				beatStep++;
			}
		}
		if (!config.sounds || clock.partAt(t) > reveal) {
			return;
		}
		introSounds(minecraft, t);
		for (int row = 0; row < tower.rowsPlayed; row++) {
			float s = sinceRow(row, t);
			if (s >= 0.0F) {
				rowSounds(minecraft, row, s);
			}
		}
		if (finale >= 0) {
			float s = clock.since(finale, t);
			if (!chained && s >= 0.05F) {
				chained = true;
				SoundScheduler.playNow(minecraft, SoundEvents.BEACON_ACTIVATE, 1.5F, 0.9F);
			}
			if (!opened && s >= CHAIN) {
				opened = true;
				SoundScheduler.playNow(minecraft, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.RAVAGER_ROAR, 0.6F, 0.7F);
				SoundScheduler.playNow(minecraft, SoundEvents.BEACON_POWER_SELECT, 1.2F, 0.9F);
			}
		}
		if (!revealed && clock.sinceReveal(t) >= 0.0F) {
			revealed = true;
			SoundScheduler.playTotemReveal(minecraft);
		}
	}

	private void introSounds(Minecraft minecraft, float t) {
		while (bubbles < 5 && t >= 0.15F + 0.2F * bubbles && t < RISE) {
			SoundScheduler.playNow(minecraft, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.5F + 0.06F * bubbles, 0.9F);
			SoundScheduler.playNow(minecraft, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.6F + 0.08F * bubbles, 0.5F);
			bubbles++;
		}
		if (!risen && t >= RISE) {
			risen = true;
			SoundScheduler.playNow(minecraft, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.GENERIC_SPLASH, 0.5F, 0.9F);
			SoundScheduler.playNow(minecraft, SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 0.5F);
		}
		if (!roared && t >= ROAR) {
			roared = true;
			SoundScheduler.playNow(minecraft, SoundEvents.RAVAGER_ROAR, 0.7F, 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.FIRECHARGE_USE, 0.7F, 0.9F);
		}
	}

	private void rowSounds(Minecraft minecraft, int row, float s) {
		int done = hopsDone(row, s);
		while (hops[row] < done) {
			hops[row]++;
			int box = cursor(row, hops[row]);
			SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), TikiBeat.pitch(12 + 2 * box + row), 0.35F);
		}
		if (!landed[row] && s >= LAND) {
			landed[row] = true;
			SoundScheduler.playNow(minecraft, SoundEvents.BAMBOO_WOOD_HIT, 0.9F, 0.9F);
			SoundScheduler.playNow(minecraft, SoundEvents.BARREL_OPEN, 1.2F, 0.6F);
		}
		if (!turned[row] && s >= OPEN) {
			turned[row] = true;
			SoundScheduler.playNow(minecraft, SoundEvents.BAMBOO_WOOD_PLACE, 0.6F, 1.0F);
			SoundScheduler.playNow(minecraft, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F + 0.2F * row, 0.8F);
		}
		if (judged[row] || s < VERDICT) {
			return;
		}
		judged[row] = true;
		if (tower.climbs(row)) {
			SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_PLING.value(), TikiBeat.pitch(12 + 4 * row), 0.8F);
			SoundScheduler.playNow(minecraft, SoundEvents.FIRECHARGE_USE, 0.9F + 0.1F * row, 0.8F);
			if (row > 0) {
				SoundScheduler.playNow(minecraft, SoundEvents.GUARDIAN_ATTACK, 1.4F + 0.15F * row, 0.5F);
			}
			return;
		}
		SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 0.5F, 0.8F);
		SoundScheduler.playNow(minecraft, SoundEvents.FIRE_EXTINGUISH, 0.6F, 0.8F);
		SoundScheduler.playNow(minecraft, SoundEvents.WITCH_CELEBRATE, 0.5F, 0.8F);
		if (sounds != null) {
			// The beat winds down like a stopped record.
			SoundEvent bass = SoundEvents.NOTE_BLOCK_BASS.value();
			sounds.schedule(0, bass, 0.8F, 0.8F);
			sounds.schedule(2, bass, 0.65F, 0.7F);
			sounds.schedule(4, bass, 0.5F, 0.6F);
		}
	}

	private static SoundEvent voice(TikiBeat.Voice voice) {
		return switch (voice) {
			case KICK -> SoundEvents.NOTE_BLOCK_BASEDRUM.value();
			case SNARE -> SoundEvents.NOTE_BLOCK_SNARE.value();
			case HAT -> SoundEvents.NOTE_BLOCK_HAT.value();
			case BASS -> SoundEvents.NOTE_BLOCK_BASS.value();
			case COWBELL -> SoundEvents.NOTE_BLOCK_COW_BELL.value();
		};
	}

	@Override
	public boolean isFinished() {
		return startNanos >= 0L && clock.isDone(time());
	}

	@Override
	public void hurry() {
		clock.hurry(time());
	}

	@Override
	public boolean skip() {
		clock.skip(time());
		return true;
	}

	@Override
	public String phase() {
		return startNanos < 0L ? "" : clock.phaseAt(time());
	}

	@Override
	public float progress() {
		return clock.progress(time());
	}

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t)) {
			return;
		}
		float cover = clock.cover(t);
		if (cover <= 0.01F) {
			return;
		}
		// Asks for the skin of a head early, so it is there when the drop appears.
		ItemImages.cube(SceneReveal.imageName(event));
		Atlas.keepPlates(sets);
		SceneFrame frame = SceneFrame.fit(graphics.guiWidth(), graphics.guiHeight(), fullscreen);
		frame.drawBackdrop(graphics, cover, ACCENT);
		Shot shown = PlateShot.show(graphics, frame, fullscreen, preview, (on, plain) -> new Shot(font, on, t, plain));
		shown.titles(graphics, frame, 1.0F - cover);
		if (!preview && clock.partAt(t) <= reveal) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	// ----- The light that runs over the blocks -----

	private int startBox(int row) {
		return (row * 3 + 1) % TikiTower.BOXES;
	}

	/** How many hops the light makes in a row: at least eight, ending on the picked block. */
	private int totalHops(int row) {
		return 8 + Math.floorMod(tower.pick[row] - startBox(row), TikiTower.BOXES);
	}

	private int hopsDone(int row, float s) {
		if (s < 0.0F) {
			return 0;
		}
		return Math.round(totalHops(row) * FxMath.easeOutCubic(FxMath.clamp01(s / LAND)) - 0.49F);
	}

	private int cursor(int row, int hopCount) {
		return (startBox(row) + hopCount) % TikiTower.BOXES;
	}

	// ----- What happens when -----

	/** Film time at which a block turns round, or -1 if it stays shut: the picked ones, and the rest of a missed row. */
	private float opens(int row, int box) {
		if (row >= tower.rowsPlayed) {
			return -1.0F;
		}
		float start = clock.start(firstRow + row);
		if (box == tower.pick[row]) {
			return start + LAND;
		}
		return tower.climbs(row) ? -1.0F : start + VERDICT + 0.22F + 0.09F * Math.floorMod(box - tower.pick[row], TikiTower.BOXES);
	}

	/** How brightly the fires of a row burn, 0 to about 1.2: they go up when it is climbed and die when a row is missed. */
	private float burning(int row, float t) {
		if (row < 0 || !tower.climbs(row)) {
			return 0.0F;
		}
		float since = sinceRow(row, t) - VERDICT;
		if (since < 0.0F) {
			return 0.0F;
		}
		float up = FxMath.easeOutCubic(FxMath.clamp01(since / 0.16F)) + 0.45F * (float) Math.exp(-since * 6.0F);
		float flicker = 0.92F + 0.08F * FilmRig.noise(t * 9.0F, 70 + row) + 0.10F * kick(t);
		return up * flicker * alive(t);
	}

	/** 1 until a row is missed, then the fires go down. */
	private float alive(float t) {
		int miss = missRow();
		float since = miss < 0 ? -1.0F : sinceRow(miss, t) - VERDICT;
		return since < 0.0F ? 1.0F : FilmRig.lerp(1.0F, 0.12F, FilmRig.smooth(since / 0.5F));
	}

	/** 1 on a kick of the drum, fading over a few tenths of a second; 0 once the beat has stopped. */
	private float kick(float t) {
		if (!beatOn(t)) {
			return 0.0F;
		}
		int step = (int) Math.floor(t / TikiBeat.STEP);
		for (int back = 0; back < 4; back++) {
			if (TikiBeat.kick(step - back)) {
				return (float) Math.exp(-(t - (step - back) * TikiBeat.STEP) * 9.0F);
			}
		}
		return 0.0F;
	}

	private static float blockX(int box) {
		return (box - 1.5F) * STEP;
	}

	private static float blockY(int row) {
		return FLOOR + row * STOREY + 0.06F + SIZE / 2.0F;
	}

	/** One moment of the film. */
	private final class Shot extends PlateShot {
		private final int part;
		/** Seconds into the part. */
		private final float s;
		/** The row this shot is of, or -1 for the lagoon. */
		private final int row;
		private final FilmDrop prize;

		Shot(Font font, SceneFrame frame, float t, boolean plain) {
			super(font, frame, t, plain);
			this.part = Math.min(clock.partAt(t), reveal + 1);
			this.s = clock.since(part, t);
			// The reveal stays where the film ended: before the row that was missed, or on the lagoon.
			this.row = part < firstRow || finale >= 0 && part >= finale ? -1 : Math.min(part - firstRow, tower.rowsPlayed - 1);
			film(row < 0 ? LAGOON : plate(row));
			light();
			boolean great = level >= 2;
			this.prize = new FilmDrop(event, dropNumber, fallback, font, clock, t, great, 0.0F, level == TikiTower.ROWS ? AQUAMARINE : WikiTiki.rowColor(level - 1),
					"TIKI TIKI  ·  " + level + "/" + TikiTower.ROWS, 0xFFE0A8);
			cameraman();
		}

		/** Seconds since the verdict of this shot's row. */
		private float sinceVerdict() {
			return row < 0 ? -1.0F : sinceRow(row, t) - VERDICT;
		}

		/** The moon from behind, the sky from everywhere, the fires, and what the masks' eyes throw on their neighbours. */
		private void light() {
			float gain = plain ? 0.95F : 1.12F;
			camera.ambient = new float[] {0.20F * gain, 0.29F * gain, 0.34F * gain};
			List<Camera3D.Lamp> lamps = new ArrayList<>();
			lamps.add(new Camera3D.Lamp(0.53F, 0.60F, -0.60F, true, 0x9CE0FF, 0.70F * gain));
			lamps.add(new Camera3D.Lamp(-0.46F, 0.34F, 0.82F, true, 0xA8D4F0, 0.42F * gain));
			if (row < 0) {
				float fire = finale >= 0 && part >= finale ? 1.0F : 0.0F;
				float roar = roar();
				lamps.add(new Camera3D.Lamp(0.0F, HEAD_Y - 1.5F, 3.2F, false, fire > 0.0F ? eyes() : FIRELIGHT, (5.0F * fire + 8.0F * roar) * gain));
				if (fire > 0.0F) {
					// All its fires together, on the blocks between them.
					lamps.add(new Camera3D.Lamp(0.0F, 0.10F, 0.995F, true, FxMath.mix(towerLight(), 0xFFFFFF, 0.25F), 0.75F * gain));
				}
			} else {
				for (int r = Math.max(0, row - 1); r <= row; r++) {
					float fire = burning(r, t);
					for (int side = -1; side <= 1 && fire > 0.01F; side += 2) {
						lamps.add(new Camera3D.Lamp(side * BOWL_X * 0.92F, FLOOR + r * STOREY + BOWL_Y + 0.7F, BOWL_Z + 1.1F, false, FIRELIGHT, 4.6F * fire * gain));
					}
				}
				float in = sinceRow(row, t);
				if (in < LAND) {
					// The light that runs over the blocks.
					lamps.add(new Camera3D.Lamp(blockX(cursor(row, hopsDone(row, in))), blockY(row) + 0.5F, 1.9F, false, 0xFFD890, 3.6F * gain));
				} else {
					int pick = tower.pick[row];
					lamps.add(new Camera3D.Lamp(blockX(pick), blockY(row) + 0.2F, 2.0F, false, in < OPEN ? 0xFFD890 : FxMath.mix(tower.eyeColor(row, pick), 0xFFF0D8, 0.45F),
							3.4F * gain));
				}
			}
			camera.lamps = lamps.toArray(new Camera3D.Lamp[0]);
		}

		/** 1 while the head roars in the beginning. */
		private float roar() {
			float since = t - ROAR;
			return since < 0.0F || part >= firstRow ? 0.0F : FxMath.clamp01(since / 0.08F) * (1.0F - 0.5F * FxMath.clamp01((since - 0.25F) / 0.3F));
		}

		/** The colour of the masks that climbed. */
		private int eyes() {
			return tower.eyes();
		}

		// ----- The camera -----

		/** How far below its place the tower still is, in stage units. */
		private float sunk() {
			if (part >= firstRow) {
				return 0.0F;
			}
			float u = (t - RISE) / RISING;
			if (u <= 0.0F) {
				return 200.0F;
			}
			return 178.0F * (1.0F - FxMath.easeOutBack(FxMath.clamp01(u)));
		}

		private void cameraman() {
			float[] hand = FilmRig.handheld(t, 1.4F);
			float far = plate.zoom * plate.distance;
			float x = hand[0] * far;
			float y = hand[1] * far;
			float zoom;
			float trauma = 0.0F;
			float beat = 0.007F * kick(t);
			if (part < firstRow) {
				// Low over the water, closer and closer, until it breaks through.
				float before = FilmRig.smooth(t / RISE);
				float after = FxMath.easeOutCubic(FxMath.clamp01((t - RISE) / 0.7F));
				zoom = FilmRig.lerp(FilmRig.lerp(1.14F, 1.32F, before), 0.93F, after);
				y += FilmRig.lerp(FilmRig.lerp(-12.0F, -24.0F, before), 3.0F, after);
				trauma = 0.22F * before * (t < RISE ? 1.0F : 0.0F) + FilmRig.trauma(t - RISE, 0.95F, 0.8F) + 0.5F * roar();
				// Down to the first row.
				float dive = FilmRig.smooth((t - FIRST_ROW + 0.22F) / 0.22F);
				zoom += 0.9F * dive * dive;
				y -= 60.0F * dive * dive;
			} else if (finale >= 0 && part >= finale) {
				float u = FilmRig.settle(s / 0.9F);
				if (part > finale) {
					u = 1.0F;
				}
				zoom = FilmRig.lerp(1.55F, 0.93F, u) + beat;
				y += FilmRig.lerp(44.0F, 3.0F, u);
				trauma = part == finale ? 0.55F * FxMath.clamp01((s - CHAIN) / 0.1F) * FilmRig.lerp(0.6F, 1.0F, FxMath.clamp01((s - CHAIN) / 1.1F))
						: FilmRig.trauma(clock.sinceReveal(t), 0.6F, 0.4F);
			} else {
				float in = sinceRow(row, t);
				float since = sinceVerdict();
				int pick = tower.pick[row];
				float drift = FilmRig.smooth(in / ROW);
				// A step closer to the block it is about, back again so the beam is seen, a jolt when it hits.
				float closer = FilmRig.smooth((in - 0.40F) / 0.30F) * (1.0F - 0.85F * FilmRig.smooth((since + 0.04F) / 0.16F));
				zoom = 0.985F + 0.13F * closer + 0.012F * drift + beat;
				x += -blockX(pick) * 9.0F * closer + FilmRig.lerp(5.0F, -5.0F, drift) * (row % 2 == 0 ? 1.0F : -1.0F);
				y += -6.0F + 4.0F * closer;
				if (since >= 0.0F) {
					boolean climbs = tower.climbs(row);
					trauma = FilmRig.trauma(since, climbs ? 0.45F + 0.1F * row : 0.9F, climbs ? 0.3F : 0.55F);
					if (!climbs) {
						// The tower sags, and the camera with it.
						float sag = FilmRig.settle(since / 0.9F);
						zoom += 0.05F * sag;
						hand[2] += 0.035F * sag * (row % 2 == 0 ? 1.0F : -1.0F);
					}
				}
				float swing = swing();
				y += 58.0F * swing * Math.abs(swing);
				zoom += 0.10F * Math.abs(swing);
				trauma += FilmRig.trauma(clock.sinceReveal(t), 0.4F, 0.3F);
			}
			float[] shake = FilmRig.shake(t, trauma);
			move(zoom, x + shake[0], y + shake[1], hand[2] + shake[2] * 0.6F);
		}

		/** The camera is torn up from row to row: from 0 to 1 before the cut, from -1 to 0 after it. */
		private float swing() {
			if (row < 0) {
				return 0.0F;
			}
			float in = sinceRow(row, t);
			if (in < SWING_IN) {
				return -(float) Math.pow(1.0F - FxMath.clamp01(in / SWING_IN), 2.0);
			}
			if (tower.climbs(row)) {
				return (float) Math.pow(FxMath.clamp01((in - ROW + SWING_OUT) / SWING_OUT), 2.0);
			}
			return 0.0F;
		}

		private float bars() {
			return part < reveal ? BARS : FilmRig.lerp(BARS, 9.0F, FilmRig.smooth(clock.sinceReveal(t) / 0.6F));
		}

		@Override
		public CinemaStage.Look look() {
			CinemaStage.Look look = new CinemaStage.Look();
			boolean flash = RngConfig.get().screenFlash;
			boolean rays = RngConfig.get().lightRays;
			look.violet = 0.25F;
			look.bars = frame.top + bars() * frame.scale;
			look.bloom = 0.32F;
			look.flare = 0.16F;
			float gone = clock.sinceReveal(t);
			if (gone >= 0.0F) {
				look.blur = 0.62F * FilmRig.smooth(gone / 0.5F);
				look.colour = 0.9F;
				look.shaftX = frame.screenX(W / 2.0F);
				look.shaftY = frame.screenY(prize.y());
				look.shaftClear = 0.0F;
				look.shafts = rays ? 0.55F * FxMath.clamp01(gone / 0.3F) * clock.revealVisibility(t) : 0.0F;
				look.flare = 0.3F;
				look.exposure = flash ? 1.3F * (1.0F - FxMath.clamp01(gone / 0.2F)) : 0.0F;
				return look;
			}
			if (row < 0) {
				boolean end = part == finale;
				// The moon behind the tower, or the light out of its mouth.
				if (end && s >= CHAIN) {
					float[] mouth = mouth();
					look.shaftX = screenX(mouth[0]);
					look.shaftY = screenY(mouth[1]);
					look.shaftClear = 0.2F;
					look.shafts = rays ? 0.75F * FxMath.clamp01((s - CHAIN) / 0.2F) : 0.0F;
				} else {
					camera.project(0.300F * 300.0F, 6.6F + 0.36F * 300.0F, -300.0F, p);
					look.shaftX = screenX(p[0]);
					look.shaftY = screenY(p[1]);
					look.shaftSpot = 26.0F * grown * frame.scale;
					look.shafts = rays ? 0.26F : 0.0F;
				}
				float wave = end ? s - CHAIN : t - RISE;
				if (wave >= 0.0F && wave < 0.6F) {
					float[] at = end ? mouth() : new float[] {W / 2.0F, water()};
					look.shockX = screenX(at[0]);
					look.shockY = screenY(at[1]);
					look.shockRadius = (10.0F + 240.0F * FxMath.easeOutCubic(wave / 0.6F)) * frame.scale;
					look.shock = 0.65F * (1.0F - wave / 0.6F);
					look.exposure = flash ? (end ? 0.7F : 0.35F) * (1.0F - FxMath.clamp01(wave / 0.2F)) : 0.0F;
					look.flare = 0.16F + 0.5F * (1.0F - wave / 0.6F);
				}
				if (end) {
					// It burns through the film.
					look.exposure += flash ? 1.6F * (float) Math.pow(FxMath.clamp01((s - FINALE + 0.35F) / 0.35F), 2.0) : 0.0F;
				} else {
					float dive = FxMath.clamp01((t - FIRST_ROW + 0.16F) / 0.16F);
					look.panY = -0.22F * H * dive * dive * frame.scale;
				}
				return look;
			}
			float swing = swing();
			look.panY = 0.24F * H * Math.abs(swing) * frame.scale;
			float since = sinceVerdict();
			int pick = tower.pick[row];
			camera.project(blockX(pick), blockY(row), 0.4F, p);
			look.shaftX = screenX(p[0]);
			look.shaftY = screenY(p[1]);
			look.shaftClear = 0.35F;
			boolean climbs = tower.climbs(row);
			float seen = FxMath.clamp01((sinceRow(row, t) - OPEN) / 0.1F);
			look.shafts = rays ? (0.30F * seen + (climbs && since >= 0.0F ? 0.35F * (float) Math.exp(-since * 3.0F) : 0.0F)) * (climbs ? 1.0F : alive(t)) : 0.0F;
			if (since >= 0.0F && since < 0.4F) {
				look.shockX = look.shaftX;
				look.shockY = look.shaftY;
				look.shockRadius = (8.0F + 170.0F * FxMath.easeOutCubic(since / 0.4F)) * frame.scale;
				look.shock = (climbs ? 0.42F : 0.6F) * (1.0F - since / 0.4F);
				look.flare = 0.16F + 0.45F * (1.0F - since / 0.4F);
				look.exposure = flash ? (climbs ? 0.45F : 0.25F) * (1.0F - FxMath.clamp01(since / 0.16F)) : 0.0F;
			}
			if (!climbs && since >= 0.0F) {
				float down = FilmRig.smooth(since / 0.5F);
				look.exposure -= 0.55F * down;
				look.colour = 1.0F - 0.45F * down;
			}
			return look;
		}

		/** The height of the water line at the tower's foot. */
		private float water() {
			camera.project(0.0F, 0.0F, FOOT_Z, q);
			return q[1];
		}

		// ----- The head on top -----

		private float jaw() {
			if (part < firstRow) {
				return 5.5F * roar();
			}
			if (finale >= 0 && part >= finale) {
				return 7.0F * FxMath.easeOutBack(FxMath.clamp01((s - CHAIN + 0.08F) / 0.16F)) * (part > finale ? 1.0F : 1.0F + 0.08F * (float) Math.sin(t * 40.0F));
			}
			float since = tower.climbs(row) ? -1.0F : sinceVerdict();
			// It laughs at you.
			return since < 0.0F ? 0.6F * kick(t) : 1.6F + 1.6F * (float) Math.sin(since * 24.0F) * FxMath.clamp01(1.6F - since);
		}

		private Basis headBasis() {
			float look = 0.05F * FilmRig.noise(t * 0.8F, 61);
			float nod = 0.03F + 0.06F * roar();
			return TikiMasks.basis(0.0F, HEAD_Y, HEAD_Z, PI + look, nod, 0.0F, HEAD_PIXEL);
		}

		/** Its mouth on the picture. */
		private float[] mouth() {
			float[] at = new float[3];
			headBasis().point(0.0F, 9.0F, -10.0F, p);
			camera.project(p[0], p[1], p[2], at);
			return at;
		}

		private void head(GuiGraphicsExtractor graphics) {
			int color = 0xFF6A30;
			float glow;
			if (part < firstRow) {
				glow = FxMath.clamp01((t - RISE - 0.35F) / 0.2F) * (0.8F + 0.2F * (float) Math.sin(t * 9.0F)) + 0.9F * roar();
			} else if (finale >= 0 && part >= finale) {
				float u = FxMath.clamp01((s - CHAIN + 0.1F) / 0.15F);
				color = FxMath.mix(color, AQUAMARINE, part > finale ? 1.0F : u);
				glow = part > finale ? 1.6F : 0.9F + 0.9F * u;
			} else {
				glow = 1.0F;
			}
			Basis basis = headBasis();
			TikiMasks.draw(graphics, camera, basis, TikiMasks.CHIEF, jaw(), color, glow, 0xFFFFFF, 1.0F);
			for (int side = 0; side < 2; side++) {
				float[] eye = TikiMasks.eyeAt(camera, basis, TikiMasks.CHIEF, side);
				float unit = camera.zoom * eye[2];
				Shapes.light(graphics, eye[0], eye[1], 1.15F * unit, FxMath.argb(0.55F * Math.min(1.0F, glow), color));
			}
			float open = jaw();
			if (open > 1.0F && (row < 0 || tower.climbs(row))) {
				float[] mouth = mouth();
				int breath = finale >= 0 && part >= finale ? AQUAMARINE : FIRELIGHT;
				Shapes.light(graphics, mouth[0], mouth[1], 0.42F * open * camera.zoom * mouth[2], FxMath.argb(0.9F, breath));
				Shapes.light(graphics, mouth[0], mouth[1], 0.22F * open * camera.zoom * mouth[2], FxMath.argb(0.9F, 0xFFFFFF));
			}
		}

		// ----- The masks -----

		/** How far a block has turned: 0 its question mark, 1 its face; a little too far, then back. */
		private float turn(int r, int box) {
			float opens = opens(r, box);
			if (opens < 0.0F || t < opens) {
				return 0.0F;
			}
			float u = FxMath.clamp01((t - opens) / 0.24F);
			return FxMath.easeOutBack(u);
		}

		private Basis blockBasis(int r, int box) {
			float turn = turn(r, box);
			float opens = opens(r, box);
			float since = opens < 0.0F ? -1.0F : t - opens;
			float in = sinceRow(r, t);
			float out = 0.0F;
			float x = blockX(box);
			float y = blockY(r);
			float roll = 0.0F;
			if (r < tower.rowsPlayed && in >= 0.0F && in < LAND && cursor(r, hopsDone(r, in)) == box) {
				out = 0.16F;
			} else if (since >= 0.0F) {
				// It jumps out of the shelf, turns and is thrown back.
				out = 0.75F * (float) Math.sin(PI * FxMath.clamp01(since / 0.30F)) + 0.10F;
			}
			float verdict = r < tower.rowsPlayed && box == tower.pick[r] ? in - VERDICT : -1.0F;
			if (verdict >= 0.0F && !tower.climbs(r) && verdict < 0.5F) {
				x += 0.09F * (float) Math.sin(verdict * 75.0F) * (1.0F - verdict / 0.5F);
				roll = 0.10F * (float) Math.sin(verdict * 52.0F) * (1.0F - verdict / 0.5F);
			} else if (verdict >= 0.0F && tower.climbs(r)) {
				out += 0.35F * (float) Math.exp(-verdict * 7.0F);
			}
			if (tower.climbs(r) && since >= 0.0F) {
				roll += 0.012F * (float) Math.sin(t * 5.2F + r) + 0.02F * kick(t);
			}
			return TikiMasks.basis(x, y, BLOCK_Z + out, PI * turn, 0.0F, roll, SIZE / 16.0F);
		}

		/** The eyes of an open block: how bright they burn. */
		private float glow(int r, int box) {
			float opens = opens(r, box);
			if (opens < 0.0F) {
				return 0.0F;
			}
			float since = t - opens - 0.10F;
			if (since < 0.0F) {
				return 0.0F;
			}
			if (box != tower.pick[r]) {
				// One of them would have let you climb.
				return box == tower.safe[r] && r > 0 ? 0.65F + 0.6F * (float) Math.sin(since * 11.0F) : 0.55F;
			}
			float hit = sinceRow(r, t) - VERDICT;
			return FxMath.clamp01(since / 0.06F) * (1.0F + 0.10F * (float) Math.sin(t * 6.0F + r) + (hit >= 0.0F ? 0.9F * (float) Math.exp(-hit * 4.0F) : 0.0F));
		}

		private void blocks(GuiGraphicsExtractor graphics, int from, int to) {
			for (int r = from; r <= to; r++) {
				// From the outside in, so none covers its neighbour's face.
				for (int box : new int[] {0, 3, 1, 2}) {
					if (r == row && box == tower.pick[r]) {
						continue;
					}
					block(graphics, r, box);
				}
			}
			if (row >= from && row <= to && tower.pick[row] >= 0) {
				block(graphics, row, tower.pick[row]);
			}
		}

		private void block(GuiGraphicsExtractor graphics, int r, int box) {
			Basis basis = blockBasis(r, box);
			float glow = glow(r, box);
			int eyes = tower.eyeColor(r, box);
			float open = 0.0F;
			if (tower.climbs(r) && box == tower.pick[r] && glow > 0.0F) {
				open = 0.9F * kick(t);
			}
			boolean dim = r < tower.rowsPlayed && !tower.climbs(r) && box != tower.pick[r];
			TikiMasks.draw(graphics, camera, basis, faces[r][box], open, eyes, glow, dim ? 0xB8B8C0 : 0xFFFFFF, 1.0F);
			if (glow <= 0.0F || turn(r, box) < 0.5F) {
				return;
			}
			for (int side = 0; side < 2; side++) {
				float[] eye = TikiMasks.eyeAt(camera, basis, faces[r][box], side);
				float unit = camera.zoom * eye[2];
				Shapes.light(graphics, eye[0], eye[1], 0.30F * unit * (0.8F + 0.25F * glow), FxMath.argb(0.50F * Math.min(1.0F, glow), eyes));
			}
		}

		/** The aura around an open mask: light, and wisps of it that rise. */
		private void auras(GuiGraphicsExtractor graphics) {
			for (int r = Math.max(0, row - 1); r <= Math.min(TikiTower.ROWS - 1, row + 1); r++) {
				for (int box = 0; box < TikiTower.BOXES; box++) {
					float opens = opens(r, box);
					float since = opens < 0.0F ? -1.0F : t - opens - 0.12F;
					if (since < 0.0F) {
						continue;
					}
					boolean pick = box == tower.pick[r];
					float strength = (pick ? 1.0F : 0.5F) * FxMath.clamp01(since / 0.15F) * (r == TikiTower.ROWS - 1 ? 1.25F : 1.0F);
					int aura = tower.auraColor(r, box);
					camera.project(blockX(box), blockY(r), BLOCK_Z, p);
					float unit = camera.zoom * p[2];
					float x = p[0];
					float y = p[1];
					float flare = (float) Math.exp(-since * 6.0F);
					Shapes.light(graphics, x, y, unit * (1.55F + 0.7F * flare), FxMath.argb(FxMath.clamp01((0.55F + 0.4F * flare) * strength), aura));
					for (int i = 0; i < 6; i++) {
						float run = (t * 0.75F + i / 6.0F + box * 0.13F) % 1.0F;
						float side = (Shapes.hash(r * 64 + box * 8 + i + 600) - 0.5F) * 1.9F;
						float size = unit * (0.45F + 0.5F * run);
						Paint.sprite(graphics, SMOKE.at(0.08F + 0.7F * run), x + side * unit * 0.62F, y + unit * (0.5F - 1.5F * run), size, size * 1.3F, i * 1.3F,
								FxMath.argb(0.55F * strength * FxMath.clamp01(run * 5.0F) * (1.0F - run), aura), true);
					}
				}
			}
		}

		// ----- The set -----

		@Override
		public void scenery(GuiGraphicsExtractor graphics) {
			onStage(graphics);
			Paint.fill(graphics, 0, 0, (int) W, (int) H, 0xFF020608);
			off(graphics);
			on(graphics);
			if (plate.ready()) {
				plate.draw(graphics, 0xFFFFFFFF);
			} else {
				Paint.fillGradient(graphics, -20, -12, 340, 120, 0xFF0C1230, 0xFF1C5458);
				Paint.fillGradient(graphics, -20, 120, 340, 192, 0xFF0C3A3C, 0xFF04100F);
			}
			if (row >= 0) {
				// The fires of this row, in their own light and a little of the masks' colour.
				float fire = burning(row, t);
				if (fire > 0.01F && Atlas.plate(fires(row)).ready()) {
					Atlas.plate(fires(row)).light(graphics, FxMath.argb(Math.min(1.0F, 0.52F * fire), FxMath.mix(FIRELIGHT, eyes(), 0.22F)));
				}
			} else {
				swirl(graphics);
				bank(graphics, 128.0F, 34.0F, 5.0F, 0.20F, 0.0F, 0x7CC8C8);
			}
			if (part >= reveal) {
				// All of it goes out of focus together.
				actors(graphics);
			}
			off(graphics);
		}

		/** What shines out of the depth before the tower comes: its light, and two eyes that rise towards you. */
		private void swirl(GuiGraphicsExtractor graphics) {
			if (part >= firstRow) {
				return;
			}
			float up = FxMath.clamp01(t / RISE);
			float gone = 1.0F - FxMath.clamp01((t - RISE) / 0.25F);
			if (gone <= 0.0F) {
				return;
			}
			float y = water();
			graphics.pose().pushMatrix();
			graphics.pose().translate(160.0F, y + 3.0F);
			graphics.pose().scale(1.0F, 0.17F);
			Shapes.light(graphics, 0.0F, 0.0F, 30.0F + 58.0F * up, FxMath.argb((0.25F + 0.6F * up * up) * gone, 0x50F0C8));
			Shapes.light(graphics, 0.0F, 0.0F, 12.0F + 34.0F * up, FxMath.argb(0.9F * up * up * gone, 0xD8FFE8));
			for (int i = 0; i < 4; i++) {
				float ring = (t * 1.1F + i / 4.0F) % 1.0F;
				Shapes.ring(graphics, 0.0F, 0.0F, 8.0F + 88.0F * ring, 2.4F * (1.0F - ring) + 0.6F, FxMath.argb(0.34F * (1.0F - ring) * (0.3F + up) * gone, 0xB8F4E8));
			}
			graphics.pose().popMatrix();
			float burn = FxMath.clamp01((t - 0.45F) / 0.5F) * gone;
			for (int side = -1; side <= 1; side += 2) {
				float x = 160.0F + side * (4.0F + 4.5F * up);
				float ey = y + 9.0F - 6.0F * up;
				graphics.pose().pushMatrix();
				graphics.pose().translate(x, ey);
				graphics.pose().scale(1.0F, 0.45F);
				Shapes.light(graphics, 0.0F, 0.0F, 7.0F + 3.0F * up, FxMath.argb(burn, 0xFF7A30));
				Shapes.light(graphics, 0.0F, 0.0F, 3.0F, FxMath.argb(burn, 0xFFF0C0));
				graphics.pose().popMatrix();
			}
		}

		@Override
		public void shine(GuiGraphicsExtractor graphics) {
			// Not clipped: the picture of what shines is smaller than the screen.
			if (part >= reveal) {
				frame.push(graphics);
				prize.shine(graphics);
				frame.pop(graphics);
				return;
			}
			if (row < 0 && part != finale) {
				return;
			}
			frame.push(graphics);
			graphics.pose().translate(W / 2.0F + moveX, H / 2.0F + moveY);
			graphics.pose().rotate(super.turned);
			graphics.pose().scale(grown, grown);
			graphics.pose().translate(-W / 2.0F, -H / 2.0F);
			if (row < 0) {
				float u = FxMath.clamp01((s - CHAIN) / 0.2F);
				float[] mouth = mouth();
				Shapes.light(graphics, mouth[0], mouth[1], 40.0F * u, FxMath.argb(u, AQUAMARINE));
				Shapes.light(graphics, mouth[0], mouth[1], 22.0F * u, FxMath.argb(u, 0xFFFFFF));
			} else {
				int pick = tower.pick[row];
				float glow = glow(row, pick) * alive(t);
				if (glow > 0.0F) {
					camera.project(blockX(pick), blockY(row), 0.2F, p);
					float unit = camera.zoom * p[2];
					Shapes.light(graphics, p[0], p[1], 1.7F * unit, FxMath.argb(Math.min(1.0F, 0.42F * glow), tower.auraColor(row, pick)));
					for (int side = 0; side < 2; side++) {
						float[] eye = TikiMasks.eyeAt(camera, blockBasis(row, pick), faces[row][pick], side);
						Shapes.light(graphics, eye[0], eye[1], 0.30F * unit, FxMath.argb(Math.min(1.0F, 0.8F * glow), tower.eyeColor(row, pick)));
					}
				}
			}
			frame.pop(graphics);
		}

		@Override
		public void behind(GuiGraphicsExtractor graphics) {
			if (part >= reveal) {
				onStage(graphics);
				prize.behind(graphics, plain);
				off(graphics);
				return;
			}
			on(graphics);
			if (row >= 0) {
				auras(graphics);
			} else {
				reflection(graphics);
				if (part == finale) {
					skyward(graphics);
				}
			}
			off(graphics);
		}

		/** The tower upside down in the water. */
		private void reflection(GuiGraphicsExtractor graphics) {
			float sunk = sunk();
			if (sunk >= 178.0F) {
				return;
			}
			float line = water();
			graphics.enableScissor(-20, Math.round(line), 340, 200);
			graphics.pose().pushMatrix();
			graphics.pose().translate(1.2F * (float) Math.sin(t * 2.1F), 2.0F * line - sunk);
			graphics.pose().scale(1.0F, -1.0F);
			whole(graphics, TOWER, FxMath.argb(0.34F, 0x9CD8D0));
			float fire = finale >= 0 && part >= finale ? 1.0F : 0.0F;
			if (fire > 0.0F) {
				Paint.light(graphics, TOWER_FIRE, -20.0F, -11.25F, 340.0F, 191.25F, FxMath.argb(0.45F, towerLight()));
			}
			graphics.pose().popMatrix();
			graphics.disableScissor();
		}

		private void whole(GuiGraphicsExtractor graphics, Atlas.Sprite sprite, int argb) {
			Paint.sprite(graphics, sprite, -20.0F, -11.25F, 340.0F, 191.25F, argb);
		}

		/** The light of all fires at the end: warm first, then the Dye's own colour. */
		private int towerLight() {
			float u = part > finale ? 1.0F : FxMath.clamp01((s - CHAIN) / 0.35F);
			return FxMath.mix(FxMath.mix(FIRELIGHT, eyes(), 0.3F), AQUAMARINE, u);
		}

		/** A column of light from the head into the sky, and rings that run up in it. */
		private void skyward(GuiGraphicsExtractor graphics) {
			float since = s - CHAIN;
			if (since < 0.0F) {
				return;
			}
			float u = FxMath.easeOutCubic(FxMath.clamp01(since / 0.25F));
			camera.project(0.0F, HEAD_Y, HEAD_Z, p);
			float wide = (16.0F + 3.0F * (float) Math.sin(t * 31.0F)) * u;
			for (int i = 0; i < 3; i++) {
				float w = wide * (1.0F - 0.3F * i);
				int color = FxMath.argb(0.36F + 0.2F * i, FxMath.mix(AQUAMARINE, 0xFFFFFF, 0.35F * i));
				int none = FxMath.argb(0.0F, AQUAMARINE);
				Paint.fillAcross(graphics, p[0] - w, -30.0F, p[0], p[1], none, color);
				Paint.fillAcross(graphics, p[0], -30.0F, p[0] + w, p[1], color, none);
			}
			for (int i = 0; i < 4; i++) {
				float run = (since * 1.6F + i / 4.0F) % 1.0F;
				graphics.pose().pushMatrix();
				graphics.pose().translate(p[0], p[1] - 90.0F * run);
				graphics.pose().scale(1.0F, 0.22F);
				Shapes.ring(graphics, 0.0F, 0.0F, (18.0F + 26.0F * run) * u, 1.6F, FxMath.argb(0.8F * (1.0F - run) * u, 0xC8FFF4));
				graphics.pose().popMatrix();
			}
		}

		// ----- The actors -----

		@Override
		public List<CinemaStage.Actor> actors() {
			if (part >= reveal) {
				// An actor and not a part of the front, so it stands before the beams of its own light.
				return List.of(CinemaStage.Actor.plain(graphics -> {
					onStage(graphics);
					prize.draw(graphics);
					off(graphics);
				}));
			}
			if (row < 0 && t < RISE) {
				return List.of();
			}
			float blur = 0.55F * FxMath.clamp01(Math.abs(swing()) * 1.4F);
			return List.of(new CinemaStage.Actor(graphics -> {
				on(graphics);
				actors(graphics);
				off(graphics);
			}, CinemaStage.UNLIT, blur, null, 0.0F, null, 0.0F));
		}

		/** The tower as it comes out of the water, or the blocks of the rows this shot sees. */
		private void actors(GuiGraphicsExtractor graphics) {
			if (row >= 0) {
				blocks(graphics, Math.max(0, row - 1), Math.min(TikiTower.ROWS - 1, row + 1));
				if (row >= TikiTower.ROWS - 2) {
					head(graphics);
				}
				return;
			}
			float sunk = sunk();
			graphics.enableScissor(-20, -20, 340, Math.round(water()));
			graphics.pose().pushMatrix();
			graphics.pose().translate(0.0F, sunk);
			whole(graphics, TOWER, 0xFFFFFFFF);
			if (finale >= 0 && part >= finale) {
				float pulse = 0.66F + 0.2F * kick(t) + (s < CHAIN ? 0.0F : 0.25F * (float) Math.exp(-(s - CHAIN) * 3.0F));
				Paint.light(graphics, TOWER_FIRE, -20.0F, -11.25F, 340.0F, 191.25F, FxMath.argb(Math.min(1.0F, pulse), towerLight()));
			} else if (roar() > 0.0F) {
				Paint.light(graphics, TOWER_FIRE, -20.0F, -11.25F, 340.0F, 191.25F, FxMath.argb(0.4F * roar(), FIRELIGHT));
			}
			blocks(graphics, 0, TikiTower.ROWS - 1);
			head(graphics);
			graphics.pose().popMatrix();
			graphics.disableScissor();
		}

		// ----- In front of them -----

		@Override
		public void front(GuiGraphicsExtractor graphics) {
			if (part >= reveal) {
				onStage(graphics);
				FilmDrop.embers(graphics, FIREFLIES, t, 34, 0.8F * clock.revealVisibility(t));
				off(graphics);
				return;
			}
			on(graphics);
			if (row >= 0) {
				for (int r = Math.max(0, row - 1); r <= row; r++) {
					flames(graphics, r);
				}
				beams(graphics);
				cursorLight(graphics);
				auraFrames(graphics);
				sparks(graphics);
			} else if (part == finale) {
				for (int r = 0; r < TikiTower.ROWS; r++) {
					flames(graphics, r);
				}
				chain(graphics);
				wave(graphics, s - CHAIN, AQUAMARINE);
			} else {
				splash(graphics);
				fireRing(graphics);
			}
			off(graphics);
			onStage(graphics);
			FilmDrop.embers(graphics, row >= 0 && burning(row, t) > 0.0F ? FIREBALLS : FIREFLIES, t, 30, 0.75F);
			off(graphics);
		}

		/** The fires in the bowls of a row; they shoot up when it is climbed. */
		private void flames(GuiGraphicsExtractor graphics, int r) {
			float fire = burning(r, t);
			if (fire <= 0.03F) {
				return;
			}
			float since = sinceRow(r, t) - VERDICT;
			for (int side = -1; side <= 1; side += 2) {
				camera.project(side * BOWL_X, FLOOR + r * STOREY + BOWL_Y, BOWL_Z, p);
				float unit = camera.zoom * p[2];
				float tall = unit * (1.15F + 1.1F * (float) Math.exp(-since * 5.0F)) * Math.min(1.1F, fire);
				Flames.flame(graphics, p[0], p[1], tall, t * 1.2F + side * 0.37F + r * 0.21F, 1.0F);
				Shapes.light(graphics, p[0], p[1] - 0.35F * tall, 1.4F * unit, FxMath.argb(0.30F * Math.min(1.0F, fire), FIRELIGHT));
				if (row >= 0 && since < 0.7F) {
					Flames.fireball(graphics, p[0], p[1] - 0.5F * unit, 1.9F * unit, side * 0.6F, since / 0.7F, 0.75F);
				}
			}
		}

		/** The light that runs over the blocks: a frame of gold on the one it is on. */
		private void cursorLight(GuiGraphicsExtractor graphics) {
			float in = sinceRow(row, t);
			if (in < 0.0F || in >= LAND + 0.05F) {
				return;
			}
			int box = in < LAND ? cursor(row, hopsDone(row, in)) : tower.pick[row];
			camera.project(blockX(box), blockY(row), 0.35F, p);
			float unit = camera.zoom * p[2];
			float seen = in < LAND ? 1.0F : 1.0F - (in - LAND) / 0.05F;
			Shapes.light(graphics, p[0], p[1], 1.35F * unit, FxMath.argb(0.42F * seen, 0xFFC860));
			square(graphics, row, box, 1.5F, 0xFFE08A, seen);
		}

		/** A frame of light around a block. */
		private void square(GuiGraphicsExtractor graphics, int r, int box, float wide, int color, float seen) {
			float h = SIZE * 0.53F;
			float[][] at = new float[4][3];
			for (int i = 0; i < 4; i++) {
				camera.project(blockX(box) + (i == 0 || i == 3 ? -h : h), blockY(r) + (i < 2 ? h : -h), 0.40F, at[i]);
			}
			for (int i = 0; i < 4; i++) {
				float[] a = at[i];
				float[] b = at[(i + 1) % 4];
				Sprites.bar(graphics, a[0], a[1], b[0], b[1], wide, FxMath.argb(seen, color));
				Shapes.light(graphics, a[0], a[1], 3.4F * wide, FxMath.argb(0.8F * seen, color));
			}
		}

		/** In the top row the aura counts: the masks of the last two rows stand in a frame of theirs, so you see if they match. */
		private void auraFrames(GuiGraphicsExtractor graphics) {
			if (row < TikiTower.ROWS - 1) {
				return;
			}
			float in = sinceRow(row, t);
			float breath = 0.82F + 0.18F * (float) Math.sin(t * 7.0F);
			for (int r = row - 1; r <= row; r++) {
				float seen = FxMath.clamp01((in - (r == row ? LAND + 0.18F : 0.10F)) / 0.12F) * breath;
				float missed = r == row && !tower.climbs(row) ? sinceVerdict() : -1.0F;
				if (missed >= 0.0F) {
					// The wrong one goes out like a bad lamp.
					seen *= FilmRig.noise(t * 22.0F, 91) > -0.1F ? 1.0F : 0.25F;
				}
				if (seen <= 0.01F) {
					continue;
				}
				int box = tower.pick[r];
				int aura = tower.auraColor(r, box);
				square(graphics, r, box, 2.6F, aura, 0.75F * seen);
				square(graphics, r, box, 1.1F, FxMath.mix(aura, 0xFFFFFF, 0.55F), seen);
				camera.project(blockX(box), blockY(r), 0.35F, p);
				float unit = camera.zoom * p[2];
				for (int i = 0; i < 10; i++) {
					// Wisps that rise from its edges.
					float run = (t * 0.9F + i / 10.0F) % 1.0F;
					float side = (i % 2 == 0 ? -1.0F : 1.0F) * (0.62F + 0.10F * Shapes.hash(r * 32 + i + 700));
					Paint.sprite(graphics, SMOKE.at(0.08F + 0.7F * run), p[0] + side * unit * SIZE * 0.85F, p[1] + unit * (0.7F - 1.5F * run), unit * (0.24F + 0.24F * run), unit * (0.36F + 0.34F * run),
							i * 1.3F, FxMath.argb(0.60F * seen * FxMath.clamp01(run * 5.0F) * (1.0F - run), aura), true);
				}
			}
		}

		/** A beam of light between two points of the picture. */
		private void beam(GuiGraphicsExtractor graphics, float x0, float y0, float x1, float y1, float wide, int color, float alpha) {
			float dx = x1 - x0;
			float dy = y1 - y0;
			float length = (float) Math.sqrt(dx * dx + dy * dy);
			if (length < 0.5F || alpha <= 0.01F) {
				return;
			}
			float angle = (float) Math.atan2(dy, dx);
			Paint.sprite(graphics, STREAK, (x0 + x1) / 2.0F, (y0 + y1) / 2.0F, length * 1.7F, wide * 6.0F, angle, FxMath.argb(0.8F * alpha, color), true);
			Sprites.bar(graphics, x0, y0, x1, y1, wide, FxMath.argb(0.9F * alpha, FxMath.mix(color, 0xFFFFFF, 0.25F)));
			Sprites.bar(graphics, x0, y0, x1, y1, wide * 0.45F, FxMath.argb(alpha, FxMath.mix(color, 0xFFFFFF, 0.85F)));
		}

		/** From the eyes of the mask below to those of the new one, if they are the same; else it breaks on them. */
		private void beams(GuiGraphicsExtractor graphics) {
			float since = sinceVerdict() + 0.10F;
			if (row == 0 || since < 0.0F) {
				return;
			}
			boolean climbs = tower.climbs(row);
			float grow = FilmRig.smooth(since / 0.12F);
			float alpha = climbs ? 1.0F : 1.0F - FxMath.clamp01((since - 0.16F) / 0.25F);
			float throb = 1.0F + 0.2F * (float) Math.sin(t * 38.0F) + 0.6F * (float) Math.exp(-Math.max(0.0F, since - 0.1F) * 7.0F);
			Basis low = blockBasis(row - 1, tower.pick[row - 1]);
			Basis high = blockBasis(row, tower.pick[row]);
			for (int side = 0; side < 2; side++) {
				float[] a = TikiMasks.eyeAt(camera, low, faces[row - 1][tower.pick[row - 1]], side);
				float[] b = TikiMasks.eyeAt(camera, high, faces[row][tower.pick[row]], side);
				float x = FilmRig.lerp(a[0], b[0], grow);
				float y = FilmRig.lerp(a[1], b[1], grow);
				beam(graphics, a[0], a[1], x, y, 1.25F * throb, eyes(), alpha);
				Shapes.light(graphics, x, y, 6.5F * throb, FxMath.argb(0.7F * alpha, eyes()));
			}
		}

		/** What flies off a mask at the verdict: light in its colour, or splinters. */
		private void sparks(GuiGraphicsExtractor graphics) {
			float since = sinceVerdict();
			if (since < 0.0F || since > 1.1F || !RngConfig.get().confetti) {
				return;
			}
			boolean climbs = tower.climbs(row);
			int color = climbs ? eyes() : MISS;
			float x = blockX(tower.pick[row]);
			float y = blockY(row);
			int count = climbs ? 46 + 12 * row : 60;
			for (int i = 0; i < count; i++) {
				float own = 0.35F + 0.6F * Shapes.hash(i * 5 + 700);
				if (since >= own) {
					continue;
				}
				float angle = 2.0F * PI * Shapes.hash(i * 5 + 701);
				float force = 2.0F + 6.0F * Shapes.hash(i * 5 + 702);
				spark(graphics, x + 0.5F * (float) Math.cos(angle), y + 0.5F * (float) Math.sin(angle), 0.45F, (float) Math.cos(angle) * force,
						(float) Math.sin(angle) * force + 1.5F, 1.5F * Shapes.hash(i * 5 + 703), since, own, 0xFFFFFF, color);
			}
		}

		// ----- Out of the water -----

		/** The froth before, the wall of water as it breaks through, and what runs off it again. */
		private void splash(GuiGraphicsExtractor graphics) {
			float line = water();
			float up = FxMath.clamp01(t / RISE);
			float since = t - RISE;
			// Bubbles that rise and burst, more and more of them.
			for (int i = 0; i < 70; i++) {
				float own = 0.35F + 0.3F * Shapes.hash(i * 4 + 800);
				float run = (t / own + Shapes.hash(i * 4 + 801)) % 1.0F;
				float seen = FxMath.clamp01(up * 1.6F - Shapes.hash(i * 4 + 802)) * (1.0F - FxMath.clamp01((since - 0.8F) / 0.5F));
				if (seen <= 0.0F) {
					continue;
				}
				float x = 160.0F + (Shapes.hash(i * 4 + 803) - 0.5F) * (40.0F + 78.0F * up);
				float y = line + 1.0F + 5.0F * Shapes.hash(i * 4 + 802) - 3.5F * run;
				float r = (0.5F + 1.5F * Shapes.hash(i * 4 + 800)) * (0.4F + 0.6F * run);
				Shapes.disc(graphics, x, y, r, FxMath.argb(0.22F * seen, 0xD8FFF4));
				Shapes.ring(graphics, x, y, r, 0.35F, FxMath.argb(0.75F * seen * (1.0F - run * run), 0xE8FFFA));
			}
			if (since < 0.0F) {
				// Steam over the place.
				for (int i = 0; i < 9; i++) {
					float run = (t * 0.8F + i / 9.0F) % 1.0F;
					float size = 14.0F + 22.0F * run;
					Paint.sprite(graphics, SMOKE.at(0.1F + 0.7F * run), 160.0F + (Shapes.hash(i + 840) - 0.5F) * 70.0F, line - 14.0F * run, size * 1.4F, size, i * 1.4F,
							FxMath.argb(0.30F * up * (1.0F - run) * FxMath.clamp01(run * 5.0F), 0xB8F0E4), false);
				}
				return;
			}
			wave(graphics, since, 0xC8F8F0);
			// White water at its foot.
			float foam = 1.0F - FxMath.clamp01((since - 0.35F) / 0.8F);
			for (int i = 0; i < 26 && foam > 0.0F; i++) {
				float run = FxMath.clamp01(since / (0.55F + 0.6F * Shapes.hash(i * 3 + 860)));
				float x = 160.0F + (i / 25.0F - 0.5F) * 112.0F * (0.8F + 0.5F * run);
				float high = (10.0F + 46.0F * Shapes.hash(i * 3 + 861)) * (float) Math.sin(PI * Math.min(1.0F, run * 0.85F + 0.12F));
				float size = 20.0F + 26.0F * run;
				Paint.sprite(graphics, SMOKE.at(0.08F + 0.8F * run), x, line - high * 0.6F, size, size * 1.25F, i * 0.9F, FxMath.argb(0.50F * (1.0F - run), 0xBCE8E0), false);
			}
			// Drops, thrown out and falling back.
			for (int i = 0; i < 150; i++) {
				float own = 0.6F + 0.75F * Shapes.hash(i * 6 + 900);
				if (since >= own) {
					continue;
				}
				float side = Shapes.hash(i * 6 + 901) * 2.0F - 1.0F;
				float vx = side * (30.0F + 130.0F * Shapes.hash(i * 6 + 902));
				float vy = -(70.0F + 190.0F * Shapes.hash(i * 6 + 903));
				float x0 = 160.0F + side * 38.0F;
				float before = Math.max(0.0F, since - 0.028F);
				float x = x0 + vx * since;
				float y = line + vy * since + 210.0F * since * since;
				if (y > line + 8.0F) {
					continue;
				}
				float fade = 1.0F - since / own;
				Sprites.bar(graphics, x0 + vx * before, line + vy * before + 210.0F * before * before, x, y, 0.5F + 0.9F * Shapes.hash(i * 6 + 904),
						FxMath.argb(0.85F * FxMath.clamp01(fade * 2.0F), 0xD8FFF8));
			}
			// It runs down the wood.
			float run = 1.0F - FxMath.clamp01((since - 0.3F) / 0.85F);
			for (int i = 0; i < 34 && run > 0.0F; i++) {
				float x = 160.0F + (Shapes.hash(i * 3 + 1100) - 0.5F) * 92.0F;
				float fall = (since * (1.5F + Shapes.hash(i * 3 + 1101)) + Shapes.hash(i * 3 + 1102)) % 1.0F;
				float top = 24.0F + (line - 24.0F) * fall + sunk();
				float bottom = Math.min(line, top + 20.0F);
				if (bottom > top) {
					Paint.fillAcross(graphics, x, top, x + 0.7F, bottom, FxMath.argb(0.5F * run, 0xD0F8F0), FxMath.argb(0.3F * run, 0xA0E8E0));
				}
			}
		}

		/** Rings that run out over the water. */
		private void wave(GuiGraphicsExtractor graphics, float since, int color) {
			if (since < 0.0F || since > 1.5F) {
				return;
			}
			graphics.pose().pushMatrix();
			graphics.pose().translate(160.0F, water() + 2.0F);
			graphics.pose().scale(1.0F, 0.15F);
			for (int i = 0; i < 4; i++) {
				float u = (since - i * 0.14F) / 0.95F;
				if (u > 0.0F && u < 1.0F) {
					Shapes.ring(graphics, 0.0F, 0.0F, 45.0F + 150.0F * FxMath.easeOutCubic(u), 7.0F * (1.0F - u) + 1.0F, FxMath.argb(0.7F * (1.0F - u), color));
				}
			}
			graphics.pose().popMatrix();
		}

		/** The ring of fire the Wiki Tiki sprays from its head. */
		private void fireRing(GuiGraphicsExtractor graphics) {
			float since = t - ROAR;
			if (since < 0.0F) {
				return;
			}
			float u = FxMath.clamp01(since / 0.55F);
			float radius = 1.6F + 7.5F * FxMath.easeOutCubic(u);
			for (int i = 0; i < 26; i++) {
				float angle = 2.0F * PI * i / 26.0F + since * 1.4F;
				float x = radius * (float) Math.cos(angle);
				float z = HEAD_Z + radius * (float) Math.sin(angle);
				camera.project(x, HEAD_Y + 1.6F - 2.2F * u * u, z, p);
				float unit = camera.zoom * p[2];
				float fade = 1.0F - u * u;
				Flames.flame(graphics, p[0], p[1] + 0.4F * unit, unit * (1.9F - 0.8F * u), t * 1.3F + i * 0.17F, fade);
				Shapes.light(graphics, p[0], p[1], 1.3F * unit, FxMath.argb(0.4F * fade, FIRELIGHT));
			}
		}

		/** At the end the light runs from mask to mask up to the head. */
		private void chain(GuiGraphicsExtractor graphics) {
			float run = FxMath.clamp01(s / CHAIN) * TikiTower.ROWS;
			float throb = 1.0F + 0.3F * (float) Math.sin(t * 38.0F);
			int color = FxMath.mix(eyes(), AQUAMARINE, s < CHAIN ? 0.0F : FxMath.clamp01((s - CHAIN) / 0.3F));
			for (int r = 0; r < TikiTower.ROWS; r++) {
				float grow = FxMath.clamp01(run - r);
				if (grow <= 0.0F) {
					break;
				}
				Basis low = blockBasis(r, tower.pick[r]);
				boolean last = r == TikiTower.ROWS - 1;
				Basis high = last ? headBasis() : blockBasis(r + 1, tower.pick[r + 1]);
				for (int side = 0; side < 2; side++) {
					float[] a = TikiMasks.eyeAt(camera, low, faces[r][tower.pick[r]], side);
					float[] b = TikiMasks.eyeAt(camera, high, last ? TikiMasks.CHIEF : faces[r + 1][tower.pick[r + 1]], side);
					float x = FilmRig.lerp(a[0], b[0], grow);
					float y = FilmRig.lerp(a[1], b[1], grow);
					beam(graphics, a[0], a[1], x, y, 0.8F * throb, color, 1.0F);
					Shapes.light(graphics, x, y, 7.0F, FxMath.argb(0.8F, color));
				}
			}
		}

		// ----- The titles, sharp over the film -----

		void titles(GuiGraphicsExtractor graphics, SceneFrame on, float fade) {
			on.push(graphics);
			on.clip(graphics);
			bars(graphics, bars());
			if (part >= reveal) {
				prize.titles(graphics);
			} else if (part < firstRow) {
				float out = 1.0F - FxMath.clamp01((t - FIRST_ROW + 0.25F) / 0.2F);
				if (t >= RISE + 0.12F) {
					slam(graphics, "TIKI TIKI", t - RISE - 0.12F, 124.0F, 3.0F, ACCENT, out);
				}
				SceneReveal.fitted(graphics, font, Component.translatable("rngdropfx.tiki.rule").getString(), 160.0F, H - 8.5F, 0.68F,
						FxMath.argb(out * FxMath.clamp01((t - 0.3F) / 0.3F), 0xE4F4EC), true);
			} else {
				ladder(graphics);
				verdict(graphics);
			}
			if (fade > 0.01F) {
				Paint.fill(graphics, 0, 0, (int) W, (int) H, FxMath.argb(fade, 0x000000));
			}
			on.unclip(graphics);
			on.pop(graphics);
		}

		/** What the rows are worth, beside the picture: lit as far as you have climbed. */
		private void ladder(GuiGraphicsExtractor graphics) {
			float in = FxMath.easeOutCubic(FxMath.clamp01((t - FIRST_ROW) / 0.35F));
			float x = 13.0F - 26.0F * (1.0F - in);
			float bottom = 128.0F;
			float step = 25.0F;
			float height = 0.0F;
			for (int r = 0; r < TikiTower.ROWS; r++) {
				if (tower.climbs(r) && sinceRow(r, t) >= VERDICT) {
					height = r + FxMath.easeOutCubic(FxMath.clamp01((sinceRow(r, t) - VERDICT) / 0.25F));
				}
			}
			Paint.rect(graphics, x - 0.6F, bottom - 3.0F * step, x + 0.6F, bottom, FxMath.argb(0.5F, 0x10100C));
			float reached = Math.max(0.0F, height - 1.0F);
			Paint.rect(graphics, x - 0.6F, bottom - reached * step, x + 0.6F, bottom, FxMath.argb(height > 0.0F ? 1.0F : 0.0F, eyes()));
			for (int r = 0; r < TikiTower.ROWS; r++) {
				float y = bottom - r * step;
				boolean got = tower.climbs(r) && sinceRow(r, t) >= VERDICT;
				boolean now = r == row;
				float pop = got ? 1.0F + 0.35F * (float) Math.exp(-(sinceRow(r, t) - VERDICT) * 7.0F) : 1.0F;
				Shapes.disc(graphics, x, y, 9.4F * pop, FxMath.argb(0.85F, got ? eyes() : now ? ACCENT : 0x4A4438));
				Shapes.disc(graphics, x, y, 8.4F * pop, FxMath.argb(0.92F, 0x0C0E0C));
				if (got) {
					Shapes.halo(graphics, x, y, 13.0F * pop, FxMath.argb(0.35F, eyes()));
				}
				ItemImages.draw(graphics, WikiTiki.row(r), ROW_FALLBACKS[r], x, y, 11.0F * pop);
				if (!got) {
					Shapes.disc(graphics, x, y, 8.4F, FxMath.argb(now ? 0.15F : 0.55F, 0x0C0E0C));
				}
			}
			// The row's drop in the bar below the picture; at the end the top one's.
			int at = row < 0 ? TikiTower.ROWS - 1 : row;
			String name = (at + 1) + "/" + TikiTower.ROWS + "  ·  " + WikiTiki.row(at);
			boolean got = tower.climbs(at) && sinceRow(at, t) >= VERDICT;
			SceneReveal.fitted(graphics, font, name, 160.0F, H - 8.5F, 0.68F, FxMath.argb(in, got ? FxMath.mix(WikiTiki.rowColor(at), 0xFFFFFF, 0.35F) : 0xB8C4BC), true);
		}

		private void verdict(GuiGraphicsExtractor graphics) {
			if (part == finale) {
				if (s >= CHAIN) {
					slam(graphics, Component.translatable("rngdropfx.tiki.perfect").getString(), s - CHAIN, 124.0F, 2.4F, AQUAMARINE, 1.0F - FxMath.clamp01((s - FINALE + 0.2F) / 0.2F));
				}
				return;
			}
			float since = sinceVerdict();
			if (since < 0.0F) {
				return;
			}
			float seen = 1.0F - FxMath.clamp01(tower.climbs(row) ? (since - 0.2F) / 0.1F : (since - 0.75F) / 0.15F);
			// The word needs a calm ground: what is behind it can be as bright as itself.
			Paint.fillGradient(graphics, 0, (int) BARS, (int) W, 58, FxMath.argb(0.72F * seen * FxMath.clamp01(since / 0.08F), 0x050A0C), 0x00050A0C);
			if (!tower.climbs(row)) {
				String key = tower.miss == TikiTower.Miss.AURA ? "rngdropfx.tiki.wrong_aura" : "rngdropfx.tiki.wrong_eyes";
				slam(graphics, Component.translatable(key).getString(), since, 24.0F, 1.7F, MISS, seen);
			} else {
				String key = row == 0 ? "rngdropfx.tiki.eyes_set" : "rngdropfx.tiki.match";
				slam(graphics, Component.translatable(key).getString(), since, 24.0F, row == 0 ? 1.5F : 1.8F + 0.2F * row, row == 0 ? eyes() : MATCH, seen);
			}
		}

		/** A word slammed over the picture; red and cyan slip apart as it hits, then they fall into place. */
		private void slam(GuiGraphicsExtractor graphics, String text, float since, float top, float scale, int color, float seen) {
			float hit = 1.0F - FxMath.clamp01(since / 0.10F);
			float width = DropAnimation.textWidth(font, text, true);
			float pop = Math.min(scale, 290.0F / Math.max(1.0F, width)) * (1.0F + 0.6F * hit * hit + 0.05F * since);
			float[] shake = FilmRig.shake(t, FilmRig.trauma(since, 0.6F, 0.3F));
			float x = 160.0F - width * pop / 2.0F + shake[0];
			float y = top + shake[1];
			float slip = 4.5F * (float) Math.exp(-since * 12.0F);
			if (slip > 0.15F) {
				DropAnimation.drawChars(graphics, font, text, x - slip, y, pop, true, 0.55F * seen, 0.0F, t, (i, center) -> 0xFF2A3C, false);
				DropAnimation.drawChars(graphics, font, text, x + slip, y, pop, true, 0.55F * seen, 0.0F, t, (i, center) -> 0x28D8FF, false);
			}
			DropAnimation.drawChars(graphics, font, text, x, y, pop, true, seen, 0.0F, t, (i, center) -> FxMath.mix(0xFFFFFF, color, FxMath.clamp01(since * 5.0F)));
			float line = FxMath.easeOutCubic(FxMath.clamp01((since - 0.04F) / 0.18F));
			Paint.sprite(graphics, STREAK, 160.0F, y + 9.0F * pop + 2.0F, width * pop * 1.25F * line, 2.4F, 0.0F, FxMath.argb(seen, color), true);
		}
	}
}
