package dev.rngdropfx.ui;

import java.io.IOException;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.rngdropfx.RngDropFxClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.system.MemoryUtil;

/**
 * A painted set: the whole scenery of one shot of a film as one picture, rendered in Blender through the lens of a
 * camera whose numbers it brings along, so what the game draws stands in it where it belongs. Some come with a cut-out:
 * the part of the picture that stands in front of the actors.
 *
 * <p>A film draws on a stage of 320 x 180 units. The picture reaches an eighth further, so it can move and shake.
 */
public final class Plate {
	/** How much bigger than the stage the picture is. */
	public static final float REACH = 1.125F;
	private static final float STAGE_WIDTH = 320.0F;
	private static final float STAGE_HEIGHT = 180.0F;

	private final String name;
	final Atlas.Sprite picture;
	final Atlas.Sprite cutout;
	/** Where the cut-out is on the picture, in its pixels. */
	private final int cutX;
	private final int cutY;
	/** The camera: what it looks at, yaw and pitch in degrees, stage units per block there, where that is on the stage, distance. */
	public final float targetX;
	public final float targetY;
	public final float targetZ;
	public final float yaw;
	public final float pitch;
	public final float zoom;
	public final float centerX;
	public final float centerY;
	public final float distance;

	private Plate(String name, JsonObject json) {
		this.name = name;
		int width = json.get("width").getAsInt();
		int height = json.get("height").getAsInt();
		this.picture = whole(new Atlas.Page(name, width, height, this));
		if (json.has("cutout")) {
			JsonArray cut = json.getAsJsonArray("cutout");
			this.cutX = cut.get(0).getAsInt();
			this.cutY = cut.get(1).getAsInt();
			this.cutout = whole(new Atlas.Page(name + " cut-out", cut.get(2).getAsInt(), cut.get(3).getAsInt(), this));
		} else {
			this.cutX = 0;
			this.cutY = 0;
			this.cutout = null;
		}
		JsonArray target = json.getAsJsonArray("target");
		this.targetX = target.get(0).getAsFloat();
		this.targetY = target.get(1).getAsFloat();
		this.targetZ = target.get(2).getAsFloat();
		this.yaw = json.get("yaw").getAsFloat();
		this.pitch = json.get("pitch").getAsFloat();
		this.zoom = json.get("zoom").getAsFloat();
		JsonArray center = json.getAsJsonArray("center");
		this.centerX = center.get(0).getAsFloat();
		this.centerY = center.get(1).getAsFloat();
		this.distance = json.get("distance").getAsFloat();
	}

	static Plate read(String name, JsonObject json) {
		return new Plate(name, json);
	}

	private static Atlas.Sprite whole(Atlas.Page page) {
		return new Atlas.Sprite(page, 0.0F, 0.0F, 1.0F, 1.0F, 0.0F, 0.0F, 1.0F, 1.0F);
	}

	/** Whether it can be drawn already. */
	public boolean ready() {
		return picture.page().ready() && (cutout == null || cutout.page().ready());
	}

	/**
	 * Keeps it on the graphics card, all of it: a shot that does not draw the cut-out must not lose it. Reads it again if
	 * it was taken back.
	 */
	void keep() {
		boolean there = picture.page().keep();
		if (cutout != null) {
			there &= cutout.page().keep();
		}
		if (!there) {
			request(picture.page().halved());
		}
	}

	/** Draws the set. The pose must be on the stage. */
	public void draw(GuiGraphicsExtractor graphics, int argb) {
		float x = STAGE_WIDTH * (1.0F - REACH) / 2.0F;
		float y = STAGE_HEIGHT * (1.0F - REACH) / 2.0F;
		Paint.sprite(graphics, picture, x, y, STAGE_WIDTH - x, STAGE_HEIGHT - y, argb);
	}

	/** The set and its mirror images around it: for a camera that swings past the edge of the picture. */
	public void drawEndless(GuiGraphicsExtractor graphics, int argb) {
		float width = STAGE_WIDTH * REACH;
		float height = STAGE_HEIGHT * REACH;
		float x = (STAGE_WIDTH - width) / 2.0F;
		float y = (STAGE_HEIGHT - height) / 2.0F;
		for (int row = -1; row <= 1; row++) {
			for (int column = -1; column <= 1; column++) {
				if (row == 0 && column == 0) {
					continue;
				}
				float left = x + (column == 0 ? 0.0F : column > 0 ? 2.0F * width : 0.0F);
				float right = left + (column == 0 ? width : -width);
				float top = y + (row == 0 ? 0.0F : row > 0 ? 2.0F * height : 0.0F);
				float bottom = top + (row == 0 ? height : -height);
				Paint.sprite(graphics, picture, left, top, right, top, right, bottom, left, bottom, argb);
			}
		}
		draw(graphics, argb);
	}

	/** Adds the picture to what is below it: for a set that holds only the light of some lamps, in any colour. */
	public void light(GuiGraphicsExtractor graphics, int argb) {
		float x = STAGE_WIDTH * (1.0F - REACH) / 2.0F;
		float y = STAGE_HEIGHT * (1.0F - REACH) / 2.0F;
		Paint.light(graphics, picture, x, y, STAGE_WIDTH - x, STAGE_HEIGHT - y, argb);
	}

	/** Draws once more what stands before the actors. */
	public void drawCutout(GuiGraphicsExtractor graphics, int argb) {
		if (cutout == null) {
			return;
		}
		float unit = STAGE_WIDTH * REACH / picture.page().width();
		float x = STAGE_WIDTH * (1.0F - REACH) / 2.0F + cutX * unit;
		float y = STAGE_HEIGHT * (1.0F - REACH) / 2.0F + cutY * unit;
		Paint.sprite(graphics, cutout, x, y, x + cutout.page().width() * unit, y + cutout.page().height() * unit, argb);
	}

	/** Reads the picture and its cut-out in the background, unless they are there. */
	void request(boolean half) {
		boolean both = picture.page().claim(half);
		boolean cut = cutout != null && cutout.page().claim(half);
		if (both || cut) {
			Atlas.read(() -> decode(half, both, cut));
		}
	}

	private void decode(boolean half, boolean both, boolean cut) {
		NativeImage whole = null;
		NativeImage part = null;
		try {
			whole = Pictures.photo(bytes(name + ".jpg"));
			if (cut) {
				try (NativeImage mask = NativeImage.read(bytes(name + "_mask.png"))) {
					part = part(whole, mask);
				}
				if (half) {
					part = smaller(part);
				}
			}
			if (both && half) {
				whole = smaller(whole);
			}
		} catch (IOException | RuntimeException e) {
			RngDropFxClient.LOGGER.error("The set {} could not be read", name, e);
		} finally {
			if (both) {
				picture.page().deliver(whole);
			} else if (whole != null) {
				whole.close();
			}
			if (cut) {
				cutout.page().deliver(part);
			}
		}
	}

	private static byte[] bytes(String file) throws IOException {
		return Atlas.bytes("plates/" + file);
	}

	private static NativeImage smaller(NativeImage image) {
		try (image) {
			return Pictures.halved(image);
		}
	}

	/** The picture's colours where the mask is bright, multiplied with how bright it is. */
	private NativeImage part(NativeImage from, NativeImage mask) {
		int width = mask.getWidth();
		int height = mask.getHeight();
		NativeImage out = new NativeImage(width, height, false);
		long to = out.getPointer();
		for (int y = 0; y < height; y++) {
			long at = from.getPointer() + ((long) (cutY + y) * from.getWidth() + cutX) * 4;
			for (int x = 0; x < width; x++, at += 4, to += 4) {
				int covered = mask.getPixel(x, y) & 0xFF;
				int color = covered == 0 ? 0 : MemoryUtil.memGetInt(at);
				int b = (color >> 16 & 0xFF) * covered / 255;
				int g = (color >> 8 & 0xFF) * covered / 255;
				int r = (color & 0xFF) * covered / 255;
				MemoryUtil.memPutInt(to, covered << 24 | b << 16 | g << 8 | r);
			}
		}
		return out;
	}
}
