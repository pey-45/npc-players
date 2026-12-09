package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Pide una vista previa de importación de una plantilla. */
public record ImportPreviewC2S(String requestId, String text) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ImportPreviewC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "import_preview"));
	public static final StreamCodec<FriendlyByteBuf, ImportPreviewC2S> CODEC =
			CustomPacketPayload.codec(ImportPreviewC2S::write, ImportPreviewC2S::new);

	private ImportPreviewC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.text, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<ImportPreviewC2S> type() {
		return TYPE;
	}
}
