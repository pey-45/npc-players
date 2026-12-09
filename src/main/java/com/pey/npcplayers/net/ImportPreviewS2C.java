package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Vista previa de una importación: validez, definición y pasos no disponibles. */
public record ImportPreviewS2C(String json) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ImportPreviewS2C> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "import_preview"));
	public static final StreamCodec<FriendlyByteBuf, ImportPreviewS2C> CODEC =
			CustomPacketPayload.codec(ImportPreviewS2C::write, ImportPreviewS2C::new);

	private ImportPreviewS2C(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.json, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<ImportPreviewS2C> type() {
		return TYPE;
	}
}
