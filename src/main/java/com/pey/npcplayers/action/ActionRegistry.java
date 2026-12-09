package com.pey.npcplayers.action;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Registro global de acciones, en orden de registro. */
public final class ActionRegistry {
	private static final Map<Identifier, NpcAction> ACTIONS = new LinkedHashMap<>();

	private ActionRegistry() {
	}

	public static synchronized void register(NpcAction action) {
		Identifier id = action.id();
		if (ACTIONS.containsKey(id)) {
			throw new IllegalStateException("Ya hay una acción registrada con el id " + id);
		}
		ACTIONS.put(id, action);
	}

	public static synchronized @Nullable NpcAction get(Identifier id) {
		return id == null ? null : ACTIONS.get(id);
	}

	public static synchronized List<NpcAction> all() {
		return List.copyOf(new ArrayList<>(ACTIONS.values()));
	}
}
