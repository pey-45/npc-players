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
	private int colX;
	private int colWidth;
	private int titleY;
	private int labelY;
	private int boxY;
	private int fieldErrorY;
	private int generalErrorY;
	private int footerY;

	public DuplicateScreen(Screen parent, String sourceName) {
		super(Component.translatable("npcplayers.screen.duplicate.title", sourceName), parent);
		this.sourceName = sourceName;
	}

	@Override
	protected void build() {
		this.colWidth = Math.min(UiLayout.FORM_WIDTH, Math.max(0, this.width - 16));
		this.colX = (this.width - this.colWidth) / 2;
		int contentHeight = 9 + 10 + 9 + 4 + 20 + 2 + 9 + 1 + 9 + 12 + 20;
		int y = Math.max(4, (this.height - contentHeight) / 2);
		this.titleY = y;
		y += 9 + 10;
		this.labelY = y;
		y += 9 + 4;
		this.boxY = y;
		y += 20 + 2;
		this.fieldErrorY = y;
		y += 9 + 1;
		this.generalErrorY = y;
		y += 9 + 12;
		this.footerY = y;

		this.nameBox = new EditBox(this.font, this.colX, this.boxY, this.colWidth, 20,
				Component.translatable("npcplayers.screen.duplicate.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setResponder(value -> this.updateConfirm());
		this.addRenderableWidget(this.nameBox);

		int buttonWidth = UiLayout.buttonWidth(this.colWidth, 2, 10);
		this.confirmButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.duplicate.confirm"), button -> this.duplicate())
				.bounds(this.colX, this.footerY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(this.colX + this.colWidth - buttonWidth, this.footerY, buttonWidth, 20)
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
		graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.title, this.colWidth), this.width / 2,
				this.titleY, UiColors.TEXT);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.duplicate.name"),
				this.colX, this.labelY);
		Component fieldError = this.fieldErrors.get("name");
		if (fieldError != null) {
			if (this.nameBox != null) {
				graphics.outline(this.nameBox.getX() - 1, this.nameBox.getY() - 1, this.nameBox.getWidth() + 2,
						this.nameBox.getHeight() + 2, UiColors.ERROR_BORDER);
			}
			graphics.text(this.font, UiDraw.ellipsize(this.font, fieldError, this.colWidth), this.colX,
					this.fieldErrorY, NpcScreenText.COLOR_ERROR);
		}
		if (this.generalError != null) {
			graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.generalError, this.colWidth),
					this.width / 2, this.generalErrorY, NpcScreenText.COLOR_ERROR);
		}
	}
}
