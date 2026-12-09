package com.pey.npcplayers.action;

import net.minecraft.server.level.ServerPlayer;

/**
 * Contexto de ejecución de una acción. La fase 3 ampliará esta clase con entradas y estado.
 */
public final class ActionContext {
	private final ServerPlayer player;

	public ActionContext(ServerPlayer player) {
		this.player = player;
	}

	public ServerPlayer player() {
		return player;
	}

}
