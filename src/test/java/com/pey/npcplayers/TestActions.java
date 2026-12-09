package com.pey.npcplayers;

import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.builtin.BuiltinActions;
import net.minecraft.resources.Identifier;

/** Registra las acciones integradas una sola vez para todas las pruebas. */
final class TestActions {
	private static final Identifier MOVE = Identifier.fromNamespaceAndPath("npcplayers", "move");

	private TestActions() {
	}

	static synchronized void ensureRegistered() {
		if (ActionRegistry.get(MOVE) == null) {
			BuiltinActions.registerAll();
		}
	}
}
