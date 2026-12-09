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

public final class ChatAction implements NpcAction {
	private static final List<String> KINDS = List.of("message", "command");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "chat");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("kind", "message");
		params.addProperty("text", "");
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("kind", "message", "command"),
				ParamField.text("text")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String kind = Params.getString(params, "kind", "message");
		return Component.translatable("npcplayers.step.chat." + kind,
				Params.getString(params, "text", ""));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String kind = Params.getString(params, "kind", "message");
		if (!Params.oneOf(kind, KINDS)) {
			return "npcplayers.error.chat.kind";
		}
		String text = Params.getString(params, "text", "");
		int length = text.length();
		return length < 1 || length > 256 ? "npcplayers.error.chat.text" : null;
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		return StepResult.failed("npcplayers.error.not_implemented");
	}
}
