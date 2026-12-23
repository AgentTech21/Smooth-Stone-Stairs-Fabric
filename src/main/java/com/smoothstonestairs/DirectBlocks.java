package com.smoothstonestairs;

import eu.pb4.polymer.networking.api.server.PolymerServerNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.Connection;
import net.minecraft.resources.Identifier;
import net.minecraft.util.BitStorage;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Sends the real smooth stone stairs, instead of the stone stairs stand-in, to clients that have this mod.
 * <p>
 * Polymer on its own sends everyone the stand-in, then follows up with a second packet naming the real block.
 * Until that packet arrives the client shows stone stairs, and if it is handled too early or doesn't cause a
 * redraw, the stone stairs stay. Naming the real block in the first packet leaves nothing to correct.
 * <p>
 * Block state ids can differ between server and client, because other mods may add blocks on one side only.
 * Polymer already translates the server's ids on the client, except in chunk sections with more than 256
 * different block states (a "global palette"); {@link #toLocalIds} covers those.
 */
public final class DirectBlocks {
	/** Client to server: this client can be sent the real block. */
	public static final Identifier CLIENT_SUPPORT = Identifier.fromNamespaceAndPath(SmoothStoneStairs.MOD_ID, "direct_blocks");
	/** Server to client: the server's id for the first of the stairs' block states. The rest follow it in order. */
	public static final Identifier FIRST_STATE_ID = Identifier.fromNamespaceAndPath(SmoothStoneStairs.MOD_ID, "first_state_id");

	/** Set while writing a global palette section, where ids have to fit in the number of bits the client uses. */
	public static final ScopedValue<Boolean> WRITING_GLOBAL_PALETTE = ScopedValue.newInstance();

	private static final String PROTOCOL = "protocol";
	private static final String STATE_BITS = "state_bits";

	private DirectBlocks() {
	}

	static void init() {
		ServerLifecycleEvents.SERVER_STARTING.register(server ->
				PolymerServerNetworking.setServerMetadata(FIRST_STATE_ID, IntTag.valueOf(firstStateId())));
	}

	/** What a client with this mod tells the server about itself. */
	public static CompoundTag clientSupport() {
		CompoundTag tag = new CompoundTag();
		tag.putInt(PROTOCOL, SharedConstants.getProtocolVersion());
		tag.putInt(STATE_BITS, Mth.ceillog2(Block.BLOCK_STATE_REGISTRY.size()));
		return tag;
	}

	static boolean canSend(BlockState state, @Nullable PacketContext context) {
		Connection connection = context == null ? null : context.orElse(PacketContext.CONNECTION, null);
		if (connection == null) {
			return false;
		}
		CompoundTag client = PolymerServerNetworking.getMetadata(connection, CLIENT_SUPPORT, CompoundTag.TYPE);
		// Polymer only translates ids between identical protocol versions
		if (client == null || client.getIntOr(PROTOCOL, -1) != SharedConstants.getProtocolVersion()) {
			return false;
		}
		// An id too big for the client can't be written there. Polymer's follow-up packet still corrects these.
		return !WRITING_GLOBAL_PALETTE.orElse(false) || Block.getId(state) < 1 << client.getIntOr(STATE_BITS, 0);
	}

	/** Changes the server's ids for the stairs into this client's ids, in the raw data of a global palette section. */
	public static void toLocalIds(BitStorage storage, int serverFirstId) {
		int localFirstId = firstStateId();
		if (serverFirstId == localFirstId) {
			return;
		}
		int count = states().size();
		for (int i = 0; i < storage.getSize(); i++) {
			int offset = storage.get(i) - serverFirstId;
			if (offset >= 0 && offset < count) {
				storage.set(i, localFirstId + offset);
			}
		}
	}

	public static int firstStateId() {
		return Block.getId(states().getFirst());
	}

	private static List<BlockState> states() {
		return SmoothStoneStairs.SMOOTH_STONE_STAIRS.getStateDefinition().getPossibleStates();
	}
}
