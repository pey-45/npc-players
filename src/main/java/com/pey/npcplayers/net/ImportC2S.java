package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Importa una plantilla, opcionalmente con un nombre nuevo. */
public record ImportC2S(String requestId, String text, String newName) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ImportC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "import"));
	public static final StreamCodec<FriendlyByteBuf, ImportC2S> CODEC =
			CustomPacketPayload.codec(ImportC2S::write, ImportC2S::new);

	private ImportC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.text, NpcNetwork.MAX_STRING);
		output.writeUtf(this.newName, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<ImportC2S> type() {
		return TYPE;
	}
}
