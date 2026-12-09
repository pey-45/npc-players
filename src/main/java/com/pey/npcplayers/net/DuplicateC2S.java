package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Duplica un NPC con otro nombre. */
public record DuplicateC2S(String requestId, String name, String newName) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DuplicateC2S> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "duplicate"));
	public static final StreamCodec<FriendlyByteBuf, DuplicateC2S> CODEC =
			CustomPacketPayload.codec(DuplicateC2S::write, DuplicateC2S::new);

	private DuplicateC2S(FriendlyByteBuf input) {
		this(input.readUtf(NpcNetwork.MAX_STRING), input.readUtf(NpcNetwork.MAX_STRING),
				input.readUtf(NpcNetwork.MAX_STRING));
	}

	private void write(FriendlyByteBuf output) {
		output.writeUtf(this.requestId, NpcNetwork.MAX_STRING);
		output.writeUtf(this.name, NpcNetwork.MAX_STRING);
		output.writeUtf(this.newName, NpcNetwork.MAX_STRING);
	}

	@Override
	public CustomPacketPayload.Type<DuplicateC2S> type() {
		return TYPE;
	}
}
