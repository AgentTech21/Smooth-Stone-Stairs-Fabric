package com.smoothstonestairs;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.AABB;

public class SmoothStoneStairs implements ModInitializer {
	public static final String MOD_ID = "smooth_stone_stairs";

	public static final Identifier ID = Identifier.fromNamespaceAndPath(MOD_ID, "smooth_stone_stairs");
	public static final ResourceKey<Block> BLOCK_KEY = ResourceKey.create(Registries.BLOCK, ID);
	public static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ID);
	/** Sent by clients that have this mod, through Polymer's handshake metadata. */
	public static final Identifier CLIENT_MARKER = Identifier.fromNamespaceAndPath(MOD_ID, "installed");

	/** Copy of vanilla's private Blocks.NEAR_PLANE_INTERSECTS_OUTLINE, used by every vanilla stair. */
	private static final BlockBehaviour.StateArgumentPredicate<AABB> NEAR_PLANE_INTERSECTS_OUTLINE = (state, level, pos, nearPlaneBox) -> {
		for (AABB outlineBox : state.getOcclusionShape().toAabbs()) {
			if (outlineBox.move(pos).intersects(nearPlaneBox)) {
				return true;
			}
		}
		return false;
	};

	// Built exactly like vanilla's stone-type stairs (Blocks.registerLegacyStair): stats copied from smooth stone
	// (hardness 2.0, blast resistance 6.0, needs a pickaxe to drop), base state = smooth stone.
	public static final Block SMOOTH_STONE_STAIRS = Registry.register(BuiltInRegistries.BLOCK, BLOCK_KEY,
			new SmoothStoneStairsBlock(Blocks.SMOOTH_STONE.defaultBlockState(),
					BlockBehaviour.Properties.ofLegacyCopy(Blocks.SMOOTH_STONE)
							.isViewBlocking(NEAR_PLANE_INTERSECTS_OUTLINE)
							.setId(BLOCK_KEY)));

	// Built like vanilla's Items.registerBlock.
	public static final BlockItem SMOOTH_STONE_STAIRS_ITEM = registerBlockItem();

	private static BlockItem registerBlockItem() {
		BlockItem item = new SmoothStoneStairsItem(SMOOTH_STONE_STAIRS, new Item.Properties()
				.useBlockDescriptionPrefix()
				.requiredFeatures(SMOOTH_STONE_STAIRS.requiredFeatures())
				.setId(ITEM_KEY));
		item.registerBlocks(Item.BY_BLOCK, item);
		return Registry.register(BuiltInRegistries.ITEM, ITEM_KEY, item);
	}

	@Override
	public void onInitialize() {
		DirectBlocks.init();

		// Same spot vanilla would use: smooth stone, smooth stone stairs, smooth stone slab.
		// Only visible to clients that have this mod; vanilla clients build their own creative tabs.
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS)
				.register(output -> output.insertAfter(Items.SMOOTH_STONE, SMOOTH_STONE_STAIRS_ITEM));
	}
}
