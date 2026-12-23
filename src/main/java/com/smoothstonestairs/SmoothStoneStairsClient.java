package com.smoothstonestairs;

import eu.pb4.polymer.networking.api.client.PolymerClientNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.nbt.IntTag;

/**
 * Runs only on clients. Tells servers (through Polymer's handshake) that this client has the mod,
 * so the server sends it the real block, and the smooth stone stairs item model instead of the vanilla
 * stone stairs one.
 */
public class SmoothStoneStairsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		PolymerClientNetworking.BEFORE_METADATA_SYNC.register(() -> {
			PolymerClientNetworking.setClientMetadata(SmoothStoneStairs.CLIENT_MARKER, IntTag.valueOf(1));
			PolymerClientNetworking.setClientMetadata(DirectBlocks.CLIENT_SUPPORT, DirectBlocks.clientSupport());
		});
	}
}
