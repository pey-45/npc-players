package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Lista completa del gestor y configuración, ya resuelta a JSON. */
public record NpcListS2C(String json) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<NpcListS2C> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "npc_list"));
	public static final StreamCodec<FriendlyByteBuf, NpcListS2C> CODEC =
			CustomPacketPayload.codec(NpcListS2C::write, NpcListS2C::new);

	private NpcListS2C(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.json, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<NpcListS2C> type() {
		return TYPE;
	}
}
