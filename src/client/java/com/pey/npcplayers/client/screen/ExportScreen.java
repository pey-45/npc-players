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
	private int innerX;
	private int innerWidth;
	private int explainY;
	private int textY;
	private int textHeight;
	private int statusY;

	public ExportScreen(Screen parent, String name) {
		super(Component.translatable("npcplayers.screen.export.title", name), parent);
		this.name = name;
	}

	@Override
	protected void build() {
		UiLayout.Area area = this.content(UiLayout.WIDE_WIDTH);
		this.innerX = area.x();
		this.innerWidth = area.width();
		this.explainY = area.y();
		this.textY = this.explainY + UiDraw.wrappedHeight(this.font,
				Component.translatable("npcplayers.screen.export.explain"), this.innerWidth) + 6;
		int footerY = UiLayout.footerY(this.height);
		this.statusY = footerY - 12;
		this.textHeight = Math.max(40, this.statusY - 4 - this.textY);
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
		int gap = 10;
		int buttonWidth = UiLayout.buttonWidth(this.innerWidth, 2, gap);
		Button copy = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.export.copy"), button -> this.copy())
				.bounds(UiLayout.buttonX(this.innerX, this.innerWidth, 2, gap, 0), footerY, buttonWidth, 20)
				.build());
		this.copyButton = copy;
		copy.active = !this.text.isEmpty();
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.goBack())
				.bounds(UiLayout.buttonX(this.innerX, this.innerWidth, 2, gap, 1), footerY, buttonWidth, 20)
				.build());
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
		UiDraw.panel(graphics, this.innerX, this.textY, this.innerWidth, this.textHeight);
		graphics.outline(this.innerX, this.textY, this.innerWidth, this.textHeight, UiColors.INPUT_BORDER);
		super.extractRenderState(graphics, mouseX, mouseY, a);
		this.drawHeader(graphics, this.title, null);
		UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.export.explain"),
				this.innerX, this.explainY, this.innerWidth, UiColors.TEXT_SUBTITLE, 3);
		if (this.text.isEmpty()) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.export.loading"), this.innerX + 8,
					this.textY + 8, UiColors.TEXT_SECONDARY);
		} else {
			int lines = Math.max(1, (this.textHeight - 16) / 9);
			UiDraw.wrapped(graphics, this.font, Component.literal(this.text), this.innerX + 8, this.textY + 8,
					this.innerWidth - 16, UiColors.TEXT_SUBTITLE, lines);
		}
		if (this.generalError != null) {
			graphics.text(this.font, UiDraw.ellipsize(this.font, this.generalError, this.innerWidth),
					this.innerX, this.statusY, NpcScreenText.COLOR_ERROR);
		} else if (this.copied) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.export.copied"), this.innerX,
					this.statusY, UiColors.RUNNING);
		}
	}
}
