package com.pey.npcplayers.action;

import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.run.NpcInput;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntSupplier;
import net.minecraft.server.level.ServerPlayer;

/** Contexto de ejecución de una acción: el NPC, sus entradas, el tick del paso y estado propio. */
public final class ActionContext {
	private final NpcPlayer npc;
	private final NpcInput input;
	private final IntSupplier ticksInStep;
	private final Map<String, Object> state = new HashMap<>();

	public ActionContext(NpcPlayer npc, NpcInput input, IntSupplier ticksInStep) {
		this.npc = npc;
		this.input = input;
		this.ticksInStep = ticksInStep;
	}

	public NpcPlayer npc() {
		return this.npc;
	}

	/** Se mantiene por compatibilidad con la API de la fase 1. */
	public ServerPlayer player() {
		return this.npc;
	}

	public NpcInput input() {
		return this.input;
	}

	/** Ticks transcurridos desde el start del paso actual. */
	public int ticksInStep() {
		return this.ticksInStep.getAsInt();
	}

	/** Estado propio de la acción; se vacía en cada start de paso. */
	public Map<String, Object> state() {
		return this.state;
	}

	/** Lo llama el runner antes de empezar un paso. */
	public void reset() {
		this.state.clear();
	}
}
