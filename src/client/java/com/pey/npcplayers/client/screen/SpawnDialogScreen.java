package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Elegir dónde aparece un NPC desconectado. */
public final class SpawnDialogScreen extends NpcScreen {
	private final NpcSummary summary;
	private final int maxPlayers;
	private final int players;
	private final boolean full;

	public SpawnDialogScreen(Screen parent, NpcSummary summary) {
		super(Component.translatable("npcplayers.screen.spawn.title", summary.name()), parent);
		this.summary = summary;
		NpcListData data = ClientNpcState.list();
		this.maxPlayers = data == null ? 0 : data.maxPlayers();
		this.players = data == null ? 0 : data.players();
		this.full = this.maxPlayers > 0 && this.players >= this.maxPlayers;
	}

	@Override
	protected void build() {
		int center = this.width / 2;
		int buttonWidth = 200;
		int y = this.height / 2 + 10;
		Button saved = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.spawn.saved"), button -> this.spawn(false))
				.bounds(center - buttonWidth / 2, y, buttonWidth, 20)
				.build());
		saved.active = !this.full && this.summary.position() != null;
		Button here = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.spawn.here"), button -> this.spawn(true))
				.bounds(center - buttonWidth / 2, y + 26, buttonWidth, 20)
				.build());
		here.active = !this.full && this.minecraft.player != null;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(center - 60, this.height - 42, 120, 20)
				.build());
	}

	private void spawn(boolean atPlayer) {
		this.clearErrors();
		this.trackRequest(ClientNet.spawnNpc(this.summary.name(), atPlayer));
	}

	@Override
	protected void refresh() {
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, this::goBack);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int center = this.width / 2;
		graphics.centeredText(this.font, this.title, center, 32, 0xFFFFFF);
		Component saved = this.summary.position() == null
				? Component.translatable("npcplayers.screen.manager.detail.no_position")
				: Component.translatable("npcplayers.screen.spawn.saved.detail",
						NpcScreenText.formatPosition(this.summary.position()));
		graphics.centeredText(this.font, saved, center, this.height / 2 - 24, 0xDDDDDD);
		if (this.full) {
			graphics.centeredText(this.font, Component.translatable("npcplayers.screen.spawn.full",
					this.players, this.maxPlayers), center, this.height / 2 - 52, NpcScreenText.COLOR_ERROR);
		}
		this.drawGeneralError(graphics, center - 200, this.height / 2 + 66, 400);
	}
}
