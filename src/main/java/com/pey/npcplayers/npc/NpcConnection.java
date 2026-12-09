package com.pey.npcplayers.npc;

import com.pey.npcplayers.mixin.ConnectionAccessor;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.jspecify.annotations.Nullable;

/** Conexión falsa: descarta todo y nunca procesa una desconexión de red. */
public class NpcConnection extends Connection {
	public NpcConnection(PacketFlow flow) {
		super(flow);
		// El canal embebido solo sirve para que isConnected() devuelva true.
		((ConnectionAccessor) this).setNpcChannel(new EmbeddedChannel());
	}

	@Override
	public void setReadOnly() {
	}

	@Override
	public void send(Packet<?> packet, @Nullable ChannelFutureListener listener, boolean flush) {
	}

	@Override
	public void handleDisconnection() {
	}

	@Override
	public void setListenerForServerboundHandshake(PacketListener packetListener) {
	}

	@Override
	public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> protocol, T packetListener) {
	}
}
