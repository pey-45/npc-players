package com.pey.npcplayers.gametest;

import com.google.gson.JsonObject;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcRunState;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.npc.SpawnResult;
import com.pey.npcplayers.run.SequenceRunner;
import java.util.List;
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

public class NpcActionsGameTest {
	/*
	 * El servidor de pruebas tiene max-players = 1, así que cada prueba espera a que no haya
	 * otro NPC conectado antes de aparecer el suyo.
	 */
	private static final int TIMEOUT = 3000;
	/** NpcSpawnGameTest ocupa el único hueco de jugador hasta ~tick 214 y comprueba la cuenta. */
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
		action.accept(spawn(helper, name, relative, yaw, sequence));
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
		manager(helper).despawn(name);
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
		return new Sequence(RepeatMode.ONCE, 1, List.of(steps));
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

	private static Step blockStep(String op, BlockPos absolute) {
		JsonObject params = new JsonObject();
		params.addProperty("op", op);
		params.addProperty("x", absolute.getX());
		params.addProperty("y", absolute.getY());
		params.addProperty("z", absolute.getZ());
		return new Step(id("block"), params);
	}

	private static Step inventoryStep(String op, int slot) {
		JsonObject params = new JsonObject();
		params.addProperty("op", op);
		params.addProperty("slot", slot);
		return new Step(id("inventory"), params);
	}

	private static Step chatCommandStep(String text) {
		JsonObject params = new JsonObject();
		params.addProperty("kind", "command");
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
			helper.assertTrue(manager(helper).startRun(name) == null, "startRun debe aceptar la secuencia");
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
			helper.assertTrue(manager(helper).startRun(name) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(180, () -> {
				double dx = npc.getX() - (absoluteStart.getX() + 0.5 + 3.0);
				double dz = npc.getZ() - (absoluteStart.getZ() + 0.5);
				helper.assertTrue(Math.sqrt(dx * dx + dz * dz) <= 0.5,
						"Debe acabar junto al destino, está en " + npc.getX() + ", " + npc.getZ());
				helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Debe terminar, estado " + runner.state());
				finish(helper, name);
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
			helper.assertTrue(manager(helper).startRun(name) == null, "startRun debe aceptar la secuencia");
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
		String name = "ActBreak";
		onFree(helper, name, new BlockPos(2, 2, 4), -90.0F,
				once(blockStep("break", helper.absolutePos(relativeTarget))), npc -> {
					SequenceRunner runner = manager(helper).runner(npc);
					helper.assertTrue(manager(helper).startRun(name) == null, "startRun debe aceptar la secuencia");
					helper.runAfterDelay(220, () -> {
						helper.assertTrue(helper.getBlockState(relativeTarget).isAir(),
								"El bloque debe ser aire, es " + helper.getBlockState(relativeTarget));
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
		onFree(helper, name, new BlockPos(2, 2, 4), -90.0F,
				once(blockStep("place", helper.absolutePos(relativeTarget))), npc -> {
					npc.getInventory().setSelectedSlot(0);
					npc.getInventory().setItem(0, new ItemStack(Items.DIRT, 4));
					SequenceRunner runner = manager(helper).runner(npc);
					helper.assertTrue(manager(helper).startRun(name) == null, "startRun debe aceptar la secuencia");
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
			helper.assertTrue(manager(helper).startRun(name) == null, "startRun debe aceptar la secuencia");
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
		Sequence sequence = new Sequence(RepeatMode.TIMES, 3, List.of(waitStep(1)));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(manager(helper).startRun(name) == null, "startRun debe aceptar la secuencia");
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
			helper.assertTrue(manager(helper).startRun(name) == null, "startRun debe aceptar la secuencia");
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
			helper.assertTrue(manager(helper).startRun(name) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(40, () -> {
				helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Debe terminar, estado " + runner.state());
				finish(helper, name);
			});
		});
	}
}
