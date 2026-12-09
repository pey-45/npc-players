package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Crea o edita un NPC. {@code originalName} vacío significa que es nuevo. */
public record SaveNpcC2S(String requestId, String originalName, String definitionJson) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SaveNpcC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "save_npc"));
	public static final StreamCodec<FriendlyByteBuf, SaveNpcC2S> CODEC =
			CustomPacketPayload.codec(SaveNpcC2S::write, SaveNpcC2S::new);

	private SaveNpcC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.originalName, NpcNetwork.MAX_STRING);
		output.writeUtf(this.definitionJson, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<SaveNpcC2S> type() {
		return TYPE;
	}
}
