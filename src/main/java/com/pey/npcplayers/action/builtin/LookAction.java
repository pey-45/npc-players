package com.pey.npcplayers.action.builtin;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public final class LookAction implements NpcAction {
	private static final List<String> TARGETS = List.of("angle", "block", "entity", "nearest_player");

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
		params.addProperty("x", 0);
		params.addProperty("y", 0);
		params.addProperty("z", 0);
		params.addProperty("entityType", "minecraft:cow");
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("target", "angle", "block", "entity", "nearest_player"),
				ParamField.decimal("yaw").showIf("target", "angle"),
				ParamField.decimal("pitch").showIf("target", "angle"),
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
		return StepResult.failed("npcplayers.error.not_implemented");
	}
}
