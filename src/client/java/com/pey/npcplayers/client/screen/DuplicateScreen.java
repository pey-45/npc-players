package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.model.NpcNames;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Diálogo para duplicar un NPC con otro nombre. */
public final class DuplicateScreen extends NpcScreen {
	private final String sourceName;
	private @Nullable EditBox nameBox;
	private @Nullable Button confirmButton;

	public DuplicateScreen(Screen parent, String sourceName) {
		super(Component.translatable("npcplayers.screen.duplicate.title", sourceName), parent);
		this.sourceName = sourceName;
	}

	@Override
	protected void build() {
		int center = this.width / 2;
		this.nameBox = new EditBox(this.font, center - 100, this.height / 2 - 10, 200, 20,
				Component.translatable("npcplayers.screen.duplicate.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setResponder(value -> this.updateConfirm());
		this.addRenderableWidget(this.nameBox);
		this.confirmButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.duplicate.confirm"), button -> this.duplicate())
				.bounds(center - 100, this.height / 2 + 20, 95, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(center + 5, this.height / 2 + 20, 95, 20)
				.build());
		this.updateConfirm();
	}

	private void updateConfirm() {
		if (this.confirmButton != null) {
			this.confirmButton.active = this.nameBox != null && NpcNames.isValidFormat(this.nameBox.getValue().trim());
		}
	}

	private void duplicate() {
		if (this.nameBox == null) {
			return;
		}
		this.clearErrors();
		this.trackRequest(ClientNet.duplicate(this.sourceName, this.nameBox.getValue().trim()));
	}

	@Override
	protected void refresh() {
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, this::goBack);
		}
	}

	@Override
	protected boolean acceptsField(String field) {
		return "name".equals(field);
	}

	@Override
	protected void afterBuild() {
		if (this.nameBox != null) {
			this.setInitialFocus(this.nameBox);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int center = this.width / 2;
		graphics.centeredText(this.font, this.title, center, this.height / 2 - 42, 0xFFFFFF);
		graphics.text(this.font, Component.translatable("npcplayers.screen.duplicate.name"), center - 100,
				this.height / 2 - 22, 0xDDDDDD);
		this.drawError(graphics, "name", center - 100, this.height / 2 + 44);
		this.drawGeneralError(graphics, center - 200, this.height / 2 + 62, 400);
	}
}
