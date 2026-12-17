package com.pey.npcplayers;

import com.pey.npcplayers.action.builtin.BuiltinActions;
import com.pey.npcplayers.command.NpcCommand;
import com.pey.npcplayers.menu.NpcInventoryMenu;
import com.pey.npcplayers.menu.NpcMenus;
import com.pey.npcplayers.net.NpcNetwork;
import com.pey.npcplayers.net.ServerNetHandlers;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.npc.NpcTeam;
import com.pey.npcplayers.npc.Permissions;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NpcPlayersMod implements ModInitializer {
	public static final String MOD_ID = "npcplayers";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		BuiltinActions.registerAll();
		NpcManager.init();
		NpcMenus.register();
		NpcNetwork.registerPayloads();
		ServerNetHandlers.register();
		NpcCommand.register();
		// Clic derecho sobre un NPC: abre su inventario con el del jugador debajo
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !(entity instanceof Player target)
					|| target.getTeam() == null || !NpcTeam.TEAM_NAME.equals(target.getTeam().getName())) {
				return InteractionResult.PASS;
			}
			if (level.isClientSide()) {
				// El servidor decide; así el cliente no usa además el objeto de la mano (comer, lanzar…)
				return InteractionResult.SUCCESS;
			}
			if (!(entity instanceof NpcPlayer npc) || !(player instanceof ServerPlayer serverPlayer)
					|| !Permissions.canUse(serverPlayer)) {
				return InteractionResult.PASS;
			}
			NpcInventoryMenu.open(serverPlayer, npc, false);
			return InteractionResult.SUCCESS;
		});
		LOGGER.info("NPC Players cargado");
	}
}
