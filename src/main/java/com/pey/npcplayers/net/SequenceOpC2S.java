package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Gestiona una secuencia: create, rename, duplicate, delete o select. {@code arg} es el nombre nuevo. */
public record SequenceOpC2S(String requestId, String npc, String op, String sequence, String arg) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SequenceOpC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "sequence_op"));
	public static final StreamCodec<FriendlyByteBuf, SequenceOpC2S> CODEC =
			CustomPacketPayload.codec(SequenceOpC2S::write, SequenceOpC2S::new);

	private SequenceOpC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.npc, NpcNetwork.MAX_STRING);
		output.writeUtf(this.op, NpcNetwork.MAX_STRING);
		output.writeUtf(this.sequence, NpcNetwork.MAX_STRING);
		output.writeUtf(this.arg, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<SequenceOpC2S> type() {
		return TYPE;
	}
}
