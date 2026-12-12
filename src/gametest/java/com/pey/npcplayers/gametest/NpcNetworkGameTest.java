package com.pey.npcplayers.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pey.npcplayers.menu.NpcInventoryContainer;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcRunState;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.net.ServerNetHandlers;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.npc.SpawnResult;
import com.pey.npcplayers.run.SequenceRunner;
import com.pey.npcplayers.store.NpcJson;
import com.pey.npcplayers.store.TemplateCodec;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

public class NpcNetworkGameTest {
	/*
	 * El servidor de pruebas tiene max-players = 1, así que la prueba que aparece un NPC
	 * espera a que no haya otro conectado, igual que NpcActionsGameTest.
	 */
	private static final int TIMEOUT = 3000;
	/** NpcSpawnGameTest ocupa el único hueco de jugador hasta ~tick 214. */
	private static final int FIRST_SPAWN_TICK = 230;

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("npcplayers", path);
	}

	private static NpcManager manager(GameTestHelper helper) {
		return NpcManager.get(helper.getLevel().getServer());
	}

	private static void onFree(GameTestHelper helper, String name, BlockPos relative, float yaw, Sequence sequence,
			Consumer<NpcPlayer> action) {
		NpcManager manager = manager(helper);
		MinecraftServer server = helper.getLevel().getServer();
		if (helper.getTick() < FIRST_SPAWN_TICK) {
			helper.runAfterDelay(1, () -> onFree(helper, name, relative, yaw, sequence, action));
			return;
		}
		if (manager.online(name) != null) {
			manager.despawn(name);
			helper.runAfterDelay(1, () -> onFree(helper, name, relative, yaw, sequence, action));
			return;
		}
		if (server.getPlayerList().getPlayerCount() >= server.getPlayerList().getMaxPlayers()) {
			helper.runAfterDelay(1, () -> onFree(helper, name, relative, yaw, sequence, action));
			return;
		}
		manager.delete(name);
		ServerLevel level = helper.getLevel();
		BlockPos absolute = helper.absolutePos(relative);
		SavedPosition position = new SavedPosition(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5,
				yaw, 0.0F, level.dimension().identifier().toString());
		String error = manager.create(new NpcDefinition(name, position, sequence, null));
		helper.assertTrue(error == null, "No se pudo crear " + name + ": " + error);
		SpawnResult result = manager.spawn(name, position);
		helper.assertTrue(result.success(), "No se pudo hacer aparecer " + name + ": " + result.errorKey());
		action.accept(result.player());
	}

	private static void ground(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 1, z, Blocks.STONE);
			}
		}
	}

	private static Sequence waitSequence(int ticks) {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", ticks);
		return new Sequence(RepeatMode.ONCE, 1, List.of(new Step(id("wait"), params)));
	}

	private static JsonObject parse(String json) {
		return JsonParser.parseString(json).getAsJsonObject();
	}

	private static JsonObject findNpc(JsonObject list, String name) {
		for (var element : list.getAsJsonArray("npcs")) {
			JsonObject entry = element.getAsJsonObject();
			if (name.equals(entry.get("name").getAsString())) {
				return entry;
			}
		}
		return null;
	}

	private static boolean hasError(List<FieldError> errors, String field, String key) {
		for (FieldError error : errors) {
			if (error.key().equals(key) && (field == null || error.field().equals(field))) {
				return true;
			}
		}
		return false;
	}

	@GameTest(maxTicks = TIMEOUT)
	public void crudAndSummaryJson(GameTestHelper helper) {
		NpcManager manager = manager(helper);
		String name = "NetNpc";
		String renamed = "NetRenamed";
		String copy = "NetCopied";
		String imported = "NetImported";
		for (String stale : List.of(name, renamed, copy, imported, "NetBad")) {
			manager.delete(stale);
		}

		SavedPosition position = new SavedPosition(16.5, 4.0, 16.5, 0.0F, 0.0F,
				helper.getLevel().dimension().identifier().toString());
		NpcDefinition definition = new NpcDefinition(name, position, waitSequence(10), null);
		List<FieldError> errors = ServerNetHandlers.saveNpc(manager, null, null,
				NpcJson.toJson(definition).toString());
		helper.assertTrue(errors.isEmpty(), "Crear debe funcionar, errores: " + errors);
		helper.assertTrue(manager.store().get(name) != null, "El NPC debe quedar guardado");

		JsonObject list = parse(ServerNetHandlers.npcListJson(manager, false));
		helper.assertFalse(list.get("isOp").getAsBoolean(), "isOp debe reflejar el parámetro");
		helper.assertTrue(list.get("config").getAsJsonObject().get("prefix").getAsString() != null,
				"La lista debe incluir la configuración");
		JsonObject entry = findNpc(list, name);
		helper.assertTrue(entry != null, "La lista debe incluir el NPC nuevo");
		helper.assertFalse(entry.get("online").getAsBoolean(), "El NPC debe figurar desconectado");
		helper.assertTrue("stopped".equals(entry.get("state").getAsString()),
				"El estado debe ser stopped, es " + entry.get("state"));
		helper.assertTrue(entry.get("stepCount").getAsInt() == 1,
				"Debe haber un paso, hay " + entry.get("stepCount"));
		helper.assertTrue(entry.get("occupiedSlots").getAsInt() == -1,
				"Desconectado debe usar -1, es " + entry.get("occupiedSlots"));
		helper.assertTrue("npcplayers.action.wait".equals(entry.get("stepSummary").getAsString()),
				"El resumen debe ser la acción wait, es " + entry.get("stepSummary"));

		NpcDefinition edited = definition.withName(renamed);
		errors = ServerNetHandlers.saveNpc(manager, null, name, NpcJson.toJson(edited).toString());
		helper.assertTrue(errors.isEmpty(), "Editar y renombrar debe funcionar, errores: " + errors);
		helper.assertTrue(manager.store().get(name) == null, "El nombre viejo ya no debe existir");
		NpcDefinition stored = manager.store().get(renamed);
		helper.assertTrue(stored != null && stored.sequence().steps().size() == 1,
				"El NPC renombrado debe conservar el paso");

		errors = ServerNetHandlers.saveNpc(manager, null, null,
				NpcJson.toJson(new NpcDefinition("ab", position, Sequence.empty(), null)).toString());
		helper.assertTrue(hasError(errors, "name", "npcplayers.error.name_format"),
				"Un nombre corto debe dar error de formato, errores: " + errors);

		errors = ServerNetHandlers.duplicate(manager, renamed, copy);
		helper.assertTrue(errors.isEmpty(), "Duplicar debe funcionar, errores: " + errors);
		helper.assertTrue(manager.store().get(copy) != null, "La copia debe existir");

		String template = TemplateCodec.encode(manager.store().get(renamed));
		errors = ServerNetHandlers.importNpc(manager, null, template, imported);
		helper.assertTrue(errors.isEmpty(), "Importar debe funcionar, errores: " + errors);
		helper.assertTrue(manager.store().get(imported) != null, "El NPC importado debe existir");

		JsonObject preview = parse(ServerNetHandlers.importPreviewJson(template));
		helper.assertTrue(preview.get("ok").getAsBoolean(), "La vista previa debe ser válida");
		helper.assertTrue(renamed.equals(preview.get("suggestedName").getAsString()),
				"El nombre sugerido debe ser el de la plantilla");
		helper.assertTrue(preview.getAsJsonArray("unavailableSteps").isEmpty(),
				"La plantilla solo tiene acciones disponibles");

		for (String stale : List.of(renamed, copy, imported)) {
			errors = ServerNetHandlers.deleteNpc(manager, stale);
			helper.assertTrue(errors.isEmpty(), "Borrar " + stale + " debe funcionar, errores: " + errors);
			helper.assertTrue(manager.store().get(stale) == null, stale + " ya no debe existir");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 6000)
	public void inventoryAndLiveSummary(GameTestHelper helper) {
		ground(helper);
		String name = "NetLive";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, waitSequence(200), npc -> {
			NpcManager manager = manager(helper);
			NpcInventoryContainer container = new NpcInventoryContainer(npc);

			container.setItem(0, new ItemStack(Items.DIRT, 5));
			helper.assertTrue(npc.getInventory().getItem(0).is(Items.DIRT),
					"El hueco 0 del contenedor debe ir al inventario del NPC");
			helper.assertTrue(npc.getInventory().getItem(0).getCount() == 5,
					"Debe conservarse la cantidad");

			container.setItem(36, new ItemStack(Items.DIAMOND_BOOTS));
			helper.assertTrue(npc.getInventory().getItem(36).is(Items.DIAMOND_BOOTS),
					"El hueco 36 debe mapear a la armadura de los pies");

			ItemStack before = npc.getInventory().getItem(41).copy();
			container.setItem(41, new ItemStack(Items.STONE, 4));
			helper.assertTrue(container.getItem(41).isEmpty(), "El hueco 41 debe estar bloqueado");
			helper.assertTrue(ItemStack.matches(before, npc.getInventory().getItem(41)),
					"El hueco bloqueado no debe tocar el inventario real");
			for (int slot = NpcInventoryContainer.BLOCKED_START; slot < NpcInventoryContainer.SIZE; slot++) {
				helper.assertFalse(container.canPlaceItem(slot, new ItemStack(Items.STONE)),
						"El hueco " + slot + " no debe aceptar objetos");
			}

			JsonObject entry = findNpc(parse(ServerNetHandlers.npcListJson(manager, true)), name);
			helper.assertTrue(entry != null, "La lista debe incluir el NPC conectado");
			helper.assertTrue(entry.get("online").getAsBoolean(), "El NPC debe figurar conectado");
			helper.assertTrue(entry.get("occupiedSlots").getAsInt() >= 2,
					"Debe contar los objetos del inventario, es " + entry.get("occupiedSlots"));
			helper.assertTrue(helper.getLevel().dimension().identifier().toString().equals(
					entry.get("position").getAsJsonObject().get("dimension").getAsString()),
					"La lista debe incluir la dimensión del NPC");

			helper.assertTrue(ServerNetHandlers.control(manager, name, "start").isEmpty(),
					"Iniciar debe funcionar");
			List<FieldError> running = ServerNetHandlers.saveNpc(manager, null, name,
					NpcJson.toJson(manager.store().get(name)).toString());
			helper.assertTrue(hasError(running, "sequence", "npcplayers.error.run.pause_first"),
					"Editar en marcha debe fallar, errores: " + running);
			helper.assertTrue(ServerNetHandlers.control(manager, name, "pause").isEmpty(),
					"Pausar debe funcionar");
			helper.assertTrue(ServerNetHandlers.control(manager, name, "resume").isEmpty(),
					"Reanudar debe funcionar");
			helper.assertTrue(ServerNetHandlers.control(manager, name, "cancel").isEmpty(),
					"Cancelar debe funcionar");

			manager.despawn(name);
			helper.runAfterDelay(3, () -> {
				helper.assertFalse(container.stillValid(npc),
						"El contenedor debe invalidarse al desconectar el NPC");
				helper.assertTrue(ServerNetHandlers.deleteNpc(manager, name).isEmpty(),
						"Borrar el NPC desconectado debe funcionar");
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 6000)
	public void despawnHandlerRemovesPlayer(GameTestHelper helper) {
		ground(helper);
		String name = "NetDespawn";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, waitSequence(2000), npc -> {
			NpcManager manager = manager(helper);
			SequenceRunner runner = manager.runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner al aparecer");
			helper.assertTrue(ServerNetHandlers.control(manager, name, "start").isEmpty(),
					"Iniciar debe funcionar");
			helper.assertTrue(ServerNetHandlers.control(manager, name, "pause").isEmpty(),
					"Pausar debe funcionar antes de desconectar");
			helper.assertTrue(runner.state() == NpcRunState.PAUSED, "Debe quedar en pausa, estado " + runner.state());

			int before = helper.getLevel().getServer().getPlayerList().getPlayerCount();
			List<FieldError> errors = ServerNetHandlers.despawnNpc(manager, name);
			helper.assertTrue(errors.isEmpty(), "Desconectar debe funcionar, errores: " + errors);
			helper.assertTrue(manager.online(name) == null,
					"Desconectar debe sacar al NPC de la lista de jugadores en el mismo tick");
			helper.assertTrue(helper.getLevel().getServer().getPlayerList().getPlayer(npc.getUUID()) == null,
					"El jugador falso debe desaparecer del PlayerList");
			helper.assertTrue(helper.getLevel().getServer().getPlayerList().getPlayerCount() < before,
					"Debe bajar el número de jugadores conectados");
			helper.assertTrue(runner.state() == NpcRunState.STOPPED,
					"Desconectar debe parar la secuencia, estado " + runner.state());

			helper.runAfterDelay(3, () -> {
				helper.assertTrue(ServerNetHandlers.deleteNpc(manager, name).isEmpty(),
						"El NPC desconectado debe poder borrarse");
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 6000)
	public void cancelHandlerStopsFromRunningAndPaused(GameTestHelper helper) {
		ground(helper);
		String name = "NetCancel";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, waitSequence(2000), npc -> {
			NpcManager manager = manager(helper);
			SequenceRunner runner = manager.runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner al aparecer");

			helper.assertTrue(ServerNetHandlers.control(manager, name, "start").isEmpty(),
					"Iniciar debe funcionar");
			helper.assertTrue(runner.state() == NpcRunState.RUNNING, "Debe quedar en marcha, estado " + runner.state());
			helper.assertTrue(ServerNetHandlers.control(manager, name, "cancel").isEmpty(),
					"Cancelar en marcha debe funcionar");
			helper.assertTrue(runner.state() == NpcRunState.STOPPED,
					"Cancelar en marcha debe dejar STOPPED, estado " + runner.state());
			helper.assertTrue(manager.online(name) != null, "Cancelar no debe desconectar al NPC");

			helper.assertTrue(ServerNetHandlers.control(manager, name, "start").isEmpty(),
					"Iniciar de nuevo debe funcionar");
			helper.assertTrue(ServerNetHandlers.control(manager, name, "pause").isEmpty(),
					"Pausar debe funcionar");
			helper.assertTrue(runner.state() == NpcRunState.PAUSED, "Debe quedar en pausa, estado " + runner.state());
			helper.assertTrue(ServerNetHandlers.control(manager, name, "cancel").isEmpty(),
					"Cancelar en pausa debe funcionar");
			helper.assertTrue(runner.state() == NpcRunState.STOPPED,
					"Cancelar en pausa debe dejar STOPPED, estado " + runner.state());
			helper.assertTrue(manager.online(name.toUpperCase(Locale.ROOT)) != null,
					"El nombre no debe distinguir mayúsculas al cancelar");

			helper.runAfterDelay(3, () -> {
				manager.despawn(name);
				helper.runAfterDelay(3, () -> {
					helper.assertTrue(ServerNetHandlers.deleteNpc(manager, name).isEmpty(),
							"El NPC debe poder borrarse al terminar");
					helper.succeed();
				});
			});
		});
	}
}
