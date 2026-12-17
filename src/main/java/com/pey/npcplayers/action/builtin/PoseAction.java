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

/** Agacharse o saltar en el sitio durante unos ticks; con 1 tick, un solo salto. */
public final class PoseAction implements NpcAction {
	private static final List<String> OPS = List.of("sneak", "jump");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "pose");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("op", "sneak");
		params.addProperty("durationTicks", 20);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("op", "sneak", "jump"),
				ParamField.integer("durationTicks")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String op = Params.getString(params, "op", "sneak");
		int ticks = Params.getInt(params, "durationTicks", 20);
		if (op.equals("jump") && ticks == 1) {
			return Component.translatable("npcplayers.step.pose.jump_once");
		}
		return Component.translatable("npcplayers.step.pose." + (op.equals("jump") ? "jump" : "sneak"),
				String.format(Locale.ROOT, "%.1f", ticks / 20.0));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		if (!Params.oneOf(Params.getString(params, "op", "sneak"), OPS)) {
			return "npcplayers.error.pose.op";
		}
		int ticks = Params.getInt(params, "durationTicks", 20);
		return ticks < 1 || ticks > 72000 ? "npcplayers.error.pose.duration" : null;
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		// Se mantiene la tecla durante los ticks pedidos y se suelta al siguiente, para que el último cuente
		if (ctx.ticksInStep() > Params.getInt(params, "durationTicks", 20)) {
			ctx.input().releaseAll();
			return StepResult.DONE;
		}
		boolean jump = Params.getString(params, "op", "sneak").equals("jump");
		ctx.input().setMovement(0.0F, 0.0F);
		ctx.input().setSneaking(!jump);
		ctx.input().setJumping(jump);
		return StepResult.RUNNING;
	}

	@Override
	public void stop(ActionContext ctx) {
		ctx.input().releaseAll();
	}
}
