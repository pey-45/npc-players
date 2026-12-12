package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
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
	private @Nullable Button copyButton;
	private int panelY;
	private int innerX;
	private int innerWidth;
	private int textY;
	private int textHeight;

	public ExportScreen(Screen parent, String name) {
		super(Component.translatable("npcplayers.screen.export.title", name), parent);
		this.name = name;
	}

	@Override
	protected int backgroundColor() {
		return UiColors.DIALOG_BACKGROUND;
	}

	@Override
	protected void build() {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 600, 320);
		this.panelY = panel.y();
		this.innerX = panel.x() + 14;
		this.innerWidth = panel.width() - 28;
		this.textY = this.panelY + 56;
		if (!this.requested) {
			this.requested = true;
			ClientNpcState.TemplateView cached = ClientNpcState.template();
			if (cached != null && cached.name().equals(this.name)) {
				this.text = cached.text();
			} else {
				ClientNpcState.clearTemplate();
				this.requestId = ClientNet.export(this.name);
				this.trackRequest(this.requestId);
			}
		}
		int footerY = this.panelY + panel.height() - 28;
		this.textHeight = Math.max(40, footerY - 22 - this.textY);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.goBack())
				.bounds(panel.right() - 254, footerY, 120, 20)
				.build());
		Button copy = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.export.copy"), button -> this.copy())
				.bounds(panel.right() - 128, footerY, 120, 20)
				.build());
		this.copyButton = copy;
		copy.active = !this.text.isEmpty();
	}

	private void copy() {
		if (this.text.isEmpty()) {
			return;
		}
		this.minecraft.keyboardHandler.setClipboard(this.text);
		this.copied = true;
	}

	@Override
	protected void refresh() {
		ClientNpcState.TemplateView template = ClientNpcState.template();
		if (template != null && template.name().equals(this.name) && !template.text().equals(this.text)) {
			this.text = template.text();
			if (this.copyButton != null) {
				this.copyButton.active = true;
			}
		}
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, () -> {
			});
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 600, 320);
		UiDraw.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.innerX, this.panelY + 12, UiColors.TEXT);
		UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.export.explain"),
				this.innerX, this.panelY + 30, this.innerWidth, UiColors.TEXT_SUBTITLE, 3);
		graphics.fill(this.innerX, this.textY, this.innerX + this.innerWidth, this.textY + this.textHeight,
				UiColors.INPUT_BG);
		graphics.outline(this.innerX, this.textY, this.innerWidth, this.textHeight, UiColors.INPUT_BORDER);
		if (this.text.isEmpty()) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.export.loading"), this.innerX + 8,
					this.textY + 8, UiColors.TEXT_SECONDARY);
		} else {
			int lines = Math.max(1, (this.textHeight - 16) / 9);
			UiDraw.wrapped(graphics, this.font, Component.literal(this.text), this.innerX + 8, this.textY + 8,
					this.innerWidth - 16, UiColors.TEXT_SUBTITLE, lines);
		}
		int footerY = panel.y() + panel.height() - 28;
		if (this.copied) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.export.copied"), this.innerX,
					footerY - 14, UiColors.RUNNING);
		}
		this.drawGeneralError(graphics, this.innerX, footerY - 14, this.innerWidth);
	}
}
