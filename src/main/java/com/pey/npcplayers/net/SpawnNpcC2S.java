package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Hace aparecer un NPC en su posición guardada o en la del jugador. */
public record SpawnNpcC2S(String requestId, String name, boolean atPlayer) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SpawnNpcC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "spawn_npc"));
	public static final StreamCodec<FriendlyByteBuf, SpawnNpcC2S> CODEC =
			CustomPacketPayload.codec(SpawnNpcC2S::write, SpawnNpcC2S::new);

	private SpawnNpcC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING), input.readBoolean());
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.name, NpcNetwork.MAX_STRING);
		output.writeBoolean(this.atPlayer);
	}

	@Override
	public CustomPacketPayload.Type<SpawnNpcC2S> type() {
		return TYPE;
	}
}
