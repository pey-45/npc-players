package com.pey.npcplayers.gametest;

import com.google.gson.JsonObject;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

public class NpcActionsGameTest {
	/* El servidor de pruebas tiene max-players = 1: cada prueba espera su turno con NpcTestSlot. */
	private static final int TIMEOUT = 3000;

	/** Mensajes de chat de NPC contados por texto, para comprobar que cada paso Chat dice el mensaje una vez. */
	private static final Map<String, Integer> CHAT_MESSAGES = new ConcurrentHashMap<>();

	static {
		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
			if (sender instanceof NpcPlayer) {
				CHAT_MESSAGES.merge(message.signedContent(), 1, Integer::sum);
			}
		});
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("npcplayers", path);
	}

	private static NpcManager manager(GameTestHelper helper) {
		return NpcManager.get(helper.getLevel().getServer());
	}

	private static void onFree(GameTestHelper helper, String name, BlockPos relative, float yaw, Sequence sequence,
			Consumer<NpcPlayer> action) {
		whenFree(helper, name, () -> action.accept(spawn(helper, name, relative, yaw, sequence)));
	}

	/** Ejecuta la acción cuando hay hueco de jugador; no hace aparecer a nadie por sí solo. */
	private static void whenFree(GameTestHelper helper, String name, Runnable action) {
		NpcTestSlot.acquire(helper, action);
	}

	private static NpcPlayer spawn(GameTestHelper helper, String name, BlockPos relative, float yaw, Sequence sequence) {
		ServerLevel level = helper.getLevel();
		NpcManager manager = manager(helper);
		manager.delete(name);
		BlockPos abs = helper.absolutePos(relative);
		SavedPosition position = new SavedPosition(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, yaw, 0.0F,
				level.dimension().identifier().toString());
		String error = manager.create(new NpcDefinition(name, position, sequence, null));
		helper.assertTrue(error == null, "No se pudo crear " + name + ": " + error);
		SpawnResult result = manager.spawn(name, position);
		helper.assertTrue(result.success(), "No se pudo hacer aparecer " + name + ": " + result.errorKey());
		return result.player();
	}

	private static void finish(GameTestHelper helper, String name) {
		NpcTestSlot.release(helper);
		helper.succeed();
	}

	private static void ground(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 1, z, Blocks.STONE);
			}
		}
	}

	private static Sequence once(Step... steps) {
		return new Sequence("Secuencia 1", RepeatMode.ONCE, 1, List.of(steps));
	}

	private static Step waitStep(int ticks) {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", ticks);
		return new Step(id("wait"), params);
	}

	private static Step moveStep(String direction, double blocks) {
		JsonObject params = new JsonObject();
		params.addProperty("mode", "blocks");
		params.addProperty("direction", direction);
		params.addProperty("blocks", blocks);
		return new Step(id("move"), params);
	}

	private static Step lookAtBlockStep(BlockPos absolute) {
		JsonObject params = new JsonObject();
		params.addProperty("target", "block");
		params.addProperty("x", absolute.getX());
		params.addProperty("y", absolute.getY());
		params.addProperty("z", absolute.getZ());
		return new Step(id("look"), params);
	}

	private static Step clickStep(String button, String frequency) {
		JsonObject params = new JsonObject();
		params.addProperty("button", button);
		params.addProperty("frequency", frequency);
		return new Step(id("click"), params);
	}

	private static Step inventoryStep(String op, int slot) {
		JsonObject params = new JsonObject();
		params.addProperty("op", op);
		params.addProperty("slot", slot);
		params.addProperty("fromZone", "hand");
		params.addProperty("fromColumn", 1);
		params.addProperty("toZone", "head");
		params.addProperty("toColumn", 1);
		params.addProperty("item", "minecraft:bread");
		params.addProperty("stack", false);
		return new Step(id("inventory"), params);
	}

	private static Step chatCommandStep(String text) {
		JsonObject params = new JsonObject();
		params.addProperty("kind", "command");
		params.addProperty("text", text);
		return new Step(id("chat"), params);
	}

	private static Step chatMessageStep(String text) {
		JsonObject params = new JsonObject();
		params.addProperty("kind", "message");
		params.addProperty("text", text);
		return new Step(id("chat"), params);
	}

	@GameTest(maxTicks = TIMEOUT)
	public void waitFinishesAfterTicks(GameTestHelper helper) {
		ground(helper);
		String name = "ActWait";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, once(waitStep(20)), npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(5, () -> helper.assertTrue(runner.state() == NpcRunState.RUNNING,
					"Debe estar en marcha, no " + runner.state()));
			helper.runAfterDelay(60, () -> {
				helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Debe terminar, estado " + runner.state());
				finish(helper, name);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveWalksToDestination(GameTestHelper helper) {
		ground(helper);
		String name = "ActMove";
		BlockPos start = new BlockPos(2, 2, 4);
		BlockPos absoluteStart = helper.absolutePos(start);
		onFree(helper, name, start, -90.0F, once(moveStep("east", 3.0)), npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			// Se comprueba en cuanto termina la secuencia, sin depender de cuántos ticks tarde.
			helper.succeedWhen(() -> {
				helper.assertTrue(runner.state() != NpcRunState.PAUSED, "No debe pausarse, error " + runner.error());
				helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Aún no ha terminado");
				double dx = npc.getX() - (absoluteStart.getX() + 0.5 + 3.0);
				double dz = npc.getZ() - (absoluteStart.getZ() + 0.5);
				helper.assertTrue(Math.sqrt(dx * dx + dz * dz) <= 0.5,
						"Debe acabar junto al destino, está en " + npc.getX() + ", " + npc.getZ());
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveIntoWallFailsStuck(GameTestHelper helper) {
		ground(helper);
		helper.setBlock(4, 2, 4, Blocks.STONE);
		helper.setBlock(4, 3, 4, Blocks.STONE);
		String name = "ActStuck";
		onFree(helper, name, new BlockPos(2, 2, 4), -90.0F, once(moveStep("east", 3.0)), npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(180, () -> {
				helper.assertTrue(runner.state() == NpcRunState.PAUSED, "Debe pausarse, estado " + runner.state());
				helper.assertTrue("npcplayers.error.run.stuck".equals(runner.error()),
						"El error debe ser run.stuck, es " + runner.error());
				finish(helper, name);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void breaksBlock(GameTestHelper helper) {
		ground(helper);
		BlockPos relativeTarget = new BlockPos(4, 2, 4);
		helper.setBlock(relativeTarget, Blocks.DIRT);
		// El bloque de detrás no debe tocarse: el paso acaba justo al romper el primero
		BlockPos behind = new BlockPos(5, 2, 4);
		helper.setBlock(behind, Blocks.DIRT);
		String name = "ActBreak";
		onFree(helper, name, new BlockPos(2, 2, 4), -90.0F,
				once(lookAtBlockStep(helper.absolutePos(relativeTarget)), clickStep("attack", "until_broken")), npc -> {
					SequenceRunner runner = manager(helper).runner(npc);
					// Las estadísticas se guardan por jugador entre ejecuciones: se compara con el valor previo.
					int minedBefore = npc.getStats().getValue(Stats.BLOCK_MINED.get(Blocks.DIRT));
					helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
					helper.runAfterDelay(220, () -> {
						helper.assertTrue(helper.getBlockState(relativeTarget).isAir(),
								"El bloque debe ser aire, es " + helper.getBlockState(relativeTarget));
						int mined = npc.getStats().getValue(Stats.BLOCK_MINED.get(Blocks.DIRT));
						helper.assertTrue(helper.getBlockState(behind).is(Blocks.DIRT),
								"El bloque de detrás debe seguir intacto, es " + helper.getBlockState(behind));
						helper.assertTrue(mined == minedBefore + 1,
								"La estadística de tierra picada debe subir 1, pasó de " + minedBefore + " a " + mined);
						helper.assertTrue(runner.state() == NpcRunState.STOPPED,
								"Debe terminar, estado " + runner.state());
						finish(helper, name);
					});
				});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void placesBlock(GameTestHelper helper) {
		ground(helper);
		BlockPos relativeTarget = new BlockPos(4, 2, 4);
		String name = "ActPlace";
		// Para colocar se mira al bloque de apoyo (el suelo) y se usa, como un jugador
		onFree(helper, name, new BlockPos(2, 2, 4), -90.0F,
				once(lookAtBlockStep(helper.absolutePos(relativeTarget.below())), clickStep("use", "once")), npc -> {
					npc.getInventory().setSelectedSlot(0);
					npc.getInventory().setItem(0, new ItemStack(Items.DIRT, 4));
					SequenceRunner runner = manager(helper).runner(npc);
					helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
					helper.runAfterDelay(60, () -> {
						helper.assertTrue(helper.getBlockState(relativeTarget).is(Blocks.DIRT),
								"Debe aparecer tierra, es " + helper.getBlockState(relativeTarget));
						helper.assertTrue(runner.state() == NpcRunState.STOPPED,
								"Debe terminar, estado " + runner.state());
						finish(helper, name);
					});
				});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void inventorySelectsSlot(GameTestHelper helper) {
		ground(helper);
		String name = "ActSlot";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, once(inventoryStep("select_slot", 3)), npc -> {
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(30, () -> {
				helper.assertTrue(npc.getInventory().getSelectedSlot() == 2,
						"La ranura debe ser 2, es " + npc.getInventory().getSelectedSlot());
				finish(helper, name);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void repeatsTimes(GameTestHelper helper) {
		ground(helper);
		String name = "ActRepeat";
		Sequence sequence = new Sequence("Secuencia 1", RepeatMode.TIMES, 3, List.of(waitStep(1)));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(40, () -> {
				helper.assertTrue(runner.loop() == 3, "Deben ser 3 vueltas, son " + runner.loop());
				helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Debe terminar, estado " + runner.state());
				finish(helper, name);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void pauseAndResumeKeepIndex(GameTestHelper helper) {
		ground(helper);
		String name = "ActPause";
		Sequence sequence = once(waitStep(30), waitStep(30));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(40, () -> {
				helper.assertTrue(runner.stepIndex() == 1, "Debe ir por el paso 1, va por " + runner.stepIndex());
				helper.assertTrue(manager(helper).pauseRun(name) == null, "pauseRun debe funcionar");
				helper.assertTrue(runner.state() == NpcRunState.PAUSED, "Debe quedar pausado");
				helper.assertTrue(runner.stepIndex() == 1, "El índice debe conservarse al pausar");
				helper.assertTrue(manager(helper).resumeRun(name) == null, "resumeRun debe funcionar");
				helper.assertTrue(runner.state() == NpcRunState.RUNNING, "Debe reanudarse");
				helper.assertTrue(runner.stepIndex() == 1, "El índice debe conservarse al reanudar");
				helper.assertTrue(manager(helper).cancelRun(name) == null, "cancelRun debe funcionar");
				finish(helper, name);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void chatCommandFinishes(GameTestHelper helper) {
		ground(helper);
		String name = "ActChat";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, once(chatCommandStep("say hola")), npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(40, () -> {
				helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Debe terminar, estado " + runner.state());
				finish(helper, name);
			});
		});
	}

	/** Chat y Comando deben ejecutarse exactamente una vez por vuelta, no dos. */
	@GameTest(maxTicks = TIMEOUT)
	public void chatAndCommandRunOncePerLoop(GameTestHelper helper) {
		ground(helper);
		String name = "ActOnce";
		String chatMarker = "npcplayers-once-chat";
		String commandMarker = "npcplayers-once-command";
		Sequence sequence = new Sequence("Secuencia 1", RepeatMode.TIMES, 2, List.of(
				waitStep(2), chatMessageStep(chatMarker), chatCommandStep("me " + commandMarker)));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(30, () -> {
				int chats = CHAT_MESSAGES.getOrDefault(chatMarker, 0);
				int commands = CHAT_MESSAGES.getOrDefault(commandMarker, 0);
				NpcRunState state = runner.state();
				int loop = runner.loop();
				CHAT_MESSAGES.remove(chatMarker);
				CHAT_MESSAGES.remove(commandMarker);
				// Desconectar antes de comprobar: si falla, libera el único hueco de jugador.
				manager(helper).despawn(name);
				helper.assertTrue(chats == 2, "El paso Chat debe decir el mensaje una vez por vuelta (2), dijo " + chats);
				helper.assertTrue(commands == 2,
						"El paso Comando debe ejecutarse una vez por vuelta (2), ejecutó " + commands);
				helper.assertTrue(loop == 2, "Deben ser 2 vueltas, son " + loop);
				helper.assertTrue(state == NpcRunState.STOPPED, "Debe terminar, estado " + state);
				helper.succeed();
			});
		});
	}

	/** Lo mismo cuando «Iniciar» es lo que hace aparecer al NPC: un mensaje y un comando, una sola vez. */
	@GameTest(maxTicks = TIMEOUT)
	public void startSpawnsAndRunsOnce(GameTestHelper helper) {
		ground(helper);
		String name = "ActOnceSpawn";
		String chatMarker = "npcplayers-start-chat";
		String commandMarker = "npcplayers-start-command";
		whenFree(helper, name, () -> {
			NpcManager manager = manager(helper);
			manager.delete(name);
			ServerLevel level = helper.getLevel();
			BlockPos absolute = helper.absolutePos(new BlockPos(2, 2, 4));
			SavedPosition position = new SavedPosition(absolute.getX() + 0.5, absolute.getY(),
					absolute.getZ() + 0.5, 0.0F, 0.0F, level.dimension().identifier().toString());
			Sequence sequence = once(waitStep(2), chatMessageStep(chatMarker),
					chatCommandStep("me " + commandMarker));
			String error = manager.create(new NpcDefinition(name, position, sequence, null));
			helper.assertTrue(error == null, "No se pudo crear " + name + ": " + error);

			List<FieldError> errors = ServerNetHandlers.control(manager, name, "start");
			helper.assertTrue(errors.isEmpty(), "Iniciar debe aparecer y arrancar: " + errors);
			helper.assertTrue(manager.online(name) != null, "Iniciar debe hacer aparecer al NPC");
			SequenceRunner runner = manager.runner(name);
			helper.assertTrue(runner != null, "El NPC aparecido debe tener un runner");

			helper.runAfterDelay(30, () -> {
				int chats = CHAT_MESSAGES.getOrDefault(chatMarker, 0);
				int commands = CHAT_MESSAGES.getOrDefault(commandMarker, 0);
				NpcRunState state = runner.state();
				CHAT_MESSAGES.remove(chatMarker);
				CHAT_MESSAGES.remove(commandMarker);
				manager.despawn(name);
				helper.assertTrue(chats == 1, "El paso Chat debe decir el mensaje una sola vez, dijo " + chats);
				helper.assertTrue(commands == 1, "El paso Comando debe ejecutarse una sola vez, ejecutó " + commands);
				helper.assertTrue(state == NpcRunState.STOPPED, "Debe terminar, estado " + state);
				helper.succeed();
			});
		});
	}
}
