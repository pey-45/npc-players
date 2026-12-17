package com.pey.npcplayers.action.builtin;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import com.pey.npcplayers.npc.NpcPlayer;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class LookAction implements NpcAction {
	private static final List<String> TARGETS = List.of("angle", "turn", "block", "entity", "nearest_player");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "look");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("target", "angle");
		params.addProperty("yaw", 0.0);
		params.addProperty("pitch", 0.0);
		params.addProperty("turnYaw", 90.0);
		params.addProperty("turnPitch", 0.0);
		params.addProperty("x", 0);
		params.addProperty("y", 0);
		params.addProperty("z", 0);
		params.addProperty("entityType", "minecraft:cow");
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("target", "angle", "turn", "block", "entity", "nearest_player"),
				ParamField.decimal("yaw").showIf("target", "angle"),
				ParamField.decimal("pitch").showIf("target", "angle"),
				ParamField.decimal("turnYaw").showIf("target", "turn"),
				ParamField.decimal("turnPitch").showIf("target", "turn"),
				ParamField.integer("x").showIf("target", "block"),
				ParamField.integer("y").showIf("target", "block"),
				ParamField.integer("z").showIf("target", "block"),
				ParamField.text("entityType").showIf("target", "entity")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String target = Params.getString(params, "target", "angle");
		return switch (target) {
			case "block" -> Component.translatable("npcplayers.step.look.block",
					Params.getInt(params, "x", 0),
					Params.getInt(params, "y", 0),
					Params.getInt(params, "z", 0));
			case "entity" -> Component.translatable("npcplayers.step.look.entity",
					Params.getString(params, "entityType", "minecraft:cow"));
			case "nearest_player" -> Component.translatable("npcplayers.step.look.nearest_player");
			case "turn" -> describeTurn(Params.getDouble(params, "turnYaw", 0.0), Params.getDouble(params, "turnPitch", 0.0));
			default -> Component.translatable("npcplayers.step.look.angle",
					Params.number(Params.getDouble(params, "yaw", 0.0)),
					Params.number(Params.getDouble(params, "pitch", 0.0)));
		};
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String target = Params.getString(params, "target", "angle");
		if (!Params.oneOf(target, TARGETS)) {
			return "npcplayers.error.look.target";
		}
		double yaw = Params.getDouble(params, "yaw", 0.0);
		if (!Double.isFinite(yaw) || yaw < -180.0 || yaw > 180.0) {
			return "npcplayers.error.look.yaw";
		}
		double pitch = Params.getDouble(params, "pitch", 0.0);
		if (!Double.isFinite(pitch) || pitch < -90.0 || pitch > 90.0) {
			return "npcplayers.error.look.pitch";
		}
		double turnYaw = Params.getDouble(params, "turnYaw", 0.0);
		if (!Double.isFinite(turnYaw) || turnYaw < -360.0 || turnYaw > 360.0) {
			return "npcplayers.error.look.turn_yaw";
		}
		double turnPitch = Params.getDouble(params, "turnPitch", 0.0);
		if (!Double.isFinite(turnPitch) || turnPitch < -180.0 || turnPitch > 180.0) {
			return "npcplayers.error.look.turn_pitch";
		}
		String entityType = Params.getString(params, "entityType", "minecraft:cow");
		if (Identifier.tryParse(entityType) == null) {
			return "npcplayers.error.look.entity";
		}
		return null;
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		String target = Params.getString(params, "target", "angle");
		switch (target) {
			case "block" -> ctx.input().lookAt(Vec3.atCenterOf(new BlockPos(
					Params.getInt(params, "x", 0),
					Params.getInt(params, "y", 0),
					Params.getInt(params, "z", 0))));
			case "entity" -> {
				Entity entity = nearestEntity(ctx.npc(), Params.getString(params, "entityType", "minecraft:cow"));
				if (entity == null) {
					return StepResult.failed("npcplayers.error.run.no_entity");
				}
				ctx.input().lookAt(entity.getEyePosition());
			}
			case "nearest_player" -> {
				ServerPlayer player = nearestPlayer(ctx.npc());
				if (player == null) {
					return StepResult.failed("npcplayers.error.run.no_player");
				}
				ctx.input().lookAt(player.getEyePosition());
			}
			// Giro relativo: positivo a la derecha y hacia arriba (en Minecraft la inclinación negativa es arriba)
			case "turn" -> ctx.input().look(
					Mth.wrapDegrees(ctx.npc().getYRot() + (float) Params.getDouble(params, "turnYaw", 0.0)),
					ctx.npc().getXRot() - (float) Params.getDouble(params, "turnPitch", 0.0));
			default -> ctx.input().look(
					(float) Params.getDouble(params, "yaw", 0.0),
					(float) Params.getDouble(params, "pitch", 0.0));
		}
		return StepResult.DONE;
	}

	/** «Girar 30° a la derecha y 10° hacia arriba»; omite la parte que valga 0. */
	private static Component describeTurn(double yaw, double pitch) {
		Component horizontal = yaw == 0.0 ? null : Component.translatable(
				yaw > 0.0 ? "npcplayers.step.look.turn.right" : "npcplayers.step.look.turn.left", Params.number(Math.abs(yaw)));
		Component vertical = pitch == 0.0 ? null : Component.translatable(
				pitch > 0.0 ? "npcplayers.step.look.turn.up" : "npcplayers.step.look.turn.down", Params.number(Math.abs(pitch)));
		if (horizontal != null && vertical != null) {
			return Component.translatable("npcplayers.step.look.turn.both", horizontal, vertical);
		}
		if (horizontal == null && vertical == null) {
			return Component.translatable("npcplayers.step.look.turn.none");
		}
		return Component.translatable("npcplayers.step.look.turn", horizontal != null ? horizontal : vertical);
	}

	private static @Nullable Entity nearestEntity(NpcPlayer npc, String entityType) {
		Identifier id = Identifier.tryParse(entityType);
		EntityType<?> type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getValue(id);
		if (type == null) {
			return null;
		}
		Entity nearest = null;
		double best = 32.0 * 32.0;
		for (Entity entity : npc.level().getEntitiesOfClass(Entity.class, npc.getBoundingBox().inflate(32.0),
				entity -> entity.getType() == type && entity != npc && entity.isAlive())) {
			double distance = npc.distanceToSqr(entity);
			if (distance < best) {
				best = distance;
				nearest = entity;
			}
		}
		return nearest;
	}

	private static @Nullable ServerPlayer nearestPlayer(NpcPlayer npc) {
		ServerPlayer nearest = null;
		double best = 64.0 * 64.0;
		for (ServerPlayer player : npc.level().getServer().getPlayerList().getPlayers()) {
			if (player instanceof NpcPlayer || player == npc || player.level() != npc.level() || player.isSpectator()) {
				continue;
			}
			double distance = npc.distanceToSqr(player);
			if (distance < best) {
				best = distance;
				nearest = player;
			}
		}
		return nearest;
	}
}
