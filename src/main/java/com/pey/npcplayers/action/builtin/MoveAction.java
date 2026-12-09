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

public final class MoveAction implements NpcAction {
	private static final List<String> MODES = List.of("blocks", "coordinate");
	private static final List<String> DIRECTIONS = List.of("north", "south", "east", "west", "facing");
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
				ParamField.choice("direction", "north", "south", "east", "west", "facing").showIf("mode", "blocks"),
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
		return Component.translatable("npcplayers.step.move.blocks",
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

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		return StepResult.failed("npcplayers.error.not_implemented");
	}
}
