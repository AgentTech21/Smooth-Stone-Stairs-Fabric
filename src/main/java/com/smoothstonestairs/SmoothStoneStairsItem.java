package com.smoothstonestairs;

import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.core.api.utils.PolymerClientDecoded;
import eu.pb4.polymer.networking.api.server.PolymerServerNetworking;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * Every client is sent a stone stairs item stack, named "Smooth Stone Stairs".
 * <p>
 * Clients with this mod (they announce it through Polymer's handshake, see {@link SmoothStoneStairsClient})
 * also get this mod's item model on that stack, so they see smooth stone stairs. Vanilla clients get no model
 * override, so they render the vanilla stone stairs model instead of a missing-texture cube.
 */
public class SmoothStoneStairsItem extends BlockItem implements PolymerItem, PolymerClientDecoded {
	public SmoothStoneStairsItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public Item getPolymerItem(ItemStack itemStack, PacketContext context) {
		return Items.STONE_STAIRS;
	}

	@Override
	public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context, HolderLookup.Provider lookup) {
		// null = Polymer uses the stone stairs item's own (vanilla) model
		return clientHasMod(context) ? PolymerItem.super.getPolymerItemModel(stack, context, lookup) : null;
	}

	static boolean clientHasMod(@Nullable PacketContext context) {
		Connection connection = context == null ? null : context.orElse(PacketContext.CONNECTION, null);
		if (connection == null) {
			return false;
		}
		IntTag marker = PolymerServerNetworking.getMetadata(connection, SmoothStoneStairs.CLIENT_MARKER, IntTag.TYPE);
		return marker != null && marker.intValue() >= 1;
	}

	@Override
	public ItemStack getPolymerItemStack(ItemStack itemStack, TooltipFlag tooltipType, PacketContext context, HolderLookup.Provider lookup) {
		ItemStack out = PolymerItem.super.getPolymerItemStack(itemStack, tooltipType, context, lookup);
		// Vanilla clients don't have this mod's language file, so give them an English fallback
		// instead of the raw translation key. Clients that have the lang entry still translate it.
		out.set(DataComponents.ITEM_NAME, Component.translatableWithFallback(this.getDescriptionId(), "Smooth Stone Stairs"));
		return out;
	}
}
