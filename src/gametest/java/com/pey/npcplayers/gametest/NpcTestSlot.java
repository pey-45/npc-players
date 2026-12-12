package com.pey.npcplayers.gametest;

import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Turno común para las pruebas que conectan NPCs.
 *
 * <p>El servidor de pruebas tiene {@code max-players = 1} y las pruebas corren en paralelo, así que solo una puede
 * tener NPCs conectados a la vez. {@code helper.getTick()} cuenta desde el inicio de cada prueba, no es un reloj
 * común, así que el turno se reparte con este cerrojo y el reloj del servidor.
 *
 * <p>Quien tiene el turno lo renueva en cada tick de su prueba. Cuando la prueba termina, pase o falle, sus tareas
 * dejan de ejecutarse y el latido se para: la siguiente prueba que espera desconecta a los NPCs que quedaron y toma el
 * turno. Así un fallo nunca deja el hueco ocupado para las demás.
 */
final class NpcTestSlot {
	/** Ticks del servidor sin latido tras los que se da por terminada la prueba que tenía el turno. */
	private static final int STALE_TICKS = 5;

	private static Object holder;
	private static int heartbeat;

	private NpcTestSlot() {
	}

	/** Ejecuta {@code action} cuando esta prueba tiene el turno y no hay ningún NPC conectado. */
	static void acquire(GameTestHelper helper, Runnable action) {
		MinecraftServer server = helper.getLevel().getServer();
		int now = server.getTickCount();
		if (holder != null && holder != helper && now - heartbeat > STALE_TICKS) {
			holder = null;
		}
		if (holder != null && holder != helper) {
			helper.runAfterDelay(1, () -> acquire(helper, action));
			return;
		}
		if (holder == null) {
			holder = helper;
			heartbeat = now;
			beat(helper, server);
		}
		if (despawnAll(server) || server.getPlayerList().getPlayerCount() >= server.getPlayerList().getMaxPlayers()) {
			// Quedaban NPCs de otra prueba o el hueco aún no se ha liberado: se espera un tick.
			helper.runAfterDelay(1, () -> acquire(helper, action));
			return;
		}
		action.run();
	}

	/**
	 * Renueva el latido en cada tick de la prueba. Se reprograma de uno en uno: {@code helper.onEachTick} metería miles
	 * de tareas a la vez en el mapa que el juego recorre en ese momento, y se saltarían o repetirían tareas.
	 */
	private static void beat(GameTestHelper helper, MinecraftServer server) {
		if (holder != helper) {
			return;
		}
		heartbeat = server.getTickCount();
		helper.runAfterDelay(1, () -> beat(helper, server));
	}

	/** Desconecta los NPCs de esta prueba y cede el turno. */
	static void release(GameTestHelper helper) {
		despawnAll(helper.getLevel().getServer());
		if (holder == helper) {
			holder = null;
		}
	}

	private static boolean despawnAll(MinecraftServer server) {
		List<String> names = new ArrayList<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player instanceof NpcPlayer npc) {
				names.add(npc.getPlainTextName());
			}
		}
		NpcManager manager = NpcManager.get(server);
		for (String name : names) {
			manager.despawn(name);
		}
		return !names.isEmpty();
	}
}
