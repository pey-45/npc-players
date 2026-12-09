package com.pey.npcplayers.npc;

import org.jspecify.annotations.Nullable;

/** Resultado de aparecer un NPC: o el jugador creado, o una clave de traducción de error. */
public record SpawnResult(@Nullable NpcPlayer player, @Nullable String errorKey) {
	public static SpawnResult ok(NpcPlayer player) {
		return new SpawnResult(player, null);
	}

	public static SpawnResult error(String errorKey) {
		return new SpawnResult(null, errorKey);
	}

	public boolean success() {
		return player != null;
	}
}
