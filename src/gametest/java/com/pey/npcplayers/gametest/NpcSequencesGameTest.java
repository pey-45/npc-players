package com.pey.npcplayers.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcRunState;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.net.ServerNetHandlers;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.SpawnResult;
import com.pey.npcplayers.run.SequenceRunner;
import com.pey.npcplayers.store.NpcJson;
import com.pey.npcplayers.store.NpcStore;
import com.pey.npcplayers.store.TemplateCodec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

/** Varias secuencias por NPC en el servidor: operaciones, ejecución, guardado, comandos y migración. */
public class NpcSequencesGameTest {
	private static NpcManager manager(GameTestHelper helper) {
		return NpcManager.get(helper.getLevel().getServer());
	}

	private static Sequence waits(String name, int steps) {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", 2000);
		Step step = new Step(Identifier.fromNamespaceAndPath("npcplayers", "wait"), params);
		return new Sequence(name, RepeatMode.ONCE, 1, java.util.Collections.nCopies(steps, step));
	}

	private static String json(Sequence sequence) {
		return NpcJson.sequenceToJson(sequence).toString();
	}

	private static SavedPosition position(GameTestHelper helper) {
		BlockPos at = helper.absolutePos(new BlockPos(2, 2, 4));
		return new SavedPosition(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F,
				helper.getLevel().dimension().identifier().toString());
	}

	private static void create(GameTestHelper helper, String name, List<Sequence> sequences) {
		NpcManager manager = manager(helper);
		manager.delete(name);
		String error = manager.create(new NpcDefinition(name, position(helper), sequences, "", null));
		helper.assertTrue(error == null, "No se pudo crear " + name + ": " + error);
	}

	private static List<String> names(GameTestHelper helper, String npc) {
		return manager(helper).store().get(npc).sequences().stream().map(Sequence::name).toList();
	}

	private static void ok(GameTestHelper helper, List<FieldError> errors, String what) {
		helper.assertTrue(errors.isEmpty(), what + " debe funcionar: " + errors);
	}

	private static void fails(GameTestHelper helper, List<FieldError> errors, String key, String what) {
		helper.assertTrue(errors.size() == 1 && errors.getFirst().key().equals(key),
				what + " debe fallar con " + key + ": " + errors);
	}

	@GameTest(maxTicks = 100)
	public void sequenceOperations(GameTestHelper helper) {
		NpcManager manager = manager(helper);
		String npc = "SeqOps";
		create(helper, npc, List.of());
		fails(helper, ServerNetHandlers.control(manager, npc, "start"), "npcplayers.error.sequence.none", "Iniciar");
		helper.assertTrue(manager.online(npc) == null, "Sin secuencias no se hace aparecer al NPC");

		ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "create", "  Minar  ", ""), "Crear");
		ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "create", "Pescar", ""), "Crear otra");
		helper.assertTrue(manager.store().get(npc).selected().equals("Minar"), "La primera queda elegida");
		List<FieldError> repeated = ServerNetHandlers.sequenceOp(manager, npc, "create", "minar", "");
		fails(helper, repeated, "npcplayers.error.sequence.name_exists", "Repetir nombre");
		helper.assertTrue(repeated.getFirst().field().equals("name"), "El error va al campo del nombre");
		fails(helper, ServerNetHandlers.sequenceOp(manager, npc, "create", "x".repeat(33), ""),
				"npcplayers.error.sequence.name_format", "Nombre largo");
		fails(helper, ServerNetHandlers.sequenceOp(manager, npc, "select", "Nada", ""),
				"npcplayers.error.sequence.not_found", "Elegir una que no existe");

		ok(helper, ServerNetHandlers.saveSequence(manager, npc, "Minar", json(waits("ignorado", 2))), "Guardar");
		ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "duplicate", "minar", ""), "Duplicar");
		helper.assertTrue(names(helper, npc).equals(List.of("Minar", "Minar (2)", "Pescar")),
				"La copia va detrás de la original: " + names(helper, npc));
		helper.assertTrue(manager.store().get(npc).find("Minar (2)").steps().size() == 2, "La copia lleva los pasos");
		ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "rename", "Minar", "Cavar"), "Renombrar la elegida");
		helper.assertTrue(manager.store().get(npc).selected().equals("Cavar"), "Renombrada sigue elegida");
		ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "rename", "Cavar", "CAVAR"), "Cambiar mayúsculas");
		ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "delete", "CAVAR", ""), "Borrar la elegida");
		helper.assertTrue(manager.store().get(npc).selected().equals("Minar (2)"), "Pasa a la primera que queda");

		fails(helper, ServerNetHandlers.saveSequence(manager, npc, "Pescar", "{}"), "npcplayers.error.json",
				"Guardar sin pasos");
		fails(helper, ServerNetHandlers.saveSequence(manager, npc, "Pescar",
				"{\"repeat\":\"times\",\"times\":0,\"steps\":[]}"), "npcplayers.error.times", "Cero veces");
		fails(helper, ServerNetHandlers.saveSequence(manager, npc, "Nada", json(waits("Nada", 1))),
				"npcplayers.error.sequence.not_found", "Guardar una que no existe");

		// Duplicar e importar el NPC copian todas las secuencias y la elegida
		ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "select", "pescar", ""), "Elegir");
		manager.delete("SeqCopy");
		manager.delete("SeqImport");
		ok(helper, ServerNetHandlers.duplicate(manager, npc, "SeqCopy"), "Duplicar el NPC");
		ok(helper, ServerNetHandlers.importNpc(manager, null, TemplateCodec.encode(manager.store().get(npc)),
				"SeqImport"), "Importar");
		for (String copy : List.of("SeqCopy", "SeqImport")) {
			helper.assertTrue(manager.store().get(copy).sequences().equals(manager.store().get(npc).sequences())
					&& manager.store().get(copy).selected().equals("Pescar"), copy + " debe llevar todo");
			manager.delete(copy);
		}
		manager.delete(npc);
		helper.succeed();
	}

	@GameTest(maxTicks = 6000)
	public void operationsWhileAnotherIsActive(GameTestHelper helper) {
		NpcTestSlot.acquire(helper, () -> {
			NpcManager manager = manager(helper);
			String npc = "SeqRun";
			create(helper, npc, List.of(waits("Uno", 1), waits("Dos", 3)));
			SpawnResult spawned = manager.spawn(npc, null);
			helper.assertTrue(spawned.success(), "Debe aparecer: " + spawned.errorKey());
			SequenceRunner runner = manager.runner(spawned.player());

			ok(helper, ServerNetHandlers.control(manager, npc, "start", "dos"), "Iniciar una concreta");
			helper.assertTrue(runner.sequenceName().equals("Dos") && runner.stepCount() == 3,
					"Debe ejecutar Dos: " + runner.sequenceName());
			helper.assertTrue(manager.store().get(npc).selected().equals("Uno"), "Iniciar no cambia la elegida");

			JsonObject entry = null;
			for (var element : JsonParser.parseString(ServerNetHandlers.npcListJson(manager, true)).getAsJsonObject()
					.getAsJsonArray("npcs")) {
				if (element.getAsJsonObject().get("name").getAsString().equals(npc)) {
					entry = element.getAsJsonObject();
				}
			}
			helper.assertTrue(entry != null && entry.get("running").getAsString().equals("Dos")
					&& entry.get("selected").getAsString().equals("Uno") && entry.get("stepCount").getAsInt() == 3
					&& entry.getAsJsonArray("sequences").size() == 2, "Lista: " + entry);

			for (boolean paused : new boolean[] {false, true}) {
				if (paused) {
					ok(helper, ServerNetHandlers.control(manager, npc, "pause"), "Pausar");
				}
				fails(helper, ServerNetHandlers.control(manager, npc, "start"), "npcplayers.error.run.other_active",
						"Iniciar la elegida con otra activa");
				fails(helper, ServerNetHandlers.sequenceOp(manager, npc, "rename", "Dos", "Tres"),
						"npcplayers.error.sequence.in_use", "Renombrar la activa");
				fails(helper, ServerNetHandlers.sequenceOp(manager, npc, "delete", "dos", ""),
						"npcplayers.error.sequence.in_use", "Borrar la activa");
				ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "create", "Extra", ""), "Crear");
				ok(helper, ServerNetHandlers.saveSequence(manager, npc, "Extra", json(waits("Extra", 1))), "Guardar");
				ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "rename", "Extra", "Otra"), "Renombrar otra");
				ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "duplicate", "Dos", "Copia"), "Duplicar");
				ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "select", "Otra", ""), "Elegir");
				ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "delete", "Otra", ""), "Borrar otra");
				ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "delete", "Copia", ""), "Borrar la copia");
				if (!paused) {
					fails(helper, ServerNetHandlers.control(manager, npc, "start", "Dos"),
							"npcplayers.error.run.already_running", "Iniciar la que ya está");
					fails(helper, ServerNetHandlers.saveSequence(manager, npc, "Dos", json(waits("Dos", 1))),
							"npcplayers.error.run.pause_first", "Guardar la que está en marcha");
				}
			}
			ok(helper, ServerNetHandlers.saveSequence(manager, npc, "Dos", json(waits("Dos", 2))), "Guardar en pausa");
			helper.assertTrue(runner.stepCount() == 3, "El cambio no se aplica a la ejecución pausada");
			ok(helper, ServerNetHandlers.control(manager, npc, "start", "Dos"), "Iniciar la pausada reinicia");
			helper.assertTrue(runner.state() == NpcRunState.RUNNING && runner.stepCount() == 2, "Con los pasos nuevos");
			ok(helper, ServerNetHandlers.control(manager, npc, "cancel"), "Cancelar");
			ok(helper, ServerNetHandlers.control(manager, npc, "start"), "Iniciar la elegida");
			helper.assertTrue(runner.sequenceName().equals("Uno"), "Debe ejecutar la elegida");

			manager.despawn(npc);
			helper.runAfterDelay(3, () -> {
				manager.delete(npc);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void savingNeverTouchesTheRest(GameTestHelper helper) {
		NpcManager manager = manager(helper);
		String npc = "SeqKeep";
		create(helper, npc, List.of(waits("Uno", 1), waits("Dos", 2)));
		ok(helper, ServerNetHandlers.sequenceOp(manager, npc, "select", "Dos", ""), "Elegir");
		NpcDefinition before = manager.store().get(npc);
		ok(helper, ServerNetHandlers.saveSequence(manager, npc, "Uno", json(waits("Cambiado", 4))), "Guardar");
		NpcDefinition after = manager.store().get(npc);
		helper.assertTrue(after.name().equals(npc) && after.position().equals(before.position())
				&& after.selected().equals("Dos") && names(helper, npc).equals(List.of("Uno", "Dos"))
				&& after.find("Uno").steps().size() == 4 && after.find("Dos").equals(before.find("Dos")),
				"Solo debe cambiar Uno: " + after);

		// Guardar el NPC (nombre y posición) conserva las secuencias aunque lleguen otras
		SavedPosition old = before.position();
		SavedPosition up = new SavedPosition(old.x(), old.y() + 1, old.z(), old.yaw(), old.pitch(), old.dimension());
		NpcDefinition sent = new NpcDefinition(npc, up,
				List.of(waits("Intrusa", 1)), "Intrusa", null);
		ok(helper, ServerNetHandlers.saveNpc(manager, null, npc, NpcJson.toJson(sent).toString()), "Guardar el NPC");
		NpcDefinition saved = manager.store().get(npc);
		helper.assertTrue(saved.sequences().equals(after.sequences()) && saved.selected().equals("Dos")
				&& saved.position().y() == before.position().y() + 1, "Solo nombre y posición: " + saved);

		// El detalle del NPC ya no lleva las secuencias; cada una se pide aparte
		helper.assertTrue(NpcJson.fromJson(JsonParser.parseString(ServerNetHandlers.detailJson(manager, npc))
				.getAsJsonObject()).sequences().isEmpty(), "El detalle solo lleva nombre y posición");
		helper.assertTrue(NpcJson.sequenceFromJson(JsonParser.parseString(
				ServerNetHandlers.sequenceJson(manager, npc, "")).getAsJsonObject()).equals(saved.find("Dos")),
				"Sin nombre se devuelve la elegida");

		// Una secuencia de más de 32 KB se guarda y sobrevive a la recarga
		Sequence big = waits("Uno", 1000);
		helper.assertTrue(json(big).length() > 32767, "Debe pasar de 32 KB");
		ok(helper, ServerNetHandlers.saveSequence(manager, npc, "Uno", json(big)), "Guardar la grande");
		helper.assertTrue(manager.store().get(npc).find("Uno").steps().size() == 1000, "Los 1000 pasos");
		manager.delete(npc);
		helper.succeed();
	}

	@GameTest(maxTicks = 6000)
	public void sequenceCommands(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		NpcManager manager = manager(helper);
		String npc = "SeqCmd";
		create(helper, npc, List.of());
		CommandSourceStack console = server.createCommandSourceStack().withSuppressedOutput();
		java.util.function.Consumer<String> run = command -> server.getCommands()
				.performPrefixedCommand(console, command);

		run.accept("npc repeat " + npc + " times 3");
		helper.assertTrue(names(helper, npc).equals(List.of("Secuencia 1")), "repeat crea «Secuencia 1»");
		helper.assertTrue(manager.store().get(npc).selectedSequence().times() == 3, "Con su repetición");
		run.accept("npc sequence delete " + npc + " \"Secuencia 1\"");
		helper.assertTrue(names(helper, npc).isEmpty(), "delete con comillas");

		run.accept("npc step add " + npc + " {\"action\":\"otro:nada\"}");
		helper.assertTrue(names(helper, npc).isEmpty(), "Un paso inválido no crea nada");
		run.accept("npc step add " + npc + " {\"action\":\"npcplayers:wait\",\"params\":{\"ticks\":5}}");
		helper.assertTrue(names(helper, npc).equals(List.of("Secuencia 1")), "step add crea «Secuencia 1»");

		run.accept("npc sequence create " + npc + " \"Minar el túnel\"");
		run.accept("npc sequence create " + npc + " Pescar");
		run.accept("npc sequence rename " + npc + " Pescar \"Pesca nocturna\"");
		run.accept("npc sequence select " + npc + " \"minar el túnel\"");
		helper.assertTrue(manager.store().get(npc).selected().equals("Minar el túnel"), "select");
		run.accept("npc step add " + npc + " {\"action\":\"npcplayers:wait\",\"params\":{\"ticks\":7}}");
		helper.assertTrue(manager.store().get(npc).find("Minar el túnel").steps().size() == 1
				&& manager.store().get(npc).find("Secuencia 1").steps().size() == 1, "step actúa sobre la elegida");
		helper.assertTrue(names(helper, npc).equals(List.of("Secuencia 1", "Minar el túnel", "Pesca nocturna")),
				"Secuencias: " + names(helper, npc));
		run.accept("npc sequence list " + npc);
		run.accept("npc info " + npc);
		run.accept("npc step list " + npc);
		manager.delete(npc);

		NpcTestSlot.acquire(helper, () -> {
			create(helper, npc, List.of(waits("Uno", 1), waits("Dos tres", 1)));
			run.accept("npc start " + npc + " Nada");
			helper.assertTrue(manager.online(npc) == null, "Una secuencia que no existe no hace aparecer al NPC");
			run.accept("npc start " + npc + " \"Dos tres\"");
			SequenceRunner runner = manager.runner(npc);
			helper.assertTrue(runner != null && runner.sequenceName().equals("Dos tres"), "start con nombre");
			// La elegida no es la activa: se puede editar con los comandos
			run.accept("npc step clear " + npc);
			helper.assertTrue(manager.store().get(npc).find("Uno").steps().isEmpty(), "Se edita la elegida");
			run.accept("npc sequence select " + npc + " \"Dos tres\"");
			run.accept("npc step clear " + npc);
			run.accept("npc repeat " + npc + " forever");
			Sequence active = manager.store().get(npc).find("Dos tres");
			helper.assertTrue(active.steps().size() == 1 && active.repeat() == RepeatMode.ONCE,
					"step y repeat no modifican la secuencia en marcha: " + active);
			run.accept("npc cancel " + npc);
			run.accept("npc start " + npc);
			helper.assertTrue(runner.sequenceName().equals("Dos tres"), "start sin nombre usa la elegida");
			manager.despawn(npc);
			helper.runAfterDelay(3, () -> {
				manager.delete(npc);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void oldStoreIsMigrated(GameTestHelper helper) {
		try {
			Path file = Files.createTempFile("npcs-old", ".json");
			Files.writeString(file, "{\"npcs\":[{\"name\":\"Antiguo\",\"sequence\":{\"repeat\":\"forever\",\"times\":1,"
					+ "\"steps\":[{\"action\":\"npcplayers:wait\",\"params\":{\"ticks\":5}}]}}]}",
					StandardCharsets.UTF_8);
			NpcStore store = new NpcStore();
			store.load(file);
			store.save(file);
			NpcStore reloaded = new NpcStore();
			reloaded.load(file);
			Files.delete(file);
			NpcDefinition definition = reloaded.get("Antiguo");
			helper.assertTrue(definition != null && definition.selected().equals("Secuencia 1")
					&& definition.sequences().size() == 1
					&& definition.selectedSequence().repeat() == RepeatMode.FOREVER
					&& definition.selectedSequence().steps().size() == 1, "Migración: " + definition);
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		helper.succeed();
	}
}
