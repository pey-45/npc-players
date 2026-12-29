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
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

/** Pruebas de las variantes de acciones que no se cubren en {@link NpcActionsGameTest}. */
public class NpcActionVariantsGameTest {
	/* El servidor de pruebas tiene max-players = 1: cada prueba espera su turno con NpcTestSlot. */
	private static final int TIMEOUT = 3000;

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("npcplayers", path);
	}

	private static NpcManager manager(GameTestHelper helper) {
		return NpcManager.get(helper.getLevel().getServer());
	}

	private static void onFree(GameTestHelper helper, String name, BlockPos relative, float yaw, Sequence sequence,
			Consumer<NpcPlayer> action) {
		NpcTestSlot.acquire(helper, () -> action.accept(spawn(helper, name, relative, yaw, sequence)));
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

	private static Step moveBlocksStep(String direction, double blocks, String gait, boolean jump) {
		JsonObject params = new JsonObject();
		params.addProperty("mode", "blocks");
		params.addProperty("direction", direction);
		params.addProperty("blocks", blocks);
		params.addProperty("gait", gait);
		params.addProperty("jump", jump);
		return new Step(id("move"), params);
	}

	private static Step moveCoordinateStep(double x, double y, double z, String gait, boolean jump) {
		JsonObject params = new JsonObject();
		params.addProperty("mode", "coordinate");
		params.addProperty("x", x);
		params.addProperty("y", y);
		params.addProperty("z", z);
		params.addProperty("gait", gait);
		params.addProperty("jump", jump);
		return new Step(id("move"), params);
	}

	private static Step lookAngleStep(double yaw, double pitch) {
		JsonObject params = new JsonObject();
		params.addProperty("target", "angle");
		params.addProperty("yaw", yaw);
		params.addProperty("pitch", pitch);
		return new Step(id("look"), params);
	}

	private static Step lookTurnStep(double turnYaw, double turnPitch) {
		JsonObject params = new JsonObject();
		params.addProperty("target", "turn");
		params.addProperty("turnYaw", turnYaw);
		params.addProperty("turnPitch", turnPitch);
		return new Step(id("look"), params);
	}

	private static Step poseStep(String op, int durationTicks) {
		JsonObject params = new JsonObject();
		params.addProperty("op", op);
		params.addProperty("durationTicks", durationTicks);
		return new Step(id("pose"), params);
	}

	private static Step lookBlockStep(BlockPos absolute) {
		JsonObject params = new JsonObject();
		params.addProperty("target", "block");
		params.addProperty("x", absolute.getX());
		params.addProperty("y", absolute.getY());
		params.addProperty("z", absolute.getZ());
		return new Step(id("look"), params);
	}

	private static Step lookEntityStep(String entityType) {
		JsonObject params = new JsonObject();
		params.addProperty("target", "entity");
		params.addProperty("entityType", entityType);
		return new Step(id("look"), params);
	}

	private static Step clickStep(String button, String frequency, int interval, int durationTicks) {
		JsonObject params = new JsonObject();
		params.addProperty("button", button);
		params.addProperty("frequency", frequency);
		params.addProperty("interval", interval);
		params.addProperty("durationTicks", durationTicks);
		return new Step(id("click"), params);
	}

	private static Step clickOnceStep(String button) {
		JsonObject params = new JsonObject();
		params.addProperty("button", button);
		params.addProperty("frequency", "once");
		return new Step(id("click"), params);
	}

	private static Step swapHandsStep() {
		JsonObject params = new JsonObject();
		params.addProperty("op", "swap_hands");
		return new Step(id("inventory"), params);
	}

	private static Step inventoryMoveStep(String fromZone, int fromColumn, String toZone, int toColumn) {
		JsonObject params = new JsonObject();
		params.addProperty("op", "move");
		params.addProperty("fromZone", fromZone);
		params.addProperty("fromColumn", fromColumn);
		params.addProperty("toZone", toZone);
		params.addProperty("toColumn", toColumn);
		return new Step(id("inventory"), params);
	}

	private static Step inventoryHoldStep(String item) {
		JsonObject params = new JsonObject();
		params.addProperty("op", "hold");
		params.addProperty("item", item);
		return new Step(id("inventory"), params);
	}

	private static Step inventoryDropStep(String fromZone, int fromColumn, boolean stack) {
		JsonObject params = new JsonObject();
		params.addProperty("op", "drop");
		params.addProperty("fromZone", fromZone);
		params.addProperty("fromColumn", fromColumn);
		params.addProperty("stack", stack);
		return new Step(id("inventory"), params);
	}

	private static Cow spawnCow(GameTestHelper helper, BlockPos relative) {
		Cow cow = helper.spawn(EntityTypes.COW, relative);
		cow.setNoAi(true);
		AttributeInstance maxHealth = cow.getAttribute(Attributes.MAX_HEALTH);
		helper.assertTrue(maxHealth != null, "La vaca debe tener atributo de vida máxima");
		maxHealth.setBaseValue(200.0);
		cow.setHealth(200.0F);
		AttributeInstance knockback = cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
		if (knockback != null) {
			knockback.setBaseValue(1.0);
		}
		return cow;
	}

	private static double horizontalDistance(NpcPlayer npc, double x, double z) {
		double dx = npc.getX() - x;
		double dz = npc.getZ() - z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	private static double angleTo(Vec3 from, Vec3 target, Vec3 view) {
		Vec3 direction = target.subtract(from).normalize();
		return Math.toDegrees(Math.acos(Math.clamp(view.dot(direction), -1.0, 1.0)));
	}

	private static int itemCount(GameTestHelper helper, BlockPos relative, Item item) {
		int total = 0;
		for (ItemEntity entity : helper.getEntities(EntityTypes.ITEM, relative, 6.0)) {
			if (entity.getItem().is(item)) {
				total += entity.getItem().getCount();
			}
		}
		return total;
	}

	private static void assertFinished(GameTestHelper helper, SequenceRunner runner) {
		helper.assertTrue(runner.state() != NpcRunState.PAUSED, "No debe pausarse, error " + runner.error());
		helper.assertTrue(runner.state() == NpcRunState.STOPPED, "Aún no ha terminado, estado " + runner.state());
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveReachesCoordinate(GameTestHelper helper) {
		ground(helper);
		String name = "VarCoord";
		BlockPos start = new BlockPos(2, 2, 4);
		BlockPos abs = helper.absolutePos(start);
		double targetX = abs.getX() + 0.5 + 4.0;
		double targetZ = abs.getZ() + 0.5;
		Sequence sequence = once(moveCoordinateStep(targetX, abs.getY(), targetZ, "walk", false));
		onFree(helper, name, start, -90.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(horizontalDistance(npc, targetX, targetZ) <= 0.5,
						"Debe acabar junto al destino, está en " + npc.getX() + ", " + npc.getZ());
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveSprints(GameTestHelper helper) {
		ground(helper);
		String name = "VarSprint";
		BlockPos start = new BlockPos(2, 2, 4);
		BlockPos abs = helper.absolutePos(start);
		double targetX = abs.getX() + 0.5 + 4.0;
		double targetZ = abs.getZ() + 0.5;
		boolean[] sawSprint = {false};
		Sequence sequence = once(moveCoordinateStep(targetX, abs.getY(), targetZ, "sprint", false));
		onFree(helper, name, start, -90.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				if (npc.isSprinting()) {
					sawSprint[0] = true;
				}
				assertFinished(helper, runner);
				helper.assertTrue(sawSprint[0], "El NPC debe correr en algún tick");
				helper.assertTrue(horizontalDistance(npc, targetX, targetZ) <= 0.5,
						"Debe acabar junto al destino, está en " + npc.getX() + ", " + npc.getZ());
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveSneaks(GameTestHelper helper) {
		ground(helper);
		String name = "VarSneak";
		BlockPos start = new BlockPos(2, 2, 4);
		BlockPos abs = helper.absolutePos(start);
		double targetX = abs.getX() + 0.5 + 3.0;
		double targetZ = abs.getZ() + 0.5;
		boolean[] sawSneak = {false};
		Sequence sequence = once(moveCoordinateStep(targetX, abs.getY(), targetZ, "sneak", false));
		onFree(helper, name, start, -90.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				if (npc.isShiftKeyDown() || npc.isCrouching()) {
					sawSneak[0] = true;
				}
				assertFinished(helper, runner);
				helper.assertTrue(sawSneak[0], "El NPC debe agacharse en algún tick");
				helper.assertTrue(horizontalDistance(npc, targetX, targetZ) <= 0.5,
						"Debe acabar junto al destino, está en " + npc.getX() + ", " + npc.getZ());
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveJumps(GameTestHelper helper) {
		ground(helper);
		String name = "VarJump";
		BlockPos start = new BlockPos(2, 2, 4);
		boolean[] rose = {false};
		Sequence sequence = once(moveBlocksStep("east", 2.0, "walk", true));
		onFree(helper, name, start, -90.0F, sequence, npc -> {
			double startY = npc.getY();
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				if (npc.getY() > startY + 0.4) {
					rose[0] = true;
				}
				assertFinished(helper, runner);
				helper.assertTrue(rose[0], "La Y del NPC debe subir al saltar, estaba en " + startY);
				NpcTestSlot.release(helper);
			});
		});
	}

	/** Atrás: retrocede sin darse la vuelta (mirando al este, acaba 2 bloques más al oeste). */
	@GameTest(maxTicks = TIMEOUT)
	public void moveBackKeepsFacing(GameTestHelper helper) {
		ground(helper);
		String name = "VarBack";
		BlockPos start = new BlockPos(4, 2, 4);
		Sequence sequence = once(moveBlocksStep("back", 2.0, "walk", false));
		onFree(helper, name, start, -90.0F, sequence, npc -> {
			double targetX = npc.getX() - 2.0;
			double targetZ = npc.getZ();
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(horizontalDistance(npc, targetX, targetZ) <= 0.5,
						"Debe acabar 2 bloques detrás, está en " + npc.getX() + ", " + npc.getZ());
				helper.assertTrue(Math.abs(Mth.wrapDegrees(npc.getYRot() + 90.0F)) < 1.0F,
						"Debe seguir mirando al este, giro " + npc.getYRot());
				NpcTestSlot.release(helper);
			});
		});
	}

	/** Izquierda: mirando al este, se desplaza de lado hacia el norte. */
	@GameTest(maxTicks = TIMEOUT)
	public void moveLeftStrafes(GameTestHelper helper) {
		ground(helper);
		String name = "VarLeft";
		BlockPos start = new BlockPos(3, 2, 4);
		Sequence sequence = once(moveBlocksStep("left", 2.0, "walk", false));
		onFree(helper, name, start, -90.0F, sequence, npc -> {
			double targetX = npc.getX();
			double targetZ = npc.getZ() - 2.0;
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(horizontalDistance(npc, targetX, targetZ) <= 0.5,
						"Debe acabar 2 bloques a su izquierda, está en " + npc.getX() + ", " + npc.getZ());
				helper.assertTrue(Math.abs(Mth.wrapDegrees(npc.getYRot() + 90.0F)) < 1.0F,
						"Debe seguir mirando al este, giro " + npc.getYRot());
				NpcTestSlot.release(helper);
			});
		});
	}

	/** Girar suma a la vista actual: 90° a la derecha y 30° arriba, y luego 180° a la izquierda. */
	@GameTest(maxTicks = TIMEOUT)
	public void lookTurnsRelative(GameTestHelper helper) {
		ground(helper);
		String name = "VarTurn";
		Sequence sequence = once(lookTurnStep(90.0, 30.0), lookTurnStep(-180.0, 0.0));
		onFree(helper, name, new BlockPos(3, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(Math.abs(Mth.wrapDegrees(npc.getYRot() + 90.0F)) < 0.5F,
						"Tras +90 y -180 el giro debe ser -90, es " + npc.getYRot());
				helper.assertTrue(Math.abs(npc.getXRot() + 30.0F) < 0.5F,
						"30° hacia arriba es inclinación -30, es " + npc.getXRot());
				NpcTestSlot.release(helper);
			});
		});
	}

	/** Agacharse en el sitio y levantarse al acabar el paso. */
	@GameTest(maxTicks = TIMEOUT)
	public void poseSneaksInPlace(GameTestHelper helper) {
		ground(helper);
		String name = "VarCrouch";
		boolean[] sawSneak = {false};
		Sequence sequence = once(poseStep("sneak", 10));
		onFree(helper, name, new BlockPos(3, 2, 4), 0.0F, sequence, npc -> {
			double startX = npc.getX();
			double startZ = npc.getZ();
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				if (npc.isShiftKeyDown()) {
					sawSneak[0] = true;
				}
				assertFinished(helper, runner);
				helper.assertTrue(sawSneak[0], "El NPC debe agacharse en algún tick");
				helper.assertFalse(npc.isShiftKeyDown(), "Al acabar el paso debe levantarse");
				helper.assertTrue(horizontalDistance(npc, startX, startZ) <= 0.1, "No debe moverse");
				NpcTestSlot.release(helper);
			});
		});
	}

	/** Saltar con 1 tick da un salto. */
	@GameTest(maxTicks = TIMEOUT)
	public void poseJumpsOnce(GameTestHelper helper) {
		ground(helper);
		String name = "VarHop";
		boolean[] rose = {false};
		Sequence sequence = once(waitStep(10), poseStep("jump", 1), waitStep(20));
		onFree(helper, name, new BlockPos(3, 2, 4), 0.0F, sequence, npc -> {
			double startY = npc.getY();
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				if (npc.getY() > startY + 0.4) {
					rose[0] = true;
				}
				assertFinished(helper, runner);
				helper.assertTrue(rose[0], "La Y del NPC debe subir al saltar, estaba en " + startY);
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveSwims(GameTestHelper helper) {
		ground(helper);
		for (int x = 3; x <= 7; x++) {
			for (int z = 3; z <= 5; z++) {
				helper.setBlock(x, 2, z, Blocks.WATER);
				helper.setBlock(x, 3, z, Blocks.WATER);
			}
		}
		String name = "VarSwim";
		BlockPos start = new BlockPos(2, 2, 4);
		BlockPos abs = helper.absolutePos(start);
		double startX = abs.getX() + 0.5;
		double targetX = startX + 4.0;
		double targetZ = abs.getZ() + 0.5;
		Sequence sequence = once(moveCoordinateStep(targetX, abs.getY(), targetZ, "walk", false));
		onFree(helper, name, start, -90.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				boolean arrived = horizontalDistance(npc, targetX, targetZ) <= 0.5;
				helper.assertTrue(arrived || npc.getX() - startX >= 3.0,
						"Debe cruzar nadando o avanzar 3 bloques, avanzó " + (npc.getX() - startX));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void lookAtAngle(GameTestHelper helper) {
		ground(helper);
		String name = "VarAngle";
		Sequence sequence = once(lookAngleStep(90.0, 30.0));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(Math.abs(npc.getYRot() - 90.0F) <= 1.0F,
						"El yaw debe ser 90, es " + npc.getYRot());
				helper.assertTrue(Math.abs(npc.getXRot() - 30.0F) <= 1.0F,
						"El pitch debe ser 30, es " + npc.getXRot());
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void lookAtBlock(GameTestHelper helper) {
		ground(helper);
		BlockPos relativeBlock = new BlockPos(5, 2, 4);
		helper.setBlock(relativeBlock, Blocks.STONE);
		BlockPos absoluteBlock = helper.absolutePos(relativeBlock);
		String name = "VarBlock";
		Sequence sequence = once(lookBlockStep(absoluteBlock));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				double angle = angleTo(npc.getEyePosition(), Vec3.atCenterOf(absoluteBlock), npc.getViewVector(1.0F));
				helper.assertTrue(angle < 5.0, "La vista debe apuntar al bloque, ángulo " + angle);
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void lookAtEntity(GameTestHelper helper) {
		ground(helper);
		Cow cow = helper.spawn(EntityTypes.COW, new BlockPos(5, 2, 4));
		cow.setNoAi(true);
		String name = "VarCow";
		Sequence sequence = once(lookEntityStep("minecraft:cow"));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				double angle = angleTo(npc.getEyePosition(), cow.getEyePosition(), npc.getViewVector(1.0F));
				helper.assertTrue(angle < 5.0, "La vista debe apuntar a la vaca, ángulo " + angle);
				cow.discard();
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void lookAtMissingEntityPauses(GameTestHelper helper) {
		ground(helper);
		String name = "VarNoCow";
		Sequence sequence = once(lookEntityStep("minecraft:ender_dragon"));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(20, () -> {
				helper.assertTrue(runner.state() == NpcRunState.PAUSED, "Debe pausarse, estado " + runner.state());
				helper.assertTrue("npcplayers.error.run.no_entity".equals(runner.error()),
						"El error debe ser run.no_entity, es " + runner.error());
				finish(helper, name);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void attackOnceDamages(GameTestHelper helper) {
		ground(helper);
		Cow cow = spawnCow(helper, new BlockPos(5, 2, 4));
		String name = "VarHitOnce";
		Sequence sequence = once(lookEntityStep("minecraft:cow"), clickOnceStep("attack"));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			int dealtBefore = npc.getStats().getValue(Stats.CUSTOM.get(Stats.DAMAGE_DEALT));
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(cow.getHealth() < cow.getMaxHealth(),
						"La vaca debe recibir daño, vida " + cow.getHealth() + " de " + cow.getMaxHealth());
				int dealt = npc.getStats().getValue(Stats.CUSTOM.get(Stats.DAMAGE_DEALT));
				helper.assertTrue(dealt > dealtBefore,
						"La estadística de daño causado debe subir, pasó de " + dealtBefore + " a " + dealt);
				cow.discard();
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void attackIntervalHitsTwice(GameTestHelper helper) {
		ground(helper);
		Cow cow = spawnCow(helper, new BlockPos(4, 2, 4));
		String name = "VarHitMany";
		Sequence sequence = once(lookEntityStep("minecraft:cow"), clickStep("attack", "interval", 10, 60));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			float[] lastHealth = {cow.getHealth()};
			int[] hits = {0};
			helper.succeedWhen(() -> {
				if (cow.getHealth() < lastHealth[0]) {
					hits[0]++;
					lastHealth[0] = cow.getHealth();
				}
				assertFinished(helper, runner);
				helper.assertTrue(hits[0] >= 2, "La vaca debe recibir al menos 2 golpes, recibió " + hits[0]);
				cow.discard();
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void useLeverPowersIt(GameTestHelper helper) {
		ground(helper);
		BlockPos relativeLever = new BlockPos(4, 2, 4);
		helper.setBlock(relativeLever, Blocks.LEVER.defaultBlockState()
				.setValue(LeverBlock.FACE, AttachFace.FLOOR)
				.setValue(LeverBlock.FACING, Direction.EAST));
		String name = "VarLever";
		Sequence sequence = once(lookBlockStep(helper.absolutePos(relativeLever)), clickOnceStep("use"));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(helper.getBlockState(relativeLever).getValue(LeverBlock.POWERED),
						"La palanca debe quedar encendida, es " + helper.getBlockState(relativeLever));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void useSnowballThrowsIt(GameTestHelper helper) {
		ground(helper);
		String name = "VarSnowball";
		Sequence sequence = once(clickOnceStep("use"));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(0, new ItemStack(Items.SNOWBALL, 16));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getInventory().getItem(0).getCount() < 16,
						"La bola de nieve debe gastarse, quedan " + npc.getInventory().getItem(0).getCount());
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void swapHandsMovesItem(GameTestHelper helper) {
		ground(helper);
		String name = "VarSwap";
		Sequence sequence = once(swapHandsStep());
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(0, new ItemStack(Items.STONE, 3));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(),
						"La mano principal debe quedar vacía");
				helper.assertTrue(npc.getItemInHand(InteractionHand.OFF_HAND).is(Items.STONE)
								&& npc.getItemInHand(InteractionHand.OFF_HAND).getCount() == 3,
						"La mano secundaria debe tener la piedra, tiene " + npc.getItemInHand(InteractionHand.OFF_HAND));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void dropOneItem(GameTestHelper helper) {
		ground(helper);
		String name = "VarDropOne";
		BlockPos start = new BlockPos(2, 2, 4);
		Sequence sequence = once(inventoryDropStep("hand", 1, false));
		onFree(helper, name, start, 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(0, new ItemStack(Items.STONE, 5));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getInventory().getItem(0).getCount() == 4,
						"El inventario debe bajar en 1, queda " + npc.getInventory().getItem(0).getCount());
				helper.assertTrue(itemCount(helper, start, Items.STONE) == 1,
						"Debe soltarse 1 piedra, hay " + itemCount(helper, start, Items.STONE));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void dropWholeStack(GameTestHelper helper) {
		ground(helper);
		String name = "VarDropAll";
		BlockPos start = new BlockPos(2, 2, 4);
		Sequence sequence = once(inventoryDropStep("hand", 1, true));
		onFree(helper, name, start, 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(0, new ItemStack(Items.STONE, 5));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getInventory().getItem(0).isEmpty(),
						"El inventario debe quedar vacío, tiene " + npc.getInventory().getItem(0));
				helper.assertTrue(itemCount(helper, start, Items.STONE) == 5,
						"Debe soltarse todo el stack, hay " + itemCount(helper, start, Items.STONE));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveRowToHelmetEquips(GameTestHelper helper) {
		ground(helper);
		String name = "VarMoveHelmet";
		Sequence sequence = once(inventoryMoveStep("row1", 1, "head", 1));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(9, new ItemStack(Items.IRON_HELMET));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET),
						"El casco debe estar en la cabeza, es " + npc.getItemBySlot(EquipmentSlot.HEAD));
				helper.assertTrue(npc.getInventory().getItem(9).isEmpty(),
						"La ranura de origen debe quedar vacía, tiene " + npc.getInventory().getItem(9));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveHelmetToRowRemoves(GameTestHelper helper) {
		ground(helper);
		String name = "VarMoveDown";
		Sequence sequence = once(inventoryMoveStep("head", 1, "row2", 3));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(39, new ItemStack(Items.IRON_HELMET));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),
						"La cabeza debe quedar vacía, tiene " + npc.getItemBySlot(EquipmentSlot.HEAD));
				helper.assertTrue(npc.getInventory().getItem(20).is(Items.IRON_HELMET),
						"El casco debe estar en la fila 2 columna 3, hay " + npc.getInventory().getItem(20));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveSwordToHelmetRejects(GameTestHelper helper) {
		ground(helper);
		String name = "VarMoveReject";
		Sequence sequence = once(inventoryMoveStep("row1", 1, "head", 1));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(9, new ItemStack(Items.IRON_SWORD));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(20, () -> {
				helper.assertTrue(runner.state() == NpcRunState.PAUSED, "Debe pausarse, estado " + runner.state());
				helper.assertTrue("npcplayers.error.run.slot_rejects".equals(runner.error()),
						"El error debe ser run.slot_rejects, es " + runner.error());
				helper.assertTrue(npc.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),
						"La cabeza debe quedar vacía");
				helper.assertTrue(npc.getInventory().getItem(9).is(Items.IRON_SWORD),
						"La espada debe seguir en su ranura");
				finish(helper, name);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveShieldToOffhand(GameTestHelper helper) {
		ground(helper);
		String name = "VarMoveShield";
		Sequence sequence = once(inventoryMoveStep("row1", 2, "offhand", 1));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(10, new ItemStack(Items.SHIELD));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD),
						"El escudo debe estar en la otra mano, hay " + npc.getItemBySlot(EquipmentSlot.OFFHAND));
				helper.assertTrue(npc.getInventory().getItem(10).isEmpty(),
						"La ranura de origen debe quedar vacía, tiene " + npc.getInventory().getItem(10));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void moveEmptySlotPauses(GameTestHelper helper) {
		ground(helper);
		String name = "VarMoveEmpty";
		Sequence sequence = once(inventoryMoveStep("row1", 1, "head", 1));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(20, () -> {
				helper.assertTrue(runner.state() == NpcRunState.PAUSED, "Debe pausarse, estado " + runner.state());
				helper.assertTrue("npcplayers.error.run.slot_empty".equals(runner.error()),
						"El error debe ser run.slot_empty, es " + runner.error());
				finish(helper, name);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void holdFromHotbarSelects(GameTestHelper helper) {
		ground(helper);
		String name = "VarHoldHotbar";
		Sequence sequence = once(inventoryHoldStep("bread"));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(0, new ItemStack(Items.STONE, 2));
			npc.getInventory().setItem(4, new ItemStack(Items.BREAD, 2));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getInventory().getSelectedSlot() == 4,
						"Debe seleccionar la ranura 4, es " + npc.getInventory().getSelectedSlot());
				helper.assertTrue(npc.getInventory().getItem(0).is(Items.STONE),
						"La ranura 0 no debe cambiar");
				helper.assertTrue(npc.getInventory().getItem(4).is(Items.BREAD),
						"La ranura 4 debe seguir teniendo pan");
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void holdFromRowSwapsWithSelected(GameTestHelper helper) {
		ground(helper);
		String name = "VarHoldRow";
		Sequence sequence = once(inventoryHoldStep("minecraft:bread"));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(0, new ItemStack(Items.STONE, 2));
			npc.getInventory().setItem(10, new ItemStack(Items.BREAD, 3));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getInventory().getSelectedSlot() == 0,
						"Debe seguir seleccionada la ranura 0");
				helper.assertTrue(npc.getInventory().getSelectedItem().is(Items.BREAD)
								&& npc.getInventory().getSelectedItem().getCount() == 3,
						"La mano debe tener el pan, tiene " + npc.getInventory().getSelectedItem());
				helper.assertTrue(npc.getInventory().getItem(10).is(Items.STONE)
								&& npc.getInventory().getItem(10).getCount() == 2,
						"La fila debe recibir la piedra, tiene " + npc.getInventory().getItem(10));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void holdMissingItemPauses(GameTestHelper helper) {
		ground(helper);
		String name = "VarHoldMissing";
		Sequence sequence = once(inventoryHoldStep("minecraft:diamond"));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(0, new ItemStack(Items.STONE, 2));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(20, () -> {
				helper.assertTrue(runner.state() == NpcRunState.PAUSED, "Debe pausarse, estado " + runner.state());
				helper.assertTrue("npcplayers.error.run.item_not_found".equals(runner.error()),
						"El error debe ser run.item_not_found, es " + runner.error());
				finish(helper, name);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void dropFromRowLeavesItem(GameTestHelper helper) {
		ground(helper);
		String name = "VarDropRow";
		BlockPos start = new BlockPos(2, 2, 4);
		Sequence sequence = once(inventoryDropStep("row1", 1, false));
		onFree(helper, name, start, 0.0F, sequence, npc -> {
			npc.getInventory().setSelectedSlot(0);
			npc.getInventory().setItem(9, new ItemStack(Items.STONE, 1));
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.succeedWhen(() -> {
				assertFinished(helper, runner);
				helper.assertTrue(npc.getInventory().getItem(9).isEmpty(),
						"La ranura de origen debe quedar vacía, tiene " + npc.getInventory().getItem(9));
				helper.assertTrue(itemCount(helper, start, Items.STONE) == 1,
						"Debe soltarse 1 piedra, hay " + itemCount(helper, start, Items.STONE));
				NpcTestSlot.release(helper);
			});
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void repeatForeverKeepsRunning(GameTestHelper helper) {
		ground(helper);
		String name = "VarForever";
		Sequence sequence = new Sequence("Secuencia 1", RepeatMode.FOREVER, 1, List.of(waitStep(5)));
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, sequence, npc -> {
			SequenceRunner runner = manager(helper).runner(npc);
			helper.assertTrue(runner != null, "El NPC debe tener un runner");
			helper.assertTrue(manager(helper).startRun(name, null) == null, "startRun debe aceptar la secuencia");
			helper.runAfterDelay(100, () -> {
				helper.assertTrue(runner.state() == NpcRunState.RUNNING,
						"Debe seguir en marcha, estado " + runner.state());
				helper.assertTrue(runner.loop() >= 3, "Debe haber hecho al menos 3 vueltas, lleva " + runner.loop());
				helper.assertTrue(manager(helper).cancelRun(name) == null, "cancelRun debe funcionar");
				helper.assertTrue(runner.state() == NpcRunState.STOPPED,
						"Cancelar debe dejarlo parado, estado " + runner.state());
				finish(helper, name);
			});
		});
	}

	private static Step waitStep(int ticks) {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", ticks);
		return new Step(id("wait"), params);
	}
}
