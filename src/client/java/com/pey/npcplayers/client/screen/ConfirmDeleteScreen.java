package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Confirmación de borrado de un NPC. */
public final class ConfirmDeleteScreen extends NpcScreen {
	private final NpcSummary summary;
	private boolean openingInventory;
	private int panelY;
	private int innerX;
	private int innerWidth;

	public ConfirmDeleteScreen(Screen parent, NpcSummary summary) {
		super(Component.translatable("npcplayers.screen.delete.title", summary.name()), parent);
		this.summary = summary;
	}

	@Override
	protected int backgroundColor() {
		return UiColors.DIALOG_BACKGROUND;
	}

	@Override
	protected void build() {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 400, 300);
		this.panelY = panel.y();
		this.innerX = panel.x() + 12;
		this.innerWidth = panel.width() - 24;
		int footerY = panel.y() + panel.height() - 28;
		// Botones alineados a la derecha y repartidos en el ancho disponible.
		int count = this.summary.online() ? 3 : 2;
		int buttonWidth = Math.min(120, UiLayout.buttonWidth(this.innerWidth, count, 4));
		int startX = this.innerX + this.innerWidth - (buttonWidth * count + 4 * (count - 1));
		int next = 0;
		if (this.summary.online()) {
			this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.delete.open_inventory"),
					button -> this.openInventory())
					.bounds(startX + (buttonWidth + 4) * next++, footerY, buttonWidth, 20)
					.build());
		}
		this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.delete.confirm").withStyle(ChatFormatting.RED),
				button -> this.delete())
				.bounds(startX + (buttonWidth + 4) * next++, footerY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(startX + (buttonWidth + 4) * next, footerY, buttonWidth, 20)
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
		ClientNpcState.returnToDeleteAfterInventory(this.summary.name());
		ClientNet.closeManager();
		this.trackRequest(ClientNet.openInventory(this.summary.name()));
	}

	@Override
	protected void refresh() {
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			boolean inventory = this.openingInventory;
			this.openingInventory = false;
			if (inventory && !result.ok()) {
				ClientNpcState.returnToDeleteAfterInventory(null);
			}
			this.handleResult(result, () -> {
				if (!inventory) {
					this.goBack();
				}
			});
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 400, 300);
		UiDraw.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.innerX, this.panelY + 12, UiColors.TEXT);
		int y = this.panelY + 32;
		y = UiDraw.wrapped(graphics, this.font, Component.translatable(
				"npcplayers.screen.delete.message." + (this.summary.stepCount() == 1 ? "one" : "many"),
				this.summary.stepCount()), this.innerX, y, this.innerWidth, UiColors.TEXT_SUBTITLE, 3) + 4;
		if (this.summary.online() && "running".equals(this.summary.state())) {
			int height = Math.max(30, UiDraw.wrappedHeight(this.font,
					Component.translatable("npcplayers.screen.delete.running"), this.innerWidth - 16) + 12);
			UiDraw.notice(graphics, this.innerX, y, this.innerWidth, height, UiColors.WARN_BG, UiColors.WARN_BORDER);
			UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.delete.running"),
					this.innerX + 8, y + 7, this.innerWidth - 16, UiColors.WARN_TEXT, 3);
			y += height + 4;
		}
		if (this.summary.occupiedSlots() > 0) {
			Component inventory = Component.translatable("npcplayers.screen.delete.inventory."
					+ (this.summary.occupiedSlots() == 1 ? "one" : "many"), this.summary.occupiedSlots());
			int height = Math.max(30, UiDraw.wrappedHeight(this.font, inventory, this.innerWidth - 16) + 12);
			UiDraw.notice(graphics, this.innerX, y, this.innerWidth, height, UiColors.WARN_BG, UiColors.WARN_BORDER);
			UiDraw.wrapped(graphics, this.font, inventory, this.innerX + 8, y + 7, this.innerWidth - 16,
					UiColors.WARN_TEXT, 3);
		}
		this.drawGeneralError(graphics, this.innerX, panel.y() + panel.height() - 48, this.innerWidth);
	}
}
