package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Borra un NPC. */
public record DeleteNpcC2S(String requestId, String name) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DeleteNpcC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "delete_npc"));
	public static final StreamCodec<FriendlyByteBuf, DeleteNpcC2S> CODEC =
			CustomPacketPayload.codec(DeleteNpcC2S::write, DeleteNpcC2S::new);

	private DeleteNpcC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.name, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<DeleteNpcC2S> type() {
		return TYPE;
	}
}
