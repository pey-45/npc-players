package com.pey.npcplayers.npc;

import io.netty.channel.ChannelFutureListener;
import java.util.Set;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import org.jspecify.annotations.Nullable;

/** Listener del juego para un NPC: no envía paquetes y se desconecta sin tocar la red. */
public class NpcPacketListener extends ServerGamePacketListenerImpl {
	public NpcPacketListener(MinecraftServer server, Connection connection, ServerPlayer player, CommonListenerCookie cookie) {
		super(server, connection, player, cookie);
	}

	@Override
	public void send(Packet<?> packet) {
	}

	@Override
	public void send(Packet<?> packet, @Nullable ChannelFutureListener listener) {
	}

	@Override
	public void disconnect(Component reason) {
		this.disconnect(new DisconnectionDetails(reason));
	}

	@Override
	public void disconnect(DisconnectionDetails details) {
		if (isNetworkDisconnect(details.reason())) {
			NpcManager.get(this.server).disconnect((NpcPlayer) this.player, details);
		}
	}

	private static boolean isNetworkDisconnect(Component reason) {
		return reason.getContents() instanceof TranslatableContents text
				&& (text.getKey().equals("multiplayer.disconnect.idling")
				|| text.getKey().equals("multiplayer.disconnect.duplicate_login"));
	}

	@Override
	public void teleport(PositionMoveRotation destination, Set<Relative> relatives) {
		super.teleport(destination, relatives);
		if (this.player.level().getPlayerByUUID(this.player.getUUID()) != null) {
			this.resetPosition();
			this.player.level().getChunkSource().move(this.player);
		}
	}
}
