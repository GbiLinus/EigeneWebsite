package dev.rngdropfx.fx;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.WikiTiki;
import dev.rngdropfx.items.ItemImages;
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
 * A Wiki Tiki drop as a tower game in the Backwater Bayou, to an original note-block phonk beat. Four
 * rows of four boxes, one row per drop: Bobbin' Scriptures, Troubled Bubble, Tiki Mask and, at the
 * top, the Aquamarine Dye. In every row a cursor runs over the boxes and stops on one; it opens on a
 * Tiki mask. The first mask sets the eye colour; you climb only if the next mask has the same eyes,
 * and at the top the aura must match too. The drop decides the deal (see {@link TikiTower}), so the
 * tower ends exactly where your drop is.
 *
 * <p>A resource pack of the player's own can replace the beat with the Tiki Tiki song, see {@link TikiSong}.
 */
final class TikiAnimation implements HudAnimation {
	private static final float INTRO = 1.2F;
	private static final float ROW = 1.2F;
	private static final float TOP_WIN = 1.6F;
	/** Inside a row: the cursor stops, the box opens, the verdict. */
	private static final float LAND = 0.6F;
	private static final float OPEN = 0.72F;
	private static final float VERDICT = 0.9F;

	private static final int ACCENT = 0xFFB03A;
	private static final int AQUAMARINE = 0x4FE6C8;
	private static final int WOOD = 0x9C6A3A;
	private static final int WOOD_DARK = 0x5C3A1C;
	private static final int WOOD_LIGHT = 0xC48A4E;
	private static final int MATCH = 0x55FF6A;
	private static final int MISS = 0xFF4D4D;

	// ----- Layout on the stage -----

	private static final float BOX = 26.0F;
	private static final float GAP = 5.0F;
	private static final float ROW_HEIGHT = 30.0F;
	private static final float ROW_GAP = 4.0F;
	private static final float TOWER_BOTTOM = 168.0F;
	private static final float TOWER_WIDTH = TikiTower.BOXES * BOX + (TikiTower.BOXES - 1) * GAP;
	private static final float TOWER_LEFT = 160.0F - TOWER_WIDTH / 2.0F;
	private static final float MASK_SCALE = 1.6F;
	private static final float TOTEM_X = 254.0F;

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
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack fallback;
	private TikiSong.Clip song;

	private int beatStep;
	private boolean beatStopped;
	private final int[] hops = new int[TikiTower.ROWS];
	private final boolean[] landed = new boolean[TikiTower.ROWS];
	private final boolean[] opened = new boolean[TikiTower.ROWS];
	private final boolean[] judged = new boolean[TikiTower.ROWS];
	private boolean revealed;
	private boolean towerConfetti;
	private boolean revealConfetti;

	/**
	 * @param level how high the tower goes, from {@link WikiTiki#level}: 1 to 4
	 */
	TikiAnimation(DropEvent event, int dropNumber, int level, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.level = Math.max(1, Math.min(TikiTower.ROWS, level));
		this.tower = TikiTower.deal(this.level, System.nanoTime() ^ ((long) dropNumber << 20) ^ event.itemName().hashCode());
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.TIKI);
		int rows = tower.rowsPlayed;
		String[] names = new String[rows + 3];
		float[] lengths = new float[rows + 3];
		names[0] = "INTRO";
		lengths[0] = INTRO;
		for (int row = 0; row < rows; row++) {
			names[row + 1] = "ROW" + (row + 1);
			lengths[row + 1] = row == TikiTower.ROWS - 1 && this.level == TikiTower.ROWS ? TOP_WIN : ROW;
		}
		names[rows + 1] = "REVEAL";
		lengths[rows + 1] = this.level == TikiTower.ROWS ? 3.4F : 2.8F;
		names[rows + 2] = "OUTRO";
		lengths[rows + 2] = 0.5F;
		this.clock = new SceneClock(names, lengths, rows + 1, 2.0F);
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
		return startNanos < 0L ? 0.0F : (System.nanoTime() - startNanos) / 1.0E9F * speed;
	}

	/** Seconds since row {@code row} began; negative before it, or for a row that is never played. */
	private float sinceRow(int row, float t) {
		if (row >= tower.rowsPlayed) {
			return -1.0F;
		}
		return clock.since(clock.indexOf("ROW" + (row + 1)), t);
	}

	/** The row that fails, or -1 if you reach the Dye. */
	private int missRow() {
		return level >= TikiTower.ROWS ? -1 : level;
	}

	/** True while the beat runs: until a row is missed, or to the end of the reveal for the Dye. */
	private boolean beatOn(float t) {
		if (clock.partAt(t) >= clock.indexOf("OUTRO")) {
			return false;
		}
		int miss = missRow();
		return miss < 0 || sinceRow(miss, t) < VERDICT;
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = System.nanoTime();
		this.fallback = event.category().icon().copy();
		RngConfig config = RngConfig.get();
		if (config.sounds && config.tikiSong) {
			// A resource pack brings the song: its intro replaces the note-block beat.
			song = TikiSong.play(minecraft, 0.0F);
		}
	}

	@Override
	public void end(Minecraft minecraft) {
		stopSong(minecraft);
	}

	private void stopSong(Minecraft minecraft) {
		if (song != null) {
			song.fadeOut();
			song = null;
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		RngConfig config = RngConfig.get();
		if (!beatOn(t)) {
			if (!beatStopped) {
				beatStopped = true;
				stopSong(minecraft);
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
		if (!config.sounds || clock.partAt(t) > clock.indexOf("REVEAL")) {
			return;
		}
		for (int row = 0; row < tower.rowsPlayed; row++) {
			float s = sinceRow(row, t);
			if (s < 0.0F) {
				continue;
			}
			int done = hopsDone(row, s);
			while (hops[row] < done) {
				hops[row]++;
				int box = cursor(row, hops[row]);
				SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), TikiBeat.pitch(12 + 2 * box + row), 0.35F);
			}
			if (!landed[row] && s >= LAND) {
				landed[row] = true;
				SoundScheduler.playNow(minecraft, SoundEvents.BAMBOO_WOOD_HIT, 0.9F, 0.9F);
			}
			if (!opened[row] && s >= OPEN) {
				opened[row] = true;
				SoundScheduler.playNow(minecraft, SoundEvents.BARREL_OPEN, 1.2F, 0.5F);
				SoundScheduler.playNow(minecraft, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F + 0.2F * row, 0.8F);
			}
			if (!judged[row] && s >= VERDICT) {
				judged[row] = true;
				if (tower.climbs(row)) {
					SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_PLING.value(), TikiBeat.pitch(12 + 4 * row), 0.8F);
					if (row == TikiTower.ROWS - 1) {
						SoundScheduler.playNow(minecraft, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.8F);
						SoundScheduler.playNow(minecraft, SoundEvents.BEACON_POWER_SELECT, 1.2F, 0.8F);
					}
				} else {
					SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 0.5F, 0.8F);
					if (sounds != null) {
						// The beat winds down like a stopped record.
						SoundEvent bass = SoundEvents.NOTE_BLOCK_BASS.value();
						sounds.schedule(0, bass, 0.8F, 0.8F);
						sounds.schedule(2, bass, 0.65F, 0.7F);
						sounds.schedule(4, bass, 0.5F, 0.6F);
					}
				}
			}
		}
		if (!revealed && clock.sinceReveal(t) >= 0.0F) {
			revealed = true;
			SoundScheduler.playTotemReveal(minecraft);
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
		return clock.phaseAt(time());
	}

	@Override
	public float progress() {
		return clock.progress(time());
	}

	// ----- The cursor -----

	private int startBox(int row) {
		return (row * 3 + 1) % TikiTower.BOXES;
	}

	/** How many hops the cursor makes in a row: at least eight, ending on the picked box. */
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

	// ----- Layout -----

	private static float rowTop(int row) {
		return TOWER_BOTTOM - ROW_HEIGHT - row * (ROW_HEIGHT + ROW_GAP);
	}

	private static float boxLeft(int box) {
		return TOWER_LEFT + box * (BOX + GAP);
	}

	private static float boxCenterX(int box) {
		return boxLeft(box) + BOX / 2.0F;
	}

	private static float rowCenterY(int row) {
		return rowTop(row) + ROW_HEIGHT / 2.0F;
	}

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t)) {
			return;
		}
		RngConfig config = RngConfig.get();
		float cover = clock.cover(t);
		if (cover <= 0.01F) {
			return;
		}
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		SceneFrame frame = SceneFrame.fit(width, height, fullscreen);
		frame.drawBackdrop(graphics, cover, ACCENT);
		frame.push(graphics);
		frame.clip(graphics);

		float pulse = pulse(t);
		drawBayou(graphics, t, cover);
		drawTotem(graphics, t, cover);
		drawTitle(graphics, font, t, cover);

		// The tower bounces a little on every kick.
		graphics.pose().pushMatrix();
		float bounce = 1.0F + 0.012F * pulse;
		graphics.pose().translate(160.0F, 100.0F);
		graphics.pose().scale(bounce, bounce);
		graphics.pose().translate(-160.0F, -100.0F);
		drawStilts(graphics, cover);
		for (int row = 0; row < TikiTower.ROWS; row++) {
			drawRow(graphics, font, row, t, cover);
		}
		drawBeams(graphics, t, cover);
		for (int row = 0; row < TikiTower.ROWS; row++) {
			drawLabel(graphics, font, row, t, cover);
		}
		drawVerdicts(graphics, font, t, cover, config, confetti, frame);
		graphics.pose().popMatrix();

		if (pulse > 0.01F) {
			int w = Math.round(SceneFrame.WIDTH);
			int h = Math.round(SceneFrame.HEIGHT);
			int edge = FxMath.argb(0.16F * pulse * cover, 0x8A3CFF);
			Paint.fillGradient(graphics, 0, 0, w, 26, edge, FxMath.argb(0.0F, 0x8A3CFF));
			Paint.fillGradient(graphics, 0, h - 26, w, h, FxMath.argb(0.0F, 0x8A3CFF), edge);
		}

		float sinceReveal = clock.sinceReveal(t);
		if (sinceReveal >= 0.0F) {
			drawReveal(graphics, font, t, sinceReveal, cover, config, confetti, frame, width);
		}
		frame.unclip(graphics);
		frame.pop(graphics);

		if (!preview && clock.partAt(t) < clock.indexOf("OUTRO")) {
			SceneReveal.skipHint(graphics, font, cover);
		}
	}

	/** 1 on a kick, fading over a few tenths of a second; 0 once the beat has stopped. */
	private float pulse(float t) {
		if (!beatOn(t)) {
			return 0.0F;
		}
		int step = (int) Math.floor(t / TikiBeat.STEP);
		for (int back = 0; back < 4; back++) {
			if (TikiBeat.kick(step - back)) {
				float since = t - (step - back) * TikiBeat.STEP;
				return (float) Math.exp(-since * 9.0F);
			}
		}
		return 0.0F;
	}

	// ----- The bayou -----

	private static void drawBayou(GuiGraphicsExtractor graphics, float t, float alpha) {
		int w = Math.round(SceneFrame.WIDTH);
		int h = Math.round(SceneFrame.HEIGHT);
		Paint.fillGradient(graphics, 0, 0, w, h, FxMath.argb(alpha, 0x140B2A), FxMath.argb(alpha, 0x0B2E2E));
		for (int i = 0; i < 55; i++) {
			float x = Shapes.hash(i * 2 + 401) * w;
			float y = Shapes.hash(i * 2 + 402) * 110.0F;
			float twinkle = 0.3F + 0.7F * (0.5F + 0.5F * (float) Math.sin(t * 2.0F + i * 1.9F));
			Paint.fill(graphics, Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(alpha * twinkle * 0.6F, 0xFFFFFF));
		}
		// The moon over the swamp.
		Shapes.halo(graphics, 292.0F, 30.0F, 30.0F, FxMath.argb(0.07F * alpha, 0xE8F4D8));
		Shapes.disc(graphics, 292.0F, 30.0F, 11.0F, FxMath.argb(alpha, 0xE8EED2));
		Shapes.disc(graphics, 288.0F, 27.0F, 2.5F, FxMath.argb(alpha * 0.35F, 0xB8BE9C));
		Shapes.disc(graphics, 295.0F, 34.0F, 1.8F, FxMath.argb(alpha * 0.35F, 0xB8BE9C));
		// Trees on the far bank.
		int far = FxMath.argb(alpha, 0x08201C);
		for (int x = 0; x < w; x += 2) {
			float top = 128.0F - 10.0F * (0.5F + 0.5F * (float) Math.sin(x * 0.05F)) - 7.0F * Shapes.hash(x / 6 + 450);
			Paint.fill(graphics, x, Math.round(top), x + 2, 166, far);
		}
		// Bamboo on the left, swaying.
		float[] stalks = {6.0F, 17.0F, 27.0F, 304.0F, 314.0F};
		for (int i = 0; i < stalks.length; i++) {
			float sway = 1.5F * (float) Math.sin(t * 0.9F + i * 1.3F);
			int x = Math.round(stalks[i] + sway);
			int dark = FxMath.argb(alpha, i % 2 == 0 ? 0x2E5E2A : 0x26502A);
			Paint.fill(graphics, x, 0, x + 5, 170, dark);
			Paint.fill(graphics, x + 1, 0, x + 2, 170, FxMath.argb(alpha * 0.5F, 0x5E9A4A));
			for (int y = 12 + i * 7; y < 170; y += 24) {
				Paint.fill(graphics, x - 1, y, x + 6, y + 2, FxMath.argb(alpha, 0x1C3A1A));
			}
			// A leaf.
			int leafY = 30 + i * 23;
			Sprites.triangle(graphics, x + 5, leafY, x + 18, leafY + 3 + sway, x + 5, leafY + 5, FxMath.argb(alpha, 0x3E7A34));
		}
		// The water, with ripples.
		Paint.fillGradient(graphics, 0, 166, w, h, FxMath.argb(alpha, 0x0C3A40), FxMath.argb(alpha, 0x06201F));
		for (int i = 0; i < 14; i++) {
			float x = (Shapes.hash(i + 470) * (w + 40) + t * (6.0F + 4.0F * Shapes.hash(i + 480))) % (w + 40) - 20;
			int y = 169 + Math.round(9.0F * Shapes.hash(i + 490));
			Paint.fill(graphics, Math.round(x), y, Math.round(x) + 8 + Math.round(8 * Shapes.hash(i + 495)), y + 1, FxMath.argb(alpha * 0.35F, 0x7FD8D0));
		}
		// Fireflies.
		for (int i = 0; i < 16; i++) {
			float x = (Shapes.hash(i + 500) * w + (float) Math.sin(t * 0.7F + i) * 12.0F) % w;
			float y = 40.0F + Shapes.hash(i + 510) * 120.0F + (float) Math.cos(t * 0.9F + i * 2.0F) * 6.0F;
			float glow = 0.5F + 0.5F * (float) Math.sin(t * 3.0F + i * 1.7F);
			Shapes.halo(graphics, x, y, 3.0F, FxMath.argb(0.25F * glow * alpha, 0xD8FF6A));
			Paint.fill(graphics, Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 1, FxMath.argb(glow * alpha, 0xF4FFB0));
		}
	}

	/** A carved totem pole beside the tower: its eyes take the colour of your first mask. */
	private void drawTotem(GuiGraphicsExtractor graphics, float t, float alpha) {
		int eyes = sinceRow(0, t) >= OPEN ? tower.eyes() : 0x40302A;
		// The pole behind the mask blocks, the width of their faces.
		Paint.fill(graphics, Math.round(TOTEM_X - 14), 72, Math.round(TOTEM_X + 8), 170, FxMath.argb(alpha, WOOD_DARK));
		for (int i = 0; i < 3; i++) {
			float glow = eyes == 0x40302A ? 0.0F : 0.6F + 0.4F * (float) Math.sin(t * 4.0F + i);
			drawMask(graphics, TOTEM_X, 86.0F + i * 32.0F, 2.0F, eyes, glow, alpha, 0.85F);
		}
		// A torch on top.
		Paint.fill(graphics, Math.round(TOTEM_X - 1), 56, Math.round(TOTEM_X + 2), 70, FxMath.argb(alpha, 0x4A2E16));
		float flicker = 0.8F + 0.2F * (float) Math.sin(t * 13.0F) * (float) Math.sin(t * 7.1F);
		Shapes.halo(graphics, TOTEM_X + 0.5F, 52.0F, 16.0F, FxMath.argb(0.12F * flicker * alpha, ACCENT));
		Sprites.triangle(graphics, TOTEM_X - 3.0F, 57.0F, TOTEM_X + 4.0F, 57.0F, TOTEM_X + 0.5F, 47.0F - 2.0F * flicker, FxMath.argb(alpha, 0xFF8A2A));
		Sprites.triangle(graphics, TOTEM_X - 1.5F, 57.0F, TOTEM_X + 2.5F, 57.0F, TOTEM_X + 0.5F, 51.0F - flicker, FxMath.argb(alpha, 0xFFE27A));
	}

	private void drawTitle(GuiGraphicsExtractor graphics, Font font, float t, float alpha) {
		float in = FxMath.easeOutBack(FxMath.clamp01(t / 0.6F));
		float wobble = (float) Math.sin(t * 3.0F) * 0.8F;
		SceneReveal.fitted(graphics, font, "TIKI TIKI", 160.0F, 5.0F + wobble, 1.15F * Math.max(0.2F, in), FxMath.argb(alpha, ACCENT), true);
		String rule = Component.translatable("rngdropfx.tiki.rule").getString();
		SceneReveal.fitted(graphics, font, rule, 160.0F, 18.0F, 0.5F, FxMath.argb(alpha * FxMath.clamp01((t - 0.3F) / 0.4F), 0xC8E8E0), true);
	}

	/** Stilts under the tower, standing in the water. */
	private static void drawStilts(GuiGraphicsExtractor graphics, float alpha) {
		for (int i = 0; i < 3; i++) {
			int x = Math.round(TOWER_LEFT + 6 + i * (TOWER_WIDTH - 12) / 2.0F);
			Paint.fill(graphics, x - 2, Math.round(TOWER_BOTTOM), x + 2, 178, FxMath.argb(alpha, WOOD_DARK));
		}
	}

	// ----- The rows -----

	private void drawRow(GuiGraphicsExtractor graphics, Font font, int row, float t, float alpha) {
		float s = sinceRow(row, t);
		boolean played = row < tower.rowsPlayed && s >= 0.0F;
		boolean judgedNow = played && s >= VERDICT;
		boolean climbed = judgedNow && tower.climbs(row);
		boolean missed = judgedNow && !tower.climbs(row);
		boolean active = played && !judgedNow;
		float top = rowTop(row);
		int left = Math.round(TOWER_LEFT - 5.0F);
		int right = Math.round(TOWER_LEFT + TOWER_WIDTH + 5.0F);
		int y0 = Math.round(top - 2.0F);
		int y1 = Math.round(top + ROW_HEIGHT + 2.0F);
		int plank = climbed ? 0x1E3A2E : missed ? 0x3A1616 : active ? 0x4A2E16 : 0x2A1A0E;
		Paint.fill(graphics, left, y0, right, y1, FxMath.argb(alpha * 0.92F, plank));
		Paint.fill(graphics, left, y1 - 3, right, y1, FxMath.argb(alpha, WOOD_DARK));
		int border = climbed ? MATCH : missed ? MISS : active ? ACCENT : 0x3A2412;
		float borderAlpha = active ? 0.55F + 0.45F * (float) Math.sin(t * 10.0F) : climbed || missed ? 0.85F : 0.6F;
		outline(graphics, left, y0, right, y1, FxMath.argb(alpha * borderAlpha, border));

		for (int box = 0; box < TikiTower.BOXES; box++) {
			drawBox(graphics, font, row, box, s, t, alpha);
		}
	}

	private void drawBox(GuiGraphicsExtractor graphics, Font font, int row, int box, float s, float t, float alpha) {
		float x = boxLeft(box);
		float y = rowTop(row) + (ROW_HEIGHT - BOX) / 2.0F;
		boolean played = row < tower.rowsPlayed && s >= 0.0F;
		int pick = tower.pick[row];
		boolean picked = played && box == pick;
		if (!played) {
			drawCrate(graphics, font, x, y, alpha * (row < tower.rowsPlayed ? 0.85F : 0.6F), false);
			return;
		}
		if (s < LAND) {
			boolean lit = cursor(row, hopsDone(row, s)) == box;
			drawCrate(graphics, font, x, y - (lit ? 2.0F : 0.0F), alpha, lit);
			return;
		}
		boolean miss = !tower.climbs(row);
		if (picked) {
			float shake = s < OPEN ? 1.5F * (float) Math.sin(s * 90.0F) : 0.0F;
			if (miss && s >= VERDICT && s < VERDICT + 0.3F) {
				shake = 2.0F * (float) Math.sin(s * 70.0F) * (1.0F - (s - VERDICT) / 0.3F);
			}
			if (s < OPEN) {
				drawCrate(graphics, font, x + shake, y - 2.0F, alpha, true);
				return;
			}
			float pop = FxMath.easeOutBack(FxMath.clamp01((s - OPEN) / 0.18F));
			drawOpen(graphics, row, box, x + shake, y, t, s - OPEN, alpha, pop, false);
			return;
		}
		// The other boxes open, dimmed, once the row is missed: one of them would have let you climb.
		float reveal = VERDICT + 0.08F + 0.07F * ((box - pick + TikiTower.BOXES) % TikiTower.BOXES);
		if (miss && s >= reveal) {
			float pop = FxMath.easeOutBack(FxMath.clamp01((s - reveal) / 0.18F));
			drawOpen(graphics, row, box, x, y, t, s - reveal, alpha * 0.7F, pop, true);
			if (box == tower.safe[row] && row > 0) {
				float blink = 0.5F + 0.5F * (float) Math.sin(t * 9.0F);
				outline(graphics, Math.round(x - 1), Math.round(y - 1), Math.round(x + BOX + 1), Math.round(y + BOX + 1),
						FxMath.argb(alpha * blink, tower.eyes()));
			}
			return;
		}
		drawCrate(graphics, font, x, y, alpha, false);
	}

	/** A closed crate with a carved question mark; lit while the cursor is on it. */
	private static void drawCrate(GuiGraphicsExtractor graphics, Font font, float x, float y, float alpha, boolean lit) {
		int x0 = Math.round(x);
		int y0 = Math.round(y);
		int size = Math.round(BOX);
		Paint.fill(graphics, x0, y0, x0 + size, y0 + size, FxMath.argb(alpha, 0x3A2412));
		Paint.fill(graphics, x0 + 2, y0 + 2, x0 + size - 2, y0 + size - 2, FxMath.argb(alpha, lit ? 0x9A6230 : 0x7A4E26));
		for (int i = 1; i < 4; i++) {
			Paint.fill(graphics, x0 + 2, y0 + 2 + i * 6, x0 + size - 2, y0 + 3 + i * 6, FxMath.argb(alpha * 0.6F, 0x4E3018));
		}
		Paint.fill(graphics, x0 + 2, y0 + 2, x0 + 4, y0 + size - 2, FxMath.argb(alpha * 0.7F, WOOD_LIGHT));
		SceneReveal.centered(graphics, font, "?", x0 + size / 2.0F, y0 + size / 2.0F - 4.0F, 1.0F, FxMath.argb(alpha, lit ? 0xFFF0B0 : 0xD89A50), true);
		if (lit) {
			Shapes.halo(graphics, x0 + size / 2.0F, y0 + size / 2.0F, 22.0F, FxMath.argb(0.18F * alpha, ACCENT));
			outline(graphics, x0 - 1, y0 - 1, x0 + size + 1, y0 + size + 1, FxMath.argb(alpha, 0xFFE07A));
		}
	}

	/** An open box: the mask with its aura, popping up as it opens. */
	private void drawOpen(GuiGraphicsExtractor graphics, int row, int box, float x, float y, float t, float since, float alpha, float pop,
			boolean dim) {
		int x0 = Math.round(x);
		int y0 = Math.round(y);
		int size = Math.round(BOX);
		Paint.fill(graphics, x0, y0, x0 + size, y0 + size, FxMath.argb(alpha, 0x22140A));
		Paint.fill(graphics, x0 + 1, y0 + 1, x0 + size - 1, y0 + size - 1, FxMath.argb(alpha, 0x140C06));
		int aura = tower.auraColor(row, box);
		float cx = x + BOX / 2.0F;
		float cy = y + BOX / 2.0F;
		float flare = since < 0.3F ? 1.0F - since / 0.3F : 0.0F;
		Shapes.halo(graphics, cx, cy, (14.0F + 8.0F * flare) * pop, FxMath.argb(alpha * (0.35F + 0.3F * flare), aura));
		// Aura flames rising.
		for (int i = 0; i < 5; i++) {
			float phase = (t * 0.9F + i / 5.0F + box * 0.13F) % 1.0F;
			float fx = cx - 9.0F + 18.0F * Shapes.hash(row * 16 + box * 4 + i + 600);
			float fy = cy + 10.0F - 22.0F * phase;
			Paint.fill(graphics, Math.round(fx), Math.round(fy), Math.round(fx) + 1, Math.round(fy) + 2, FxMath.argb(alpha * (1.0F - phase) * 0.8F, aura));
		}
		float glow = dim ? 0.4F : 0.7F + 0.3F * (float) Math.sin(t * 5.0F + row);
		drawMask(graphics, cx, cy, MASK_SCALE * Math.max(0.05F, pop), tower.eyeColor(row, box), glow + flare, alpha, dim ? 0.7F : 1.0F);
	}

	/** Draws a frame of one pixel around a rectangle. */
	private static void outline(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int argb) {
		Paint.fill(graphics, x0, y0, x1, y0 + 1, argb);
		Paint.fill(graphics, x0, y1 - 1, x1, y1, argb);
		Paint.fill(graphics, x0, y0 + 1, x0 + 1, y1 - 1, argb);
		Paint.fill(graphics, x1 - 1, y0 + 1, x1, y1 - 1, argb);
	}

	/** How deep the mask block is drawn, in mask pixels: its top and right side show this much. */
	private static final int MASK_DEPTH = 3;

	/**
	 * A carved Tiki mask as a block, 15 × 15 pixels of {@code scale} stage units around its centre: a 12 × 12
	 * face with a heavy brow, glowing eyes, a broad nose and a mouth full of teeth, the lit top with a crown of
	 * leaves and feathers, and the shaded right side, each {@value #MASK_DEPTH} pixels deep.
	 */
	static void drawMask(GuiGraphicsExtractor graphics, float cx, float cy, float scale, int eyes, float glow, float alpha, float light) {
		if (scale < 0.1F || alpha <= 0.01F) {
			return;
		}
		int d = MASK_DEPTH;
		int wood = FxMath.argb(alpha, FxMath.mix(0x000000, WOOD, light));
		int dark = FxMath.argb(alpha, FxMath.mix(0x000000, WOOD_DARK, light));
		int lightWood = FxMath.argb(alpha, FxMath.mix(0x000000, WOOD_LIGHT, light));
		int side = FxMath.argb(alpha, FxMath.mix(0x000000, FxMath.mix(WOOD_DARK, WOOD, 0.45F), light));
		int sideDark = FxMath.argb(alpha, FxMath.mix(0x000000, FxMath.mix(WOOD_DARK, 0x000000, 0.3F), light));
		int leaf = FxMath.argb(alpha, FxMath.mix(0x000000, 0x4FB040, light));
		int leafLit = FxMath.argb(alpha, FxMath.mix(0x000000, 0x7CD85A, light));
		int red = FxMath.argb(alpha, FxMath.mix(0x000000, 0xE04A3A, light));
		int yellow = FxMath.argb(alpha, FxMath.mix(0x000000, 0xF0C040, light));
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx - 7.5F * scale, cy - 7.5F * scale);
		graphics.pose().scale(scale, scale);
		// The top: rows stepping back and to the right, a crown of leaves and feathers on it.
		for (int i = 0; i < d; i++) {
			int y = d - 1 - i;
			int x = 1 + i;
			Paint.fill(graphics, x, y, x + 3, y + 1, i == 0 ? leaf : leafLit);
			Paint.fill(graphics, x + 3, y, x + 6, y + 1, red);
			Paint.fill(graphics, x + 6, y, x + 9, y + 1, yellow);
			Paint.fill(graphics, x + 9, y, x + 12, y + 1, i == 0 ? leaf : leafLit);
		}
		// The right side: columns stepping up, darker, with the mouth line carved round the corner.
		for (int j = 0; j < d; j++) {
			int x = 12 + j;
			int top = d - j;
			Paint.fill(graphics, x, top, x + 1, top + 12, side);
			Paint.fill(graphics, x, top + 2, x + 1, top + 3, sideDark);
			Paint.fill(graphics, x, top + 8, x + 1, top + 11, sideDark);
		}
		// The face.
		int f = d;
		Paint.fill(graphics, 0, f, 12, f + 12, wood);
		Paint.fill(graphics, 0, f, 12, f + 1, lightWood);
		Paint.fill(graphics, 0, f + 2, 12, f + 3, dark);
		// Eye sockets and the eyes.
		Paint.fill(graphics, 2, f + 3, 5, f + 6, dark);
		Paint.fill(graphics, 7, f + 3, 10, f + 6, dark);
		int eye = FxMath.argb(alpha, glow > 0.0F ? FxMath.mix(eyes, 0xFFFFFF, 0.25F * FxMath.clamp01(glow - 0.7F)) : 0x241810);
		Paint.fill(graphics, 3, f + 4, 4, f + 6, eye);
		Paint.fill(graphics, 8, f + 4, 9, f + 6, eye);
		// Nose and cheeks.
		Paint.fill(graphics, 5, f + 5, 7, f + 8, dark);
		Paint.fill(graphics, 5, f + 5, 7, f + 6, lightWood);
		Paint.fill(graphics, 1, f + 7, 3, f + 8, lightWood);
		Paint.fill(graphics, 9, f + 7, 11, f + 8, lightWood);
		// Mouth with teeth.
		Paint.fill(graphics, 1, f + 8, 11, f + 11, dark);
		int teeth = FxMath.argb(alpha, FxMath.mix(0x000000, 0xF0E6C8, light));
		Paint.fill(graphics, 2, f + 9, 3, f + 10, teeth);
		Paint.fill(graphics, 4, f + 9, 5, f + 10, teeth);
		Paint.fill(graphics, 7, f + 9, 8, f + 10, teeth);
		Paint.fill(graphics, 9, f + 9, 10, f + 10, teeth);
		// Chin.
		Paint.fill(graphics, 4, f + 11, 8, f + 12, dark);
		graphics.pose().popMatrix();
		if (glow > 0.0F) {
			float ey = cy + 0.5F * scale;
			Shapes.halo(graphics, cx - 4.0F * scale, ey, 2.2F * scale, FxMath.argb(0.35F * FxMath.clamp01(glow) * alpha, eyes));
			Shapes.halo(graphics, cx + 1.0F * scale, ey, 2.2F * scale, FxMath.argb(0.35F * FxMath.clamp01(glow) * alpha, eyes));
		}
	}

	/** Glowing lines from eye to eye between the masks that match. */
	private void drawBeams(GuiGraphicsExtractor graphics, float t, float alpha) {
		for (int row = 1; row < tower.rowsPlayed; row++) {
			float s = sinceRow(row, t);
			if (s < VERDICT || !tower.climbs(row)) {
				continue;
			}
			float grow = FxMath.clamp01((s - VERDICT) / 0.15F);
			float pulse = 0.55F + 0.45F * (float) Math.sin(t * 6.0F - row);
			int color = FxMath.argb(alpha * pulse * 0.8F, tower.eyes());
			float[] from = eyePoint(row - 1, tower.pick[row - 1]);
			float[] to = eyePoint(row, tower.pick[row]);
			for (int side = -1; side <= 1; side += 2) {
				float dx = side * 2.5F * MASK_SCALE;
				float ex = from[0] + dx + (to[0] - from[0]) * grow;
				float ey = from[1] + (to[1] - from[1]) * grow;
				Sprites.bar(graphics, from[0] + dx, from[1], ex, ey, 1.0F, color);
			}
		}
	}

	private static float[] eyePoint(int row, int box) {
		// Between the eyes of the mask block: a little left of the box centre (the side shows on the right).
		return new float[] {boxCenterX(box) - 1.5F * MASK_SCALE, rowTop(row) + (ROW_HEIGHT - BOX) / 2.0F + BOX / 2.0F + 0.5F * MASK_SCALE};
	}

	/** The drop of each row on the left: its picture and name, lit once you reach it. */
	private void drawLabel(GuiGraphicsExtractor graphics, Font font, int row, float t, float alpha) {
		float s = sinceRow(row, t);
		boolean reached = s >= VERDICT && tower.climbs(row);
		boolean current = reached && row == level - 1;
		float cy = rowCenterY(row);
		float iconX = TOWER_LEFT - 20.0F;
		float size = current ? 18.0F + 2.0F * (float) Math.sin(t * 6.0F) : 16.0F;
		if (current) {
			Shapes.halo(graphics, iconX, cy, 16.0F, FxMath.argb(0.3F * alpha, WikiTiki.rowColor(row)));
		}
		ItemImages.draw(graphics, WikiTiki.row(row), ROW_FALLBACKS[row], iconX, cy, size);
		if (!reached) {
			Paint.fill(graphics, Math.round(iconX - 9), Math.round(cy - 9), Math.round(iconX + 9), Math.round(cy + 9), FxMath.argb(0.55F * alpha, 0x0A0A12));
		}
		String name = WikiTiki.row(row);
		float scale = 0.5F;
		float width = font.width(name) * scale;
		int color = reached ? WikiTiki.rowColor(row) : 0x9494A4;
		SceneReveal.centered(graphics, font, name, iconX - 13.0F - width / 2.0F, cy - 2.0F, scale, FxMath.argb(alpha, color), true);
	}

	private void drawVerdicts(GuiGraphicsExtractor graphics, Font font, float t, float alpha, RngConfig config, Confetti confetti, SceneFrame frame) {
		for (int row = 0; row < tower.rowsPlayed; row++) {
			float s = sinceRow(row, t);
			if (s < VERDICT || clock.sinceReveal(t) >= 0.0F) {
				continue;
			}
			float since = s - VERDICT;
			float y = rowTop(row) - 6.0F;
			if (!tower.climbs(row)) {
				String key = tower.miss == TikiTower.Miss.AURA ? "rngdropfx.tiki.wrong_aura" : "rngdropfx.tiki.wrong_eyes";
				float in = FxMath.easeOutBack(FxMath.clamp01(since / 0.25F));
				SceneReveal.fitted(graphics, font, Component.translatable(key).getString(), 160.0F, y - 2.0F, 0.75F * Math.max(0.2F, in),
						FxMath.argb(alpha, MISS), true);
			} else if (row == 0) {
				if (since < 0.6F) {
					float fade = 1.0F - FxMath.clamp01((since - 0.4F) / 0.2F);
					SceneReveal.fitted(graphics, font, Component.translatable("rngdropfx.tiki.eyes_set").getString(), 160.0F, y, 0.6F,
							FxMath.argb(alpha * fade, tower.eyes()), true);
				}
			} else if (row == TikiTower.ROWS - 1) {
				// The Dye: every mask the same eyes and the same aura.
				float in = FxMath.easeOutBack(FxMath.clamp01(since / 0.3F));
				for (int i = 0; i < 3; i++) {
					float ring = FxMath.clamp01((since - i * 0.12F) / 0.6F);
					if (ring > 0.0F && ring < 1.0F) {
						Shapes.ring(graphics, 160.0F, 100.0F, 20.0F + 120.0F * ring, 2.0F, FxMath.argb(alpha * (1.0F - ring), AQUAMARINE));
					}
				}
				SceneReveal.fitted(graphics, font, Component.translatable("rngdropfx.tiki.perfect").getString(), 160.0F, y - 4.0F,
						1.0F * Math.max(0.2F, in), FxMath.argb(alpha, AQUAMARINE), true);
				if (!towerConfetti && config.confetti) {
					towerConfetti = true;
					confetti.burst(frame.screenX(160.0F), frame.screenY(rowCenterY(row)), 80, new int[] {AQUAMARINE, 0xFFFFFF, 0x9AFFF0, ACCENT}, 1.0F);
				}
			} else if (since < 0.5F) {
				float fade = 1.0F - FxMath.clamp01((since - 0.3F) / 0.2F);
				float rise = 4.0F * since;
				SceneReveal.centered(graphics, font, Component.translatable("rngdropfx.tiki.match").getString(), TOWER_LEFT + TOWER_WIDTH + 18.0F,
						rowCenterY(row) - 4.0F - rise, 0.6F, FxMath.argb(alpha * fade, MATCH), true);
			}
		}
	}

	private void drawReveal(GuiGraphicsExtractor graphics, Font font, float t, float sinceReveal, float cover, RngConfig config, Confetti confetti,
			SceneFrame frame, int width) {
		float alpha = clock.revealVisibility(t) * cover;
		Paint.fill(graphics, 0, 0, Math.round(SceneFrame.WIDTH), Math.round(SceneFrame.HEIGHT),
				FxMath.argb(0.6F * FxMath.clamp01(sinceReveal / 0.5F) * alpha, 0x060812));
		int accent = level == TikiTower.ROWS ? AQUAMARINE : WikiTiki.rowColor(level - 1);
		if (!revealConfetti && config.confetti) {
			revealConfetti = true;
			int[] palette = {accent, 0xFFFFFF, ACCENT, tower.eyes()};
			confetti.burst(frame.screenX(160.0F), frame.screenY(62.0F), level >= 3 ? 130 : 70, palette, 1.2F);
			if (level == TikiTower.ROWS) {
				confetti.rain(width, 60, palette);
			}
		}
		float startX = TOWER_LEFT - 20.0F;
		float startY = rowCenterY(level - 1);
		float rise = FxMath.easeOutCubic(FxMath.clamp01(sinceReveal / 0.7F));
		float itemX = startX + (160.0F - startX) * rise;
		float itemY = startY + (62.0F - startY) * rise;
		SceneReveal.draw(graphics, font, event, dropNumber, fallback, t, sinceReveal, itemX, itemY, 40.0F, 160.0F, 90.0F, alpha, accent,
				"Tiki Tiki • " + level + "/" + TikiTower.ROWS, level >= 2, config.lightRays);
	}
}
