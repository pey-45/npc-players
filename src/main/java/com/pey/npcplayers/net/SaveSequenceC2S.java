package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Guarda los pasos y la repetición de una secuencia. */
public record SaveSequenceC2S(String requestId, String npc, String sequence, String sequenceJson) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SaveSequenceC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "save_sequence"));
	public static final StreamCodec<FriendlyByteBuf, SaveSequenceC2S> CODEC =
			CustomPacketPayload.codec(SaveSequenceC2S::write, SaveSequenceC2S::new);

	private SaveSequenceC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_LARGE));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.npc, NpcNetwork.MAX_STRING);
		output.writeUtf(this.sequence, NpcNetwork.MAX_STRING);
		output.writeUtf(this.sequenceJson, NpcNetwork.MAX_LARGE);
	}

	@Override
	public CustomPacketPayload.Type<SaveSequenceC2S> type() {
		return TYPE;
	}
}
