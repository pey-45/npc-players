package com.pey.npcplayers.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pey.npcplayers.npc.NpcPacketListener;
import com.pey.npcplayers.npc.NpcPlayer;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
	/** Fija la posición antes de que placeNewPlayer use el nivel, como fixStartingPos de Carpet. */
	@Inject(
			method = "placeNewPlayer",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;level()Lnet/minecraft/server/level/ServerLevel;")
	)
	private void npcplayers$fixStartingPosition(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo ci) {
		if (player instanceof NpcPlayer npc) {
			npc.fixStartingPosition.run();
		}
	}

	/**
	 * Crea un listener falso para los NPC en lugar del listener de red normal.
	 * WrapOperation (no Redirect) para convivir con el Redirect equivalente de Carpet.
	 */
	@WrapOperation(
			method = "placeNewPlayer",
			at = @At(
					value = "NEW",
					target = "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/network/Connection;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/network/CommonListenerCookie;)Lnet/minecraft/server/network/ServerGamePacketListenerImpl;"
			)
	)
	private ServerGamePacketListenerImpl npcplayers$replaceListener(MinecraftServer server, Connection connection, ServerPlayer player,
			CommonListenerCookie cookie, Operation<ServerGamePacketListenerImpl> original) {
		return player instanceof NpcPlayer npc
				? new NpcPacketListener(server, connection, npc, cookie)
				: original.call(server, connection, player, cookie);
	}
}
