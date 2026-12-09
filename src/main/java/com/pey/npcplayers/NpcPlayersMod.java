package com.pey.npcplayers;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NpcPlayersMod implements ModInitializer {
	public static final String MOD_ID = "npcplayers";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("NPC Players cargado");
	}
}
