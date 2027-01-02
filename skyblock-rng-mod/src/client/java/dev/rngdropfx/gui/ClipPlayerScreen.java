package dev.rngdropfx.gui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.clips.ClipRecorder;
import dev.rngdropfx.clips.Ffmpeg;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.PriceTag;
import dev.rngdropfx.stats.Trophies;
import dev.rngdropfx.ui.Paint;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/**
 * Plays the clip of a trophy: the picture as large as the window allows, the drop's name, tier, date and
 * price above it, and below it a seek bar, play and pause, the microphone volume and buttons to open the
 * folder, save an MP4 copy (with ffmpeg) or delete the clip.
 */
public final class ClipPlayerScreen extends Screen {
	private static float volume = 1.0F;

	private final Screen parent;
	private final Trophies.Trophy trophy;
	private ClipPlayback playback;
	private String error;
	private long openNanos;
	private long lastFrameNanos;
	private float dt;

	// Layout of the last frame.
	private int videoX;
	private int videoY;
	private int videoWidth;
	private int videoHeight;
	private int seekY;
	private int controlsY;
	private int playX;
	private int volumeX;
	private final int[] buttonX = new int[4];
	private final int[] buttonWidth = new int[4];
	private final float[] buttonHover = new float[4];
	private float playHover;
	private boolean draggingSeek;
	private boolean draggingVolume;
	private boolean wasPlaying;
	private long deleteArmedNanos;
	private volatile String exportMessage;
	private volatile boolean exporting;

	public ClipPlayerScreen(Screen parent, Trophies.Trophy trophy) {
		super(Component.translatable("rngdropfx.player.title"));
		this.parent = parent;
		this.trophy = trophy;
	}

	@Override
	protected void init() {
		if (openNanos == 0L) {
			openNanos = System.nanoTime();
		}
		if (playback == null && error == null) {
			Path file = ClipRecorder.folder().resolve(trophy.clip);
			try {
				playback = ClipPlayback.open(file);
				playback.setVolume(volume);
				playback.play();
			} catch (IOException | RuntimeException | LinkageError e) {
				RngDropFxClient.LOGGER.warn("Clip player: {} cannot be opened", file, e);
				error = Component.translatable(Files.exists(file) ? "rngdropfx.player.broken" : "rngdropfx.player.missing").getString();
			}
		}
	}

	@Override
	public void removed() {
		if (playback != null) {
			playback.close();
			playback = null;
		}
		super.removed();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}

	private void layout() {
		int top = 34;
		int bottom = 46;
		int maxWidth = width - 24;
		int maxHeight = height - top - bottom;
		float aspect = playback != null ? playback.width() / (float) playback.height() : 16.0F / 9.0F;
		videoWidth = Math.min(maxWidth, Math.round(maxHeight * aspect));
		videoHeight = Math.round(videoWidth / aspect);
		videoX = (width - videoWidth) / 2;
		videoY = top + (maxHeight - videoHeight) / 2;
		seekY = videoY + videoHeight + 8;
		controlsY = seekY + 10;
	}

	// ----- Drawing -----

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		if (minecraft.level == null) {
			extractPanorama(graphics, partialTick);
		}
		if (RngConfig.get().menuBlur) {
			extractBlurredBackground(graphics);
		}
		Paint.fill(graphics, 0, 0, width, height, Theme.argb(0.82F, Theme.BG_DEEP));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		long now = System.nanoTime();
		dt = lastFrameNanos == 0L ? 0.0F : Math.min((now - lastFrameNanos) / 1.0E9F, 0.1F);
		lastFrameNanos = now;
		Theme.Palette palette = Theme.palette();
		layout();
		if (playback != null) {
			if (draggingSeek) {
				playback.seek(seekValue(mouseX));
			}
			playback.update();
		}
		drawTitle(graphics, font);

		// The picture, with a black frame around it.
		UiDraw.roundRect(graphics, videoX - 2, videoY - 2, videoX + videoWidth + 2, videoY + videoHeight + 2, 4, 0xFF000000);
		if (playback != null && playback.texture() != null) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, playback.texture(), videoX, videoY, 0.0F, 0.0F, videoWidth, videoHeight, playback.width(),
					playback.height(), playback.width(), playback.height());
		} else {
			String text = error != null ? error : Component.translatable("rngdropfx.player.loading").getString();
			UiDraw.text(graphics, font, text, (width - font.width(text)) / 2, videoY + videoHeight / 2 - 4,
					Theme.argb(1.0F, error != null ? Theme.DANGER : Theme.TEXT_MUTED));
		}
		if (playback != null && !playback.playing() && playback.texture() != null) {
			// A big play button over the paused picture.
			float cx = videoX + videoWidth / 2.0F;
			float cy = videoY + videoHeight / 2.0F;
			UiDraw.circle(graphics, cx, cy, 16.0F, 0x90000000);
			TrophyShelf.playTriangle(graphics, Math.round(cx - 4), Math.round(cy - 8), 17, 0xF0FFFFFF);
		}

		drawSeekBar(graphics, palette, mouseX, mouseY);
		drawControls(graphics, palette, mouseX, mouseY);
	}

	private void drawTitle(GuiGraphicsExtractor graphics, Font font) {
		DropTier tier = DropTier.parse(trophy.tier, DropTier.RARE);
		int rarity = trophy.color != 0 ? trophy.color & 0xFFFFFF : tier.color();
		String name = trophy.manual ? Component.translatable("rngdropfx.trophies.manual").getString() : trophy.item;
		graphics.pose().pushMatrix();
		graphics.pose().translate(width / 2.0F, 7.0F);
		graphics.pose().scale(1.5F, 1.5F);
		String shown = UiDraw.ellipsize(font, name == null ? "" : name, (int) ((width - 40) / 1.5F));
		UiDraw.text(graphics, font, shown, -font.width(shown) / 2, 0, Theme.argb(1.0F, rarity));
		graphics.pose().popMatrix();
		StringBuilder line = new StringBuilder();
		if (!trophy.manual) {
			line.append(Component.translatable(tier.translationKey()).getString()).append("  ·  ");
		}
		line.append(TrophyShelf.date(trophy.time));
		if (trophy.coins > 0L) {
			line.append("  ·  ≈ ").append(PriceTag.coins(trophy.coins));
		}
		if (trophy.clipMic) {
			line.append("  ·  ").append(Component.translatable("rngdropfx.player.with_mic").getString());
		}
		String sub = UiDraw.ellipsize(font, line.toString(), width - 20);
		UiDraw.text(graphics, font, sub, (width - font.width(sub)) / 2, 22, Theme.argb(1.0F, Theme.TEXT_MUTED));
	}

	private float seekValue(double mouseX) {
		if (playback == null) {
			return 0.0F;
		}
		return (float) Theme.clamp01((float) ((mouseX - videoX) / Math.max(1, videoWidth))) * playback.duration();
	}

	private boolean inSeek(double mouseX, double mouseY) {
		return mouseX >= videoX - 2 && mouseX <= videoX + videoWidth + 2 && mouseY >= seekY - 4 && mouseY <= seekY + 7;
	}

	private void drawSeekBar(GuiGraphicsExtractor graphics, Theme.Palette palette, int mouseX, int mouseY) {
		float progress = playback == null ? 0.0F : playback.position() / Math.max(0.01F, playback.duration());
		boolean hover = inSeek(mouseX, mouseY) || draggingSeek;
		int barHeight = hover ? 4 : 3;
		int top = seekY + (4 - barHeight) / 2;
		UiDraw.roundRect(graphics, videoX, top, videoX + videoWidth, top + barHeight, 2, Theme.argb(1.0F, Theme.LINE_STRONG));
		int filled = videoX + Math.round(videoWidth * progress);
		if (filled > videoX + 1) {
			UiDraw.roundRect(graphics, videoX, top, filled, top + barHeight, 2, Theme.argb(1.0F, palette.accent()));
		}
		UiDraw.circle(graphics, filled, top + barHeight / 2.0F, hover ? 4.5F : 3.0F, Theme.argb(1.0F, 0xFFFFFF));
		if (hover && playback != null && !draggingSeek) {
			String at = ClipRecorder.duration(seekValue(mouseX));
			int labelX = Math.max(videoX, Math.min(videoX + videoWidth - font.width(at), mouseX - font.width(at) / 2));
			UiDraw.text(graphics, font, at, labelX, seekY - 12, Theme.argb(1.0F, Theme.TEXT));
		}
	}

	private String buttonLabel(int index) {
		return switch (index) {
			case 0 -> Component.translatable("rngdropfx.player.folder").getString();
			case 1 -> exporting ? Component.translatable("rngdropfx.player.mp4_busy").getString()
					: Component.translatable("rngdropfx.player.mp4").getString();
			case 2 -> armed() ? Component.translatable("rngdropfx.player.delete_confirm").getString()
					: Component.translatable("rngdropfx.player.delete").getString();
			default -> Component.translatable("rngdropfx.player.back").getString();
		};
	}

	private boolean armed() {
		return deleteArmedNanos != 0L && System.nanoTime() - deleteArmedNanos < 3_000_000_000L;
	}

	private boolean ffmpegAvailable() {
		return Ffmpeg.find(RngConfig.get().ffmpegPath) != null;
	}

	private void drawControls(GuiGraphicsExtractor graphics, Theme.Palette palette, int mouseX, int mouseY) {
		int rowY = controlsY;
		// Play / pause.
		playX = videoX;
		boolean overPlay = mouseX >= playX && mouseX < playX + 18 && mouseY >= rowY && mouseY < rowY + 18;
		playHover = UiDraw.approach(playHover, overPlay ? 1.0F : 0.0F, dt, 16.0F);
		UiDraw.circle(graphics, playX + 9.0F, rowY + 9.0F, 9.0F, Theme.argb(1.0F, Theme.mix(palette.strong(), palette.accent(), playHover)));
		if (playback != null && playback.playing()) {
			Paint.fill(graphics, playX + 6, rowY + 5, playX + 8, rowY + 13, 0xFFFFFFFF);
			Paint.fill(graphics, playX + 10, rowY + 5, playX + 12, rowY + 13, 0xFFFFFFFF);
		} else {
			TrophyShelf.playTriangle(graphics, playX + 7, rowY + 4, 10, 0xFFFFFFFF);
		}
		String time = playback == null ? "0:00 / 0:00"
				: ClipRecorder.duration(playback.position()) + " / " + ClipRecorder.duration(playback.duration());
		UiDraw.text(graphics, font, time, playX + 24, rowY + 5, Theme.argb(1.0F, Theme.TEXT_SUB));

		// Microphone volume.
		volumeX = playX + 24 + font.width("00:00 / 00:00") + 14;
		if (playback != null && playback.hasSound()) {
			TrophyShelf.micIcon(graphics, volumeX, rowY + 5, Theme.argb(1.0F, Theme.TEXT_MUTED));
			int barX = volumeX + 9;
			UiDraw.roundRect(graphics, barX, rowY + 8, barX + 50, rowY + 10, 1, Theme.argb(1.0F, Theme.LINE_STRONG));
			int knob = barX + Math.round(50 * volume / 2.0F);
			UiDraw.roundRect(graphics, barX, rowY + 8, knob, rowY + 10, 1, Theme.argb(1.0F, palette.accent()));
			UiDraw.circle(graphics, knob, rowY + 9.0F, 3.0F, 0xFFFFFFFF);
			UiDraw.text(graphics, font, Math.round(volume * 100) + "%", barX + 56, rowY + 5, Theme.argb(1.0F, Theme.TEXT_FAINT));
		}

		// Buttons on the right: folder, MP4, delete, back.
		int right = videoX + videoWidth;
		for (int i = 3; i >= 0; i--) {
			if (i == 1 && !ffmpegAvailable()) {
				buttonWidth[i] = 0;
				continue;
			}
			buttonWidth[i] = Rows.buttonWidth(font, buttonLabel(i));
			right -= buttonWidth[i];
			buttonX[i] = right;
			right -= 4;
		}
		for (int i = 0; i < 4; i++) {
			if (buttonWidth[i] == 0) {
				continue;
			}
			boolean over = inButton(i, mouseX, mouseY);
			buttonHover[i] = UiDraw.approach(buttonHover[i], over ? 1.0F : 0.0F, dt, 16.0F);
			Rows.drawButton(graphics, font, palette, buttonX[i], rowY + 1, buttonWidth[i], 16, buttonLabel(i), i == 3 || (i == 2 && armed()),
					buttonHover[i]);
		}
		String message = exportMessage;
		if (message != null) {
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, message, videoWidth), videoX, rowY + 22, Theme.argb(1.0F, Theme.TEXT_MUTED));
		}
	}

	private boolean inButton(int index, double mouseX, double mouseY) {
		return buttonWidth[index] > 0 && mouseX >= buttonX[index] && mouseX < buttonX[index] + buttonWidth[index] && mouseY >= controlsY + 1
				&& mouseY < controlsY + 17;
	}

	private boolean inVolume(double mouseX, double mouseY) {
		return playback != null && playback.hasSound() && mouseX >= volumeX + 7 && mouseX <= volumeX + 61 && mouseY >= controlsY + 3
				&& mouseY <= controlsY + 15;
	}

	private void setVolumeAt(double mouseX) {
		volume = Theme.clamp01((float) ((mouseX - volumeX - 9) / 50.0)) * 2.0F;
		if (playback != null) {
			playback.setVolume(volume);
		}
	}

	// ----- Input -----

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(event, doubleClick);
		}
		if (playback != null && inSeek(mouseX, mouseY)) {
			draggingSeek = true;
			wasPlaying = playback.playing();
			playback.seek(seekValue(mouseX));
			return true;
		}
		if (inVolume(mouseX, mouseY)) {
			draggingVolume = true;
			setVolumeAt(mouseX);
			return true;
		}
		boolean onVideo = mouseX >= videoX && mouseX < videoX + videoWidth && mouseY >= videoY && mouseY < videoY + videoHeight;
		boolean onPlay = mouseX >= playX && mouseX < playX + 18 && mouseY >= controlsY && mouseY < controlsY + 18;
		if (playback != null && (onVideo || onPlay)) {
			playback.toggle();
			click();
			return true;
		}
		for (int i = 0; i < 4; i++) {
			if (inButton(i, mouseX, mouseY)) {
				click();
				press(i);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (draggingVolume) {
			setVolumeAt(event.x());
			return true;
		}
		return draggingSeek || super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (draggingSeek && playback != null) {
			playback.seek(seekValue(event.x()));
		}
		draggingSeek = false;
		draggingVolume = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (playback != null) {
			switch (event.key()) {
				case GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_K -> {
					playback.toggle();
					return true;
				}
				case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_J -> {
					playback.seek(playback.position() - 5.0F);
					return true;
				}
				case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_L -> {
					playback.seek(playback.position() + 5.0F);
					return true;
				}
				default -> {
				}
			}
		}
		return super.keyPressed(event);
	}

	private void press(int index) {
		switch (index) {
			case 0 -> openFolder();
			case 1 -> exportMp4();
			case 2 -> delete();
			default -> onClose();
		}
	}

	private void openFolder() {
		try {
			Files.createDirectories(ClipRecorder.folder());
			Util.getPlatform().openPath(ClipRecorder.folder());
		} catch (IOException | RuntimeException e) {
			exportMessage = ClipRecorder.folder().toString();
		}
	}

	private void exportMp4() {
		Path ffmpeg = Ffmpeg.find(RngConfig.get().ffmpegPath);
		if (ffmpeg == null || exporting) {
			return;
		}
		Path clip = ClipRecorder.folder().resolve(trophy.clip);
		Path target = ClipRecorder.exportFolder().resolve(trophy.clip.replaceFirst("\\.avi$", "") + ".mp4");
		int fps = RngConfig.get().clipFpsValue();
		exporting = true;
		exportMessage = Component.translatable("rngdropfx.player.mp4_busy").getString();
		Thread thread = new Thread(() -> {
			try {
				Ffmpeg.toMp4(ffmpeg, clip, target, fps);
				exportMessage = Component.translatable("rngdropfx.player.mp4_done", target.getFileName().toString()).getString();
			} catch (IOException | RuntimeException e) {
				RngDropFxClient.LOGGER.warn("Clip player: MP4 export failed", e);
				exportMessage = Component.translatable("rngdropfx.player.mp4_failed").getString();
			} finally {
				exporting = false;
			}
		}, "RNG Drop FX MP4 export");
		thread.setDaemon(true);
		thread.start();
	}

	private void delete() {
		if (!armed()) {
			deleteArmedNanos = System.nanoTime();
			return;
		}
		String file = trophy.clip;
		if (playback != null) {
			playback.close();
			playback = null;
		}
		ClipRecorder.delete(file);
		ClipThumbnails.forget(file);
		Trophies.detachClip(file);
		onClose();
	}
}
