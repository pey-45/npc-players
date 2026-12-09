package com.pey.npcplayers.action.builtin;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public final class WaitAction implements NpcAction {
	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "wait");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", 20);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(ParamField.integer("ticks"));
	}

	@Override
	public Component describe(JsonObject params) {
		int ticks = Params.getInt(params, "ticks", 20);
		return Component.translatable("npcplayers.step.wait",
				String.format(Locale.ROOT, "%.1f", ticks / 20.0));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		int ticks = Params.getInt(params, "ticks", 20);
		return ticks < 1 || ticks > 72000 ? "npcplayers.error.wait.ticks" : null;
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		return ctx.ticksInStep() >= Params.getInt(params, "ticks", 20) ? StepResult.DONE : StepResult.RUNNING;
	}
}
