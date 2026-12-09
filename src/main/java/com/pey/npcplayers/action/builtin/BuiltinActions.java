package com.pey.npcplayers.action.builtin;

import com.pey.npcplayers.action.ActionRegistry;

public final class BuiltinActions {
	private BuiltinActions() {
	}

	public static void registerAll() {
		ActionRegistry.register(new MoveAction());
		ActionRegistry.register(new LookAction());
		ActionRegistry.register(new ClickAction());
		ActionRegistry.register(new BlockAction());
		ActionRegistry.register(new InventoryAction());
		ActionRegistry.register(new WaitAction());
		ActionRegistry.register(new ChatAction());
		ActionRegistry.register(new UnrecordedAction());
	}
}
