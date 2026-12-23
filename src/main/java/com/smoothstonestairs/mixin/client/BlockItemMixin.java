package com.smoothstonestairs.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.smoothstonestairs.SmoothStoneStairs;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The client shows a placed block straight away, before the server answers. The item it holds is Polymer's
 * stone stairs stand-in, so without this it would show stone stairs until the answer arrives.
 */
@Mixin(BlockItem.class)
abstract class BlockItemMixin {
	@ModifyReturnValue(method = "getPlacementState", at = @At("RETURN"))
	private @Nullable BlockState smoothStoneStairs$predictRealBlock(@Nullable BlockState state, BlockPlaceContext context) {
		if (state != null && state.is(Blocks.STONE_STAIRS) && context.getLevel().isClientSide()
				&& SmoothStoneStairs.ID.equals(PolymerItemUtils.getPolymerIdentifier(context.getItemInHand()))) {
			return SmoothStoneStairs.SMOOTH_STONE_STAIRS.withPropertiesOf(state);
		}
		return state;
	}
}
