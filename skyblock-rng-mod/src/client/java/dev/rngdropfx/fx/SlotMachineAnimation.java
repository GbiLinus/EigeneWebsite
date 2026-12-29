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
import dev.rngdropfx.items.Stacks;
import dev.rngdropfx.ui.Atlas;
import dev.rngdropfx.ui.Paint;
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
			new Symbol("Necron's Handle", () -> Stacks.of(Items.STICK)),
			new Symbol("Implosion", () -> Stacks.of(Items.PAPER)),
			new Symbol("Shadow Warp", () -> Stacks.of(Items.PAPER)),
			new Symbol("Wither Shield", () -> Stacks.of(Items.PAPER)),
			new Symbol("Dark Claymore", () -> Stacks.of(Items.STONE_SWORD)),
			new Symbol("Wither Catalyst", () -> Stacks.of(Items.NETHER_STAR)),
			new Symbol("Precursor Gear", () -> Stacks.of(Items.CLOCK)),
			new Symbol("Wither Blood", () -> Stacks.of(Items.REDSTONE)),
			new Symbol("Recombobulator 3000", () -> Stacks.of(Items.COMPARATOR)),
			new Symbol("Fifth Master Star", () -> Stacks.of(Items.NETHER_STAR)),
			new Symbol("Giant's Sword", () -> Stacks.of(Items.IRON_SWORD)),
			new Symbol("Auto Recombobulator 3000", () -> Stacks.of(Items.REPEATER)));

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
	private static final float SIGN_BULBS_X = 98.0F;
	private static final float SIGN_BULBS_TOP = 7.0F;
	private static final float SIGN_BULBS_BOTTOM = 33.0F;
	private static final float WINDOW_TOP = 52.0F;
	private static final float CELL = 28.0F;
	private static final float WINDOW_BOTTOM = WINDOW_TOP + CELL * 2.8F;
	private static final float PAY_LINE = (WINDOW_TOP + WINDOW_BOTTOM) / 2.0F;
	private static final float REEL_WIDTH = 56.0F;
	private static final float REEL_GAP = 6.0F;
	private static final float LEVER_X = 119.0F;
	private static final float LEVER_Y = 92.0F;
	/** The baked cabinet in panel units; its window, text plate and tray are where the reels, the text and the coins are. */
	private static final float CABINET_HALF = 116.0F;
	private static final float CABINET_TOP = -2.0F;
	private static final float CABINET_BOTTOM = 198.0F;
	/** The baked lever: half its picture's width and height; it turns around the middle. */
	private static final float LEVER_HALF = 30.0F;

	/** What rolls down at the reveal: over the window's frame and the text plate, between the golden pillars, above the tray. */
	private static final float SHUTTER_X = 97.5F;
	private static final float SHUTTER_TOP = 45.0F;
	private static final float SHUTTER_BOTTOM = 169.0F;
	private static final float SHUTTER_SLAT = 9.0F;

	private static final Atlas.Sprite CABINET = Atlas.sprite("slots");
	private static final Atlas.Flipbook LEVER = Atlas.book("lever");
	private static final Atlas.Flipbook COIN = Atlas.book("coin");
	private static final Atlas.Sprite BULB = Atlas.sprite("bulb");
	private static final int GOLD = 0xE8B04A;
	private static final int CRIMSON = 0xC72C48;

	private final DropEvent event;
	private final int dropNumber;
	private final float speed;
	private final boolean preview;
	private boolean fullscreen;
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
		this.reels = new SlotReels(symbols.size(), target, SceneTime.nanos() ^ event.itemName().hashCode());
	}

	@Override
	public void setFullscreen(boolean on) {
		fullscreen = on;
	}

	@Override
	public AnimationKind kind() {
		return AnimationKind.SLOTS;
	}

	private float time() {
		return startNanos < 0L ? 0.0F : (SceneTime.nanos() - startNanos) / 1.0E9F * speed;
	}

	private float spinTime(float t) {
		return clock.since(SPIN, t);
	}

	@Override
	public void begin(Minecraft minecraft, SoundScheduler sounds) {
		this.sounds = sounds;
		this.startNanos = SceneTime.nanos();
		for (Symbol symbol : symbols) {
			fallbacks.add(symbol.fallback().get());
		}
		skull = Stacks.of(Items.WITHER_SKELETON_SKULL);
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
			drawShutter(graphics, sinceReveal, alpha);
			// The drop rises out of the middle reel.
			float rise = FxMath.easeOutCubic(FxMath.clamp01(sinceReveal / 0.6F));
			float itemY = PAY_LINE + (73.0F - PAY_LINE) * rise;
			float size = 22.0F + 26.0F * rise;
			SceneReveal.draw(graphics, font, event, dropNumber, targetFallback(), t, sinceReveal, 0.0F, itemY, size, 0.0F, 104.0F, alpha, CRIMSON,
					Component.translatable("rngdropfx.slots.subtitle").getString(), true, config.lightRays, -SHUTTER_X, SHUTTER_X);
		}
		graphics.pose().popMatrix();

		if (!preview && clock.partAt(t) < PARTS.length - 1) {
			SceneReveal.skipHint(graphics, font, visible);
		}
	}

	/** The shutter that rolls down over the reels and the text plate: the drop and its name stand before it. */
	private static void drawShutter(GuiGraphicsExtractor graphics, float since, float alpha) {
		float bottom = SHUTTER_TOP + (SHUTTER_BOTTOM - SHUTTER_TOP) * FxMath.easeOutCubic(FxMath.clamp01(since / 0.35F));
		int above = FxMath.argb(alpha, 0x2C0A18);
		int below = FxMath.argb(alpha, 0x0B0408);
		Paint.quad(graphics, -SHUTTER_X, SHUTTER_TOP, SHUTTER_X, SHUTTER_TOP, SHUTTER_X, bottom, -SHUTTER_X, bottom, above, above, below, below);
		for (float y = bottom - SHUTTER_SLAT; y > SHUTTER_TOP; y -= SHUTTER_SLAT) {
			Paint.rect(graphics, -SHUTTER_X, y, SHUTTER_X, y + 0.5F, FxMath.argb(0.45F * alpha, 0x000000));
			Paint.rect(graphics, -SHUTTER_X, y + 0.5F, SHUTTER_X, y + 1.0F, FxMath.argb(0.05F * alpha, 0xFFFFFF));
		}
		Paint.rect(graphics, -SHUTTER_X, bottom - 1.5F, SHUTTER_X, bottom, FxMath.argb(alpha, GOLD));
		Paint.rect(graphics, -SHUTTER_X, bottom, SHUTTER_X, bottom + 0.8F, FxMath.argb(0.8F * alpha, 0x6B3F12));
	}

	private ItemStack targetFallback() {
		return fallbacks.isEmpty() ? Stacks.of(Items.WITHER_SKELETON_SKULL) : fallbacks.get(reels.target());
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

		// The reels turn behind the window of the cabinet, the lever sits at its side.
		UiDraw.shadow(graphics, left, bodyTop, right, bodyBottom, 10, visible);
		if (party) {
			Shapes.light(graphics, 0.0F, PAY_LINE, 190.0F, FxMath.argb(0.45F * visible, FxMath.hsv(t * 0.8F, 0.55F, 1.0F)));
		}
		drawLever(graphics, t, visible);
		drawReels(graphics, t, visible);
		Paint.sprite(graphics, CABINET, -CABINET_HALF, CABINET_TOP, CABINET_HALF, CABINET_BOTTOM, FxMath.argb(visible, 0xFFFFFF));
		drawPayLine(graphics, t, visible);
		drawSign(graphics, font, t, visible, party);
		drawInfo(graphics, font, t, visible);
		drawTray(graphics, t, visible);
	}

	private void drawSign(GuiGraphicsExtractor graphics, Font font, float t, float visible, boolean party) {
		// Light bulbs around the sign: they chase while the reels spin and blink wildly on a win.
		int bulbs = 30;
		float perimeter = 2.0F * (SIGN_BULBS_X * 2.0F + SIGN_BULBS_BOTTOM - SIGN_BULBS_TOP);
		float spin = spinTime(t);
		for (int i = 0; i < bulbs; i++) {
			float along = perimeter * i / bulbs;
			float[] p = onRect(-SIGN_BULBS_X, SIGN_BULBS_TOP, SIGN_BULBS_X, SIGN_BULBS_BOTTOM, along);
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
			Paint.sprite(graphics, BULB, p[0] - 2.7F, p[1] - 2.7F, p[0] + 2.7F, p[1] + 2.7F, FxMath.argb(visible, lit ? 0xFFFFFF : 0x7A6458));
			if (lit) {
				Shapes.light(graphics, p[0], p[1], 7.5F, FxMath.argb(0.85F * visible, color));
			}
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
		// A little higher than the window: the cabinet covers the rest.
		Paint.fill(graphics, windowLeft, top - 2, windowRight, bottom + 2, FxMath.argb(visible, 0x0A0508));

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

	}

	/** The pay line across the reels, with an arrow on each side. */
	private void drawPayLine(GuiGraphicsExtractor graphics, float t, float visible) {
		float sinceWin = clock.since(WIN, t);
		float left = reelCenter(0) - REEL_WIDTH / 2.0F - 3.0F;
		float right = reelCenter(2) + REEL_WIDTH / 2.0F + 3.0F;
		int color = FxMath.argb(visible, sinceWin >= 0.0F ? FxMath.hsv(t * 1.2F, 0.7F, 1.0F) : 0xFF3B4E);
		Paint.rect(graphics, left, PAY_LINE, right, PAY_LINE + 0.8F, color);
		Paint.triangle(graphics, left - 4.0F, PAY_LINE - 5.0F, left - 4.0F, PAY_LINE + 6.0F, left + 4.0F, PAY_LINE + 0.4F, color);
		Paint.triangle(graphics, right + 4.0F, PAY_LINE - 5.0F, right + 4.0F, PAY_LINE + 6.0F, right - 4.0F, PAY_LINE + 0.4F, color);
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
		Paint.sprite(graphics, LEVER.at(FxMath.clamp01(down)), LEVER_X - LEVER_HALF, LEVER_Y - LEVER_HALF * 2.0F, LEVER_X + LEVER_HALF,
				LEVER_Y + LEVER_HALF * 2.0F, FxMath.argb(visible, 0xFFFFFF));
	}

	private void drawInfo(GuiGraphicsExtractor graphics, Font font, float t, float visible) {
		float y = WINDOW_BOTTOM + 12.2F;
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
			// It turns over as it falls and lies still on the pile.
			Atlas.Sprite coin = COIN.loop(Shapes.hash(i + 70) * 0.25F + (1.0F - fall) * 1.6F);
			Paint.sprite(graphics, coin, x - 3.4F, cy - 3.4F, x + 3.4F, cy + 3.4F, FxMath.argb(visible, 0xFFFFFF));
		}
	}
}
