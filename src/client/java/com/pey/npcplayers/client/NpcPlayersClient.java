package com.pey.npcplayers.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class NpcPlayersClient implements ClientModInitializer {
	private static KeyMapping openManager;

	@Override
	public void onInitializeClient() {
		ClientNet.register();
		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath("npcplayers", "main"));
		openManager = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.npcplayers.open_manager", InputConstants.Type.KEYBOARD, InputConstants.KEY_N, category));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			boolean open = false;
			while (openManager.consumeClick()) {
				open = true;
			}
			if (open && client.player != null && client.gui.screen() == null) {
				ClientNet.openManager();
			} else if (client.player != null && client.gui.screen() == null && ClientNpcState.requestDeleteReturn() != null) {
				// Inventario abierto desde el diálogo de borrar: al cerrarlo se vuelve al gestor y al diálogo.
				ClientNet.openManager();
			}
		});
	}

	public static KeyMapping openManagerKey() {
		return openManager;
	}
}
