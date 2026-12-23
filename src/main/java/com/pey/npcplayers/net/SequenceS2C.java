package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Secuencia completa para el editor y los índices de sus pasos no disponibles. */
public record SequenceS2C(String requestId, String npc, String sequenceJson, String unavailableStepsJson) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SequenceS2C> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "sequence"));
	public static final StreamCodec<FriendlyByteBuf, SequenceS2C> CODEC =
			CustomPacketPayload.codec(SequenceS2C::write, SequenceS2C::new);

	private SequenceS2C(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_LARGE),
				input.readUtf(NpcNetwork.MAX_LARGE));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.npc, NpcNetwork.MAX_STRING);
		output.writeUtf(this.sequenceJson, NpcNetwork.MAX_LARGE);
		output.writeUtf(this.unavailableStepsJson, NpcNetwork.MAX_LARGE);
	}

	@Override
	public CustomPacketPayload.Type<SequenceS2C> type() {
		return TYPE;
	}
}
