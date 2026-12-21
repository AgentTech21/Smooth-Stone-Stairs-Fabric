package com.smoothstonestairs;

import eu.pb4.polymer.core.api.block.PolymerBlock;
import eu.pb4.polymer.core.api.utils.PolymerClientDecoded;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A normal vanilla {@link StairBlock} on the server.
 * <p>
 * Vanilla clients are sent {@code minecraft:stone_stairs} with the same facing, half, shape and
 * waterlogged values, so collision, placement and corner connections match exactly.
 * <p>
 * Clients that have Polymer and this mod installed decode the real block instead
 * ({@link PolymerClientDecoded}) and render it with the smooth stone model shipped in this jar.
 */
public class SmoothStoneStairsBlock extends StairBlock implements PolymerBlock, PolymerClientDecoded {
	public SmoothStoneStairsBlock(BlockState baseState, Properties properties) {
		super(baseState, properties);
	}

	@Override
	public BlockState getPolymerBlockState(BlockState state, @Nullable PacketContext context) {
		return Blocks.STONE_STAIRS.withPropertiesOf(state);
	}
}
