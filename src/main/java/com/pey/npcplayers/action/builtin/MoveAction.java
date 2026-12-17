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
	private static final List<String> MODES = List.of("blocks", "coordinate");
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
				ParamField.choice("mode", "blocks", "coordinate"),
				ParamField.decimal("blocks").showIf("mode", "blocks"),
				ParamField.choice("direction", "north", "south", "east", "west", "facing", "back", "left", "right").showIf("mode", "blocks"),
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
		return Component.translatable(RELATIVE.contains(direction) ? "npcplayers.step.move.relative" : "npcplayers.step.move.blocks",
				Params.number(Params.getDouble(params, "blocks", 5.0)),
				Params.translated("npcplayers.direction." + direction),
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
		private final Vec3 target;
		/** Giro que se mantiene en los movimientos relativos; null si el NPC gira hacia el destino. */
		private final @Nullable Float keepYaw;
		private double travelled;

		private MoveState(Vec3 target, @Nullable Float keepYaw) {
			this.target = target;
			this.keepYaw = keepYaw;
		}
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
		boolean relative = Params.getString(params, "mode", "blocks").equals("blocks")
				&& RELATIVE.contains(Params.getString(params, "direction", "facing"));
		ctx.state().put(STATE_KEY, new MoveState(target(ctx, params), relative ? ctx.npc().getYRot() : null));
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		if (!(ctx.state().get(STATE_KEY) instanceof MoveState state)) {
			return StepResult.failed("npcplayers.error.run.exception");
		}
		var npc = ctx.npc();
		double dx = state.target.x - npc.getX();
		double dz = state.target.z - npc.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);
		if (distance <= 0.3) {
			ctx.input().releaseAll();
			return StepResult.DONE;
		}

		String gait = Params.getString(params, "gait", "walk");
		ctx.input().setSprinting(gait.equals("sprint"));
		ctx.input().setSneaking(gait.equals("sneak"));
		if (state.keepYaw == null) {
			ctx.input().setMovement(1.0F, 0.0F);
			ctx.input().look((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0), 0.0F);
		} else {
			// Sin girar: el destino se pasa a avance y paso lateral respecto a la vista guardada
			double yaw = Math.toRadians(state.keepYaw);
			double forward = (dx * -Math.sin(yaw) + dz * Math.cos(yaw)) / distance;
			double strafe = (dx * Math.cos(yaw) + dz * Math.sin(yaw)) / distance;
			ctx.input().setMovement((float) forward, (float) strafe);
			ctx.input().look(state.keepYaw, npc.getXRot());
		}
		ctx.input().setJumping(Params.getBool(params, "jump", false) || npc.isInWater());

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

	@Override
	public void stop(ActionContext ctx) {
		ctx.input().releaseAll();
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
		Direction direction = directionName.equals("facing") ? Direction.fromYRot(ctx.npc().getYRot()) : Direction.byName(directionName);
		if (direction == null || !direction.getAxis().isHorizontal()) {
			direction = Direction.fromYRot(ctx.npc().getYRot());
		}
		var npc = ctx.npc();
		return new Vec3(
				npc.getX() + direction.getStepX() * blocks,
				npc.getY(),
				npc.getZ() + direction.getStepZ() * blocks);
	}
}
