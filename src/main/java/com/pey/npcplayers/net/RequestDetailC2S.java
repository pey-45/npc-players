package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Pide la definición completa de un NPC. */
public record RequestDetailC2S(String requestId, String name) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<RequestDetailC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "request_detail"));
	public static final StreamCodec<FriendlyByteBuf, RequestDetailC2S> CODEC =
			CustomPacketPayload.codec(RequestDetailC2S::write, RequestDetailC2S::new);

	private RequestDetailC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.name, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<RequestDetailC2S> type() {
		return TYPE;
	}
}
