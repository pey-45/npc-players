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

public final class ClickAction implements NpcAction {
	private static final List<String> BUTTONS = List.of("attack", "use");
	private static final List<String> FREQUENCIES = List.of("once", "continuous", "interval");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "click");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("button", "use");
		params.addProperty("frequency", "once");
		params.addProperty("interval", 20);
		params.addProperty("durationTicks", 200);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("button", "attack", "use"),
				ParamField.choice("frequency", "once", "continuous", "interval"),
				ParamField.integer("interval").showIf("frequency", "interval"),
				ParamField.integer("durationTicks")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String frequency = Params.getString(params, "frequency", "once");
		String button = Params.getString(params, "button", "use");
		return Component.translatable("npcplayers.step.click." + frequency,
				Params.translated("npcplayers.button." + button),
				Params.getInt(params, "interval", 20),
				Params.getInt(params, "durationTicks", 200));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String button = Params.getString(params, "button", "use");
		if (!Params.oneOf(button, BUTTONS)) {
			return "npcplayers.error.click.button";
		}
		String frequency = Params.getString(params, "frequency", "once");
		if (!Params.oneOf(frequency, FREQUENCIES)) {
			return "npcplayers.error.click.frequency";
		}
		if (Params.getInt(params, "interval", 20) < 1) {
			return "npcplayers.error.click.interval";
		}
		if (!frequency.equals("once") && Params.getInt(params, "durationTicks", 200) < 1) {
			return "npcplayers.error.click.duration";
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
