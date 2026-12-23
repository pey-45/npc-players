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
		params.addProperty("unlimited", false);
		params.addProperty("ticks", 20);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(ParamField.bool("unlimited"), ParamField.integer("ticks").showIf("unlimited", "false"));
	}

	@Override
	public Component describe(JsonObject params) {
		if (Params.getBool(params, "unlimited", false)) {
			return Component.translatable("npcplayers.step.wait_unlimited");
		}
		int ticks = Params.getInt(params, "ticks", 20);
		return Component.translatable("npcplayers.step.wait",
				String.format(Locale.ROOT, "%.1f", ticks / 20.0));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		boolean invalid = !Params.getBool(params, "unlimited", false) && Params.getInt(params, "ticks", 20) < 1;
		return invalid ? "npcplayers.error.wait.ticks" : null;
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		boolean done = !Params.getBool(params, "unlimited", false)
				&& ctx.ticksInStep() >= Params.getInt(params, "ticks", 20);
		return done ? StepResult.DONE : StepResult.RUNNING;
	}
}
