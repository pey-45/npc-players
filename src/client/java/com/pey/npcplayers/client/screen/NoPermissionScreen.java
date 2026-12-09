package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Aviso cuando el jugador no puede gestionar NPCs. */
public final class NoPermissionScreen extends NpcScreen {
	public NoPermissionScreen() {
		super(Component.translatable("npcplayers.screen.no_permission.title"), null);
	}

	@Override
	protected int backgroundColor() {
		return UiColors.DIALOG_BACKGROUND;
	}

	@Override
	protected void build() {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 460, 190);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.onClose())
				.bounds(panel.right() - 128, panel.y() + panel.height() - 28, 120, 20)
				.build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 460, 190);
		UiDraw.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int x = panel.x() + 16;
		int y = panel.y() + 16;
		// Icono de aviso del diseño.
		graphics.fill(x + 8, y, x + 16, y + 2, UiColors.PAUSED);
		graphics.fill(x + 6, y + 4, x + 8, y + 12, UiColors.PAUSED);
		graphics.fill(x + 16, y + 4, x + 18, y + 12, UiColors.PAUSED);
		graphics.fill(x + 4, y + 14, x + 20, y + 26, UiColors.PAUSED);
		graphics.fill(x + 11, y + 17, x + 13, y + 23, UiColors.PANEL);
		graphics.text(this.font, this.title, x + 28, y + 6, UiColors.TEXT);
		UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.no_permission.message"), x,
				y + 38, panel.width() - 32, UiColors.TEXT_SUBTITLE, 4);
	}
}
