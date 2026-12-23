package com.smoothstonestairs.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.smoothstonestairs.DirectBlocks;
import net.minecraft.core.IdMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.GlobalPalette;
import net.minecraft.world.level.chunk.Palette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Lets {@link DirectBlocks} know when a block section is being written with raw ids instead of a small palette. */
@Mixin(targets = "net.minecraft.world.level.chunk.PalettedContainer$Data")
abstract class PalettedContainerDataMixin<T> {
	@Shadow
	public abstract Palette<T> palette();

	@WrapMethod(method = "write")
	private void smoothStoneStairs$markGlobalPalette(FriendlyByteBuf buffer, IdMap<T> globalMap, Operation<Void> original) {
		if (globalMap == Block.BLOCK_STATE_REGISTRY && this.palette() instanceof GlobalPalette<T>) {
			ScopedValue.where(DirectBlocks.WRITING_GLOBAL_PALETTE, true).run(() -> original.call(buffer, globalMap));
		} else {
			original.call(buffer, globalMap);
		}
	}
}
