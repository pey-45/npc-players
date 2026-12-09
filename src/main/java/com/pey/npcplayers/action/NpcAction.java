package com.pey.npcplayers.action;

import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** API pública de acciones (R23). */
public interface NpcAction {
	Identifier id();

	JsonObject defaultParams();

	List<ParamField> fields();

	Component describe(JsonObject params);

	/** null si es válido; si no, clave de traducción del error. */
	@Nullable String validate(JsonObject params);

	void start(ActionContext ctx, JsonObject params);

	StepResult tick(ActionContext ctx, JsonObject params);

	default void stop(ActionContext ctx) {
	}
}
