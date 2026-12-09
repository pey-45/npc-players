package com.pey.npcplayers.npc;

import com.pey.npcplayers.store.ModConfig;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;

/** Equipo del marcador que pinta el prefijo y el nombre de los NPC. */
public final class NpcTeam {
	private static final String TEAM_NAME = "npcplayers";

	private final MinecraftServer server;

	public NpcTeam(MinecraftServer server) {
		this.server = server;
	}

	public void add(String name) {
		PlayerTeam team = team();
		team.getScoreboard().addPlayerToTeam(name, team);
	}

	public void remove(String name) {
		ServerScoreboard scoreboard = this.server.getScoreboard();
		if (scoreboard.getPlayersTeam(name) != null) {
			scoreboard.removePlayerFromTeam(name);
		}
	}

	public void refresh(ModConfig config) {
		PlayerTeam team = team();
		TeamColor color = TeamColor.byName(config.color());
		Component prefix = Component.literal(config.prefix() + " ")
				.withStyle(Style.EMPTY.withColor(color == null ? TextColor.AQUA : color.textColor()));
		team.setPlayerPrefix(prefix);
		team.setColor(Optional.ofNullable(color));
	}

	private PlayerTeam team() {
		ServerScoreboard scoreboard = this.server.getScoreboard();
		PlayerTeam team = scoreboard.getPlayerTeam(TEAM_NAME);
		return team != null ? team : scoreboard.addPlayerTeam(TEAM_NAME);
	}
}
