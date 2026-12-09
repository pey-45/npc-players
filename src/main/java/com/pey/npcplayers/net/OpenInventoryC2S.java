package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Abre el inventario del NPC como un cofre de 5 filas. */
public record OpenInventoryC2S(String requestId, String name) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<OpenInventoryC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "open_inventory"));
	public static final StreamCodec<FriendlyByteBuf, OpenInventoryC2S> CODEC =
			CustomPacketPayload.codec(OpenInventoryC2S::write, OpenInventoryC2S::new);

	private OpenInventoryC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.name, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<OpenInventoryC2S> type() {
		return TYPE;
	}
}
