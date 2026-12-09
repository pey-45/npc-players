package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Resultado de una petición con {@link #requestId} y errores de validación en JSON. */
public record ResultS2C(String requestId, boolean ok, String errorsJson) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ResultS2C> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "result"));
	public static final StreamCodec<FriendlyByteBuf, ResultS2C> CODEC =
			CustomPacketPayload.codec(ResultS2C::write, ResultS2C::new);

	private ResultS2C(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readBoolean(), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeBoolean(this.ok);
		output.writeUtf(this.errorsJson, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<ResultS2C> type() {
		return TYPE;
	}
}
