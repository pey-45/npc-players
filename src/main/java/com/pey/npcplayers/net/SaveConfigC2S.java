package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Guarda la configuración del servidor (solo operadores). */
public record SaveConfigC2S(String requestId, String configJson) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SaveConfigC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "save_config"));
	public static final StreamCodec<FriendlyByteBuf, SaveConfigC2S> CODEC =
			CustomPacketPayload.codec(SaveConfigC2S::write, SaveConfigC2S::new);

	private SaveConfigC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.configJson, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<SaveConfigC2S> type() {
		return TYPE;
	}
}
