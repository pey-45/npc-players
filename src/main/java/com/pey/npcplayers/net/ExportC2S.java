package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Pide la plantilla exportada de un NPC. */
public record ExportC2S(String requestId, String name) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ExportC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "export"));
	public static final StreamCodec<FriendlyByteBuf, ExportC2S> CODEC =
			CustomPacketPayload.codec(ExportC2S::write, ExportC2S::new);

	private ExportC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.name, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<ExportC2S> type() {
		return TYPE;
	}
}
