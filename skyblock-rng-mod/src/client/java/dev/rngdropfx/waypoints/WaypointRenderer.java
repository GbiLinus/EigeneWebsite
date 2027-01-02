package dev.rngdropfx.waypoints;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.rngdropfx.Guard;
import dev.rngdropfx.RngDropFxClient;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.fx.MovieHud;
import dev.rngdropfx.perf.ModProfiler;
import dev.rngdropfx.ui.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the waypoints of the region you are in: a box around each block, a sign with number, name and distance over it that
 * always has the same size on the screen and sits on whole pixels, lines with strokes that run along a route, and a pillar
 * of light and a line from the middle of the screen for the next point. Everything is made of plain white rectangles.
 */
public final class WaypointRenderer {
	private static final Identifier WHITE = Identifier.fromNamespaceAndPath(RngDropFxClient.MOD_ID, "textures/entity/white.png");
	private static final int BRIGHT = 0xF000F0;
	/** Beyond this, a point is drawn smaller and nearer, which looks the same and is never cut off by the far plane. */
	private static final double NEAR = 40.0;
	/** What is nearer to the eye than this is not drawn. */
	private static final double CLIP = 0.1;
	private static final int PANEL = 0x0E1420;
	private static final int MOST_PLACES = 300;
	/** So many signs, the nearest ones, are drawn one after the other, so that the nearer one covers the one behind it. */
	private static final int STACKED = 24;
	/** The height of a sign, in its own pixels. */
	private static final int SIGN = 13;

	/** The camera of the picture that is being drawn. All places below are seen from its eye. */
	private record View(Vec3 eye, Vec3 right, Vec3 up, Vec3 ahead, Quaternionf turn, double screenPixel, int letter, boolean through) {
		/** How much nearer something at this distance is drawn. */
		double pull(double distance) {
			return through && distance > NEAR ? NEAR / distance : 1.0;
		}

		/** From the world to what is drawn. */
		Vec3 pulled(double x, double y, double z) {
			Vec3 way = new Vec3(x - eye.x, y - eye.y, z - eye.z);
			double pull = pull(way.length());
			return pull == 1.0 ? way : way.scale(pull);
		}
	}

	/** A point that is drawn. */
	private record Mark(Route route, int index, boolean next, float strength, Vec3 at, double distance, double pull) {
	}

	/** A line from one place of the world to another. */
	private record Line(Vec3 from, Vec3 to, int color, float alpha, float width, boolean runs) {
	}

	private WaypointRenderer() {
	}

	public static void install() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			long start = ModProfiler.start();
			Guard.run("waypoints", () -> draw(context));
			ModProfiler.end(ModProfiler.Part.WAYPOINTS, start);
		});
	}

	private static void draw(LevelRenderContext context) {
		RngConfig config = RngConfig.get();
		Minecraft minecraft = Minecraft.getInstance();
		CameraRenderState camera = context.levelState().cameraRenderState;
		WaypointGuide guide = WaypointGuide.INSTANCE;
		if (!config.waypoints || guide.region().isEmpty() || minecraft.player == null || !camera.initialized || minecraft.gui.hud.isHidden()
				|| MovieHud.isHidden() || AnimationManager.INSTANCE.playsScene()) {
			return;
		}
		View view = null;
		List<Mark> marks = new ArrayList<>();
		List<Line> lines = new ArrayList<>();
		for (Route route : Waypoints.all()) {
			if (route.points.isEmpty() || !route.shownIn(guide.region(), guide.zone())) {
				continue;
			}
			if (view == null) {
				view = view(camera, minecraft, config);
			}
			if (route.numbered && route != guide.recording()) {
				route(view, config, route, marks, lines);
			} else {
				places(view, config, route, marks, lines);
			}
		}
		if (view == null) {
			return;
		}
		marks.sort((a, b) -> Double.compare(b.distance, a.distance));
		View from = view;
		SubmitNodeCollector collector = context.submitNodeCollector();
		PoseStack poseStack = context.poseStack();
		double time = System.nanoTime() / 1.0E9 % 1000.0;
		collector.order(1).submitCustomGeometry(poseStack, type(view), (pose, out) -> {
			for (Line line : lines) {
				line(from, pose, out, line, time);
			}
			for (Mark mark : marks) {
				box(from, pose, out, mark, time);
				if (mark.next && config.waypointBeam) {
					beam(from, pose, out, mark, time);
				}
			}
		});
		// Within one layer letters come before rectangles: each sign gets a layer, and its letters the one after it.
		int first = Math.max(0, marks.size() - STACKED);
		for (int i = 0; i < marks.size(); i++) {
			sign(view, config, minecraft.font, collector, poseStack, marks.get(i), 2 + Math.max(0, i - first));
		}
	}

	private static View view(CameraRenderState camera, Minecraft minecraft, RngConfig config) {
		Quaternionf turn = new Quaternionf(camera.orientation);
		int height = Math.max(1, minecraft.getWindow().getHeight());
		// How wide one pixel of the screen is, one block ahead of the eye.
		double screenPixel = 2.0 / (Math.max(0.01, Math.abs(camera.projectionMatrix.m11())) * height);
		int letter = Math.max(1, (int) Math.round(height / 400.0 * config.waypointScale));
		return new View(camera.pos, axis(turn, 1, 0, 0), axis(turn, 0, 1, 0), axis(turn, 0, 0, -1), turn, screenPixel, letter, config.waypointThroughWalls);
	}

	private static Vec3 axis(Quaternionf turn, float x, float y, float z) {
		return new Vec3(turn.transform(new Vector3f(x, y, z)));
	}

	private static RenderType type(View view) {
		return view.through ? RenderTypes.textSeeThrough(WHITE) : RenderTypes.text(WHITE);
	}

	// ----- What is drawn -----

	/** The points from the last one reached on, as many as the settings say; the next one stands out. */
	private static void route(View view, RngConfig config, Route route, List<Mark> marks, List<Line> lines) {
		List<Waypoint> points = route.points;
		int count = points.size();
		int next = WaypointGuide.INSTANCE.next(route);
		int reached = WaypointGuide.INSTANCE.reached(route);
		int ahead = config.waypointAhead == 0 ? count : Math.min(config.waypointAhead, count);
		for (int i = ahead - 1; i >= 0; i--) {
			int index = next + i;
			if (index >= count && !route.loop && config.waypointAhead != 0) {
				continue;
			}
			index %= count;
			// The line to the one after it, unless that is not shown or the way ends here.
			int after = (index + 1) % count;
			if (config.waypointLines && i < ahead - 1 && (after != 0 || route.loop)) {
				lines.add(new Line(middle(points.get(index)), middle(points.get(after)), route.color, 0.9F - 0.4F * i / Math.max(1, ahead), 2.6F, true));
			}
			marks.add(mark(view, route, index, i == 0, i == 0 ? 1.0F : 0.9F - 0.3F * Math.min(1.0F, i / 6.0F)));
		}
		if (reached >= 0 && reached < count && reached != next && (reached + 1) % count == next) {
			if (ahead < count) {
				marks.add(mark(view, route, reached, false, 0.45F));
			}
			if (config.waypointLines && (next != 0 || route.loop)) {
				lines.add(new Line(middle(points.get(reached)), middle(points.get(next)), route.color, 0.55F, 2.6F, true));
			}
		}
		if (config.waypointTracer) {
			lines.add(new Line(view.eye.add(view.ahead.scale(1.5)), middle(points.get(next)), route.color, 0.8F, 2.0F, false));
		}
	}

	/** Every point alike: loose places, or a route that is being recorded. */
	private static void places(View view, RngConfig config, Route route, List<Mark> marks, List<Line> lines) {
		int count = Math.min(route.points.size(), MOST_PLACES);
		for (int i = route.points.size() - count; i < route.points.size(); i++) {
			marks.add(mark(view, route, i, false, 0.9F));
			if (route.numbered && config.waypointLines && i > 0) {
				lines.add(new Line(middle(route.points.get(i - 1)), middle(route.points.get(i)), route.color, 0.7F, 2.6F, true));
			}
		}
	}

	private static Mark mark(View view, Route route, int index, boolean next, float strength) {
		Vec3 middle = middle(route.points.get(index));
		double distance = middle.distanceTo(view.eye);
		return new Mark(route, index, next, strength, view.pulled(middle.x, middle.y, middle.z), distance, view.pull(distance));
	}

	private static Vec3 middle(Waypoint point) {
		return new Vec3(point.x + 0.5, point.y + 0.5, point.z + 0.5);
	}

	// ----- Lines -----

	/** A thin line; on a route with brighter strokes that run to the next point. */
	private static void line(View view, PoseStack.Pose pose, VertexConsumer out, Line line, double time) {
		stroke(view, pose, out, line.from, line.to, 0.0, 1.0, Theme.argb(line.runs ? line.alpha * 0.45F : line.alpha, line.color), line.width);
		if (!line.runs) {
			return;
		}
		double length = line.from.distanceTo(line.to);
		double part = Math.max(2.0, length / 32.0);
		int bright = Theme.argb(line.alpha, Theme.mix(line.color, 0xFFFFFF, 0.35F));
		for (double at = (time * 2.5) % part - part; at < length; at += part) {
			double start = Math.max(0.0, at);
			double end = Math.min(length, at + part * 0.4);
			if (end > start) {
				stroke(view, pose, out, line.from, line.to, start / length, end / length, bright, line.width * 1.5F);
			}
		}
	}

	/** A part of the way from one place of the world to another. */
	private static void stroke(View view, PoseStack.Pose pose, VertexConsumer out, Vec3 from, Vec3 to, double start, double end, int argb, double width) {
		double dx = to.x - from.x;
		double dy = to.y - from.y;
		double dz = to.z - from.z;
		ribbon(view, pose, out, view.pulled(from.x + dx * start, from.y + dy * start, from.z + dz * start), view.pulled(from.x + dx * end, from.y + dy * end, from.z + dz * end),
				argb, argb, width, 0.0);
	}

	/** A flat band between two places that faces the eye, so many pixels of the screen wide but no narrower than {@code least} blocks. */
	private static void ribbon(View view, PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, int colorA, int colorB, double width, double least) {
		double depthA = a.dot(view.ahead);
		double depthB = b.dot(view.ahead);
		if (depthA < CLIP && depthB < CLIP) {
			return;
		}
		if (depthA < CLIP) {
			a = a.lerp(b, (CLIP - depthA) / (depthB - depthA));
			depthA = CLIP;
		} else if (depthB < CLIP) {
			b = b.lerp(a, (CLIP - depthB) / (depthA - depthB));
			depthB = CLIP;
		}
		Vec3 along = b.subtract(a);
		// Both ends use the same side, or the band would twist.
		Vec3 side = along.cross(a.add(b).scale(0.5)).normalize();
		if (side.lengthSqr() < 0.5) {
			return;
		}
		// Lines are as strong on a big screen as on a small one.
		double pixel = view.screenPixel * Math.max(1.0, view.letter / 2.0) * 0.5;
		Vec3 wideA = side.scale(Math.max(least, width * pixel * depthA));
		Vec3 wideB = side.scale(Math.max(least, width * pixel * depthB));
		vertex(pose, out, a.subtract(wideA), colorA);
		vertex(pose, out, b.subtract(wideB), colorB);
		vertex(pose, out, b.add(wideB), colorB);
		vertex(pose, out, a.add(wideA), colorA);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer out, Vec3 at, int argb) {
		vertex(pose, out, (float) at.x, (float) at.y, (float) at.z, argb);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, int argb) {
		out.addVertex(pose, x, y, z).setColor(argb).setUv(0.5F, 0.5F).setLight(BRIGHT);
	}

	// ----- Boxes -----

	/** The block: sides that are stronger at the bottom, and its edges. */
	private static void box(View view, PoseStack.Pose pose, VertexConsumer out, Mark mark, double time) {
		if (mark.at.dot(view.ahead) < -1.0) {
			return;
		}
		float beat = mark.next ? 0.5F + 0.5F * (float) Math.sin(time * 4.2) : 0.0F;
		int color = mark.route.color;
		int low = Theme.argb(mark.next ? 0.42F + 0.14F * beat : 0.34F * mark.strength, color);
		int high = Theme.argb(mark.next ? 0.16F + 0.10F * beat : 0.14F * mark.strength, color);
		int edge = Theme.argb(mark.strength, mark.next ? Theme.mix(color, 0xFFFFFF, 0.3F + 0.3F * beat) : color);
		double half = 0.504 * mark.pull;
		float x0 = (float) (mark.at.x - half);
		float x1 = (float) (mark.at.x + half);
		float y0 = (float) (mark.at.y - half);
		float y1 = (float) (mark.at.y + half);
		float z0 = (float) (mark.at.z - half);
		float z1 = (float) (mark.at.z + half);
		wall(pose, out, x0, z1, x1, z1, y0, y1, low, high);
		wall(pose, out, x1, z0, x0, z0, y0, y1, low, high);
		wall(pose, out, x1, z1, x1, z0, y0, y1, low, high);
		wall(pose, out, x0, z0, x0, z1, y0, y1, low, high);
		vertex(pose, out, x0, y1, z1, high);
		vertex(pose, out, x1, y1, z1, high);
		vertex(pose, out, x1, y1, z0, high);
		vertex(pose, out, x0, y1, z0, high);
		vertex(pose, out, x0, y0, z0, low);
		vertex(pose, out, x1, y0, z0, low);
		vertex(pose, out, x1, y0, z1, low);
		vertex(pose, out, x0, y0, z1, low);
		double width = mark.next ? 3.4 : 2.2;
		for (int i = 0; i < 4; i++) {
			float x = (i & 1) == 0 ? x0 : x1;
			float z = (i & 2) == 0 ? z0 : z1;
			float y = (i & 1) == 0 ? y0 : y1;
			ribbon(view, pose, out, new Vec3(x, y0, z), new Vec3(x, y1, z), edge, edge, width, 0.0);
			ribbon(view, pose, out, new Vec3(x0, y, z), new Vec3(x1, y, z), edge, edge, width, 0.0);
			float across = (i & 2) == 0 ? x0 : x1;
			ribbon(view, pose, out, new Vec3(across, y, z0), new Vec3(across, y, z1), edge, edge, width, 0.0);
		}
	}

	/** An upright side whose left end, seen from outside, comes first. */
	private static void wall(PoseStack.Pose pose, VertexConsumer out, float x0, float z0, float x1, float z1, float bottom, float top, int low, int high) {
		vertex(pose, out, x0, top, z0, high);
		vertex(pose, out, x0, bottom, z0, low);
		vertex(pose, out, x1, bottom, z1, low);
		vertex(pose, out, x1, top, z1, high);
	}

	/** A pillar of light over the block that fades towards the sky, with brighter rings that climb it. */
	private static void beam(View view, PoseStack.Pose pose, VertexConsumer out, Mark mark, double time) {
		double bottom = mark.at.y + 0.5 * mark.pull;
		double piece = 3.0 * mark.pull;
		int pieces = 12;
		for (int i = 0; i < pieces; i++) {
			float from = 1.0F - i / (float) pieces;
			float to = 1.0F - (i + 1) / (float) pieces;
			Vec3 a = new Vec3(mark.at.x, bottom + piece * i, mark.at.z);
			Vec3 b = new Vec3(mark.at.x, bottom + piece * (i + 1), mark.at.z);
			ribbon(view, pose, out, a, b, Theme.argb(0.1F + 0.12F * from, mark.route.color), Theme.argb(0.1F + 0.12F * to, mark.route.color), 5.0, 0.26 * mark.pull);
			int core = Theme.mix(mark.route.color, 0xFFFFFF, 0.35F);
			ribbon(view, pose, out, a, b, Theme.argb(0.1F + 0.6F * from, core), Theme.argb(0.1F + 0.6F * to, core), 2.0, 0.09 * mark.pull);
		}
		for (int i = 0; i < 3; i++) {
			double way = (time * 0.25 + i / 3.0) % 1.0;
			double y = bottom + way * 24.0 * mark.pull;
			ribbon(view, pose, out, new Vec3(mark.at.x, y, mark.at.z), new Vec3(mark.at.x, y + 0.9 * mark.pull, mark.at.z), Theme.argb((float) (0.9 - 0.75 * way), 0xFFFFFF),
					Theme.argb((float) (0.9 - 0.75 * way), 0xFFFFFF), 2.0, 0.09 * mark.pull);
		}
	}

	// ----- Signs -----

	/** The number on a tile in the route's colour, then the name and the distance on a dark panel. */
	private static void sign(View view, RngConfig config, Font font, SubmitNodeCollector collector, PoseStack poseStack, Mark mark, int layer) {
		Vec3 foot = mark.at.add(0.0, 0.5 * mark.pull, 0.0);
		double depth = foot.dot(view.ahead);
		if (depth < 0.3) {
			return;
		}
		// On whole pixels of the screen: letters are only sharp there.
		double pixel = view.screenPixel * depth;
		int height = view.through ? view.letter * (mark.next ? 8 : 6) : view.letter * 10;
		double right = Math.round(foot.dot(view.right) / pixel) * pixel;
		double up = (Math.round(foot.dot(view.up) / pixel) + height) * pixel;
		Vec3 at = view.ahead.scale(depth).add(view.right.scale(right)).add(view.up.scale(up));

		Route route = mark.route;
		String number = route.numbered ? String.valueOf(mark.index + 1) : "";
		String name = route.points.get(mark.index).name;
		String way = config.waypointDistance ? distance(mark.distance) : "";
		int numberWidth = number.isEmpty() ? 3 : Math.max(SIGN, font.width(number) + 7);
		int nameWidth = name.isEmpty() ? 0 : font.width(name) + 7;
		int wayWidth = way.isEmpty() ? 0 : font.width(way) + 7;
		int panel = nameWidth + wayWidth - (nameWidth > 0 && wayWidth > 0 ? 3 : 0);
		int width = numberWidth + panel;
		int left = -width / 2;
		int color = route.color;
		float strength = Math.max(0.5F, mark.strength);
		boolean light = Theme.luminance(color) > 0.45F;

		poseStack.pushPose();
		poseStack.translate(at.x, at.y, at.z);
		poseStack.mulPose(view.turn);
		float scale = (float) (pixel * view.letter);
		poseStack.scale(scale, -scale, scale);
		collector.order(layer).submitCustomGeometry(poseStack, type(view), (pose, out) -> {
			if (mark.next) {
				plate(pose, out, left - 1, -SIGN - 1, left + width + 1, 1, Theme.argb(1.0F, 0xFFFFFF));
			}
			plate(pose, out, left, -SIGN, left + width, 0, Theme.argb(0.86F * strength, PANEL));
			tile(pose, out, left, -SIGN, left + numberWidth, 0, panel > 0, color, strength);
		});
		int paper = Theme.argb(strength, mark.next ? 0xFFFFFF : 0xE4EAF6);
		poseStack.translate(0.0F, 0.0F, 0.3F);
		write(view, collector, poseStack, layer + 1, number, left + (numberWidth - font.width(number) + 1) / 2, Theme.argb(1.0F, light ? 0x0B0F18 : 0xFFFFFF));
		write(view, collector, poseStack, layer + 1, name, left + numberWidth + 4, paper);
		write(view, collector, poseStack, layer + 1, way, left + width - wayWidth + 4, Theme.argb(strength, Theme.mix(color, 0xFFFFFF, 0.45F)));
		poseStack.popPose();
	}

	static String distance(double blocks) {
		return blocks < 1000.0 ? Math.round(blocks) + "m" : String.format(java.util.Locale.ROOT, "%.1fkm", blocks / 1000.0);
	}

	/** A rectangle without its four corner pixels. */
	private static void plate(PoseStack.Pose pose, VertexConsumer out, int left, int top, int right, int bottom, int argb) {
		flat(pose, out, left + 1, top, right - 1, bottom, argb);
		flat(pose, out, left, top + 1, left + 1, bottom - 1, argb);
		flat(pose, out, right - 1, top + 1, right, bottom - 1, argb);
	}

	/** The coloured tile at the left end of a sign, lit from above. */
	private static void tile(PoseStack.Pose pose, VertexConsumer out, int left, int top, int right, int bottom, boolean open, int color, float strength) {
		int body = Theme.argb(strength, color);
		int end = open ? right : right - 1;
		flat(pose, out, left + 1, top + 1, end, bottom - 1, body);
		flat(pose, out, left + 1, top, end, top + 1, Theme.argb(strength, Theme.mix(color, 0xFFFFFF, 0.45F)));
		flat(pose, out, left + 1, bottom - 1, end, bottom, Theme.argb(strength, Theme.mix(color, 0x000000, 0.35F)));
		flat(pose, out, left, top + 1, left + 1, bottom - 1, body);
		if (!open) {
			flat(pose, out, right - 1, top + 1, right, bottom - 1, body);
		}
	}

	private static void flat(PoseStack.Pose pose, VertexConsumer out, int left, int top, int right, int bottom, int argb) {
		vertex(pose, out, left, top, 0.0F, argb);
		vertex(pose, out, left, bottom, 0.0F, argb);
		vertex(pose, out, right, bottom, 0.0F, argb);
		vertex(pose, out, right, top, 0.0F, argb);
	}

	private static void write(View view, SubmitNodeCollector collector, PoseStack poseStack, int layer, String text, int left, int argb) {
		if (!text.isEmpty()) {
			collector.order(layer).submitText(poseStack, left, -SIGN + 3, Component.literal(text).getVisualOrderText(), false,
					view.through ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, BRIGHT, argb, 0, 0);
		}
	}
}
