package com.pey.npcplayers.gametest;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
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
import com.pey.npcplayers.store.ModConfig;
import com.pey.npcplayers.store.TemplateCodec;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;

/**
 * Pruebas de juego del comportamiento de jugador real (R2), la API (R23), plantillas (R28), borrado (R30/R31),
 * el límite del servidor (R26) y las dimensiones.
 *
 * <p>El servidor de pruebas tiene {@code max-players = 1}: cada prueba espera su turno con {@link NpcTestSlot}.
 */
public class NpcBehaviorGameTest {
	private static final int TIMEOUT = 3000;

	private static final Identifier MARCA_ID = Identifier.fromNamespaceAndPath("npcplayers-gametest", "marca");
	private static final AtomicBoolean MARCA_EJECUTADA = new AtomicBoolean();

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("npcplayers", path);
	}

	private static NpcManager manager(GameTestHelper helper) {
		return NpcManager.get(helper.getLevel().getServer());
	}

	private static void whenFree(GameTestHelper helper, Runnable action) {
		NpcTestSlot.acquire(helper, action);
	}

	private static void onFree(GameTestHelper helper, String name, BlockPos relative, float yaw, Sequence sequence,
			Consumer<NpcPlayer> action) {
		whenFree(helper, () -> action.accept(spawn(helper, name, relative, yaw, sequence)));
	}

	private static SavedPosition positionAt(GameTestHelper helper, BlockPos relative, float yaw) {
		ServerLevel level = helper.getLevel();
		BlockPos absolute = helper.absolutePos(relative);
		return new SavedPosition(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5, yaw, 0.0F,
				level.dimension().identifier().toString());
	}

	private static NpcPlayer spawn(GameTestHelper helper, String name, BlockPos relative, float yaw, Sequence sequence) {
		NpcManager manager = manager(helper);
		manager.delete(name);
		SavedPosition position = positionAt(helper, relative, yaw);
		String error = manager.create(new NpcDefinition(name, position, sequence, null));
		helper.assertTrue(error == null, "No se pudo crear " + name + ": " + error);
		SpawnResult result = manager.spawn(name, position);
		helper.assertTrue(result.success(), "No se pudo hacer aparecer " + name + ": " + result.errorKey());
		return result.player();
	}

	private static void finish(GameTestHelper helper) {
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

	private static Step moveStep(String direction, double blocks, String gait) {
		JsonObject params = new JsonObject();
		params.addProperty("mode", "blocks");
		params.addProperty("direction", direction);
		params.addProperty("blocks", blocks);
		params.addProperty("gait", gait);
		return new Step(id("move"), params);
	}

	/** SleepStatus es privado en ServerLevel; se lee para comprobar la cuenta real del nivel. */
	private static SleepStatus sleepStatus(ServerLevel level) {
		try {
			Field field = ServerLevel.class.getDeclaredField("sleepStatus");
			field.setAccessible(true);
			return (SleepStatus) field.get(level);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("No se pudo leer ServerLevel.sleepStatus", e);
		}
	}

	private static synchronized void ensureMarcaRegistered() {
		if (ActionRegistry.get(MARCA_ID) == null) {
			ActionRegistry.register(new MarcaAction());
		}
	}

	@GameTest(maxTicks = TIMEOUT)
	public void mobTargetsNpcWithoutHurtingIt(GameTestHelper helper) {
		ground(helper);
		String name = "BehMob";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, Sequence.empty(), npc -> {
			float health = npc.getHealth();
			Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(5, 2, 4));
			helper.runAfterDelay(100, () -> {
				helper.assertTrue(zombie.isAlive(), "El zombi debe seguir vivo para poder atacar");
				helper.assertTrue(zombie.getTarget() == npc,
						"El zombi debe tener al NPC como objetivo, objetivo: " + zombie.getTarget());
				helper.assertTrue(npc.getHealth() == health,
						"El NPC no debe perder vida, vida " + npc.getHealth() + " de " + health);
				helper.assertTrue(npc.isAlive(), "El NPC debe seguir vivo");
				helper.discard(zombie);
				finish(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void npcCanBePushed(GameTestHelper helper) {
		ground(helper);
		String name = "BehPush";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, Sequence.empty(), npc -> {
			double before = npc.getX();
			npc.push(0.6, 0.0, 0.0);
			helper.runAfterDelay(5, () -> {
				helper.assertTrue(npc.getX() - before > 0.05,
						"Empujar debe mover al NPC, x pasó de " + before + " a " + npc.getX());
				finish(helper);
			});
		});
	}

	/** El empuje que aplica un jugador (p. ej. una estocada) mueve al NPC; sin el mixin se anularía. */
	@GameTest(maxTicks = TIMEOUT)
	public void npcKeepsPlayerKnockback(GameTestHelper helper) {
		ground(helper);
		String name = "BehKnock";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, Sequence.empty(), npc -> {
			Player attacker = helper.makeMockServerPlayer(GameType.SURVIVAL);
			attacker.setYRot(-90.0F);
			double before = npc.getX();
			// Velocidad pendiente de enviar, como tras un golpe de hoglin o ravager: es cuando vanilla la anularía
			npc.syncVelocity = true;
			attacker.causeExtraKnockback(npc, 0.4F, npc.getDeltaMovement(),
					attacker.damageSources().playerAttack(attacker), 0.0F, false);
			helper.assertTrue(npc.getDeltaMovement().x > 0.1,
					"El empuje debe darle velocidad al NPC, velocidad: " + npc.getDeltaMovement());
			helper.runAfterDelay(5, () -> {
				helper.assertTrue(npc.getX() - before > 0.05,
						"El empuje debe mover al NPC, x pasó de " + before + " a " + npc.getX());
				finish(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void npcCountsForSleeping(GameTestHelper helper) {
		ground(helper);
		String name = "BehSleep";
		BlockPos bedRelative = new BlockPos(3, 2, 4);
		helper.setBlock(bedRelative, Blocks.BED.red());
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, Sequence.empty(), npc -> {
			ServerLevel level = helper.getLevel();
			helper.runAfterDelay(5, () -> {
				BlockPos bed = helper.absolutePos(bedRelative);
				helper.assertTrue(npc.startSleeping(bed), "El NPC debe poder acostarse");
				// startSleeping no actualiza la lista; es lo que hace ServerPlayer.startSleepInBed al final.
				level.updateSleepingPlayerList();
				helper.assertTrue(npc.isSleeping(), "El NPC debe estar durmiendo");

				// ServerLevel.updateSleepingPlayerList usa SleepStatus.update(level.players()): cuenta a todo
				// jugador no espectador, durmiendo o no. El NPC es un ServerPlayer más en esa lista.
				SleepStatus status = sleepStatus(level);
				helper.assertTrue(level.players().contains(npc), "El NPC debe estar en la lista de jugadores del nivel");
				helper.assertTrue(status.sleepersNeeded(100) == 1,
						"SleepStatus debe contar al NPC como jugador activo, cuenta " + status.sleepersNeeded(100));
				helper.assertTrue(status.amountSleeping() == 1,
						"SleepStatus debe contar al NPC dormido, cuenta " + status.amountSleeping());

				npc.stopSleepInBed(true, true);
				finish(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void npcLoadsPlayerChunks(GameTestHelper helper) {
		ground(helper);
		String name = "BehChunk";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, Sequence.empty(), npc -> {
			MinecraftServer server = helper.getLevel().getServer();
			// GameTestServer crea su PlayerList sin distancia de simulación (0). Se sube para comprobar el
			// comportamiento normal de un jugador, que carga los chunks de alrededor.
			int previousDistance = server.getPlayerList().getSimulationDistance();
			server.getPlayerList().setSimulationDistance(5);
			helper.runAfterDelay(80, () -> {
				try {
					ServerLevel level = helper.getLevel();
					DistanceManager distanceManager = level.getChunkSource().chunkMap.getDistanceManager();
					ChunkPos npcChunk = npc.chunkPosition();
					helper.assertTrue(level.getChunkSource().hasChunk(npcChunk.x(), npcChunk.z()),
							"El chunk del NPC debe estar cargado");
					helper.assertTrue(distanceManager.inEntityTickingRange(npcChunk.pack()),
							"El chunk del NPC debe estar en entidad-tickeo");
					ChunkPos far = new ChunkPos(npcChunk.x() + 4, npcChunk.z());
					helper.assertTrue(level.getChunkSource().hasChunk(far.x(), far.z()),
							"El chunk a 4 del NPC debe estar cargado como chunk de jugador");
					helper.assertTrue(distanceManager.inEntityTickingRange(far.pack()),
							"El chunk a 4 del NPC debe estar en entidad-tickeo");
				} finally {
					server.getPlayerList().setSimulationDistance(previousDistance);
				}
				finish(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void walkingCountsStats(GameTestHelper helper) {
		ground(helper);
		String name = "BehStats";
		onFree(helper, name, new BlockPos(2, 2, 4), -90.0F, once(moveStep("east", 4.0, "walk")), npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Aún no ha terminado: " + runner.state());
				int walked = npc.getStats().getValue(Stats.CUSTOM.get(Stats.WALK_ONE_CM));
				helper.assertTrue(walked > 0, "La estadística de caminar debe sumar, vale " + walked);
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void advancementsCanBeAwarded(GameTestHelper helper) {
		ground(helper);
		String name = "BehAdv";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, Sequence.empty(), npc -> {
			helper.assertTrue(npc.getAdvancements() != null, "El NPC debe tener progreso de logros");
			AdvancementHolder holder = helper.getLevel().getServer().getAdvancements()
					.get(Identifier.withDefaultNamespace("story/root"));
			helper.assertTrue(holder != null, "Debe existir el logro story/root");
			String criterion = holder.value().criteria().keySet().iterator().next();
			boolean awarded = npc.getAdvancements().award(holder, criterion);
			helper.assertTrue(awarded || npc.getAdvancements().getOrStartProgress(holder).isDone(),
					"Conceder el logro no debe fallar");
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void survivesAndDoesNotGetHungry(GameTestHelper helper) {
		ground(helper);
		String name = "BehLife";
		onFree(helper, name, new BlockPos(2, 2, 4), -90.0F, once(moveStep("east", 5.0, "sprint")), npc -> {
			helper.assertTrue(npc.gameMode.getGameModeForPlayer() == GameType.SURVIVAL,
					"El NPC debe aparecer en SURVIVAL, está en " + npc.gameMode.getGameModeForPlayer());
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(200, () -> {
				helper.assertTrue(npc.getFoodData().getFoodLevel() == 20,
						"La comida debe seguir en 20, es " + npc.getFoodData().getFoodLevel());
				float health = npc.getHealth();
				npc.hurtServer(helper.getLevel(), helper.getLevel().damageSources().lava(), 1000.0F);
				helper.assertTrue(npc.getHealth() == health,
						"El daño grande no debe cambiar la vida, vida " + npc.getHealth() + " de " + health);
				helper.assertTrue(npc.isAlive(), "El NPC debe seguir vivo tras el daño");
				finish(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void npcIsInConfiguredTeam(GameTestHelper helper) {
		ground(helper);
		String name = "BehTeam";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, Sequence.empty(), npc -> {
			ModConfig config = manager(helper).config();
			PlayerTeam team = helper.getLevel().getServer().getScoreboard().getPlayersTeam(name);
			helper.assertTrue(team != null, "El NPC debe estar en un equipo del marcador");
			helper.assertTrue(team.getName().equals("npcplayers"), "El equipo debe ser el del mod, es " + team.getName());
			helper.assertTrue(team.getPlayerPrefix().getString().contains(config.prefix()),
					"El prefijo del equipo debe contener «" + config.prefix() + "», es «"
							+ team.getPlayerPrefix().getString() + "»");
			TeamColor expected = TeamColor.byName(config.color());
			helper.assertTrue(team.getColor().isPresent(), "El equipo debe tener color");
			helper.assertTrue(team.getColor().get() == expected,
					"El color del equipo debe ser " + config.color() + ", es " + team.getColor().get());
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void apiRegistersAndRunsCustomAction(GameTestHelper helper) {
		ground(helper);
		String name = "BehApi";
		ensureMarcaRegistered();
		MARCA_EJECUTADA.set(false);
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, once(new Step(MARCA_ID, new JsonObject())), npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(5, () -> {
				helper.assertTrue(MARCA_EJECUTADA.get(), "La acción registrada con la API debe ejecutarse");
				helper.assertTrue(runner.state() == NpcRunState.STOPPED,
						"La secuencia debe terminar, estado " + runner.state());
				finish(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void templateWithUnknownStepPauses(GameTestHelper helper) {
		ground(helper);
		String name = "BehTpl";
		whenFree(helper, () -> {
			NpcManager manager = manager(helper);
			manager.delete(name);
			SavedPosition position = positionAt(helper, new BlockPos(2, 2, 4), 0.0F);
			Sequence sequence = once(waitStep(1), new Step(Identifier.fromNamespaceAndPath("otro", "mod_no_existe"),
					new JsonObject()), waitStep(40));
			String template = TemplateCodec.encode(new NpcDefinition("BehTplSrc", position, sequence, null));

			TemplateCodec.DecodeResult decoded = TemplateCodec.decode(template);
			helper.assertTrue(decoded.ok(), "La plantilla debe decodificarse");
			helper.assertTrue(TemplateCodec.unavailableSteps(decoded.def().selectedSequence()).equals(List.of(1)),
					"El paso desconocido debe figurar en el índice 1: "
							+ TemplateCodec.unavailableSteps(decoded.def().selectedSequence()));

			List<FieldError> errors = ServerNetHandlers.importNpc(manager, null, template, name);
			helper.assertTrue(errors.isEmpty(), "Importar la plantilla debe funcionar: " + errors);
			helper.assertTrue(manager.store().get(name) != null, "El NPC importado debe quedar guardado");

			SpawnResult result = manager.spawn(name, null);
			helper.assertTrue(result.success(), "El NPC importado debe aparecer: " + result.errorKey());
			SequenceRunner runner = manager.runner(result.player());
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager.startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(10, () -> {
				helper.assertTrue(runner.state() == NpcRunState.PAUSED,
						"El runner debe pausarse con un paso desconocido, estado " + runner.state());
				helper.assertTrue("npcplayers.error.unknown_action".equals(runner.error()),
						"El error debe ser unknown_action, es " + runner.error());
				helper.assertTrue(runner.stepIndex() == 1,
						"Debe pausarse en el paso desconocido (1), va por " + runner.stepIndex());
				finish(helper);
			});
		});
	}

	/** R28 en el runner: una definición con un paso desconocido se pausa con error al llegar a ese paso. */
	@GameTest(maxTicks = TIMEOUT)
	public void unknownStepPausesRun(GameTestHelper helper) {
		ground(helper);
		String name = "BehUnknown";
		whenFree(helper, () -> {
			NpcManager manager = manager(helper);
			manager.delete(name);
			SavedPosition position = positionAt(helper, new BlockPos(2, 2, 4), 0.0F);
			Sequence sequence = once(waitStep(1), new Step(Identifier.fromNamespaceAndPath("otro", "mod_no_existe"),
					new JsonObject()), waitStep(40));
			String template = TemplateCodec.encode(new NpcDefinition("BehUnknownSrc", position, sequence, null));

			TemplateCodec.DecodeResult decoded = TemplateCodec.decode(template);
			helper.assertTrue(decoded.ok(), "La plantilla debe decodificarse");
			helper.assertTrue(TemplateCodec.unavailableSteps(decoded.def().selectedSequence()).equals(List.of(1)),
					"El paso desconocido debe figurar en el índice 1: "
							+ TemplateCodec.unavailableSteps(decoded.def().selectedSequence()));

			// Se guarda la definición decodificada directamente en el store (sin importar) para comprobar
			// qué hace el runner al llegar al paso desconocido.
			manager.store().put(new NpcDefinition(name, position, decoded.def().selectedSequence(), null));
			SpawnResult result = manager.spawn(name, null);
			helper.assertTrue(result.success(), "El NPC con el paso desconocido debe aparecer: "
					+ result.errorKey());
			SequenceRunner runner = manager.runner(result.player());
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager.startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(10, () -> {
				helper.assertTrue(runner.state() == NpcRunState.PAUSED,
						"El runner debe pausarse con un paso desconocido, estado " + runner.state());
				helper.assertTrue("npcplayers.error.unknown_action".equals(runner.error()),
						"El error debe ser unknown_action, es " + runner.error());
				helper.assertTrue(runner.stepIndex() == 1,
						"Debe pausarse en el paso desconocido (1), va por " + runner.stepIndex());
				manager.delete(name);
				finish(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void deleteWhileRunningRemovesEverything(GameTestHelper helper) {
		ground(helper);
		String name = "BehDel";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, once(waitStep(2000)), npc -> {
			NpcManager manager = manager(helper);
			SequenceRunner runner = manager.runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager.startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.assertTrue(runner.state() == NpcRunState.RUNNING, "Debe estar en marcha");

			helper.assertTrue(manager.delete(name) == null, "Borrar un NPC en marcha debe funcionar");
			helper.assertTrue(manager.online(name) == null, "El NPC debe quedar desconectado");
			helper.assertTrue(helper.getLevel().getServer().getPlayerList().getPlayer(npc.getUUID()) == null,
					"El jugador falso debe salir de la lista de jugadores");
			helper.assertTrue(runner.state() == NpcRunState.STOPPED,
					"El runner debe quedar parado, estado " + runner.state());
			helper.assertTrue(manager.runner(npc) == null, "El runner debe desaparecer del gestor");
			helper.assertTrue(manager.store().get(name) == null, "La definición no debe estar en el store");
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void despawnWhileRunningCancelsRun(GameTestHelper helper) {
		ground(helper);
		String name = "BehDespawn";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, once(waitStep(2000)), npc -> {
			NpcManager manager = manager(helper);
			SequenceRunner runner = manager.runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager.startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.assertTrue(runner.state() == NpcRunState.RUNNING, "Debe estar en marcha");

			helper.assertTrue(manager.despawn(name), "Desconectar debe encontrar al NPC conectado");
			helper.assertTrue(manager.online(name) == null, "El NPC debe quedar desconectado");
			helper.assertTrue(runner.state() == NpcRunState.STOPPED,
					"El runner debe quedar parado, estado " + runner.state());
			helper.assertTrue(manager.store().get(name) != null,
					"Desconectar no debe borrar la definición del store");
			helper.assertTrue(manager.delete(name) == null, "La definición debe poder borrarse después");
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void spawnFailsWhenServerIsFull(GameTestHelper helper) {
		ground(helper);
		String name = "BehFull";
		String other = "BehFull2";
		whenFree(helper, () -> {
			NpcManager manager = manager(helper);
			manager.delete(name);
			manager.delete(other);
			SavedPosition position = positionAt(helper, new BlockPos(2, 2, 4), 0.0F);
			helper.assertTrue(manager.create(new NpcDefinition(name, position, Sequence.empty(), null)) == null,
					"El primer NPC debe crearse");
			helper.assertTrue(manager.create(new NpcDefinition(other, position, Sequence.empty(), null)) == null,
					"El segundo NPC debe crearse");
			helper.assertTrue(manager.spawn(name, position).success(), "El primer NPC debe aparecer");
			MinecraftServer server = helper.getLevel().getServer();
			helper.assertTrue(server.getPlayerList().getMaxPlayers() == 1,
					"El servidor de pruebas debe tener max-players = 1");
			helper.assertTrue(server.getPlayerList().getPlayerCount() == 1, "Debe haber un jugador conectado");

			SpawnResult full = manager.spawn(other, position);
			helper.assertFalse(full.success(), "El segundo NPC no debe aparecer con el servidor lleno");
			helper.assertTrue("npcplayers.error.server_full".equals(full.errorKey()),
					"El error debe ser server_full, es " + full.errorKey());
			helper.assertTrue(server.getPlayerList().getPlayerCount() == 1,
					"La cuenta de jugadores no debe cambiar, es " + server.getPlayerList().getPlayerCount());
			helper.assertTrue(manager.delete(other) == null, "El segundo NPC debe poder borrarse");
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void netherPositionAndMissingDimension(GameTestHelper helper) {
		ground(helper);
		String netherName = "BehNether";
		String missingName = "BehNoDim";
		whenFree(helper, () -> {
			NpcManager manager = manager(helper);
			manager.delete(netherName);
			manager.delete(missingName);
			MinecraftServer server = helper.getLevel().getServer();
			ServerLevel nether = server.getLevel(Level.NETHER);
			helper.assertTrue(nether != null, "Debe existir el Nether");

			BlockPos base = new BlockPos(0, 64, 0);
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					nether.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
				}
			}
			nether.setBlockAndUpdate(base, Blocks.AIR.defaultBlockState());
			nether.setBlockAndUpdate(base.above(), Blocks.AIR.defaultBlockState());
			SavedPosition netherPosition = new SavedPosition(base.getX() + 0.5, base.getY(), base.getZ() + 0.5,
					0.0F, 0.0F, nether.dimension().identifier().toString());
			helper.assertTrue(manager.create(new NpcDefinition(netherName, netherPosition, Sequence.empty(), null)) == null,
					"El NPC del Nether debe crearse");
			SpawnResult result = manager.spawn(netherName, netherPosition);
			helper.assertTrue(result.success(), "El NPC del Nether debe aparecer: " + result.errorKey());
			NpcPlayer npc = result.player();
			helper.assertTrue(npc.level() == nether, "El NPC debe estar en el nivel del Nether");
			helper.assertTrue(npc.level().dimension() == Level.NETHER, "La dimensión debe ser the_nether");
			helper.assertTrue(Math.abs(npc.getX() - netherPosition.x()) < 1.0
							&& Math.abs(npc.getZ() - netherPosition.z()) < 1.0,
					"El NPC debe aparecer en la posición guardada, está en " + npc.getX() + ", " + npc.getZ());
			helper.assertTrue(manager.despawn(netherName), "El NPC del Nether debe desconectarse");

			// El mismo NPC, ahora en el End.
			ServerLevel end = server.getLevel(Level.END);
			helper.assertTrue(end != null, "Debe existir el End");
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					end.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
				}
			}
			end.setBlockAndUpdate(base, Blocks.AIR.defaultBlockState());
			end.setBlockAndUpdate(base.above(), Blocks.AIR.defaultBlockState());
			SavedPosition endPosition = new SavedPosition(base.getX() + 0.5, base.getY(), base.getZ() + 0.5,
					0.0F, 0.0F, end.dimension().identifier().toString());
			SpawnResult endResult = manager.spawn(netherName, endPosition);
			helper.assertTrue(endResult.success(), "El NPC debe aparecer en el End: " + endResult.errorKey());
			helper.assertTrue(endResult.player().level() == end, "El NPC debe estar en el nivel del End");
			helper.assertTrue(manager.despawn(netherName), "El NPC del End debe desconectarse");

			SavedPosition missingPosition = new SavedPosition(base.getX() + 0.5, base.getY(), base.getZ() + 0.5,
					0.0F, 0.0F, "npcplayers:no_existe");
			NpcDefinition missing = new NpcDefinition(missingName, missingPosition, Sequence.empty(), null);
			String createError = manager.create(missing);
			helper.assertTrue("npcplayers.error.dimension_missing".equals(createError),
					"Crear con una dimensión inexistente debe dar dimension_missing, dio " + createError);
			// create() no la guarda, así que se pone directo en el store para comprobar también spawn().
			manager.store().put(missing);
			SpawnResult missingResult = manager.spawn(missingName, null);
			helper.assertFalse(missingResult.success(), "No debe aparecer con una dimensión inexistente");
			helper.assertTrue("npcplayers.error.dimension_missing".equals(missingResult.errorKey()),
					"El error debe ser dimension_missing, es " + missingResult.errorKey());
			helper.assertTrue(manager.delete(missingName) == null, "La definición inválida debe poder borrarse");
			finish(helper);
		});
	}

	/** Acción de prueba registrada como un mod externo (R23): pone una bandera y termina en el primer tick. */
	private static final class MarcaAction implements NpcAction {
		@Override
		public Identifier id() {
			return MARCA_ID;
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
			return Component.literal("marca");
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
			MARCA_EJECUTADA.set(true);
			return StepResult.DONE;
		}
	}
}
