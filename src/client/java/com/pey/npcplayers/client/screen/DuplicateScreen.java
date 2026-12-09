package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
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
	private int panelY;
	private int innerX;
	private int innerWidth;

	public DuplicateScreen(Screen parent, String sourceName) {
		super(Component.translatable("npcplayers.screen.duplicate.title", sourceName), parent);
		this.sourceName = sourceName;
	}

	@Override
	protected int backgroundColor() {
		return UiColors.DIALOG_BACKGROUND;
	}

	@Override
	protected void build() {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 380, 210);
		this.panelY = panel.y();
		this.innerX = panel.x() + 14;
		this.innerWidth = panel.width() - 28;
		this.nameBox = new EditBox(this.font, this.innerX, this.panelY + 52, this.innerWidth, 20,
				Component.translatable("npcplayers.screen.duplicate.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setResponder(value -> this.updateConfirm());
		this.addRenderableWidget(this.nameBox);
		int footerY = panel.y() + panel.height() - 28;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(panel.right() - 254, footerY, 120, 20)
				.build());
		this.confirmButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.duplicate.confirm"), button -> this.duplicate())
				.bounds(panel.right() - 128, footerY, 120, 20)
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
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 380, 210);
		UiDraw.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.innerX, this.panelY + 12, UiColors.TEXT);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.duplicate.name"),
				this.innerX, this.panelY + 40);
		this.drawError(graphics, "name", this.innerX, this.panelY + 76);
		this.drawGeneralError(graphics, this.innerX, this.panelY + 92, this.innerWidth);
	}
}
