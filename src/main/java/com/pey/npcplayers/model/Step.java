package com.pey.npcplayers.model;

import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;

public record Step(Identifier action, JsonObject params) {
	public Step {
		if (params == null) {
			params = new JsonObject();
		}
	}

	/** Copia con un params independiente del original. */
	public Step copy() {
		return new Step(action, params.deepCopy());
	}
}
