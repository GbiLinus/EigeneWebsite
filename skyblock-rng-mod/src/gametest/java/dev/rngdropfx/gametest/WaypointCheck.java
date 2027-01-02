package dev.rngdropfx.gametest;

import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.gui.RngMenuScreen;
import dev.rngdropfx.waypoints.Route;
import dev.rngdropfx.waypoints.WaypointGuide;
import dev.rngdropfx.waypoints.Waypoints;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Waypoints in a world: a route is there only in its region, its points are set by command and by recording, and coming near
 * to one makes the next one the target. Part of the client test; alone with {@code -Drngdropfx.waypointcheck=true}.
 */
public final class WaypointCheck implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Boolean.getBoolean("rngdropfx.waypointcheck")) {
			return;
		}
		context.runOnClient(client -> {
			RngConfig.get().onlyOnHypixel = false;
			client.options.guiScale().set(2);
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(6);
			run(context, world);
		}
	}

	static void run(ClientGameTestContext context, TestSingleplayerContext world) {
		WaypointGuide guide = WaypointGuide.INSTANCE;
		world.getServer().runCommand("gamemode creative @a");
		world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 12");
		context.runOnClient(client -> {
			for (Route old : java.util.List.copyOf(Waypoints.all())) {
				Waypoints.delete(old);
			}
			RngConfig config = RngConfig.get();
			config.waypoints = true;
			config.waypointTarget = "FEET";
			client.gui.setScreen(null);
			guide.placeForTest("CRYSTAL_HOLLOWS", "Jungle");
		});
		context.waitTicks(3);

		// The first point makes a route for this region.
		command(context, "rngfx waypoint add Start");
		check(context, context.computeOnClient(client -> Waypoints.all().size() == 1 && Waypoints.all().getFirst().region.equals("CRYSTAL_HOLLOWS")
				&& Waypoints.all().getFirst().points.size() == 1 && Waypoints.all().getFirst().points.getFirst().name.equals("Start")), "the command set no point");
		context.runOnClient(client -> {
			Route route = Waypoints.all().getFirst();
			route.name = "Jade";
			int x = client.player.getBlockX();
			int y = client.player.getBlockY() - 1;
			int z = client.player.getBlockZ();
			Waypoints.addPoint(route, x - 4, y, z + 9, "");
			Waypoints.addPoint(route, x + 3, y, z + 14, "Ader");
			Waypoints.addPoint(route, x + 12, y + 3, z + 26, "");
			Waypoints.addPoint(route, x - 9, y + 2, z + 34, "");
			Waypoints.addPoint(route, x - 30, y + 6, z + 90, "");
			Route places = Waypoints.create("Orte", "CRYSTAL_HOLLOWS");
			places.numbered = false;
			places.color = 0xFFC94A;
			Waypoints.addPoint(places, x + 8, y, z + 12, "Goblin King");
			Waypoints.addPoint(places, x - 11, y, z + 20, "Temple");
			Route elsewhere = Waypoints.create("Mithril", "DWARVEN_MINES");
			Waypoints.addPoint(elsewhere, x, y, z + 6, "never here");
		});
		context.waitTicks(5);
		check(context, next(context) == 1, "standing at the first point did not make the second one the next");
		context.takeScreenshot("rngdropfx-97-waypoints");
		context.runOnClient(client -> dev.rngdropfx.perf.ModProfiler.reset());
		context.waitTicks(60);
		System.out.println("WAYPOINTS cost: " + context.computeOnClient(client -> dev.rngdropfx.perf.ModProfiler.report().parts().get(dev.rngdropfx.perf.ModProfiler.Part.WAYPOINTS)));

		// Another region: this route goes, the other one comes; no region at all: nothing.
		context.runOnClient(client -> guide.placeForTest("DWARVEN_MINES", ""));
		context.waitTicks(3);
		check(context, context.computeOnClient(client -> guide.here().size() == 1 && guide.here().getFirst().name.equals("Mithril")), "the other region shows the wrong routes");
		context.takeScreenshot("rngdropfx-97-waypoints-elsewhere");
		context.runOnClient(client -> guide.placeForTest("", ""));
		context.waitTicks(3);
		check(context, context.computeOnClient(client -> guide.here().isEmpty()), "routes are there without a region");
		context.takeScreenshot("rngdropfx-97-waypoints-nowhere");

		// Back, and walking up to the second point.
		context.runOnClient(client -> guide.placeForTest("CRYSTAL_HOLLOWS", "Jungle"));
		context.waitTicks(2);
		world.getServer().runCommand("execute as @a at @s run tp @s ~-4 ~ ~7");
		context.waitTicks(10);
		check(context, next(context) == 2, "coming near to the second point did not make the third one the next: " + next(context));
		context.takeScreenshot("rngdropfx-98-waypoints-next");
		command(context, "rngfx waypoint next");
		check(context, next(context) == 3, "the command did not go on");
		command(context, "rngfx waypoint back");
		command(context, "rngfx waypoint undo");
		check(context, next(context) == 2, "the command did not go back");

		// A recording of what is mined.
		world.getServer().runCommand("execute as @a at @s run fill ~-1 ~ ~2 ~1 ~1 ~3 minecraft:emerald_block");
		world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 25");
		context.waitTicks(10);
		context.runOnClient(client -> {
			Route route = guide.create("CRYSTAL_HOLLOWS");
			route.name = "Aufnahme";
			guide.toggleRecording(route);
		});
		for (int i = 0; i < 3; i++) {
			context.getInput().holdMouseFor(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT, 3);
			context.waitTicks(8);
		}
		check(context, context.computeOnClient(client -> guide.recording() != null && guide.recording().points.size() == 1), "a vein of three blocks did not make one point: "
				+ context.computeOnClient(client -> guide.recording() == null ? "no recording" : String.valueOf(guide.recording().points.size())));
		command(context, "rngfx waypoint record");
		check(context, context.computeOnClient(client -> guide.recording() == null), "the recording goes on");

		// The page, with a code going out and coming back in.
		context.runOnClient(client -> client.player.connection.sendCommand("rngfx waypoint menu"));
		context.waitTicks(12);
		check(context, context.computeOnClient(client -> client.gui.screen() instanceof RngMenuScreen), "the command did not open the page");
		int before = context.computeOnClient(client -> Waypoints.all().size());
		context.runOnClient(client -> ((RngMenuScreen) client.gui.screen()).importRoute(dev.rngdropfx.waypoints.RouteCode.export(named("Jade"))));
		context.waitTicks(4);
		check(context, context.computeOnClient(client -> Waypoints.all().size()) == before + 1, "the code of a route was not taken in");
		context.takeScreenshot("rngdropfx-99-waypoints-menu");
		context.getInput().setCursorPos(760, 420);
		for (int i = 1; i <= 2; i++) {
			context.getInput().scroll(-6);
			context.waitTicks(14);
			context.takeScreenshot("rngdropfx-99-waypoints-menu-" + i);
		}
		context.runOnClient(client -> {
			client.gui.screen().onClose();
			for (Route route : java.util.List.copyOf(Waypoints.all())) {
				Waypoints.delete(route);
			}
			guide.reset();
		});
		context.waitTicks(3);
	}

	private static int next(ClientGameTestContext context) {
		return context.computeOnClient(client -> WaypointGuide.INSTANCE.next(named("Jade")));
	}

	private static Route named(String name) {
		return Waypoints.all().stream().filter(route -> route.name.equals(name)).findFirst().orElseThrow();
	}

	private static void command(ClientGameTestContext context, String command) {
		context.runOnClient(client -> client.player.connection.sendCommand(command));
		context.waitTicks(3);
	}

	private static void check(ClientGameTestContext context, boolean fine, String message) {
		if (!fine) {
			context.takeScreenshot("rngdropfx-97-waypoints-failed");
			System.err.println("WAYPOINTS: " + message);
			throw new AssertionError(message);
		}
	}
}
