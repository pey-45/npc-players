package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Abre el gestor de NPC. */
public record OpenManagerC2S(String requestId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<OpenManagerC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "open_manager"));
	public static final StreamCodec<FriendlyByteBuf, OpenManagerC2S> CODEC =
			CustomPacketPayload.codec(OpenManagerC2S::write, OpenManagerC2S::new);

	private OpenManagerC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<OpenManagerC2S> type() {
		return TYPE;
	}
}
