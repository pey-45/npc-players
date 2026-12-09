package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Exportar un NPC como plantilla de texto. */
public final class ExportScreen extends NpcScreen {
	private final String name;
	private boolean requested;
	private boolean copied;
	private @Nullable String requestId;
	private String text = "";
	private @Nullable EditBox textBox;
	private @Nullable Button copyButton;

	public ExportScreen(Screen parent, String name) {
		super(Component.translatable("npcplayers.screen.export.title", name), parent);
		this.name = name;
	}

	@Override
	protected void build() {
		int margin = Math.max(24, this.width / 8);
		int width = this.width - margin * 2;
		if (!this.requested) {
			this.requested = true;
			ClientNpcState.clearTemplate();
			this.requestId = ClientNet.export(this.name);
			this.trackRequest(this.requestId);
		}
		this.textBox = new EditBox(this.font, margin, 96, width, 20,
				Component.translatable("npcplayers.screen.export.title", this.name));
		this.textBox.setMaxLength(32767);
		this.textBox.setEditable(false);
		this.textBox.setValue(this.text);
		this.addRenderableWidget(this.textBox);
		this.copyButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.export.copy"), button -> this.copy())
				.bounds(this.width - margin - 120, this.height - 32, 120, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.goBack())
				.bounds(margin, this.height - 32, 120, 20)
				.build());
		this.updateCopy();
	}

	private void copy() {
		if (this.text.isEmpty()) {
			return;
		}
		this.minecraft.keyboardHandler.setClipboard(this.text);
		this.copied = true;
	}

	private void updateCopy() {
		if (this.copyButton != null) {
			this.copyButton.active = !this.text.isEmpty();
		}
		if (this.textBox != null) {
			this.textBox.setValue(this.text);
		}
	}

	@Override
	protected void refresh() {
		ClientNpcState.TemplateView template = ClientNpcState.template();
		if (template != null && template.name().equals(this.name) && !template.text().equals(this.text)) {
			this.text = template.text();
			this.updateCopy();
		}
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, () -> {
			});
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int margin = Math.max(24, this.width / 8);
		int width = this.width - margin * 2;
		graphics.centeredText(this.font, this.title, this.width / 2, 24, 0xFFFFFF);
		graphics.textWithWordWrap(this.font, Component.translatable("npcplayers.screen.export.explain"),
				margin, 48, width, 0xDDDDDD);
		if (this.text.isEmpty()) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.export.loading"), margin, 100,
					NpcScreenText.COLOR_MUTED);
		}
		if (this.copied) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.export.copied"), margin, this.height - 58,
					NpcScreenText.COLOR_RUNNING);
		}
		this.drawGeneralError(graphics, margin, this.height - 70, width);
	}
}
