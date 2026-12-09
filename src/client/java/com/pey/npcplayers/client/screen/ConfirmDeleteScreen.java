package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Confirmación de borrado de un NPC. */
public final class ConfirmDeleteScreen extends NpcScreen {
	private final NpcSummary summary;
	private boolean openingInventory;

	public ConfirmDeleteScreen(Screen parent, NpcSummary summary) {
		super(Component.translatable("npcplayers.screen.delete.title", summary.name()), parent);
		this.summary = summary;
	}

	@Override
	protected void build() {
		int center = this.width / 2;
		int y = this.height - 34;
		if (this.summary.online()) {
			this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.delete.open_inventory"),
					button -> this.openInventory())
					.bounds(center - 230, y, 150, 20)
					.build());
		}
		this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.delete.confirm").withStyle(ChatFormatting.RED),
				button -> this.delete())
				.bounds(center - 70, y, 140, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(center + 80, y, 140, 20)
				.build());
	}

	private void delete() {
		this.clearErrors();
		this.openingInventory = false;
		this.trackRequest(ClientNet.deleteNpc(this.summary.name()));
	}

	private void openInventory() {
		this.clearErrors();
		this.openingInventory = true;
		ClientNet.closeManager();
		this.trackRequest(ClientNet.openInventory(this.summary.name()));
	}

	@Override
	protected void refresh() {
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			boolean inventory = this.openingInventory;
			this.openingInventory = false;
			this.handleResult(result, () -> {
				if (!inventory) {
					this.goBack();
				}
			});
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int center = this.width / 2;
		int margin = Math.max(30, this.width / 6);
		int width = this.width - margin * 2;
		int y = 44;
		graphics.centeredText(this.font, this.title, center, y, 0xFFFFFF);
		y += 26;
		graphics.textWithWordWrap(this.font, Component.translatable("npcplayers.screen.delete.message",
				this.summary.stepCount()), margin, y, width, 0xDDDDDD);
		y += 32;
		if (this.summary.online() && "running".equals(this.summary.state())) {
			graphics.textWithWordWrap(this.font, Component.translatable("npcplayers.screen.delete.running"),
					margin, y, width, NpcScreenText.COLOR_PAUSED);
			y += 24;
		}
		if (this.summary.occupiedSlots() > 0) {
			graphics.textWithWordWrap(this.font, Component.translatable("npcplayers.screen.delete.inventory",
					this.summary.occupiedSlots()), margin, y, width, NpcScreenText.COLOR_PAUSED);
		}
		this.drawGeneralError(graphics, margin, this.height - 62, width);
	}
}
