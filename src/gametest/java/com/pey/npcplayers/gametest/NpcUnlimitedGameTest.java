package com.pey.npcplayers.gametest;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Andar durante un tiempo, pasos sin límite, «Siguiente paso» e inclinación al caminar. */
public class NpcUnlimitedGameTest {
	private static final int TIMEOUT = 3000;
	private static final float PITCH = 30.0F;

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("npcplayers", path);
	}

	private static NpcManager manager(GameTestHelper helper) {
		return NpcManager.get(helper.getLevel().getServer());
	}

	private static void ground(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 1, z, Blocks.STONE);
			}
		}
	}

	private static void wall(GameTestHelper helper) {
		for (int z = 0; z < 8; z++) {
			helper.setBlock(4, 2, z, Blocks.STONE);
			helper.setBlock(4, 3, z, Blocks.STONE);
		}
	}

	/** Aparece mirando al este, con la inclinación {@link #PITCH}, e inicia la secuencia. */
	private static void run(GameTestHelper helper, String name, BlockPos relative, Sequence sequence,
			BiConsumer<NpcPlayer, SequenceRunner> action) {
		ground(helper);
		NpcTestSlot.acquire(helper, () -> {
			NpcManager manager = manager(helper);
			manager.delete(name);
			ServerLevel level = helper.getLevel();
			BlockPos abs = helper.absolutePos(relative);
			SavedPosition position = new SavedPosition(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, -90.0F, PITCH,
					level.dimension().identifier().toString());
			String error = manager.create(new NpcDefinition(name, position, sequence, null));
			helper.assertTrue(error == null, "No se pudo crear " + name + ": " + error);
			SpawnResult result = manager.spawn(name, position);
			helper.assertTrue(result.success(), "No se pudo hacer aparecer " + name + ": " + result.errorKey());
			SequenceRunner runner = manager.runner(result.player());
			helper.assertTrue(manager.startRun(name, null) == null, "startRun debe aceptar la secuencia");
			action.accept(result.player(), runner);
		});
	}

	private static void finish(GameTestHelper helper) {
		NpcTestSlot.release(helper);
		helper.succeed();
	}

	/** Lambda nueva cada vez: la prueba indexa sus tareas por instancia y reprogramar la misma se pierde. */
	private static void next(GameTestHelper helper, Runnable task) {
		helper.runAfterDelay(1, () -> task.run());
	}

	private static Sequence once(Step... steps) {
		return new Sequence("Secuencia 1", RepeatMode.ONCE, 1, List.of(steps));
	}

	private static Step step(String path, Object... pairs) {
		JsonObject params = new JsonObject();
		for (int i = 0; i < pairs.length; i += 2) {
			String key = (String) pairs[i];
			Object value = pairs[i + 1];
			if (value instanceof Boolean flag) {
				params.addProperty(key, flag);
			} else if (value instanceof Number number) {
				params.addProperty(key, number);
			} else {
				params.addProperty(key, (String) value);
			}
		}
		return new Step(id(path), params);
	}

	private static Step walkTicks(String direction, int ticks) {
		return step("move", "mode", "ticks", "direction", direction, "durationTicks", ticks);
	}

	private static Step walkUnlimited() {
		return step("move", "mode", "ticks", "direction", "facing", "unlimited", true, "durationTicks", 1);
	}

	private static Step longWait() {
		return step("wait", "ticks", 2000);
	}

	/** Tecla pulsada exactamente N ticks de la acción y soltada en el siguiente. */
	@GameTest(maxTicks = TIMEOUT)
	public void walkForTicksMovesExactlyThoseTicks(GameTestHelper helper) {
		int ticks = 12;
		run(helper, "UnlTicks", new BlockPos(1, 2, 4), once(longWait()), (npc, runner) -> {
			manager(helper).cancelRun("UnlTicks");
			// La acción se conduce a mano: los ticks físicos de un NPC recién aparecido no siguen a los de la prueba
			int[] tick = {0};
			ActionContext context = new ActionContext(npc, npc.input(), () -> tick[0]);
			NpcAction move = ActionRegistry.get(id("move"));
			JsonObject params = walkTicks("facing", ticks).params();
			move.start(context, params);
			for (tick[0] = 1; tick[0] <= ticks; tick[0]++) {
				helper.assertTrue(move.tick(context, params).isRunning(), "Debe seguir en el tick " + tick[0]);
				npc.input().apply();
				helper.assertTrue(npc.zza > 0.0F, "Debe avanzar en el tick " + tick[0]);
			}
			helper.assertTrue(move.tick(context, params).isDone(), "Debe terminar tras " + ticks + " ticks");
			npc.input().apply();
			helper.assertTrue(npc.zza == 0.0F, "Debe soltar la tecla al terminar");
			finish(helper);
		});
	}

	/** Dentro de una secuencia: anda y pasa al paso siguiente. */
	@GameTest(maxTicks = TIMEOUT)
	public void walkForTicksAdvancesSequence(GameTestHelper helper) {
		run(helper, "UnlAdvance", new BlockPos(1, 2, 4), once(walkTicks("facing", 30), longWait()), (npc, runner) -> {
			double startX = npc.getX();
			helper.runAfterDelay(60, () -> {
				helper.assertTrue(runner.stepIndex() == 1 && runner.state() == NpcRunState.RUNNING,
						"Debe estar en el paso 2, paso " + runner.stepIndex() + " " + runner.error());
				helper.assertTrue(npc.getX() - startX > 2.0, "Debe haber andado, x +" + (npc.getX() - startX));
				helper.assertTrue(npc.zza == 0.0F, "Debe soltar la tecla al terminar");
				finish(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void walkForTicksIntoWallEndsWithoutError(GameTestHelper helper) {
		wall(helper);
		run(helper, "UnlWall", new BlockPos(2, 2, 4), once(walkTicks("facing", 100)), (npc, runner) -> {
			helper.runAfterDelay(60, () -> {
				helper.assertTrue(runner.state() == NpcRunState.RUNNING && npc.zza > 0.0F,
						"A los 60 ticks debe seguir empujando, estado " + runner.state() + " " + runner.error());
				helper.runAfterDelay(60, () -> {
					helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Debe terminar, estado " + runner.state());
					helper.assertTrue(runner.error() == null, "Sin error, hay " + runner.error());
					finish(helper);
				});
			});
		});
	}

	/** Cada modo y dirección conserva la inclinación, durante el paso y al terminar. */
	@GameTest(maxTicks = TIMEOUT)
	public void everyMoveKeepsPitch(GameTestHelper helper) {
		BlockPos start = new BlockPos(4, 2, 4);
		BlockPos abs = helper.absolutePos(start);
		List<Step> steps = new ArrayList<>();
		for (String direction : List.of("north", "south", "west", "east", "facing", "back", "left", "right")) {
			steps.add(step("move", "mode", "blocks", "direction", direction, "blocks", 1.0));
		}
		steps.add(step("move", "mode", "coordinate", "x", abs.getX() + 0.5, "y", abs.getY(), "z", abs.getZ() + 0.5));
		for (String direction : List.of("north", "facing", "back", "left", "right")) {
			steps.add(walkTicks(direction, 5));
		}
		Sequence sequence = new Sequence("Secuencia 1", RepeatMode.ONCE, 1, steps);
		run(helper, "UnlPitch", start, sequence, (npc, runner) -> {
			Runnable[] watch = new Runnable[1];
			watch[0] = () -> {
				helper.assertTrue(Math.abs(npc.getXRot() - PITCH) < 0.01F,
						"Inclinación " + npc.getXRot() + " en el paso " + runner.stepIndex());
				helper.assertTrue(runner.state() != NpcRunState.PAUSED, "No debe pausarse: " + runner.error());
				if (runner.state() == NpcRunState.RUNNING) {
					next(helper, watch[0]);
					return;
				}
				finish(helper);
			};
			next(helper, watch[0]);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void unlimitedWalkStopsOnlyByControls(GameTestHelper helper) {
		wall(helper);
		run(helper, "UnlWalk", new BlockPos(2, 2, 4), once(walkUnlimited(), longWait()), (npc, runner) -> {
			helper.runAfterDelay(120, () -> {
				helper.assertTrue(runner.state() == NpcRunState.RUNNING && runner.stepIndex() == 0 && npc.zza > 0.0F,
						"Debe seguir andando: " + runner.state() + " " + runner.error());
				helper.assertTrue(manager(helper).pauseRun("UnlWalk") == null, "Debe poder pausarse");
				helper.runAfterDelay(3, () -> {
					helper.assertTrue(npc.zza == 0.0F, "Al pausar debe soltar la tecla");
					helper.assertTrue(manager(helper).resumeRun("UnlWalk") == null, "Debe poder reanudarse");
					helper.runAfterDelay(5, () -> {
						helper.assertTrue(npc.zza > 0.0F, "Al reanudar debe volver a andar");
						helper.assertTrue(manager(helper).skipRun("UnlWalk") == null, "Debe poder saltarse");
						helper.runAfterDelay(3, () -> {
							helper.assertTrue(runner.stepIndex() == 1 && npc.zza == 0.0F,
									"Debe estar en el paso 2 y quieto, paso " + runner.stepIndex());
							finish(helper);
						});
					});
				});
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void unlimitedSneakAndWaitKeepRunning(GameTestHelper helper) {
		Step sneak = step("pose", "op", "sneak", "unlimited", true, "durationTicks", 5);
		Step wait = step("wait", "unlimited", true, "ticks", 5);
		run(helper, "UnlPose", new BlockPos(2, 2, 4), once(sneak, wait, longWait()), (npc, runner) -> {
			helper.runAfterDelay(60, () -> {
				helper.assertTrue(runner.stepIndex() == 0 && npc.isShiftKeyDown(), "Debe seguir agachado");
				helper.assertTrue(manager(helper).skipRun("UnlPose") == null, "Debe poder saltarse");
				helper.runAfterDelay(60, () -> {
					helper.assertTrue(runner.stepIndex() == 1 && runner.state() == NpcRunState.RUNNING,
							"Debe seguir esperando, paso " + runner.stepIndex());
					helper.assertTrue(!npc.isShiftKeyDown(), "Al saltar debe levantarse");
					helper.assertTrue(manager(helper).cancelRun("UnlPose") == null, "Debe poder cancelarse");
					helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Debe quedar parado");
					finish(helper);
				});
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void unlimitedJumpAndClickKeepRunning(GameTestHelper helper) {
		Step jump = step("pose", "op", "jump", "unlimited", true, "durationTicks", 1);
		Step continuous = step("click", "button", "attack", "frequency", "continuous", "unlimited", true,
				"durationTicks", 2);
		Step interval = step("click", "button", "use", "frequency", "interval", "interval", 10, "unlimited", true,
				"durationTicks", 2);
		run(helper, "UnlClick", new BlockPos(2, 2, 4), once(jump, continuous, interval), (npc, runner) -> {
			double ground = npc.getY();
			helper.runAfterDelay(40, () -> {
				helper.assertTrue(runner.stepIndex() == 0, "Debe seguir saltando");
				double[] highest = {npc.getY()};
				for (int i = 1; i <= 20; i++) {
					helper.runAfterDelay(i, () -> highest[0] = Math.max(highest[0], npc.getY()));
				}
				helper.runAfterDelay(21, () -> {
					helper.assertTrue(highest[0] > ground + 0.4, "Debe seguir saltando pasados 40 ticks");
					manager(helper).skipRun("UnlClick");
					helper.runAfterDelay(40, () -> {
						helper.assertTrue(runner.stepIndex() == 1 && runner.state() == NpcRunState.RUNNING,
								"«Continua» sin límite no debe acabar, paso " + runner.stepIndex());
						helper.assertTrue(npc.isSwinging(), "Debe seguir atacando");
						manager(helper).skipRun("UnlClick");
						helper.runAfterDelay(40, () -> {
							helper.assertTrue(runner.stepIndex() == 2 && runner.state() == NpcRunState.RUNNING,
									"«Cada N ticks» sin límite no debe acabar, paso " + runner.stepIndex());
							finish(helper);
						});
					});
				});
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void skipAfterStuckAndUnavailableStep(GameTestHelper helper) {
		wall(helper);
		Step move = step("move", "mode", "blocks", "direction", "facing", "blocks", 4.0);
		Step unknown = new Step(Identifier.fromNamespaceAndPath("otro", "mod_no_existe"), new JsonObject());
		run(helper, "UnlStuck", new BlockPos(2, 2, 4), once(move, unknown, longWait()), (npc, runner) -> {
			helper.runAfterDelay(120, () -> {
				helper.assertTrue("npcplayers.error.run.stuck".equals(runner.error()), "Error " + runner.error());
				MinecraftServer server = helper.getLevel().getServer();
				// Por comando, como lo usaría un jugador
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
						"npc skip UnlStuck");
				helper.assertTrue(runner.stepIndex() == 1 && runner.state() == NpcRunState.PAUSED,
						"El paso no disponible vuelve a pausar, paso " + runner.stepIndex());
				helper.assertTrue("npcplayers.error.unknown_action".equals(runner.error()), "Error " + runner.error());
				helper.assertTrue(ServerNetHandlers.control(manager(helper), "UnlStuck", "skip").isEmpty(),
						"Debe poder saltarse el paso no disponible");
				helper.assertTrue(runner.stepIndex() == 2 && runner.state() == NpcRunState.RUNNING
						&& runner.error() == null, "Debe seguir en el paso 3 sin error");
				finish(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void skipOnLastStepAppliesRepeat(GameTestHelper helper) {
		Sequence twice = new Sequence("Secuencia 1", RepeatMode.TIMES, 2, List.of(longWait()));
		run(helper, "UnlLast", new BlockPos(2, 2, 4), twice, (npc, runner) -> {
			NpcManager manager = manager(helper);
			helper.assertTrue(manager.skipRun("UnlLast") == null, "Primer salto");
			helper.assertTrue(runner.state() == NpcRunState.RUNNING && runner.loop() == 1 && runner.stepIndex() == 0,
					"Debe empezar la segunda vuelta, vuelta " + runner.loop());
			helper.assertTrue(manager.skipRun("UnlLast") == null, "Segundo salto");
			helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Debe terminar, estado " + runner.state());
			helper.assertTrue("npcplayers.error.run.not_active".equals(manager.skipRun("UnlLast")),
					"Sin secuencia activa debe dar error");
			finish(helper);
		});
	}

	/** Saltar para la acción una sola vez, tanto en marcha como en pausa. */
	@GameTest(maxTicks = TIMEOUT)
	public void skipStopsActionOnce(GameTestHelper helper) {
		Identifier countId = Identifier.fromNamespaceAndPath("npcplayers_test", "count_stop");
		if (ActionRegistry.get(countId) == null) {
			ActionRegistry.register(new CountStopAction(countId));
		}
		Step counting = new Step(countId, new JsonObject());
		run(helper, "UnlCount", new BlockPos(2, 2, 4), once(counting, counting, longWait()), (npc, runner) -> {
			NpcManager manager = manager(helper);
			CountStopAction.STOPS.set(0);
			manager.skipRun("UnlCount");
			helper.assertTrue(CountStopAction.STOPS.get() == 1, "En marcha: un stop, " + CountStopAction.STOPS.get());
			manager.pauseRun("UnlCount");
			manager.skipRun("UnlCount");
			helper.assertTrue(CountStopAction.STOPS.get() == 2, "En pausa: sin segundo stop, "
					+ CountStopAction.STOPS.get());
			helper.assertTrue(runner.stepIndex() == 2 && runner.state() == NpcRunState.RUNNING,
					"Debe quedar en marcha en el paso 3");
			finish(helper);
		});
	}

	private static final class CountStopAction implements NpcAction {
		private static final AtomicInteger STOPS = new AtomicInteger();
		private final Identifier id;

		private CountStopAction(Identifier id) {
			this.id = id;
		}

		@Override
		public Identifier id() {
			return this.id;
		}

		@Override
		public JsonObject defaultParams() {
			return new JsonObject();
		}

		@Override
		public List<ParamField> fields() {
			return List.of();
		}

		@Override
		public Component describe(JsonObject params) {
			return Component.literal("count");
		}

		@Override
		public String validate(JsonObject params) {
			return null;
		}

		@Override
		public void start(ActionContext ctx, JsonObject params) {
		}

		@Override
		public StepResult tick(ActionContext ctx, JsonObject params) {
			return StepResult.RUNNING;
		}

		@Override
		public void stop(ActionContext ctx) {
			STOPS.incrementAndGet();
		}
	}
}
