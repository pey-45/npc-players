package com.pey.npcplayers.npc;

import net.minecraft.server.level.ServerPlayer;

/** Reglas de permiso (R25). */
public final class Permissions {
	private Permissions() {
	}

	public static boolean isOp(ServerPlayer player) {
		return player.permissions()
				.hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
	}

	public static boolean canUse(ServerPlayer player) {
		// Un NPC nunca puede usar el mod.
		if (player instanceof NpcPlayer) {
			return false;
		}
		return isOp(player) || NpcManager.get(player.level().getServer()).config().nonOpsAllowed();
	}
}
