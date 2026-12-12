package com.pey.npcplayers.gametest;

import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.npc.SpawnResult;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;

public class NpcSpawnGameTest {
	private static final String NPC_NAME = "GameTestNpc";

	@GameTest(maxTicks = 3000)
	public void npcSpawnsAndIsImmortal(GameTestHelper helper) {
		NpcTestSlot.acquire(helper, () -> spawnAndCheck(helper));
	}

	private static void spawnAndCheck(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		NpcManager manager = NpcManager.get(server);
		manager.delete(NPC_NAME);

		BlockPos spawn = helper.absolutePos(new BlockPos(4, 2, 4));
		SavedPosition position = new SavedPosition(
				spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0.0F, 0.0F,
				level.dimension().identifier().toString());
		String createError = manager.create(new NpcDefinition(NPC_NAME, position, Sequence.empty(), null));
		helper.assertTrue(createError == null, "No se pudo crear el NPC: " + createError);

		int playersBefore = server.getPlayerList().getPlayerCount();
		SpawnResult result = manager.spawn(NPC_NAME, position);
		helper.assertTrue(result.success(), "No se pudo hacer aparecer el NPC: " + result.errorKey());
		NpcPlayer npc = result.player();
		helper.assertTrue(server.getPlayerList().getPlayer(npc.getUUID()) != null, "El NPC debe estar en la lista de jugadores");
		helper.assertTrue(server.getPlayerList().getPlayerCount() == playersBefore + 1, "La cuenta de jugadores debe subir en 1");
		helper.assertTrue(npc.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "El NPC debe estar en SURVIVAL");

		helper.runAfterDelay(2, () -> {
			float health = npc.getHealth();
			npc.hurtServer(level, level.damageSources().lava(), 10.0F);
			npc.hurtServer(level, level.damageSources().fall(), 10.0F);
			helper.assertTrue(npc.getHealth() == health, "El daño de lava o caída no debe cambiar la vida del NPC");
			npc.setSprinting(true);
		});

		helper.runAfterDelay(210, () -> {
			helper.assertTrue(npc.getFoodData().getFoodLevel() == 20,
					"La comida del NPC debe seguir en 20, es " + npc.getFoodData().getFoodLevel());
			helper.assertTrue(manager.despawn(NPC_NAME), "despawn debe encontrar al NPC conectado");
		});

		helper.runAfterDelay(214, () -> {
			helper.assertTrue(server.getPlayerList().getPlayer(npc.getUUID()) == null, "El NPC debe salir de la lista al desconectarse");
			helper.assertTrue(server.getPlayerList().getPlayerCount() == playersBefore, "La cuenta de jugadores debe volver a su valor inicial");
			NpcTestSlot.release(helper);
			helper.succeed();
		});
	}
}
