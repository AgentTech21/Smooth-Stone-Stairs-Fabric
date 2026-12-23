package com.smoothstonestairs.gametest;

import com.smoothstonestairs.DirectBlocks;
import com.smoothstonestairs.SmoothStoneStairs;
import eu.pb4.polymer.core.impl.ClientMetadataKeys;
import eu.pb4.polymer.networking.api.server.PolymerServerNetworking;
import eu.pb4.polymer.networking.impl.ExtConnection;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.shorts.ShortArraySet;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/** What is really written to the network for each kind of client. */
public class DirectBlocksGameTests {
	private static final List<BlockState> STATES = SmoothStoneStairs.SMOOTH_STONE_STAIRS.getStateDefinition().getPossibleStates();
	/** Polymer's blocks come after all others, so the ids before them are exactly what a vanilla client has. */
	private static final int VANILLA_BITS = Mth.ceillog2(DirectBlocks.firstStateId());

	@GameTest
	public void singleBlockUpdates(GameTestHelper helper) {
		for (BlockState state : STATES) {
			check(helper, moddedClient(), sendSingle(helper, moddedClient(), state), state, "modded client");
			BlockState standIn = Blocks.STONE_STAIRS.withPropertiesOf(state);
			check(helper, vanillaClient(), sendSingle(helper, vanillaClient(), state), standIn, "vanilla client");
			check(helper, oldModClient(), sendSingle(helper, oldModClient(), state), standIn, "client with mod 1.0.0");
			check(helper, otherVersionClient(), sendSingle(helper, otherVersionClient(), state), standIn, "client on another Minecraft version");
		}
		// Other blocks are left alone
		check(helper, moddedClient(), sendSingle(helper, moddedClient(), Blocks.STONE_STAIRS.defaultBlockState()), Blocks.STONE_STAIRS.defaultBlockState(), "real stone stairs");
		helper.succeed();
	}

	@GameTest
	public void sectionUpdates(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
		BlockState state = STATES.get(37);
		helper.getLevel().setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		var section = helper.getLevel().getChunkAt(pos).getSection(helper.getLevel().getSectionIndex(pos.getY()));
		var packet = new ClientboundSectionBlocksUpdatePacket(SectionPos.of(pos), new ShortArraySet(new short[]{SectionPos.sectionRelativePos(pos)}), section);
		for (boolean modded : new boolean[]{true, false}) {
			Connection client = modded ? moddedClient() : vanillaClient();
			RegistryFriendlyByteBuf buf = write(helper, client, b -> ClientboundSectionBlocksUpdatePacket.STREAM_CODEC.encode(b, packet));
			SectionPos.STREAM_CODEC.decode(buf);
			helper.assertTrue(buf.readVarInt() == 1, "one change");
			int id = (int) (buf.readVarLong() >>> 12);
			check(helper, client, id, modded ? state : Blocks.STONE_STAIRS.withPropertiesOf(state), modded ? "modded client" : "vanilla client");
		}
		helper.succeed();
	}

	@GameTest
	public void breakParticles(GameTestHelper helper) {
		var packet = new ClientboundLevelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, BlockPos.ZERO, Block.getId(STATES.get(5)), false);
		for (boolean modded : new boolean[]{true, false}) {
			Connection client = modded ? moddedClient() : vanillaClient();
			RegistryFriendlyByteBuf buf = write(helper, client, b -> ClientboundLevelEventPacket.STREAM_CODEC.encode(b, packet));
			buf.readInt();
			buf.readBlockPos();
			// Ids of vanilla blocks are the same on every client
			check(helper, client, buf.readInt(), modded ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.STONE_STAIRS.withPropertiesOf(STATES.get(5)), modded ? "modded client" : "vanilla client");
		}
		helper.succeed();
	}

	/** Chunk sections, with few different blocks (small palette) and with very many (global palette, raw ids). */
	@GameTest
	public void chunkSections(GameTestHelper helper) {
		for (boolean global : new boolean[]{false, true}) {
			PalettedContainer<BlockState> original = section(global);
			for (String who : List.of("modded", "vanilla", "small")) {
				Connection client = switch (who) {
					case "modded" -> moddedClient();
					case "vanilla" -> vanillaClient();
					// Its block list is too small to have ids as high as the server's id for our stairs
					default -> client(tag -> tag.putInt("state_bits", 31 - Integer.numberOfLeadingZeros(DirectBlocks.firstStateId())));
				};
				boolean expectReal = who.equals("modded") || who.equals("small") && !global;
				RegistryFriendlyByteBuf buf = write(helper, client, original::write);
				helper.assertTrue(buf.getByte(0) > 8 == global, "test setup, palette bits: " + buf.getByte(0));
				IntFunction<BlockState> received = global ? readRawIds(buf, client) : readPalette(buf);
				for (int i = 0; i < 4096; i++) {
					BlockState sent = original.get(i & 15, i >> 8, i >> 4 & 15);
					BlockState got = received.apply(i);
					BlockState expected = !expectReal && sent.is(SmoothStoneStairs.SMOOTH_STONE_STAIRS) ? Blocks.STONE_STAIRS.withPropertiesOf(sent) : sent;
					helper.assertTrue(got == expected, who + " client, global palette " + global + ": expected " + expected + ", got " + got);
				}
			}
		}
		helper.succeed();
	}

	/** The server has extra blocks from other mods, so its ids for our stairs are higher than the client's. */
	@GameTest
	public void translatesDifferentIds(GameTestHelper helper) {
		int local = DirectBlocks.firstStateId();
		for (int shift : new int[]{0, 13, 80, 1000, -40}) {
			SimpleBitStorage storage = new SimpleBitStorage(17, 4096);
			int stone = Block.getId(Blocks.STONE.defaultBlockState());
			for (int i = 0; i < 4096; i++) {
				storage.set(i, i % 2 == 0 ? stone : local + shift + i / 2 % 80);
			}
			DirectBlocks.toLocalIds(storage, local + shift);
			for (int i = 0; i < 4096; i++) {
				int expected = i % 2 == 0 ? stone : local + i / 2 % 80;
				helper.assertTrue(storage.get(i) == expected, "shift " + shift + ", entry " + i + ": expected " + expected + ", got " + storage.get(i));
			}
		}
		// The id maths above relies on the states being numbered in order
		for (int i = 0; i < STATES.size(); i++) {
			helper.assertTrue(Block.getId(STATES.get(i)) == local + i, "state ids should be consecutive");
		}
		helper.succeed();
	}

	private static IntFunction<BlockState> readPalette(RegistryFriendlyByteBuf buf) {
		PalettedContainer<BlockState> section = new PalettedContainer<>(Blocks.AIR.defaultBlockState(), Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY));
		section.read(buf);
		return i -> section.get(i & 15, i >> 8, i >> 4 & 15);
	}

	/** Reads ids at the size the client asked for, which isn't always this server's own size. */
	private static IntFunction<BlockState> readRawIds(RegistryFriendlyByteBuf buf, Connection client) {
		IntTag clientBits = PolymerServerNetworking.getMetadata(client, ClientMetadataKeys.BLOCKSTATE_BITS, IntTag.TYPE);
		SimpleBitStorage storage = new SimpleBitStorage(clientBits == null ? VANILLA_BITS : clientBits.intValue(), 4096);
		buf.readByte();
		buf.readFixedSizeLongArray(storage.getRaw());
		return i -> Block.stateById(storage.get(i));
	}

	private static PalettedContainer<BlockState> section(boolean global) {
		PalettedContainer<BlockState> section = new PalettedContainer<>(Blocks.AIR.defaultBlockState(), Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY));
		List<BlockState> others = Blocks.NOTE_BLOCK.getStateDefinition().getPossibleStates();
		for (int i = 0; i < 4096; i++) {
			section.set(i & 15, i >> 8, i >> 4 & 15, i % 3 == 0 ? STATES.get(i / 3 % 80) : others.get(global ? i % others.size() : 0));
		}
		return section;
	}

	private static int sendSingle(GameTestHelper helper, Connection client, BlockState state) {
		RegistryFriendlyByteBuf buf = write(helper, client, b -> ClientboundBlockUpdatePacket.STREAM_CODEC.encode(b, new ClientboundBlockUpdatePacket(BlockPos.ZERO, state)));
		buf.readBlockPos();
		return buf.readVarInt();
	}

	private static void check(GameTestHelper helper, Connection client, int id, BlockState expected, String who) {
		helper.assertTrue(id == Block.getId(expected), who + " should be sent " + expected + ", got " + Block.stateById(id));
	}

	private static RegistryFriendlyByteBuf write(GameTestHelper helper, Connection client, Consumer<RegistryFriendlyByteBuf> writer) {
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
		PacketContext.runWithContext(client, () -> writer.accept(buf));
		return buf;
	}

	private static Connection vanillaClient() {
		return new Connection(PacketFlow.SERVERBOUND);
	}

	private static Connection oldModClient() {
		Connection connection = vanillaClient();
		ExtConnection.of(connection).polymerNet$getMetadataMap().put(SmoothStoneStairs.CLIENT_MARKER, IntTag.valueOf(1));
		return connection;
	}

	private static Connection moddedClient() {
		return client(tag -> { });
	}

	private static Connection otherVersionClient() {
		return client(tag -> tag.putInt("protocol", 1));
	}

	private static Connection client(Consumer<CompoundTag> changes) {
		Connection connection = oldModClient();
		CompoundTag support = DirectBlocks.clientSupport();
		changes.accept(support);
		ExtConnection.of(connection).polymerNet$getMetadataMap().put(DirectBlocks.CLIENT_SUPPORT, support);
		ExtConnection.of(connection).polymerNet$getMetadataMap().put(ClientMetadataKeys.BLOCKSTATE_BITS, IntTag.valueOf(support.getIntOr("state_bits", 0)));
		return connection;
	}
}
