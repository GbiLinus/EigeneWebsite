package dev.rngdropfx.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import dev.rngdropfx.config.AnimationKind;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.ItemNames;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A slot machine for the big Catacombs drops (Necron's Handle, the three scrolls, Dark Claymore,
 * ...): the lever is pulled, three reels full of dungeon loot spin and stop one after another on
 * the drop, the last one only after it let the drop pass once. Three of a kind: the lights go
 * wild, coins pour out and the drop rises out of the machine.
 */
final class SlotMachineAnimation implements HudAnimation {
	/** Dungeon loot on the reels: item name and a vanilla item to show while the picture loads. */
	private record Symbol(String name, Supplier<ItemStack> fallback) {
	}

	private static final List<Symbol> POOL = List.of(
			new Symbol("Necron's Handle", () -> new ItemStack(Items.STICK)),
			new Symbol("Implosion", () -> new ItemStack(Items.PAPER)),
			new Symbol("Shadow Warp", () -> new ItemStack(Items.PAPER)),
			new Symbol("Wither Shield", () -> new ItemStack(Items.PAPER)),
			new Symbol("Dark Claymore", () -> new ItemStack(Items.STONE_SWORD)),
			new Symbol("Wither Catalyst", () -> new ItemStack(Items.NETHER_STAR)),
			new Symbol("Precursor Gear", () -> new ItemStack(Items.CLOCK)),
			new Symbol("Wither Blood", () -> new ItemStack(Items.REDSTONE)),
			new Symbol("Recombobulator 3000", () -> new ItemStack(Items.COMPARATOR)),
			new Symbol("Fifth Master Star", () -> new ItemStack(Items.NETHER_STAR)),
			new Symbol("Giant's Sword", () -> new ItemStack(Items.IRON_SWORD)),
			new Symbol("Auto Recombobulator 3000", () -> new ItemStack(Items.REPEATER)));

	private static final String[] PARTS = {"INTRO", "PULL", "SPIN", "WIN", "REVEAL", "OUTRO"};
	private static final int PULL = 1;
	private static final int SPIN = 2;
	private static final int WIN = 3;
	private static final int REVEAL = 4;

	// The machine, in panel units around x = 0.
	private static final float PANEL_WIDTH = 262.0F;
	private static final float PANEL_HEIGHT = 196.0F;
	private static final float BODY_LEFT = -112.0F;
	private static final float BODY_RIGHT = 112.0F;
	private static final float SIGN_BOTTOM = 38.0F;
	private static final float WINDOW_TOP = 52.0F;
	private static final float CELL = 28.0F;
	private static final float WINDOW_BOTTOM = WINDOW_TOP + CELL * 2.8F;
	private static final float PAY_LINE = (WINDOW_TOP + WINDOW_BOTTOM) / 2.0F;
	private static final float REEL_WIDTH = 56.0F;
	private static final float REEL_GAP = 6.0F;
	private static final float LEVER_X = 124.0F;
	private static final float LEVER_Y = 92.0F;
	private static final int GOLD = 0xE8B04A;
	private static final int CRIMSON = 0xC72C48;

	private final DropEvent event;
	private final int dropNumber;
	private final float speed;
	private final boolean preview;
	private final boolean fullscreen;
	private final SceneClock clock;
	private final List<Symbol> symbols = new ArrayList<>();
	private final List<ItemStack> fallbacks = new ArrayList<>();
	private final SlotReels reels;
	private long startNanos = -1L;
	private SoundScheduler sounds;
	private ItemStack skull;

	private boolean pulled;
	private int reelsStopped;
	private int lastTick = -1;
	private boolean won;
	private boolean revealed;
	private boolean coinsPending;
	private boolean burstPending;

	SlotMachineAnimation(DropEvent event, int dropNumber, float durationMultiplier, boolean preview) {
		this.event = event;
		this.dropNumber = dropNumber;
		this.speed = 1.0F / Math.max(0.5F, durationMultiplier);
		this.preview = preview;
		this.fullscreen = RngConfig.get().isFullscreen(AnimationKind.SLOTS);
		// About 9 seconds in all: the machine is quick to start and the reels stop soon after each other.
		this.clock = new SceneClock(PARTS, new float[] {0.35F, 0.4F, SlotReels.spinLength(), 1.0F, 3.8F, 0.5F}, REVEAL, 2.0F);

		// The drop is one of the symbols; the others are the rest of the dungeon loot.
		String key = ItemNames.key(event.itemName());
		int target = -1;
		for (Symbol symbol : POOL) {
			if (ItemNames.key(symbol.name()).equals(key)) {
				target = symbols.size();
			}
			symbols.add(symbol);
		}
		if (target < 0) {
			target = symbols.size();
			symbols.add(new Symbol(event.itemName(), () -> event.category().icon().copy()));
		}
		this.reels = new SlotReels(symbols.size(), target, System.nanoTime() ^ event.itemName().hashCode());
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.SLOTS;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (System.nanoTime() - startNanos) / 1.0E9F * speed;
	}

	private float spinTime(float t) {
		return clock.since(SPIN, t);
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = System.nanoTime();
		for (Symbol symbol : symbols) {
			fallbacks.add(symbol.fallback().get());
		}
		skull = new ItemStack(Items.WITHER_SKELETON_SKULL);
		if (RngConfig.get().sounds) {
			SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2F, 0.5F);
		}
	}

	@Override
	public void tick(Minecraft minecraft) {
		float t = time();
		boolean sound = RngConfig.get().sounds;
		if (!pulled && clock.since(PULL, t) >= 0.0F) {
			pulled = true;
			if (sound) {
				SoundScheduler.playNow(minecraft, SoundEvents.LEVER_CLICK, 0.6F, 0.8F);
				SoundScheduler.playNow(minecraft, SoundEvents.PISTON_CONTRACT, 1.2F, 0.5F);
			}
		}
		float spin = spinTime(t);
		if (spin >= 0.0F && !won) {
			// A click for every symbol that passes the pay line of the slowest running reel.
			int running = -1;
			for (int reel = 0; reel < SlotReels.REELS; reel++) {
				if (!reels.stopped(reel, spin)) {
					running = reel;
				}
			}
			if (running >= 0) {
				int passed = (int) reels.position(running, spin);
				if (passed != lastTick) {
					lastTick = passed;
					if (sound && reels.speed(running, spin) < 30.0F) {
						SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_HAT.value(), 1.6F, 0.25F);
					}
				}
			}
			while (reelsStopped < SlotReels.REELS && reels.stopped(reelsStopped, spin)) {
				if (sound) {
					SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.7F, 0.8F);
					SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F + 0.25F * reelsStopped, 0.6F);
				}
				reelsStopped++;
			}
		}
		if (!won && clock.since(WIN, t) >= 0.0F) {
			won = true;
			coinsPending = true;
			if (sound) {
				SoundScheduler.playNow(minecraft, SoundEvents.NOTE_BLOCK_BELL.value(), 1.0F, 0.9F);
				if (sounds != null) {
					sounds.playJackpot();
				}
			}
		}
		if (won && !revealed && sound) {
			float since = clock.since(WIN, t);
			if (((int) (since * 12.0F)) % 3 == 0 && since < 1.0F) {
				SoundScheduler.playNow(minecraft, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F + 0.6F * since, 0.35F);
			}
		}
		if (!revealed && clock.since(REVEAL, t) >= 0.0F) {
			revealed = true;
			burstPending = true;
			if (sound) {
				SoundScheduler.playTotemReveal(minecraft);
			}
		}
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

	// ----- Rendering -----

	@Override
	public void render(GuiGraphicsExtractor graphics, Font font, Confetti confetti) {
		float t = time();
		if (startNanos < 0L || clock.isDone(t)) {
			return;
		}
		RngConfig config = RngConfig.get();
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		float visible = clock.cover(t);
		if (visible <= 0.01F) {
			return;
		}
		float scale = fullscreen
				? FullscreenStage.fit(width, height, PANEL_WIDTH, PANEL_HEIGHT, 10.0F)
				: Math.min(config.hudScaleValue(), Math.min((width - 8) / PANEL_WIDTH, (height - 8) / PANEL_HEIGHT));
		float top = fullscreen
				? (height - PANEL_HEIGHT * scale) / 2.0F
				: Math.max(4.0F, Math.min(height * 0.1F + config.hudYOffset, height - PANEL_HEIGHT * scale - 4.0F));
		float centerX = width / 2.0F;
		if (fullscreen) {
			FullscreenStage.draw(graphics, visible, CRIMSON, t);
		}
		float pop = clock.since(0, t) < 0.4F ? FxMath.easeOutBack(FxMath.clamp01(clock.since(0, t) / 0.4F)) : 1.0F;

		float sinceWin = clock.since(WIN, t);
		if (sinceWin >= 0.0F && sinceWin < 0.4F && config.screenFlash) {
			Paint.fill(graphics, 0, 0, width, height, FxMath.argb((1.0F - sinceWin / 0.4F) * 0.35F, GOLD));
		}
		if (coinsPending) {
			coinsPending = false;
			if (config.confetti) {
				confetti.burst(centerX, top + 174.0F * scale, 70, new int[] {0xFFD700, 0xFFAA00, 0xFFF3B0}, 0.9F);
			}
		}
		if (burstPending) {
			burstPending = false;
			if (config.confetti) {
				int[] palette = {0xFFD700, CRIMSON, 0xFFFFFF, 0xFF55FF, 0xFFAA00};
				confetti.burst(centerX, top + 74.0F * scale, 150, palette, 1.3F);
				confetti.rain(width, 70, palette);
			}
		}

		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX, top);
		graphics.pose().scale(scale * pop, scale * pop);
		drawMachine(graphics, font, t, visible);
		float sinceReveal = clock.sinceReveal(t);
		if (sinceReveal >= 0.0F) {
			float alpha = clock.revealVisibility(t) * visible;
			float dim = FxMath.clamp01(sinceReveal / 0.4F) * alpha;
			UiDraw.roundRect(graphics, Math.round(BODY_LEFT), 0, Math.round(BODY_RIGHT), Math.round(PANEL_HEIGHT), 10,
					FxMath.argb(0.72F * dim, 0x07030A));
			// The drop rises out of the middle reel.
			float rise = FxMath.easeOutCubic(FxMath.clamp01(sinceReveal / 0.6F));
			float itemY = PAY_LINE + (64.0F - PAY_LINE) * rise;
			float size = 22.0F + 26.0F * rise;
			SceneReveal.draw(graphics, font, event, dropNumber, targetFallback(), t, sinceReveal, 0.0F, itemY, size, 0.0F, 104.0F, alpha, CRIMSON,
					Component.translatable("rngdropfx.slots.subtitle").getString(), true, config.lightRays, -PANEL_WIDTH / 2.0F,
					PANEL_WIDTH / 2.0F);
		}
		graphics.pose().popMatrix();

		if (!preview && clock.partAt(t) < PARTS.length - 1) {
			SceneReveal.skipHint(graphics, font, visible);
		}
	}

	private ItemStack targetFallback() {
		return fallbacks.isEmpty() ? new ItemStack(Items.WITHER_SKELETON_SKULL) : fallbacks.get(reels.target());
	}

	private static int round(float value) {
		return Math.round(value);
	}

	private void drawMachine(GuiGraphicsExtractor graphics, Font font, float t, float visible) {
		float sinceWin = clock.since(WIN, t);
		boolean party = sinceWin >= 0.0F;
		int bodyTop = round(SIGN_BOTTOM - 6.0F);
		int bodyBottom = round(PANEL_HEIGHT);
		int left = round(BODY_LEFT);
		int right = round(BODY_RIGHT);

		// Body.
		UiDraw.shadow(graphics, left, bodyTop, right, bodyBottom, 10, visible);
		UiDraw.roundRect(graphics, left, bodyTop, right, bodyBottom, 10, FxMath.argb(0.97F * visible, 0x1C0B12));
		Paint.fillGradient(graphics, left + 2, bodyTop + 2, right - 2, bodyBottom - 2, FxMath.argb(0.5F * visible, 0x4A1422), FxMath.argb(0.0F, 0x4A1422));
		int trim = party ? FxMath.hsv(t * 0.8F, 0.55F, 1.0F) : GOLD;
		UiDraw.roundBorder(graphics, left, bodyTop, right, bodyBottom, 10, FxMath.argb(visible, trim));
		UiDraw.roundBorder(graphics, left + 3, bodyTop + 3, right - 3, bodyBottom - 3, 8, FxMath.argb(0.35F * visible, trim));

		drawLever(graphics, t, visible);
		drawSign(graphics, font, t, visible, party);
		drawReels(graphics, t, visible);
		drawInfo(graphics, font, t, visible);
		drawTray(graphics, t, visible);
	}

	private void drawSign(GuiGraphicsExtractor graphics, Font font, float t, float visible, boolean party) {
		int left = round(BODY_LEFT + 8.0F);
		int right = round(BODY_RIGHT - 8.0F);
		int bottom = round(SIGN_BOTTOM);
		UiDraw.roundRect(graphics, left, 0, right, bottom, 8, FxMath.argb(visible, 0x3A0F18));
		Paint.fillGradient(graphics, left + 2, 2, right - 2, bottom / 2, FxMath.argb(0.35F * visible, 0xFF6A7E), FxMath.argb(0.0F, 0xFF6A7E));
		UiDraw.roundBorder(graphics, left, 0, right, bottom, 8, FxMath.argb(visible, GOLD));

		// Light bulbs around the sign: they chase while the reels spin and blink wildly on a win.
		int bulbs = 30;
		float perimeter = 2.0F * ((right - left) + bottom);
		float spin = spinTime(t);
		for (int i = 0; i < bulbs; i++) {
			float along = perimeter * i / bulbs;
			float[] p = onRect(left + 3, 3, right - 3, bottom - 3, along);
			boolean lit;
			int color;
			if (party) {
				lit = ((int) (t * 10.0F) + i) % 2 == 0;
				color = FxMath.hsv(t * 0.9F + i / (float) bulbs, 0.6F, 1.0F);
			} else if (spin >= 0.0F) {
				lit = ((int) (t * 14.0F) - i) % 5 == 0;
				color = 0xFFF1B0;
			} else {
				lit = i % 2 == 0;
				color = 0xFFF1B0;
			}
			int c = lit ? color : FxMath.mix(GOLD, 0x000000, 0.6F);
			if (lit) {
				Shapes.disc(graphics, p[0], p[1], 2.6F, FxMath.argb(0.3F * visible, color));
			}
			Shapes.disc(graphics, p[0], p[1], 1.3F, FxMath.argb(visible, c));
		}

		String title = Component.translatable("rngdropfx.slots.title").getString();
		float titleScale = 1.5F;
		float titleWidth = DropAnimation.textWidth(font, title, true) * titleScale;
		float wave = party ? 1.2F : 0.0F;
		DropAnimation.drawChars(graphics, font, title, -titleWidth / 2.0F, 13.0F, titleScale, true, visible, wave, t,
				(index, charCenter) -> party ? FxMath.hsv(t * 0.7F + index * 0.07F, 0.55F, 1.0F)
						: DropAnimation.shine(0xFFD27A, charCenter, t, titleWidth / titleScale));
		// A wither skull on each side of the title.
		for (int side = -1; side <= 1 && skull != null; side += 2) {
			ItemImages.draw(graphics, "", skull, side * (titleWidth / 2.0F + 14.0F), 19.0F, 14.0F);
		}
	}

	/** A point on the border of a rectangle, {@code along} units clockwise from its top left corner. */
	private static float[] onRect(float left, float top, float right, float bottom, float along) {
		float w = right - left;
		float h = bottom - top;
		float a = along % (2.0F * (w + h));
		if (a < w) {
			return new float[] {left + a, top};
		}
		a -= w;
		if (a < h) {
			return new float[] {right, top + a};
		}
		a -= h;
		if (a < w) {
			return new float[] {right - a, bottom};
		}
		a -= w;
		return new float[] {left, bottom - a};
	}

	private float reelCenter(int reel) {
		return (reel - 1) * (REEL_WIDTH + REEL_GAP);
	}

	private void drawReels(GuiGraphicsExtractor graphics, float t, float visible) {
		float spin = Math.max(0.0F, spinTime(t));
		float sinceWin = clock.since(WIN, t);
		int windowLeft = round(reelCenter(0) - REEL_WIDTH / 2.0F - 4.0F);
		int windowRight = round(reelCenter(2) + REEL_WIDTH / 2.0F + 4.0F);
		int top = round(WINDOW_TOP);
		int bottom = round(WINDOW_BOTTOM);
		Paint.fill(graphics, windowLeft - 2, top - 2, windowRight + 2, bottom + 2, FxMath.argb(visible, GOLD));
		Paint.fill(graphics, windowLeft, top, windowRight, bottom, FxMath.argb(visible, 0x0A0508));

		for (int reel = 0; reel < SlotReels.REELS; reel++) {
			float cx = reelCenter(reel);
			int left = round(cx - REEL_WIDTH / 2.0F);
			int right = round(cx + REEL_WIDTH / 2.0F);
			// The paper of the reel, lighter in the middle like a drum.
			Paint.fillGradient(graphics, left, top, right, round(PAY_LINE), FxMath.argb(visible, 0x2A2026), FxMath.argb(visible, 0xF2E8DA));
			Paint.fillGradient(graphics, left, round(PAY_LINE), right, bottom, FxMath.argb(visible, 0xF2E8DA), FxMath.argb(visible, 0x2A2026));

			float position = reels.position(reel, spin);
			float blur = FxMath.clamp01(reels.speed(reel, spin) / 25.0F);
			boolean stopped = reels.stopped(reel, spin) && spinTime(t) >= 0.0F;
			graphics.enableScissor(left, top, right, bottom);
			int first = (int) Math.floor(position) - 2;
			for (int index = first; index <= first + 4; index++) {
				float y = PAY_LINE + (position - index) * CELL;
				int symbol = reels.symbolAt(reel, index);
				boolean winner = stopped && index == reels.travel(reel) && symbol == reels.target();
				float size = 20.0F;
				if (winner) {
					float since = spin - SlotReels.STOPS[reel];
					size += 4.0F * (float) Math.sin(Math.PI * FxMath.clamp01(since / 0.3F));
					if (sinceWin >= 0.0F) {
						size += 2.0F * FxMath.pulse(t, 6.0F);
					}
					Shapes.halo(graphics, cx, y, 15.0F, FxMath.argb(0.35F * visible, sinceWin >= 0.0F ? FxMath.hsv(t, 0.5F, 1.0F) : 0xFFD700));
				}
				if (blur > 0.2F) {
					// Motion blur: faded copies above and below.
					for (int k = 1; k <= 2; k++) {
						float offset = k * 5.0F * blur;
						ItemImages.draw(graphics, symbols.get(symbol).name(), fallbacks.get(symbol), cx, y - offset, size * 0.9F);
					}
				}
				ItemImages.draw(graphics, symbols.get(symbol).name(), fallbacks.get(symbol), cx, y, size);
			}
			if (blur > 0.2F) {
				Paint.fill(graphics, left, top, right, bottom, FxMath.argb(0.35F * blur * visible, 0xF2E8DA));
			}
			graphics.disableScissor();
			// Shading at the top and bottom of the drum.
			Paint.fillGradient(graphics, left, top, right, top + 14, FxMath.argb(0.75F * visible, 0x000000), FxMath.argb(0.0F, 0x000000));
			Paint.fillGradient(graphics, left, bottom - 14, right, bottom, FxMath.argb(0.0F, 0x000000), FxMath.argb(0.75F * visible, 0x000000));
			if (reel < SlotReels.REELS - 1) {
				Paint.fill(graphics, right + 1, top, round(right + REEL_GAP - 1.0F), bottom, FxMath.argb(visible, 0x2A0E16));
			}
		}

		// The pay line with an arrow on each side.
		int lineColor = sinceWin >= 0.0F ? FxMath.hsv(t * 1.2F, 0.7F, 1.0F) : 0xFF3B4E;
		int y = round(PAY_LINE);
		Paint.fill(graphics, windowLeft, y, windowRight, y + 1, FxMath.argb(0.8F * visible, lineColor));
		Sprites.triangle(graphics, windowLeft - 9.0F, PAY_LINE - 5.0F, windowLeft - 9.0F, PAY_LINE + 6.0F, windowLeft - 2.0F, PAY_LINE + 0.5F,
				FxMath.argb(visible, lineColor));
		Sprites.triangle(graphics, windowRight + 9.0F, PAY_LINE - 5.0F, windowRight + 9.0F, PAY_LINE + 6.0F, windowRight + 2.0F, PAY_LINE + 0.5F,
				FxMath.argb(visible, lineColor));
	}

	private void drawLever(GuiGraphicsExtractor graphics, float t, float visible) {
		// Pulled down during PULL, then springs back.
		float pull = clock.since(PULL, t);
		float down;
		if (pull < 0.0F) {
			down = 0.0F;
		} else if (pull < 0.35F) {
			down = FxMath.easeOutCubic(pull / 0.35F);
		} else {
			float back = FxMath.clamp01((pull - 0.35F) / 0.5F);
			down = 1.0F - FxMath.easeOutBack(back);
		}
		float angle = (float) (-Math.PI / 2.0 + Math.PI * 0.85 * down);
		float length = 46.0F;
		float knobX = LEVER_X + (float) Math.cos(angle) * length * 0.35F;
		float knobY = LEVER_Y + (float) Math.sin(angle) * length;
		// Housing on the side of the machine.
		UiDraw.roundRect(graphics, round(BODY_RIGHT - 2.0F), round(LEVER_Y - 10.0F), round(LEVER_X + 6.0F), round(LEVER_Y + 10.0F), 4,
				FxMath.argb(visible, 0x3A0F18));
		UiDraw.roundBorder(graphics, round(BODY_RIGHT - 2.0F), round(LEVER_Y - 10.0F), round(LEVER_X + 6.0F), round(LEVER_Y + 10.0F), 4,
				FxMath.argb(visible, GOLD));
		Sprites.bar(graphics, LEVER_X, LEVER_Y, knobX, knobY, 3.0F, FxMath.argb(visible, 0xC8C8D0));
		Sprites.bar(graphics, LEVER_X - 0.6F, LEVER_Y, knobX - 0.6F, knobY, 1.0F, FxMath.argb(visible, 0xFFFFFF));
		Shapes.disc(graphics, knobX, knobY, 6.5F, FxMath.argb(visible, 0x8A0F20));
		Shapes.disc(graphics, knobX, knobY, 5.5F, FxMath.argb(visible, 0xE0283C));
		Shapes.disc(graphics, knobX - 1.8F, knobY - 1.8F, 1.8F, FxMath.argb(0.9F * visible, 0xFFB0B8));
	}

	private void drawInfo(GuiGraphicsExtractor graphics, Font font, float t, float visible) {
		float y = WINDOW_BOTTOM + 10.0F;
		int left = round(-86.0F);
		int right = round(86.0F);
		UiDraw.roundRect(graphics, left, round(y - 4.0F), right, round(y + 12.0F), 4, FxMath.argb(visible, 0x0A0508));
		String text;
		int color;
		if (clock.since(WIN, t) >= 0.0F) {
			text = Component.translatable("rngdropfx.slots.three").getString();
			color = FxMath.hsv(t * 0.9F, 0.6F, 1.0F);
		} else if (spinTime(t) >= 0.0F) {
			text = Component.translatable("rngdropfx.slots.luck").getString();
			color = FxMath.mix(0xFFD27A, 0xFFFFFF, FxMath.pulse(t, 5.0F) * 0.5F);
		} else {
			text = event.headline().isEmpty() ? "RARE REWARD!" : event.headline().toUpperCase(Locale.ROOT);
			color = event.tier().color();
		}
		SceneReveal.centered(graphics, font, text, 0.0F, y, 0.9F, FxMath.argb(visible, color), true);
	}

	private void drawTray(GuiGraphicsExtractor graphics, float t, float visible) {
		float y = PANEL_HEIGHT - 20.0F;
		UiDraw.roundRect(graphics, -56, round(y), 56, round(y + 12.0F), 4, FxMath.argb(visible, 0x090306));
		UiDraw.roundBorder(graphics, -56, round(y), 56, round(y + 12.0F), 4, FxMath.argb(0.8F * visible, GOLD));
		// Coins pour out on a win and pile up.
		float since = clock.since(WIN, t);
		if (since < 0.0F) {
			return;
		}
		int coins = Math.min(26, (int) (since * 22.0F));
		for (int i = 0; i < coins; i++) {
			float age = since - i / 22.0F;
			float fall = FxMath.clamp01(age / 0.35F);
			float x = (Shapes.hash(i * 3 + 7) - 0.5F) * 96.0F;
			float pileY = y + 8.0F - (i % 5) * 1.2F;
			float cy = (y - 30.0F) + (pileY - (y - 30.0F)) * fall * fall;
			int color = i % 3 == 0 ? 0xFFF3B0 : 0xFFC93C;
			Shapes.disc(graphics, x, cy, 2.6F, FxMath.argb(visible, 0xB07A10));
			Shapes.disc(graphics, x - 0.3F, cy - 0.3F, 2.0F, FxMath.argb(visible, color));
		}
	}
}
