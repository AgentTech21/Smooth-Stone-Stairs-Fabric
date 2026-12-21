package com.smoothstonestairs.gametest;

import com.smoothstonestairs.SmoothStoneStairs;
import eu.pb4.polymer.core.api.block.PolymerBlockUtils;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import eu.pb4.polymer.core.api.utils.PolymerUtils;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SmoothStoneStairsGameTests {
	private static final Block BLOCK = SmoothStoneStairs.SMOOTH_STONE_STAIRS;
	private static final Item ITEM = SmoothStoneStairs.SMOOTH_STONE_STAIRS_ITEM;

	@GameTest
	public void registration(GameTestHelper helper) {
		helper.assertTrue(BuiltInRegistries.BLOCK.getKey(BLOCK).equals(SmoothStoneStairs.ID), "block id");
		helper.assertTrue(BuiltInRegistries.ITEM.getKey(ITEM).equals(SmoothStoneStairs.ID), "item id");
		helper.assertTrue(BLOCK.asItem() == ITEM, "block.asItem() should be our item");
		helper.assertTrue(BLOCK instanceof StairBlock, "should be a StairBlock");
		helper.assertTrue(BLOCK.getStateDefinition().getPossibleStates().size() == 80, "stairs have 80 states");
		helper.assertTrue(BLOCK.getDescriptionId().equals("block.smooth_stone_stairs.smooth_stone_stairs"), "block description id");
		helper.assertTrue(ITEM.getDescriptionId().equals("block.smooth_stone_stairs.smooth_stone_stairs"), "item uses block description id");
		// Polymer must treat both as server-only so vanilla clients aren't sent unknown registry entries
		helper.assertTrue(PolymerUtils.isServerOnly(BuiltInRegistries.BLOCK, BLOCK), "block is server-only for Polymer");
		helper.assertTrue(PolymerUtils.isServerOnly(BuiltInRegistries.ITEM, ITEM), "item is server-only for Polymer");
		helper.succeed();
	}

	@GameTest
	public void matchesSmoothStoneStats(GameTestHelper helper) {
		BlockState state = BLOCK.defaultBlockState();
		BlockState smooth = Blocks.SMOOTH_STONE.defaultBlockState();
		BlockPos pos = helper.absolutePos(BlockPos.ZERO);
		helper.assertTrue(state.getDestroySpeed(helper.getLevel(), pos) == 2.0F, "hardness 2.0, got " + state.getDestroySpeed(helper.getLevel(), pos));
		helper.assertTrue(BLOCK.getExplosionResistance() == 6.0F, "blast resistance 6.0, got " + BLOCK.getExplosionResistance());
		helper.assertTrue(state.requiresCorrectToolForDrops(), "requires correct tool");
		helper.assertTrue(state.getSoundType() == smooth.getSoundType(), "same sounds as smooth stone");
		helper.assertTrue(state.getMapColor(helper.getLevel(), pos) == smooth.getMapColor(helper.getLevel(), pos), "same map color");
		helper.assertTrue(state.instrument() == smooth.instrument(), "same note block instrument");
		helper.assertTrue(state.is(BlockTags.STAIRS), "in #minecraft:stairs");
		helper.assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE), "in #minecraft:mineable/pickaxe");
		helper.assertTrue(ITEM.getDefaultInstance().is(BlockItemTags.STAIRS.item()), "item in #minecraft:stairs");
		helper.assertTrue(new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state), "wooden pickaxe can harvest");
		helper.assertTrue(!new ItemStack(Items.WOODEN_AXE).isCorrectToolForDrops(state), "axe can't harvest");
		helper.succeed();
	}

	@GameTest
	public void vanillaClientsSeeMatchingStoneStairs(GameTestHelper helper) {
		PacketContext context = PacketContext.get();
		BlockPos pos = helper.absolutePos(BlockPos.ZERO);
		for (BlockState state : BLOCK.getStateDefinition().getPossibleStates()) {
			BlockState client = PolymerBlockUtils.getPolymerBlockState(state, context);
			helper.assertTrue(client.is(Blocks.STONE_STAIRS), "client block should be stone stairs, got " + client);
			helper.assertTrue(client.getValue(StairBlock.FACING) == state.getValue(StairBlock.FACING), "facing differs: " + state);
			helper.assertTrue(client.getValue(StairBlock.HALF) == state.getValue(StairBlock.HALF), "half differs: " + state);
			helper.assertTrue(client.getValue(StairBlock.SHAPE) == state.getValue(StairBlock.SHAPE), "shape differs: " + state);
			helper.assertTrue(client.getValue(StairBlock.WATERLOGGED) == state.getValue(StairBlock.WATERLOGGED), "waterlogged differs: " + state);
			// What the vanilla client predicts must match what the server simulates
			helper.assertTrue(!Shapes.joinIsNotEmpty(state.getCollisionShape(helper.getLevel(), pos), client.getCollisionShape(helper.getLevel(), pos), BooleanOp.NOT_SAME), "collision shape differs: " + state);
			helper.assertTrue(!Shapes.joinIsNotEmpty(state.getShape(helper.getLevel(), pos), client.getShape(helper.getLevel(), pos), BooleanOp.NOT_SAME), "outline shape differs: " + state);
		}

		ItemStack clientStack = PolymerItemUtils.getPolymerItemStack(new ItemStack(ITEM, 7), context, helper.getLevel().registryAccess());
		helper.assertTrue(clientStack.is(Items.STONE_STAIRS), "client item should be stone stairs, got " + clientStack);
		helper.assertTrue(clientStack.getCount() == 7, "stack count kept");
		// A vanilla client must be told to use the vanilla stone stairs model, or it renders a missing-texture cube
		Identifier vanillaModel = Items.STONE_STAIRS.components().get(DataComponents.ITEM_MODEL);
		helper.assertTrue(vanillaModel != null && vanillaModel.equals(clientStack.get(DataComponents.ITEM_MODEL)),
				"vanilla client item model should be " + vanillaModel + ", got " + clientStack.get(DataComponents.ITEM_MODEL));
		helper.assertTrue(!clientStack.getComponentsPatch().split().added().stream().anyMatch(c -> c.type() == DataComponents.ITEM_MODEL),
				"no item model override should be sent to vanilla clients");
		Component name = clientStack.get(DataComponents.ITEM_NAME);
		helper.assertTrue(name != null && name.getContents() instanceof TranslatableContents t
				&& t.getKey().equals("block.smooth_stone_stairs.smooth_stone_stairs")
				&& "Smooth Stone Stairs".equals(t.getFallback()), "client item name should fall back to 'Smooth Stone Stairs', got " + name);
		helper.succeed();
	}

	@GameTest
	public void placesAndConnectsLikeVanillaStairs(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos floor = new BlockPos(1, 0, 1);
		helper.setBlock(floor, Blocks.STONE);
		helper.setBlock(floor.east(), Blocks.STONE);
		helper.setBlock(floor.north(), Blocks.STONE);

		// Placed by actually using the item, like a player would
		ItemStack stack = new ItemStack(ITEM, 3);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
		helper.placeAt(player, stack, floor, Direction.UP);
		BlockPos placed = floor.above();
		helper.assertTrue(helper.getBlockState(placed).is(BLOCK), "placing the item should place the block, got " + helper.getBlockState(placed));
		helper.assertTrue(stack.getCount() == 2, "placing should use one item");

		// Corner connection: two stairs at right angles form an outer corner, same as vanilla
		helper.setBlock(placed, BLOCK.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		helper.setBlock(placed.north(), BLOCK.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
		BlockState expected = Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
		BlockPos vanillaPos = new BlockPos(4, 1, 1);
		helper.setBlock(vanillaPos.below(), Blocks.STONE);
		helper.setBlock(vanillaPos.below().north(), Blocks.STONE);
		helper.setBlock(vanillaPos, Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		helper.setBlock(vanillaPos.north(), expected);
		// The first stair of each pair gets its shape recomputed by the neighbour update
		StairsShape vanillaShape = helper.getBlockState(vanillaPos).getValue(StairBlock.SHAPE);
		StairsShape ourShape = helper.getBlockState(placed).getValue(StairBlock.SHAPE);
		helper.assertTrue(vanillaShape != StairsShape.STRAIGHT, "test setup should create a corner, got " + vanillaShape);
		helper.assertTrue(ourShape == vanillaShape, "corner shape should match vanilla: ours " + ourShape + ", vanilla " + vanillaShape);
		helper.succeed();
	}

	@GameTest
	public void dropsItselfOnlyWithPickaxe(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(BlockPos.ZERO);
		BlockState state = BLOCK.defaultBlockState();
		List<ItemStack> withPickaxe = Block.getDrops(state, helper.getLevel(), pos, null, null, new ItemStack(Items.WOODEN_PICKAXE));
		helper.assertTrue(withPickaxe.size() == 1 && withPickaxe.get(0).is(ITEM) && withPickaxe.get(0).getCount() == 1, "pickaxe should drop 1 stair, got " + withPickaxe);

		// Real break by a survival player with bare hands: requiresCorrectToolForDrops means no drop
		BlockPos rel = new BlockPos(2, 1, 2);
		helper.setBlock(rel, state);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.assertTrue(!player.hasCorrectToolForDrops(state), "bare hand should not be the correct tool");
		helper.succeed();
	}

	@GameTest
	public void recipesWork(GameTestHelper helper) {
		var recipes = helper.getLevel().getServer().getRecipeManager();

		// 3x3 crafting grid, stair pattern of smooth stone -> 4 stairs, found through normal recipe lookup
		ItemStack s = new ItemStack(Items.SMOOTH_STONE);
		ItemStack e = ItemStack.EMPTY;
		CraftingInput grid = CraftingInput.of(3, 3, List.of(
				s.copy(), e, e,
				s.copy(), s.copy(), e,
				s.copy(), s.copy(), s.copy()));
		var crafting = recipes.getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel());
		helper.assertTrue(crafting.isPresent(), "no crafting recipe matched the stair pattern");
		ItemStack crafted = crafting.get().value().assemble(grid);
		helper.assertTrue(crafted.is(ITEM) && crafted.getCount() == 4, "crafting should give 4 stairs, got " + crafted);

		// Stonecutter: 1 smooth stone -> 1 stair (alongside vanilla's smooth stone slab recipe)
		SingleRecipeInput cutterInput = new SingleRecipeInput(new ItemStack(Items.SMOOTH_STONE));
		List<ItemStack> cutterResults = new ArrayList<>();
		for (RecipeHolder<?> holder : recipes.getRecipes()) {
			if (holder.value() instanceof StonecutterRecipe cutter && cutter.matches(cutterInput, helper.getLevel())) {
				cutterResults.add(cutter.assemble(cutterInput));
			}
		}
		helper.assertTrue(cutterResults.stream().anyMatch(r -> r.is(ITEM) && r.getCount() == 1), "stonecutter should offer 1 stair, got " + cutterResults);
		helper.assertTrue(cutterResults.stream().anyMatch(r -> r.is(Items.SMOOTH_STONE_SLAB)), "vanilla slab recipe should still be there");

		// Recipe-book unlock advancements loaded
		for (String path : List.of("recipes/building_blocks/smooth_stone_stairs", "recipes/building_blocks/smooth_stone_stairs_from_smooth_stone_stonecutting")) {
			helper.assertTrue(helper.getLevel().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(SmoothStoneStairs.MOD_ID, path)) != null, "missing advancement " + path);
		}
		for (String path : List.of("smooth_stone_stairs", "smooth_stone_stairs_from_smooth_stone_stonecutting")) {
			Optional<RecipeHolder<?>> r = recipes.byKey(ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(SmoothStoneStairs.MOD_ID, path)));
			helper.assertTrue(r.isPresent(), "missing recipe " + path);
		}
		helper.succeed();
	}
}
