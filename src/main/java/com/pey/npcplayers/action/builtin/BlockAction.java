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

public final class BlockAction implements NpcAction {
	private static final List<String> OPS = List.of("break", "place");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "block");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("op", "break");
		params.addProperty("x", 0);
		params.addProperty("y", 0);
		params.addProperty("z", 0);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("op", "break", "place"),
				ParamField.integer("x"),
				ParamField.integer("y"),
				ParamField.integer("z")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String op = Params.getString(params, "op", "break");
		return Component.translatable("npcplayers.step.block." + op,
				Params.getInt(params, "x", 0),
				Params.getInt(params, "y", 0),
				Params.getInt(params, "z", 0));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String op = Params.getString(params, "op", "break");
		return Params.oneOf(op, OPS) ? null : "npcplayers.error.block.op";
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		return StepResult.failed("npcplayers.error.not_implemented");
	}
}
