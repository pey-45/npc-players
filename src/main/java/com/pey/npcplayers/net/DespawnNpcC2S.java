package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Desconecta un NPC sin borrarlo. */
public record DespawnNpcC2S(String requestId, String name) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DespawnNpcC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "despawn_npc"));
	public static final StreamCodec<FriendlyByteBuf, DespawnNpcC2S> CODEC =
			CustomPacketPayload.codec(DespawnNpcC2S::write, DespawnNpcC2S::new);

	private DespawnNpcC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.name, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<DespawnNpcC2S> type() {
		return TYPE;
	}
}
