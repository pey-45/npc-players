package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Plantilla exportada de un NPC. */
public record TemplateS2C(String name, String text) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<TemplateS2C> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "template"));
	public static final StreamCodec<FriendlyByteBuf, TemplateS2C> CODEC =
			CustomPacketPayload.codec(TemplateS2C::write, TemplateS2C::new);

	private TemplateS2C(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.name, NpcNetwork.MAX_STRING);
		output.writeUtf(this.text, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<TemplateS2C> type() {
		return TYPE;
	}
}
