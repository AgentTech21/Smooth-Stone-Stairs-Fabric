package com.smoothstonestairs.gametest.mixin;

import com.smoothstonestairs.gametest.ClientStateRecorder;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every block change in a client chunk goes through here: predictions, server updates and Polymer's own. */
@Mixin(LevelChunkSection.class)
public class LevelChunkSectionMixin {
	@Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("HEAD"))
	private void recordClientBlock(int x, int y, int z, BlockState state, boolean checkThreading, CallbackInfoReturnable<BlockState> cir) {
		// The test's dedicated server shares this JVM, so only look at the client's own thread
		if (Minecraft.getInstance() != null && Minecraft.getInstance().isSameThread()) {
			ClientStateRecorder.onClientBlockSet(x, y, z, state);
		}
	}
}
