package com.pey.npcplayers.action.builtin;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class MoveAction implements NpcAction {
	private static final String STATE_KEY = "move";
	private static final List<String> MODES = List.of("blocks", "ticks", "coordinate");
	private static final List<String> DIRECTIONS = List.of("north", "south", "east", "west", "facing", "back", "left", "right");
	/** Direcciones relativas a la vista: el NPC sigue mirando igual y se desplaza de espaldas o de lado. */
	private static final List<String> RELATIVE = List.of("back", "left", "right");
	private static final List<String> GAITS = List.of("walk", "sprint", "sneak");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "move");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("mode", "blocks");
		params.addProperty("blocks", 5.0);
		params.addProperty("unlimited", false);
		params.addProperty("durationTicks", 100);
		params.addProperty("direction", "facing");
		params.addProperty("x", 0.0);
		params.addProperty("y", 0.0);
		params.addProperty("z", 0.0);
		params.addProperty("gait", "walk");
		params.addProperty("jump", false);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("mode", "blocks", "ticks", "coordinate"),
				ParamField.decimal("blocks").showIf("mode", "blocks"),
				// La casilla va antes que los ticks: al marcarla solo desaparece su campo
				ParamField.bool("unlimited").showIf("mode", "ticks"),
				ParamField.integer("durationTicks").showIf("unlimited", "false"),
				ParamField.choice("direction", "north", "south", "east", "west", "facing", "back", "left", "right")
						.showIf("mode", "blocks", "ticks"),
				ParamField.decimal("x").showIf("mode", "coordinate"),
				ParamField.decimal("y").showIf("mode", "coordinate"),
				ParamField.decimal("z").showIf("mode", "coordinate"),
				ParamField.choice("gait", "walk", "sprint", "sneak"),
				ParamField.bool("jump")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String gait = Params.getString(params, "gait", "walk");
		Component gaitText = Params.translated("npcplayers.gait." + gait);
		String mode = Params.getString(params, "mode", "blocks");
		if (mode.equals("coordinate")) {
			return Component.translatable("npcplayers.step.move.coordinate",
					Params.number(Params.getDouble(params, "x", 0.0)),
					Params.number(Params.getDouble(params, "y", 0.0)),
					Params.number(Params.getDouble(params, "z", 0.0)),
					gaitText);
		}
		String direction = Params.getString(params, "direction", "facing");
		boolean relative = RELATIVE.contains(direction);
		Component directionText = Params.translated("npcplayers.direction." + direction);
		if (mode.equals("ticks")) {
			if (Params.getBool(params, "unlimited", false)) {
				return Component.translatable(relative ? "npcplayers.step.move.unlimited_relative"
						: "npcplayers.step.move.unlimited", directionText, gaitText);
			}
			return Component.translatable(relative ? "npcplayers.step.move.ticks_relative" : "npcplayers.step.move.ticks",
					Params.getInt(params, "durationTicks", 100), directionText, gaitText);
		}
		return Component.translatable(relative ? "npcplayers.step.move.relative" : "npcplayers.step.move.blocks",
				Params.number(Params.getDouble(params, "blocks", 5.0)),
				directionText,
				gaitText);
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String mode = Params.getString(params, "mode", "blocks");
		if (!Params.oneOf(mode, MODES)) {
			return "npcplayers.error.move.mode";
		}
		String gait = Params.getString(params, "gait", "walk");
		if (!Params.oneOf(gait, GAITS)) {
			return "npcplayers.error.move.gait";
		}
		String direction = Params.getString(params, "direction", "facing");
		if (!Params.oneOf(direction, DIRECTIONS)) {
			return "npcplayers.error.move.direction";
		}
		if (mode.equals("blocks")) {
			double blocks = Params.getDouble(params, "blocks", 5.0);
			if (!(blocks > 0.0 && blocks <= 256.0)) {
				return "npcplayers.error.move.blocks";
			}
		} else if (mode.equals("ticks")) {
			if (!Params.getBool(params, "unlimited", false) && Params.getInt(params, "durationTicks", 100) < 1) {
				return "npcplayers.error.move.duration";
			}
		} else {
			boolean finite = Params.finite(
					Params.getDouble(params, "x", 0.0),
					Params.getDouble(params, "y", 0.0),
					Params.getDouble(params, "z", 0.0));
			if (!finite) {
				return "npcplayers.error.move.coordinates";
			}
		}
		return null;
	}

	private static final class MoveState {
		/** Destino de «bloques» y «coordenada»; null al andar durante un tiempo. */
		private final @Nullable Vec3 target;
		/** Giro que se mantiene en los movimientos relativos y por tiempo; null si el NPC gira hacia el destino. */
		private final @Nullable Float keepYaw;
		private double travelled;

		private MoveState(@Nullable Vec3 target, @Nullable Float keepYaw) {
			this.target = target;
			this.keepYaw = keepYaw;
		}
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
		String mode = Params.getString(params, "mode", "blocks");
		String direction = Params.getString(params, "direction", "facing");
		boolean relative = !mode.equals("coordinate") && RELATIVE.contains(direction);
		Float keepYaw = relative ? ctx.npc().getYRot() : null;
		if (mode.equals("ticks")) {
			// Rumbo fijado al empezar: no hay destino, solo un giro que se mantiene
			if (keepYaw == null) {
				keepYaw = cardinal(ctx, direction).toYRot();
			}
			ctx.state().put(STATE_KEY, new MoveState(null, keepYaw));
			return;
		}
		ctx.state().put(STATE_KEY, new MoveState(target(ctx, params), keepYaw));
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		if (!(ctx.state().get(STATE_KEY) instanceof MoveState state)) {
			return StepResult.failed("npcplayers.error.run.exception");
		}
		if (state.target == null) {
			return tickForTime(ctx, params, state);
		}
		var npc = ctx.npc();
		double dx = state.target.x - npc.getX();
		double dz = state.target.z - npc.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);
		if (distance <= 0.3) {
			ctx.input().releaseAll();
			return StepResult.DONE;
		}

		applyGait(ctx, params);
		if (state.keepYaw == null) {
			ctx.input().setMovement(1.0F, 0.0F);
			ctx.input().look((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0), npc.getXRot());
		} else {
			// Sin girar: el destino se pasa a avance y paso lateral respecto a la vista guardada
			double yaw = Math.toRadians(state.keepYaw);
			double forward = (dx * -Math.sin(yaw) + dz * Math.cos(yaw)) / distance;
			double strafe = (dx * Math.cos(yaw) + dz * Math.sin(yaw)) / distance;
			ctx.input().setMovement((float) forward, (float) strafe);
			ctx.input().look(state.keepYaw, npc.getXRot());
		}

		// Progreso acumulado en bloques durante la última ventana de 40 ticks.
		state.travelled += Math.abs(npc.getX() - npc.xo) + Math.abs(npc.getZ() - npc.zo);
		if (ctx.ticksInStep() % 40 == 0) {
			if (state.travelled < 0.05) {
				ctx.input().releaseAll();
				return StepResult.failed("npcplayers.error.run.stuck");
			}
			state.travelled = 0.0;
		}
		return StepResult.RUNNING;
	}

	/** Anda durante los ticks pedidos (o sin límite); chocar no es un error. */
	private static StepResult tickForTime(ActionContext ctx, JsonObject params, MoveState state) {
		// Como en PoseAction: se suelta al tick siguiente para que el último cuente
		if (!Params.getBool(params, "unlimited", false)
				&& ctx.ticksInStep() > Params.getInt(params, "durationTicks", 100)) {
			ctx.input().releaseAll();
			return StepResult.DONE;
		}
		applyGait(ctx, params);
		switch (Params.getString(params, "direction", "facing")) {
			case "back" -> ctx.input().setMovement(-1.0F, 0.0F);
			case "left" -> ctx.input().setMovement(0.0F, 1.0F);
			case "right" -> ctx.input().setMovement(0.0F, -1.0F);
			default -> ctx.input().setMovement(1.0F, 0.0F);
		}
		ctx.input().look(state.keepYaw, ctx.npc().getXRot());
		return StepResult.RUNNING;
	}

	private static void applyGait(ActionContext ctx, JsonObject params) {
		String gait = Params.getString(params, "gait", "walk");
		ctx.input().setSprinting(gait.equals("sprint"));
		ctx.input().setSneaking(gait.equals("sneak"));
		ctx.input().setJumping(Params.getBool(params, "jump", false) || ctx.npc().isInWater());
	}

	@Override
	public void stop(ActionContext ctx) {
		ctx.input().releaseAll();
	}

	/** Punto cardinal pedido; «facing» (o algo no válido) es hacia donde mira el NPC. */
	private static Direction cardinal(ActionContext ctx, String name) {
		Direction direction = name.equals("facing") ? null : Direction.byName(name);
		return direction == null || !direction.getAxis().isHorizontal()
				? Direction.fromYRot(ctx.npc().getYRot())
				: direction;
	}

	private static Vec3 target(ActionContext ctx, JsonObject params) {
		if (Params.getString(params, "mode", "blocks").equals("coordinate")) {
			return new Vec3(
					Params.getDouble(params, "x", 0.0),
					Params.getDouble(params, "y", 0.0),
					Params.getDouble(params, "z", 0.0));
		}
		String directionName = Params.getString(params, "direction", "facing");
		double blocks = Params.getDouble(params, "blocks", 5.0);
		if (RELATIVE.contains(directionName)) {
			double yaw = Math.toRadians(ctx.npc().getYRot());
			// Adelante es (-sen, cos) y la izquierda (cos, sen), como zza y xxa del jugador
			double stepX = switch (directionName) {
				case "back" -> Math.sin(yaw);
				case "left" -> Math.cos(yaw);
				default -> -Math.cos(yaw);
			};
			double stepZ = switch (directionName) {
				case "back" -> -Math.cos(yaw);
				case "left" -> Math.sin(yaw);
				default -> -Math.sin(yaw);
			};
			return new Vec3(ctx.npc().getX() + stepX * blocks, ctx.npc().getY(), ctx.npc().getZ() + stepZ * blocks);
		}
		Direction direction = cardinal(ctx, directionName);
		var npc = ctx.npc();
		return new Vec3(
				npc.getX() + direction.getStepX() * blocks,
				npc.getY(),
				npc.getZ() + direction.getStepZ() * blocks);
	}
}
