package com.pey.npcplayers.client;

import com.pey.npcplayers.client.net.ClientNet;
import net.fabricmc.api.ClientModInitializer;

public class NpcPlayersClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientNet.register();
	}
}
