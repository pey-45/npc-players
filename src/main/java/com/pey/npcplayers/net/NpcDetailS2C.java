package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Definición completa para el editor y los índices de pasos no disponibles. */
public record NpcDetailS2C(String definitionJson, String unavailableStepsJson) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<NpcDetailS2C> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "npc_detail"));
	public static final StreamCodec<FriendlyByteBuf, NpcDetailS2C> CODEC =
			CustomPacketPayload.codec(NpcDetailS2C::write, NpcDetailS2C::new);

	private NpcDetailS2C(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.definitionJson, NpcNetwork.MAX_STRING);
		output.writeUtf(this.unavailableStepsJson, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<NpcDetailS2C> type() {
		return TYPE;
	}
}
