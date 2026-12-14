package dev.rngdropfx.gametest;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropEvent;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.stats.DropStats;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Starts a real Minecraft client with the mod, opens a world and checks the whole path:
 * server chat line, detection, animation, client command. Screenshots of the animations
 * land in the run folder under "screenshots".
 *
 * <p>Run with {@code ./gradlew runClientGameTest} (on a machine without a screen: inside xvfb-run).
 */
public class RngDropFxClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		// Outside Hypixel the mod ignores chat; let it listen in the test world.
		context.runOnClient(client -> RngConfig.get().onlyOnHypixel = false);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			int before = context.computeOnClient(client -> DropStats.sessionTotal());

			// 1. A real server chat line, coloured like Hypixel's, goes through the normal chat event.
			world.getServer().runCommand("tellraw @a {\"text\":\"CRAZY RARE DROP!  \",\"color\":\"light_purple\",\"bold\":true,"
					+ "\"extra\":[{\"text\":\"(\",\"color\":\"gray\",\"bold\":false},{\"text\":\"Judgement Core\",\"color\":\"white\",\"bold\":false},"
					+ "{\"text\":\") \",\"color\":\"gray\",\"bold\":false},{\"text\":\"(+245% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]}");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(12);
			context.takeScreenshot("rngdropfx-1-pray-rngesus-voidgloom");
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 1, "chat line was not detected as a drop");
			check(context.computeOnClient(client -> AnimationManager.INSTANCE.isPlaying()), "no animation is playing after the drop");
			context.waitTicks(150);

			// 2. Player chat must never trigger.
			world.getServer().runCommand("tellraw @a \"[MVP+] Steve: RARE DROP! Necron's Handle\"");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(5);
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 1, "player chat was counted as a drop");

			// 3. A small drop.
			world.getServer().runCommand("tellraw @a [{\"text\":\"RARE DROP! \",\"color\":\"gold\",\"bold\":true},"
					+ "{\"text\":\"Foul Flesh \",\"color\":\"blue\",\"bold\":false},{\"text\":\"(+57% ✯ Magic Find)\",\"color\":\"aqua\",\"bold\":false}]");
			world.getConnection().waitForClientboundPackets();
			context.waitTicks(15);
			context.takeScreenshot("rngdropfx-2-rare-revenant");
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 2, "RARE DROP line was not detected");
			context.waitTicks(80);

			// 4. The biggest tier, started directly.
			context.runOnClient(client -> DropPipeline.play(new DropEvent(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS,
					"", "Necron's Handle", 0xFFAA00, "+312% ✯ Magic Find", "Test")));
			context.waitTicks(10);
			context.takeScreenshot("rngdropfx-3-rngesus-incarnate-intro");
			context.waitTicks(40);
			context.takeScreenshot("rngdropfx-4-rngesus-incarnate-hold");
			context.waitTicks(150);

			// 5. The client command.
			context.runOnClient(client -> client.player.connection.sendCommand("rngfx test very_rare garden"));
			context.waitTicks(15);
			context.takeScreenshot("rngdropfx-5-command-very-rare-garden");
			check(context.computeOnClient(client -> DropStats.sessionTotal()) == before + 4, "/rngfx test did not play a drop");
			context.waitTicks(100);

			check(!context.computeOnClient(client -> AnimationManager.INSTANCE.hadRenderError()), "an animation frame failed to render");
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
