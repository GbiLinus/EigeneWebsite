package dev.rngdropfx.waypoints;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaypointsTest {
	@TempDir
	Path dir;

	@BeforeEach
	void ownFile() {
		Waypoints.useFile(dir.resolve("waypoints.json"));
	}

	@AfterEach
	void realFile() {
		Waypoints.useFile(null);
	}

	private static List<Waypoint> line(int... xs) {
		return java.util.Arrays.stream(xs).mapToObj(x -> new Waypoint(x, 64, 0, "")).toList();
	}

	private static String order(Route route) {
		StringBuilder out = new StringBuilder();
		for (Waypoint point : route.points) {
			out.append(out.isEmpty() ? "" : ",").append(point.x);
		}
		return out.toString();
	}

	// ----- Region -----

	@Test
	void aRouteIsOnlyThereInItsRegion() {
		Route route = Waypoints.create("Jade", "CRYSTAL_HOLLOWS");
		assertTrue(route.shownIn("CRYSTAL_HOLLOWS", "Jungle"));
		assertTrue(route.shownIn("CRYSTAL_HOLLOWS", ""));
		assertFalse(route.shownIn("DWARVEN_MINES", ""));
		assertFalse(route.shownIn("", ""), "shown where nobody knows what place it is");
		route.zone = "Jungle";
		assertTrue(route.shownIn("CRYSTAL_HOLLOWS", "jungle"));
		assertFalse(route.shownIn("CRYSTAL_HOLLOWS", "Goblin Holdout"));
		assertFalse(route.shownIn("CRYSTAL_HOLLOWS", ""));
		route.shown = false;
		assertFalse(route.shownIn("CRYSTAL_HOLLOWS", "Jungle"));
		assertTrue(route.belongsTo("CRYSTAL_HOLLOWS", "Jungle"));
	}

	@Test
	void regionsFromTheTabList() {
		assertEquals("CRYSTAL_HOLLOWS", Regions.of("area: crystal hollows"));
		assertEquals("DUNGEONS", Regions.of("dungeon: catacombs"));
		assertEquals("some new isle", Regions.of("Area: Some New Isle"));
		assertEquals("Some New Isle", Regions.name("some new isle"));
		assertEquals("", Regions.of(""));
		assertEquals("", Regions.of(null));
		assertEquals("", Regions.of("area:"));
		assertTrue(Regions.choices("").contains("DWARVEN_MINES"));
		assertFalse(Regions.choices("").contains("SLAYER_SVEN"), "a slayer quest is no place");
		assertTrue(Regions.choices("some new isle").contains("some new isle"));
	}

	// ----- Points and their order -----

	@Test
	void pointsAreKeptInOrder() {
		Route route = Waypoints.create("Jade", "CRYSTAL_HOLLOWS");
		for (int x : new int[] {1, 2, 3, 4}) {
			assertTrue(Waypoints.addPoint(route, x, 64, 0, ""));
		}
		assertFalse(Waypoints.addPoint(route, 2, 64, 0, "again"), "two points on one block");
		Waypoints.movePoint(route, 3, 0);
		assertEquals("4,1,2,3", order(route));
		Waypoints.movePoint(route, 0, 2);
		assertEquals("1,2,4,3", order(route));
		Waypoints.movePoint(route, 0, -1);
		Waypoints.movePoint(route, 3, 4);
		Waypoints.removePoint(route, 1);
		Waypoints.removePoint(route, 9);
		assertEquals("1,4,3", order(route));
		route.points.get(1).name = "Jade";
		route.zone = "Jungle";
		route.numbered = false;
		Waypoints.changed();

		// Read back from the file.
		Waypoints.useFile(dir.resolve("waypoints.json"));
		Route read = Waypoints.all().getFirst();
		assertEquals("1,4,3", order(read));
		assertEquals("Jade", read.points.get(1).name);
		assertEquals("Jungle", read.zone);
		assertEquals(route.id, read.id);
		assertFalse(read.numbered);
		assertEquals(route.color, read.color);
		Waypoints.delete(read);
		Waypoints.useFile(dir.resolve("waypoints.json"));
		assertTrue(Waypoints.all().isEmpty());
	}

	@Test
	void aFileWithGapsIsRepaired() throws IOException {
		Files.writeString(dir.resolve("waypoints.json"), """
				{"routes": [null, {"name": "no region", "points": []}, {"region": "HUB", "zone": null, "name": null,
				"points": [null, {"x": 1, "y": 2, "z": 3, "name": null}, {"x": 99999999, "y": 0, "z": 0}]}]}""");
		Waypoints.useFile(dir.resolve("waypoints.json"));
		assertEquals(1, Waypoints.all().size());
		Route route = Waypoints.all().getFirst();
		assertEquals(1, route.points.size());
		assertEquals("", route.points.getFirst().name);
		assertEquals("", route.zone);
		assertFalse(route.name.isEmpty() || route.id.isEmpty());
	}

	@Test
	void thereIsALimit() {
		for (int i = 0; i < Waypoints.MAX_ROUTES; i++) {
			assertNotNull(Waypoints.add(new Route("r" + i, "HUB", 0)));
		}
		assertNull(Waypoints.create("one more", "HUB"));
		Route route = Waypoints.all().getFirst();
		for (int i = 0; i < Waypoints.MAX_POINTS; i++) {
			route.points.add(new Waypoint(i, 0, 0, ""));
		}
		assertFalse(Waypoints.addPoint(route, 0, 99, 0, ""));
	}

	// ----- Along the route -----

	@Test
	void theNextPointIsReachedByComingNear() {
		List<Waypoint> points = line(0, 20, 40);
		RouteProgress progress = new RouteProgress();
		assertFalse(progress.walk(points, -10.0, 64.5, 0.5, 4.0));
		assertEquals(0, progress.next(3));
		assertEquals(-1, progress.reached());
		assertTrue(progress.walk(points, -3.0, 64.5, 0.5, 4.0));
		assertEquals(1, progress.next(3));
		assertEquals(0, progress.reached());
		assertFalse(progress.walk(points, 1.0, 64.5, 0.5, 4.0), "the same point counts once");
		assertTrue(progress.walk(points, 18.0, 64.5, 0.5, 4.0));
		assertTrue(progress.walk(points, 40.0, 64.5, 0.5, 4.0));
		assertEquals(0, progress.next(3), "after the last point comes the first");
	}

	@Test
	void pointsSideBySideAreReachedOneByOne() {
		List<Waypoint> points = line(0, 3, 6, 9);
		RouteProgress progress = new RouteProgress();
		assertTrue(progress.walk(points, 0.5, 64.5, 0.5, 8.0));
		for (int i = 0; i < 20; i++) {
			assertFalse(progress.walk(points, 0.5, 64.5, 0.5, 8.0), "standing still reached another point");
		}
		assertEquals(1, progress.next(4));
		assertTrue(progress.walk(points, 2.5, 64.5, 0.5, 8.0), "nearer to the next one than to the last");
		assertEquals(2, progress.next(4));
	}

	@Test
	void aRouteIsJoinedAnywhere() {
		List<Waypoint> points = line(0, 20, 40, 60, 80);
		RouteProgress progress = new RouteProgress();
		assertTrue(progress.walk(points, 61.0, 64.5, 0.5, 4.0), "not picked up in the middle");
		assertEquals(4, progress.next(5));
		// Walking past another point of the route, not at it, changes nothing.
		assertFalse(progress.walk(points, 20.5, 64.5, 4.0, 4.0));
		assertEquals(4, progress.next(5));
		progress.step(5, -1);
		assertEquals(3, progress.next(5));
		progress.step(5, 2);
		assertEquals(0, progress.next(5));
	}

	@Test
	void choosingAPointByHandHoldsWhileYouStand() {
		List<Waypoint> points = line(0, 20, 40, 60);
		RouteProgress progress = new RouteProgress();
		progress.walk(points, 0.5, 64.5, 0.5, 4.0);
		progress.walk(points, 20.5, 64.5, 0.5, 4.0);
		assertEquals(2, progress.next(4));
		progress.step(4, 1);
		assertFalse(progress.walk(points, 20.5, 64.5, 0.5, 4.0), "standing at a point undid the choice");
		assertEquals(3, progress.next(4));
		progress.step(4, -2);
		assertFalse(progress.walk(points, 20.5, 64.5, 0.5, 4.0), "the point went on at once after going back to it");
		assertEquals(1, progress.next(4));
		assertFalse(progress.walk(points, 10.0, 64.5, 0.5, 4.0));
		assertTrue(progress.walk(points, 19.0, 64.5, 0.5, 4.0), "coming back to it does not count");
		assertEquals(2, progress.next(4));
	}

	@Test
	void progressOutlivesPointsThatAreTakenAway() {
		RouteProgress progress = new RouteProgress();
		progress.step(5, 4);
		assertEquals(4, progress.next(5));
		assertEquals(1, progress.next(2));
		assertFalse(progress.walk(line(0, 20), 500.0, 64.0, 0.0, 4.0));
		assertFalse(progress.walk(List.of(), 0.0, 64.0, 0.0, 4.0));
		assertFalse(progress.walk(line(0), 0.0, 64.0, 0.0, 4.0), "a single point would ring without end");
		progress.step(0, 1);
		assertEquals(0, progress.next(0));
	}

	@Test
	void aRecordingMakesOnePointForEachVein() {
		Route route = Waypoints.create("Jade", "CRYSTAL_HOLLOWS");
		assertTrue(WaypointGuide.note(route, new BlockPos(0, 64, 0), WaypointGuide.VEIN));
		assertFalse(WaypointGuide.note(route, new BlockPos(1, 65, 0), WaypointGuide.VEIN));
		assertFalse(WaypointGuide.note(route, new BlockPos(3, 64, 2), WaypointGuide.VEIN));
		assertTrue(WaypointGuide.note(route, new BlockPos(9, 64, 0), WaypointGuide.VEIN));
		assertEquals("0,9", order(route));
	}

	// ----- Codes -----

	@Test
	void aCodeCarriesTheWholeRoute() {
		Route route = Waypoints.create("Jade & Umlaut ö", "CRYSTAL_HOLLOWS");
		route.zone = "Jungle";
		route.color = 0xFF6BD5;
		route.loop = false;
		Waypoints.addPoint(route, 512, 64, -30, "");
		Waypoints.addPoint(route, -513, 120, 777, "Schacht");
		String code = RouteCode.export(route);
		assertTrue(code.startsWith(RouteCode.PREFIX));
		Route read = RouteCode.read("  " + code.substring(0, 20) + "\n" + code.substring(20) + " ", "x", "HUB");
		assertEquals("Jade & Umlaut ö", read.name);
		assertEquals("CRYSTAL_HOLLOWS", read.region);
		assertEquals("Jungle", read.zone);
		assertEquals(0xFF6BD5, read.color);
		assertFalse(read.loop);
		assertTrue(read.numbered);
		assertEquals("512,-513", order(read));
		assertEquals("Schacht", read.points.get(1).name);
		assertFalse(read.id.equals(route.id), "a second copy needs an id of its own");
	}

	@Test
	void listsOfOtherModsAreRead() {
		Route route = RouteCode.read("""
				[{"x":30,"y":64,"z":-5,"r":0,"g":1,"b":0,"options":{"name":"3"}},{"x":10.7,"y":64,"z":-5,"options":{"name":"1"}},
				{"x":-20.2,"y":64,"z":-5,"options":{"name":"2"}}]""", "Import", "CRYSTAL_HOLLOWS");
		assertEquals("10,-21,30", order(route), "numbered points stand in the order of their numbers");
		assertEquals("", route.points.getFirst().name);
		assertEquals("CRYSTAL_HOLLOWS", route.region);

		Route named = RouteCode.read("{\"categories\":[{\"name\":\"Ruby\",\"waypoints\":[{\"name\":\"Start\",\"x\":1,\"y\":2,\"z\":3},{\"name\":\"7\",\"x\":4,\"y\":5,\"z\":6}]}]}", "Import", "HUB");
		assertEquals("Ruby", named.name);
		assertEquals("Start", named.points.getFirst().name);
		assertEquals("7", named.points.get(1).name);
	}

	@Test
	void plainLinesAreRead() {
		Route route = RouteCode.read("""
				512 64 -30 Jade
				x: 12, y: 70, z: -31
				-5, 64.5, 9; Amber vein

				no coordinates here""", "Import", "HUB");
		assertEquals("512,12,-5", order(route));
		assertEquals("Jade", route.points.getFirst().name);
		assertEquals("Amber vein", route.points.get(2).name);
		assertEquals(64, route.points.get(2).y);
	}

	@Test
	void nonsenseIsNoRoute() {
		for (String text : new String[] {null, "", "hello", "RNGWP1-", "RNGWP1-!!!", "RNGWP1-AAAA", "[]", "[1,2,3]", "{\"x\":1}", "[{\"x\":1", "{}", "RNGFX1-q1YqS8xNVbJSUvJIzcnJVwjPL8pJUdJRKkstKs7Mz1OyMqwFAA"}) {
			assertNull(RouteCode.read(text, "Import", "HUB"), text);
		}
		assertNull(RouteCode.read("99999999 64 0", "Import", "HUB"), "a place outside of the world");
	}
}
