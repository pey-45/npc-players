package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Aviso cuando el jugador no puede gestionar NPCs. */
public final class NoPermissionScreen extends NpcScreen {
	private int colX;
	private int colWidth;
	private int titleY;
	private int messageY;
	private int footerY;

	public NoPermissionScreen() {
		super(Component.translatable("npcplayers.screen.no_permission.title"), null);
	}

	@Override
	protected void build() {
		this.colWidth = Math.min(UiLayout.FORM_WIDTH, Math.max(0, this.width - 16));
		this.colX = (this.width - this.colWidth) / 2;
		Component message = Component.translatable("npcplayers.screen.no_permission.message");
		int messageHeight = Math.min(5,
				this.font.split(message, Math.max(1, this.colWidth)).size()) * 9;
		int contentHeight = 9 + 6 + messageHeight + 14 + 20;
		int y = Math.max(4, (this.height - contentHeight) / 2);
		this.titleY = y;
		y += 9 + 6;
		this.messageY = y;
		y += messageHeight;
		this.footerY = y + 14;
		int buttonWidth = Math.min(150, this.colWidth);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.onClose())
				.bounds(this.colX, this.footerY, buttonWidth, 20)
				.build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.title, this.colWidth), this.width / 2,
				this.titleY, UiColors.TEXT);
		Component message = Component.translatable("npcplayers.screen.no_permission.message");
		int y = this.messageY;
		int drawn = 0;
		for (FormattedCharSequence line : this.font.split(message, Math.max(1, this.colWidth))) {
			if (drawn >= 5) {
				break;
			}
			graphics.centeredText(this.font, line, this.width / 2, y, UiColors.TEXT_SECONDARY);
			y += 9;
			drawn++;
		}
	}
}
