package com.smoothstonestairs.mixin.client;

import com.smoothstonestairs.DirectBlocks;
import eu.pb4.polymer.networking.api.client.PolymerClientNetworking;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.GlobalPalette;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sections with a global palette hold the server's raw block state ids, which Polymer doesn't translate. */
@Mixin(PalettedContainer.class)
abstract class PalettedContainerMixin<T> {
	@Shadow
	private volatile PalettedContainer.Data<T> data;
	@Shadow
	@Final
	private Strategy<T> strategy;

	@Inject(method = "read", at = @At("TAIL"))
	private void smoothStoneStairs$translateIds(FriendlyByteBuf buffer, CallbackInfo ci) {
		if (this.strategy.globalMap() == Block.BLOCK_STATE_REGISTRY && this.data.palette() instanceof GlobalPalette<T>) {
			IntTag serverFirstId = PolymerClientNetworking.getMetadata(DirectBlocks.FIRST_STATE_ID, IntTag.TYPE);
			if (serverFirstId != null) {
				DirectBlocks.toLocalIds(this.data.storage(), serverFirstId.intValue());
			}
		}
	}
}
