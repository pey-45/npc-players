package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Controla la secuencia de un NPC: start, pause, resume o cancel. */
public record ControlC2S(String requestId, String name, String op) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ControlC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "control"));
	public static final StreamCodec<FriendlyByteBuf, ControlC2S> CODEC =
			CustomPacketPayload.codec(ControlC2S::write, ControlC2S::new);

	private ControlC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.name, NpcNetwork.MAX_STRING);
		output.writeUtf(this.op, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<ControlC2S> type() {
		return TYPE;
	}
}
