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

public final class InventoryAction implements NpcAction {
	private static final List<String> OPS = List.of("select_slot", "swap_hands", "drop", "equip");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "inventory");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("op", "select_slot");
		params.addProperty("slot", 1);
		params.addProperty("stack", false);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("op", "select_slot", "swap_hands", "drop", "equip"),
				ParamField.integer("slot"),
				ParamField.bool("stack").showIf("op", "drop")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String op = Params.getString(params, "op", "select_slot");
		return Component.translatable("npcplayers.step.inventory." + op,
				Params.getInt(params, "slot", 1));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String op = Params.getString(params, "op", "select_slot");
		if (!Params.oneOf(op, OPS)) {
			return "npcplayers.error.inventory.op";
		}
		int slot = Params.getInt(params, "slot", 1);
		if (op.equals("select_slot") && (slot < 1 || slot > 9)) {
			return "npcplayers.error.inventory.slot";
		}
		if (op.equals("equip") && (slot < 0 || slot > 35)) {
			return "npcplayers.error.inventory.slot";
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
