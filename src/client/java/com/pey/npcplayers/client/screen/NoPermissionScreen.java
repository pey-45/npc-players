package com.pey.npcplayers.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Aviso cuando el jugador no puede gestionar NPCs. */
public final class NoPermissionScreen extends NpcScreen {
	public NoPermissionScreen() {
		super(Component.translatable("npcplayers.screen.no_permission.title"), null);
	}

	@Override
	protected void build() {
		int buttonWidth = 120;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.onClose())
				.bounds((this.width - buttonWidth) / 2, this.height - 42, buttonWidth, 20)
				.build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int margin = Math.max(24, this.width / 6);
		int textWidth = this.width - margin * 2;
		graphics.centeredText(this.font, this.title, this.width / 2, this.height / 3 - 10, 0xFFFFFF);
		graphics.textWithWordWrap(this.font, Component.translatable("npcplayers.screen.no_permission.message"),
				margin, this.height / 3 + 12, textWidth, 0xDDDDDD);
	}
}
