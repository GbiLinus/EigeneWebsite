package dev.rngdropfx.waypoints;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.AreaDetector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Waypoints while you play: which routes belong to the place you are in, how far along each one you are, new points at a
 * key, and recordings that note a route while you walk it. It only shows and notes; it never moves or clicks for you.
 */
public final class WaypointGuide {
	public static final WaypointGuide INSTANCE = new WaypointGuide();
	/** A recording of mined blocks starts a new point this far from the last one: one for each vein, not for each block. */
	static final double VEIN = 4.5;
	/** A recording of your way notes a point each time you are this far from the last one. */
	static final double STEP = 10.0;

	private final Map<String, RouteProgress> progress = new HashMap<>();
	private String readFrom;
	private String region = "";
	private String zone = "";
	private String testRegion;
	private String testZone = "";
	/** The route new points go to. */
	private String target = "";
	private String recording = "";
	private BlockPos workedOn;
	private Block worked;

	private WaypointGuide() {
	}

	// ----- Where you are -----

	/** The region you are in, see {@link Regions}; empty if it is not known. */
	public String region() {
		return region;
	}

	/** The part of it, as the sidebar names it; empty if it names none. */
	public String zone() {
		return zone;
	}

	private void look() {
		String text = AreaDetector.areaText();
		if (!text.equals(readFrom)) {
			readFrom = text;
			enter(Regions.of(text));
		}
		zone = testRegion != null ? testZone : AreaDetector.zone();
	}

	private void enter(String here) {
		here = testRegion != null ? testRegion : here;
		if (!here.equals(region)) {
			region = here;
			progress.clear();
			recording = "";
		}
	}

	/** For the automated client test: as if the tab list and the sidebar named this place; null for the real one. */
	public void placeForTest(String region, String zone) {
		testRegion = region;
		testZone = zone;
		enter(Regions.of(AreaDetector.areaText()));
		this.zone = region != null ? zone : AreaDetector.zone();
	}

	/** You left the server. */
	public void reset() {
		readFrom = null;
		progress.clear();
		recording = "";
		workedOn = null;
	}

	// ----- Each tick -----

	public void tick(Minecraft minecraft) {
		look();
		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null || region.isEmpty()) {
			workedOn = null;
			return;
		}
		Route recorded = recording();
		if (recorded != null) {
			record(minecraft, player, recorded);
		}
		RngConfig config = RngConfig.get();
		if (!config.waypoints) {
			return;
		}
		for (Route route : Waypoints.all()) {
			if (!route.numbered || route == recorded || !route.shownIn(region, zone)) {
				continue;
			}
			if (of(route).walk(route.points, player.getX(), player.getY() + 0.9, player.getZ(), config.waypointReach) && config.waypointSound) {
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5F, 0.35F));
			}
		}
	}

	private RouteProgress of(Route route) {
		return progress.computeIfAbsent(route.id, id -> new RouteProgress());
	}

	/** The point of the route to go to. */
	public int next(Route route) {
		return of(route).next(route.points.size());
	}

	/** The point of the route you reached last; -1 for none. */
	public int reached(Route route) {
		return of(route).reached();
	}

	/** The routes shown here. */
	public List<Route> here() {
		List<Route> out = new ArrayList<>();
		for (Route route : Waypoints.all()) {
			if (route.shownIn(region, zone)) {
				out.add(route);
			}
		}
		return out;
	}

	/** Goes on ({@code by} 1) or back (-1) in every route shown here. */
	public Component step(int by) {
		Route last = null;
		for (Route route : here()) {
			if (route.numbered && !route.points.isEmpty()) {
				of(route).step(route.points.size(), by);
				last = route;
			}
		}
		return last == null ? text("no_route") : text("next", last.name, next(last) + 1, last.points.size());
	}

	// ----- New points -----

	private static Component text(String key, Object... args) {
		return Component.translatable("rngdropfx.waypoints.say." + key, args);
	}

	/** The route new points go to: the one chosen last if it belongs here, else the first that does; null for none. */
	public Route target() {
		Route chosen = Waypoints.find(target);
		if (chosen != null && chosen.belongsTo(region, zone)) {
			return chosen;
		}
		for (Route route : Waypoints.all()) {
			if (route.shownIn(region, zone)) {
				return route;
			}
		}
		return null;
	}

	/** New points go to this route from now on. */
	public void choose(Route route) {
		target = route.id;
	}

	/** A new route for this region, named by its number; null if there are too many. New points go there. */
	public Route create(String region) {
		String base = Component.translatable("rngdropfx.waypoints.new_name").getString();
		int number = 1;
		while (named(base + " " + number)) {
			number++;
		}
		Route route = Waypoints.create(base + " " + number, region);
		if (route != null) {
			route.open = true;
			choose(route);
		}
		return route;
	}

	private static boolean named(String name) {
		for (Route route : Waypoints.all()) {
			if (route.name.equals(name)) {
				return true;
			}
		}
		return false;
	}

	/** Puts a point where the settings say, into the route new points go to; says what came of it. */
	public Component put(Minecraft minecraft, String name) {
		LocalPlayer player = minecraft.player;
		if (player == null || region.isEmpty()) {
			return text("no_region");
		}
		Route route = target();
		if (route == null) {
			route = create(region);
		}
		if (route == null) {
			return text("too_many");
		}
		choose(route);
		BlockPos block = spot(minecraft, player);
		if (!Waypoints.addPoint(route, block.getX(), block.getY(), block.getZ(), name)) {
			return text(route.points.size() >= Waypoints.MAX_POINTS ? "full" : "twice", route.name);
		}
		route.shown = true;
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.6F, 0.4F));
		return text("put", route.points.size(), route.name);
	}

	/** Takes the last point of that route away again. */
	public Component undo() {
		Route route = target();
		if (route == null || route.points.isEmpty()) {
			return text("no_route");
		}
		Waypoints.removePoint(route, route.points.size() - 1);
		return text("undone", route.name, route.points.size());
	}

	private static BlockPos spot(Minecraft minecraft, LocalPlayer player) {
		if (!"FEET".equals(RngConfig.get().waypointTarget) && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
			return hit.getBlockPos();
		}
		return below(player);
	}

	/** The block you stand on, or the one right below you in the air. */
	private static BlockPos below(LocalPlayer player) {
		return BlockPos.containing(player.getX(), player.getY() - 0.2, player.getZ());
	}

	// ----- Recording -----

	/** The route that is being recorded, or null. */
	public Route recording() {
		Route route = recording.isEmpty() ? null : Waypoints.find(recording);
		return route != null && route.belongsTo(region, zone) ? route : null;
	}

	/** Starts recording into this route (null: the one new points go to, or a new one), or stops. */
	public Component toggleRecording(Route route) {
		Route running = recording();
		if (running != null && (route == null || route == running)) {
			recording = "";
			of(running).reset();
			return text("recorded", running.name, running.points.size());
		}
		if (region.isEmpty()) {
			return text("no_region");
		}
		Route into = route != null ? route : target();
		if (into == null) {
			into = create(region);
		}
		if (into == null) {
			return text("too_many");
		}
		if (!into.belongsTo(region, zone)) {
			return text("elsewhere", into.name, Regions.name(into.region));
		}
		choose(into);
		into.shown = true;
		recording = into.id;
		workedOn = null;
		return text("WALK".equals(RngConfig.get().waypointRecord) ? "recording_walk" : "recording_mined", into.name);
	}

	private void record(Minecraft minecraft, LocalPlayer player, Route route) {
		if ("WALK".equals(RngConfig.get().waypointRecord)) {
			note(route, below(player), STEP);
			return;
		}
		BlockPos mined = mined(minecraft);
		if (mined != null) {
			note(route, mined, VEIN);
		}
	}

	/** Adds the block if it is at least this far from the last point. */
	static boolean note(Route route, BlockPos block, double apart) {
		if (!route.points.isEmpty()
				&& route.points.getLast().distance(block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5) < apart) {
			return false;
		}
		return Waypoints.addPoint(route, block.getX(), block.getY(), block.getZ(), "");
	}

	/** The block you just mined: the one you worked on has become another (on SkyBlock not always air). Null for none. */
	private BlockPos mined(Minecraft minecraft) {
		BlockPos done = null;
		if (workedOn != null && minecraft.level.getBlockState(workedOn).getBlock() != worked) {
			done = workedOn;
			workedOn = null;
		}
		if (minecraft.gui.screen() == null && minecraft.options.keyAttack.isDown() && minecraft.hitResult instanceof BlockHitResult hit
				&& hit.getType() == HitResult.Type.BLOCK) {
			BlockPos block = hit.getBlockPos().immutable();
			if (minecraft.level.getBlockState(block).isAir()) {
				// Gone with the first stroke, within this tick.
				return block;
			}
			workedOn = block;
			worked = minecraft.level.getBlockState(block).getBlock();
		} else if (!minecraft.options.keyAttack.isDown()) {
			workedOn = null;
		}
		return done;
	}
}
