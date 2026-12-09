package com.pey.npcplayers.mixin;

import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Permite asignar un canal embebido a una {@link Connection} de NPC. */
@Mixin(Connection.class)
public interface ConnectionAccessor {
	@Accessor("channel")
	void setNpcChannel(Channel channel);
}
