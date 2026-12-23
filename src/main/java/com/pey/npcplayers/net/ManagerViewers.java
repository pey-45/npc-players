package com.pey.npcplayers.net;

import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.Permissions;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Jugadores con el gestor abierto: reciben la lista al abrir y cuando cambia algo. */
public final class ManagerViewers {
	private static final Map<MinecraftServer, ManagerViewers> BY_SERVER = new HashMap<>();

	private final MinecraftServer server;
	private final Set<UUID> players = new HashSet<>();
	private final Map<UUID, String> lastSent = new HashMap<>();

	private ManagerViewers(MinecraftServer server) {
		this.server = server;
	}

	public static ManagerViewers get(MinecraftServer server) {
		return BY_SERVER.computeIfAbsent(server, ManagerViewers::new);
	}

	public static @Nullable ManagerViewers find(MinecraftServer server) {
		return BY_SERVER.get(server);
	}

	public static void remove(MinecraftServer server) {
		BY_SERVER.remove(server);
	}

	public void open(ServerPlayer player) {
		this.players.add(player.getUUID());
		ServerNetHandlers.send(player, new ManagerOpenS2C(true, Permissions.isOp(player)));
		this.send(player, true);
	}

	public void deny(ServerPlayer player) {
		ServerNetHandlers.send(player, new ManagerOpenS2C(false, Permissions.isOp(player)));
	}

	public void close(ServerPlayer player) {
		this.players.remove(player.getUUID());
		this.lastSent.remove(player.getUUID());
	}

	public void broadcast() {
		for (UUID id : List.copyOf(this.players)) {
			ServerPlayer player = this.server.getPlayerList().getPlayer(id);
			if (player == null) {
				this.players.remove(id);
				this.lastSent.remove(id);
			} else {
				this.send(player, false);
			}
		}
	}

	public void tick() {
		if (this.server.getTickCount() % 10 == 0) {
			this.broadcast();
		}
	}

	private void send(ServerPlayer player, boolean force) {
		if (!Permissions.canUse(player)) {
			this.close(player);
			return;
		}
		String json = ServerNetHandlers.npcListJson(NpcManager.get(this.server), Permissions.isOp(player));
		if (!force && json.equals(this.lastSent.get(player.getUUID()))) {
			return;
		}
		if (NpcNetwork.fits(json)) {
			ServerNetHandlers.send(player, new NpcListS2C(json));
		} else {
			player.sendSystemMessage(Component.translatable("npcplayers.error.too_large"));
		}
		this.lastSent.put(player.getUUID(), json);
	}
}
