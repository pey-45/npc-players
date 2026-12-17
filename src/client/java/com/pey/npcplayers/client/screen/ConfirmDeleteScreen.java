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
import net.minecraft.util.FormattedCharSequence;

/** Confirmación de borrado de un NPC. */
public final class ConfirmDeleteScreen extends NpcScreen {
	private static final int INVENTORY_BUTTON_WIDTH = 96;

	private final NpcSummary summary;
	private boolean openingInventory;
	private int colX;
	private int colWidth;
	private int titleY;
	private int messageY;
	private int runningY;
	private int runningHeight;
	private int inventoryY;
	private int inventoryHeight;
	private int inventoryButtonX;
	private int inventoryButtonY;
	private int errorY;
	private int footerY;
	private Component messageFirst = Component.empty();
	private Component messageSecond = Component.empty();

	public ConfirmDeleteScreen(Screen parent, NpcSummary summary) {
		super(Component.translatable("npcplayers.screen.delete.title", summary.name()), parent);
		this.summary = summary;
	}

	@Override
	protected void build() {
		this.colWidth = Math.min(UiLayout.FORM_WIDTH, Math.max(0, this.width - 16));
		this.colX = (this.width - this.colWidth) / 2;
		this.prepareMessage();
		int messageHeight = this.linesHeight(this.messageFirst, this.colWidth, Integer.MAX_VALUE)
				+ this.linesHeight(this.messageSecond, this.colWidth, Integer.MAX_VALUE);
		this.runningHeight = this.running() ? Math.max(20,
				this.linesHeight(this.runningWarning(), this.colWidth - 12, 4) + 8) : 0;
		this.inventoryHeight = 0;
		if (this.summary.occupiedSlots() > 0) {
			int textWidth = Math.max(1, this.colWidth - 100);
			this.inventoryHeight = Math.max(26, this.linesHeight(this.inventoryWarning(), textWidth, 4) + 6);
		}

		int contentHeight = 9 + 3 + messageHeight
				+ (this.runningHeight > 0 ? 8 + this.runningHeight : 0)
				+ (this.inventoryHeight > 0 ? (this.runningHeight > 0 ? 4 : 8) + this.inventoryHeight : 0)
				+ 4 + 18 + 10 + 20;
		int y = Math.max(4, (this.height - contentHeight) / 2);
		this.titleY = y;
		y += 9 + 3;
		this.messageY = y;
		y += messageHeight;
		if (this.runningHeight > 0) {
			y += 8;
			this.runningY = y;
			y += this.runningHeight;
		}
		if (this.inventoryHeight > 0) {
			y += this.runningHeight > 0 ? 4 : 8;
			this.inventoryY = y;
			this.inventoryButtonX = this.colX + this.colWidth - 3 - INVENTORY_BUTTON_WIDTH;
			this.inventoryButtonY = this.inventoryY + (this.inventoryHeight - 20) / 2;
			y += this.inventoryHeight;
		}
		this.errorY = y + 4;
		y = this.errorY + 18;
		this.footerY = y + 10;

		if (this.inventoryHeight > 0 && this.summary.online()) {
			this.addRenderableWidget(Button.builder(
					Component.translatable("npcplayers.screen.delete.open_inventory"), button -> this.openInventory())
					.bounds(this.inventoryButtonX, this.inventoryButtonY, INVENTORY_BUTTON_WIDTH, 20)
					.build());
		}
		int buttonWidth = UiLayout.buttonWidth(this.colWidth, 2, 10);
		this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.delete.confirm").withStyle(ChatFormatting.RED),
				button -> this.delete())
				.bounds(this.colX, this.footerY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(this.colX + this.colWidth - buttonWidth, this.footerY, buttonWidth, 20)
				.build());
	}

	private void prepareMessage() {
		Component message = Component.translatable(
				"npcplayers.screen.delete.message." + (this.summary.stepCount() == 1 ? "one" : "many"),
				this.summary.stepCount());
		String raw = message.getString();
		int split = raw.indexOf(". ");
		if (split >= 0) {
			this.messageFirst = Component.literal(raw.substring(0, split + 1));
			this.messageSecond = Component.literal(raw.substring(split + 2));
		} else {
			this.messageFirst = message;
			this.messageSecond = Component.empty();
		}
	}

	private boolean running() {
		return this.summary.online() && "running".equals(this.summary.state());
	}

	private Component runningWarning() {
		return Component.literal("⚠ ").append(Component.translatable("npcplayers.screen.delete.running"));
	}

	private Component inventoryWarning() {
		return Component.literal("⚠ ").append(Component.translatable(
				"npcplayers.screen.delete.inventory." + (this.summary.occupiedSlots() == 1 ? "one" : "many"),
				this.summary.occupiedSlots()));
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
		if (this.runningHeight > 0) {
			UiDraw.notice(graphics, this.colX, this.runningY, this.colWidth, this.runningHeight,
					UiColors.WARN_GLASS, UiColors.WARN_BORDER);
		}
		if (this.inventoryHeight > 0) {
			UiDraw.notice(graphics, this.colX, this.inventoryY, this.colWidth, this.inventoryHeight,
					UiColors.WARN_GLASS, UiColors.WARN_BORDER);
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.title, this.colWidth), this.width / 2,
				this.titleY, UiColors.TEXT);
		int y = this.messageY;
		y = this.drawCentered(graphics, this.messageFirst, y, UiColors.TEXT_SECONDARY, Integer.MAX_VALUE);
		y = this.drawCentered(graphics, this.messageSecond, y, UiColors.TEXT_SECONDARY, Integer.MAX_VALUE);
		if (this.runningHeight > 0) {
			UiDraw.wrapped(graphics, this.font, this.runningWarning(), this.colX + 6, this.runningY + 4,
					Math.max(1, this.colWidth - 12), UiColors.WARN_TEXT, 4);
		}
		if (this.inventoryHeight > 0) {
			UiDraw.wrapped(graphics, this.font, this.inventoryWarning(), this.colX + 6, this.inventoryY + 3,
					Math.max(1, this.colWidth - 100), UiColors.WARN_TEXT, 4);
		}
		if (this.generalError != null) {
			this.drawCentered(graphics, this.generalError, this.errorY, NpcScreenText.COLOR_ERROR, 2);
		}
	}

	private int linesHeight(Component text, int width, int maxLines) {
		if (text.getString().isEmpty()) {
			return 0;
		}
		return Math.min(maxLines, this.font.split(text, Math.max(1, width)).size()) * 9;
	}

	private int drawCentered(GuiGraphicsExtractor graphics, Component text, int y, int color, int maxLines) {
		if (text.getString().isEmpty()) {
			return y;
		}
		int drawn = 0;
		for (FormattedCharSequence line : this.font.split(text, Math.max(1, this.colWidth))) {
			if (drawn >= maxLines) {
				break;
			}
			graphics.centeredText(this.font, line, this.width / 2, y, color);
			y += 9;
			drawn++;
		}
		return y;
	}
}
