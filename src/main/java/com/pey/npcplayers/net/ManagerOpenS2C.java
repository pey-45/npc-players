package com.pey.npcplayers.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Respuesta a la apertura del gestor: si no hay permiso, el cliente muestra el aviso. */
public record ManagerOpenS2C(boolean canUse, boolean isOp) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ManagerOpenS2C> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("npcplayers", "manager_open"));
	public static final StreamCodec<FriendlyByteBuf, ManagerOpenS2C> CODEC =
			CustomPacketPayload.codec(ManagerOpenS2C::write, ManagerOpenS2C::new);

	private ManagerOpenS2C(FriendlyByteBuf input) {
		this(input.readBoolean(), input.readBoolean());
	}

	private void write(FriendlyByteBuf output) {
		output.writeBoolean(this.canUse);
		output.writeBoolean(this.isOp);
	}

	@Override
	public CustomPacketPayload.Type<ManagerOpenS2C> type() {
		return TYPE;
	}
}
