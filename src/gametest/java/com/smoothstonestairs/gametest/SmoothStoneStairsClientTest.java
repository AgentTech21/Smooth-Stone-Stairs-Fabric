package com.smoothstonestairs.gametest;

import com.smoothstonestairs.SmoothStoneStairs;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs a real client with the mod against a real dedicated server: ./gradlew runClientGameTest (needs a display).
 * A client with the mod must never show smooth stone stairs as stone stairs, not even for one frame.
 */
public class SmoothStoneStairsClientTest implements FabricClientGameTest {
	private static final Block BLOCK = SmoothStoneStairs.SMOOTH_STONE_STAIRS;
	private static final int Y = 100;

	private final List<String> failures = new ArrayList<>();
	private TestDedicatedServerContext server;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestDedicatedServerContext server = context.worldBuilder().createServer()) {
			this.server = server;
			try (var connection = server.connect()) {
				connection.waitForChunksDownload();
				server.runCommand("gamemode creative @a");
				server.runCommand("fill -8 " + (Y - 1) + " -8 8 " + (Y - 1) + " 8 minecraft:oak_planks");
				server.runCommand("tp @a 0.5 " + Y + " 0.5 0 0");
				// The client is sent tags without Polymer's blocks. It shares this JVM with the test server, so the server
				// loses "mineable with a pickaxe" too and mining gets very slow. Separate programs don't have this problem.
				server.runCommand("attribute @p minecraft:block_break_speed base set 20");
				settle(context, connection);

				for (String mode : List.of("creative", "survival")) {
					server.runCommand("gamemode " + mode + " @a");
					server.runCommand("fill -8 " + Y + " -8 8 " + (Y + 3) + " 8 minecraft:air");
					server.runCommand("item replace entity @a hotbar.0 with " + SmoothStoneStairs.ID + " 64");
					server.runCommand("item replace entity @a hotbar.1 with minecraft:oak_planks 64");
					server.runCommand("item replace entity @a hotbar.2 with minecraft:diamond_pickaxe");
					settle(context, connection);
					ClientStateRecorder.drain();

					// 1. Placing with a right click
					BlockPos first = new BlockPos(0, Y, 2);
					click(context, 0, first.below());
					step(context, connection, mode + ": place a stair", first);

					// 2. Placing a second one at a right angle, so both change shape
					server.runCommand("tp @a -1.5 " + Y + " 1.5 -90 0");
					settle(context, connection);
					BlockPos second = new BlockPos(0, Y, 1);
					click(context, 0, second.below());
					step(context, connection, mode + ": place a stair that forms a corner", first, second);

					// 3. Updating blocks next to them
					BlockPos beside = new BlockPos(0, Y, 3);
					click(context, 1, beside.below());
					step(context, connection, mode + ": place planks next to a stair", first, second);

					// 4. Breaking one of them
					server.runCommand("tp @a -0.5 " + Y + " -0.5 0 30");
					settle(context, connection);
					context.getInput().pressKey(options -> options.keyHotbarSlots[2]);
					context.getInput().lookAt(second);
					context.waitTick();
					context.getInput().holdKeyFor(options -> options.keyAttack, mode.equals("creative") ? 1 : 14);
					step(context, connection, mode + ": break a stair", first);
					if (!serverState(second).isAir()) {
						failures.add(mode + ": test setup, the stair should have been broken");
					}
				}

				// 5. The server changing many at once, which uses a different packet from single changes
				server.runCommand("gamemode creative @a");
				server.runCommand("tp @a 0.5 " + (Y + 2) + " -3.5 0 35");
				server.runCommand("fill -3 " + Y + " 0 3 " + Y + " 3 " + SmoothStoneStairs.ID + "[facing=south]");
				BlockPos[] row = {new BlockPos(-3, Y, 0), new BlockPos(0, Y, 1), new BlockPos(3, Y, 3)};
				step(context, connection, "server fills an area", row);
				server.runCommand("fill -3 " + Y + " 0 3 " + Y + " 3 " + SmoothStoneStairs.ID + "[facing=north,half=top]");
				step(context, connection, "server turns them all round", row);
				connection.waitForChunksRender();
				context.takeScreenshot("smooth-stone-stairs");
			}

			// 6. Loading them as part of a chunk, after leaving and joining again
			ClientStateRecorder.drain();
			try (var connection = server.connect()) {
				connection.waitForChunksDownload();
				step(context, connection, "rejoin", new BlockPos(-3, Y, 0), new BlockPos(3, Y, 3));

				// 7. A section with so many different blocks that Minecraft switches to raw block IDs (a "global palette")
				server.runOnServer(s -> {
					var level = s.overworld();
					int i = 0;
					for (BlockPos pos : BlockPos.betweenClosed(16, 112, 16, 31, 127, 31)) {
						BlockState state = i % 5 == 0 ? BLOCK.getStateDefinition().getPossibleStates().get(i / 5 % 80)
								: Blocks.NOTE_BLOCK.getStateDefinition().getPossibleStates().get(i % 1000);
						level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
						i++;
					}
				});
				settle(context, connection);
			}
			ClientStateRecorder.drain();
			try (var connection = server.connect()) {
				connection.waitForChunksDownload();
				settle(context, connection);
				List<BlockState> expected = server.computeOnServer(s -> statesInSection(s.overworld()));
				List<BlockState> actual = context.computeOnClient(client -> statesInSection(client.level));
				int wrong = 0;
				for (int i = 0; i < expected.size(); i++) {
					if (expected.get(i) != actual.get(i)) {
						wrong++;
					}
				}
				if (wrong > 0) {
					failures.add("global palette section: " + wrong + " of 4096 blocks differ from the server");
				}
				step(context, connection, "join with a global palette section");
			}
		}

		if (!failures.isEmpty()) {
			throw new AssertionError(failures.size() + " problem(s):\n  " + String.join("\n  ", failures));
		}
	}

	private BlockState serverState(BlockPos pos) {
		return server.computeOnServer(s -> s.overworld().getBlockState(pos));
	}

	private static List<BlockState> statesInSection(BlockGetter level) {
		List<BlockState> states = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(16, 112, 16, 31, 127, 31)) {
			states.add(level.getBlockState(pos));
		}
		return states;
	}

	private static void click(ClientGameTestContext context, int slot, BlockPos lookAt) {
		context.getInput().pressKey(options -> options.keyHotbarSlots[slot]);
		// Look at the top face of the block below the spot we want to place on
		context.runOnClient(client -> client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
				new net.minecraft.world.phys.Vec3(lookAt.getX() + 0.5, lookAt.getY() + 1, lookAt.getZ() + 0.5)));
		context.waitTick();
		context.getInput().pressKey(options -> options.keyUse);
	}

	private static void settle(ClientGameTestContext context, TestServerConnection connection) {
		for (int i = 0; i < 3; i++) {
			connection.waitForServerboundPackets();
			context.waitTicks(2);
			connection.waitForClientboundPackets();
		}
	}

	/** Checks that nothing was drawn as stone stairs since the last step, and that the client agrees with the server. */
	private void step(ClientGameTestContext context, TestServerConnection connection, String name, BlockPos... stairs) {
		settle(context, connection);
		List<String> seen = context.computeOnClient(client -> ClientStateRecorder.drain());
		if (!seen.isEmpty()) {
			failures.add(name + ": showed stone stairs " + seen.size() + " time(s), e.g. " + seen.getFirst());
		}
		for (BlockPos pos : stairs) {
			BlockState onServer = serverState(pos);
			BlockState onClient = context.computeOnClient(client -> client.level.getBlockState(pos));
			if (!onServer.is(BLOCK)) {
				failures.add(name + ": test setup, server has " + BuiltInRegistries.BLOCK.getKey(onServer.getBlock()) + " at " + pos.toShortString());
			} else if (onClient != onServer) {
				failures.add(name + ": at " + pos.toShortString() + " the client has " + onClient + " but the server has " + onServer);
			}
		}
	}
}
