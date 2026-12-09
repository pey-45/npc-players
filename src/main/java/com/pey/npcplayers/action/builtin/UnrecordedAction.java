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

public final class UnrecordedAction implements NpcAction {
	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "unrecorded");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("label", "");
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(ParamField.text("label"));
	}

	@Override
	public Component describe(JsonObject params) {
		return Component.translatable("npcplayers.step.unrecorded",
				Params.getString(params, "label", ""));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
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
