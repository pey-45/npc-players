package com.pey.npcplayers.gametest;

import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.npc.Permissions;
import com.pey.npcplayers.npc.SpawnResult;
import com.pey.npcplayers.store.ModConfig;
import com.pey.npcplayers.store.TemplateCodec;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

public class NpcCommandGameTest {
	/*
	 * El servidor de pruebas tiene max-players = 1, así que la prueba que aparece un NPC
	 * espera a que no haya otro conectado, igual que NpcActionsGameTest.
	 */
	private static final int TIMEOUT = 3000;
	/** NpcSpawnGameTest ocupa el único hueco de jugador hasta ~tick 214. */
	private static final int FIRST_SPAWN_TICK = 230;

	private static NpcManager manager(GameTestHelper helper) {
		return NpcManager.get(helper.getLevel().getServer());
	}

	private static void spawnWhenFree(GameTestHelper helper, String name, Consumer<NpcPlayer> action) {
		NpcManager manager = manager(helper);
		MinecraftServer server = helper.getLevel().getServer();
		if (helper.getTick() < FIRST_SPAWN_TICK) {
			helper.runAfterDelay(1, () -> spawnWhenFree(helper, name, action));
			return;
		}
		if (manager.online(name) != null) {
			manager.despawn(name);
			helper.runAfterDelay(1, () -> spawnWhenFree(helper, name, action));
			return;
		}
		if (server.getPlayerList().getPlayerCount() >= server.getPlayerList().getMaxPlayers()) {
			helper.runAfterDelay(1, () -> spawnWhenFree(helper, name, action));
			return;
		}
		manager.delete(name);
		ServerLevel level = helper.getLevel();
		BlockPos spawn = helper.absolutePos(new BlockPos(2, 2, 4));
		SavedPosition position = new SavedPosition(
				spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0.0F, 0.0F,
				level.dimension().identifier().toString());
		String error = manager.create(new NpcDefinition(name, position, Sequence.empty(), null));
		helper.assertTrue(error == null, "No se pudo crear " + name + ": " + error);
		SpawnResult result = manager.spawn(name, position);
		helper.assertTrue(result.success(), "No se pudo hacer aparecer " + name + ": " + result.errorKey());
		action.accept(result.player());
	}

	@GameTest(maxTicks = TIMEOUT)
	public void commandsEditStore(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		NpcManager manager = NpcManager.get(server);
		ModConfig original = manager.config();
		manager.setConfig(new ModConfig(true, original.prefix(), original.color()));

		String name = "CmdNpc";
		String renamed = "CmdRenamed";
		String copy = "CmdCopy";
		String imported = "CmdImported";
		for (String stale : List.of(name, renamed, copy, imported, "CmdConsole")) {
			manager.delete(stale);
		}

		CommandSourceStack console = server.createCommandSourceStack().withSuppressedOutput();
		// Jugador de prueba desconectado: sirve como ejecutor de los comandos que exigen jugador.
		ServerPlayer mock = (ServerPlayer) helper.makeMockServerPlayer(GameType.CREATIVE);
		BlockPos absolute = helper.absolutePos(new BlockPos(3, 2, 3));
		mock.setPos(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5);
		CommandSourceStack playerSource = mock.createCommandSourceStack().withSuppressedOutput();

		server.getCommands().performPrefixedCommand(playerSource, "npc create " + name);
		NpcDefinition definition = manager.store().get(name);
		helper.assertTrue(definition != null, "create debe guardar el NPC");
		helper.assertTrue(mock.getUUID().equals(definition.owner()), "El propietario debe ser quien lo crea");
		helper.assertTrue(definition.position() != null
						&& helper.getLevel().dimension().identifier().toString().equals(definition.position().dimension()),
				"create debe guardar la dimensión del ejecutor");

		server.getCommands().performPrefixedCommand(console, "npc create CmdConsole");
		helper.assertTrue(manager.store().get("CmdConsole") == null, "create desde consola debe fallar");

		server.getCommands().performPrefixedCommand(console, "npc repeat " + name + " times 3");
		definition = manager.store().get(name);
		helper.assertTrue(definition != null && definition.sequence().repeat() == RepeatMode.TIMES
						&& definition.sequence().times() == 3,
				"repeat times 3 debe guardarse");

		server.getCommands().performPrefixedCommand(console,
				"npc step add " + name + " {\"action\":\"npcplayers:wait\",\"params\":{\"ticks\":5}}");
		definition = manager.store().get(name);
		helper.assertTrue(definition != null && definition.sequence().steps().size() == 1,
				"step add debe añadir un paso");
		helper.assertTrue(Identifier.fromNamespaceAndPath("npcplayers", "wait")
						.equals(definition.sequence().steps().get(0).action()),
				"El paso añadido debe ser la acción wait");

		server.getCommands().performPrefixedCommand(console, "npc rename " + name + " " + renamed);
		helper.assertTrue(manager.store().get(name) == null, "El nombre viejo ya no debe existir");
		definition = manager.store().get(renamed);
		helper.assertTrue(definition != null, "rename debe guardar el nombre nuevo");
		helper.assertTrue(definition.sequence().steps().size() == 1, "rename debe conservar los pasos");

		server.getCommands().performPrefixedCommand(console, "npc duplicate " + renamed + " " + copy);
		NpcDefinition duplicate = manager.store().get(copy);
		helper.assertTrue(duplicate != null, "duplicate debe crear la copia");
		helper.assertTrue(duplicate.sequence().steps().size() == 1, "La copia debe conservar los pasos");

		server.getCommands().performPrefixedCommand(console, "npc export " + renamed);
		helper.assertTrue(manager.store().get(renamed) != null, "export no debe borrar el NPC");

		String template = TemplateCodec.encode(manager.store().get(renamed));
		server.getCommands().performPrefixedCommand(console, "npc import " + template + " " + imported);
		NpcDefinition importedDefinition = manager.store().get(imported);
		helper.assertTrue(importedDefinition != null, "import debe crear el NPC");
		helper.assertTrue(importedDefinition.sequence().steps().size() == 1, "import debe conservar los pasos");
		helper.assertTrue(importedDefinition.position() != null
						&& helper.getLevel().dimension().identifier().toString()
								.equals(importedDefinition.position().dimension()),
				"import debe conservar la posición");

		int before = manager.store().all().size();
		server.getCommands().performPrefixedCommand(console, "npc import " + template);
		helper.assertTrue(manager.store().all().size() == before,
				"import de un nombre existente sin nombre nuevo debe fallar");

		server.getCommands().performPrefixedCommand(console, "npc config nonops false");
		helper.assertFalse(manager.config().nonOpsAllowed(), "config nonops false debe guardarse");

		for (String stale : List.of(renamed, copy, imported)) {
			manager.delete(stale);
		}
		manager.setConfig(original);
		helper.succeed();
	}

	@GameTest(maxTicks = TIMEOUT)
	public void npcCannotUseMod(GameTestHelper helper) {
		String name = "CmdNpcPerm";
		spawnWhenFree(helper, name, npc -> {
			helper.assertFalse(Permissions.canUse(npc), "Un NPC nunca puede usar el mod");
			helper.assertFalse(Permissions.isOp(npc), "Un NPC no debe ser operador");
			manager(helper).despawn(name);
			helper.succeed();
		});
	}
}
