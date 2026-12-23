package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Pide una secuencia completa; {@code sequence} vacío es la elegida. */
public record RequestSequenceC2S(String requestId, String npc, String sequence) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<RequestSequenceC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "request_sequence"));
	public static final StreamCodec<FriendlyByteBuf, RequestSequenceC2S> CODEC =
			CustomPacketPayload.codec(RequestSequenceC2S::write, RequestSequenceC2S::new);

	private RequestSequenceC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.npc, NpcNetwork.MAX_STRING);
		output.writeUtf(this.sequence, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<RequestSequenceC2S> type() {
		return TYPE;
	}
}
