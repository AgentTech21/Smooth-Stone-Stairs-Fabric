package com.smoothstonestairs.gametest;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Remembers every time the client's world is told to show vanilla stone stairs, even for a split second. */
public final class ClientStateRecorder {
	private static final List<String> STONE_STAIRS_SEEN = new ArrayList<>();

	private ClientStateRecorder() {
	}

	/** Only called on the client's render thread. */
	public static void onClientBlockSet(int x, int y, int z, BlockState state) {
		if (state.is(Blocks.STONE_STAIRS)) {
			String cause = StackWalker.getInstance().walk(frames -> frames
					.map(f -> f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1) + "." + f.getMethodName())
					.filter(f -> f.matches("(BlockItem\\.placeBlock|BlockStatePredictionHandler\\.endPredictionsUpTo|ClientPacketListener\\.handle.*|PolymerClientProtocolHandler.*)"))
					.findFirst().orElse("other"));
			STONE_STAIRS_SEEN.add("section pos " + x + "," + y + "," + z + " from " + cause);
		}
	}

	public static List<String> drain() {
		List<String> seen = List.copyOf(STONE_STAIRS_SEEN);
		STONE_STAIRS_SEEN.clear();
		return seen;
	}
}
