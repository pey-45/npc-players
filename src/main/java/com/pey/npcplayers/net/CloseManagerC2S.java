package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Cierra el gestor de NPC. */
public record CloseManagerC2S(String requestId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CloseManagerC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "close_manager"));
	public static final StreamCodec<FriendlyByteBuf, CloseManagerC2S> CODEC =
			CustomPacketPayload.codec(CloseManagerC2S::write, CloseManagerC2S::new);

	private CloseManagerC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<CloseManagerC2S> type() {
		return TYPE;
	}
}
