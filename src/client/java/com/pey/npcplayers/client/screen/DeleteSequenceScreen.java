package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.SequenceSummary;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Confirmación de borrado de una secuencia. */
public final class DeleteSequenceScreen extends NpcScreen {
	private final String npcName;
	private final SequenceSummary sequence;
	private int colX;
	private int colWidth;
	private int titleY;

	DeleteSequenceScreen(SequencesScreen parent, String npcName, SequenceSummary sequence) {
		super(Component.translatable("npcplayers.screen.sequence_delete.title"), parent);
		this.npcName = npcName;
		this.sequence = sequence;
	}

	@Override
	protected void build() {
		this.colWidth = Math.min(UiLayout.FORM_WIDTH, Math.max(0, this.width - 16));
		this.colX = (this.width - this.colWidth) / 2;
		this.titleY = Math.max(4, (this.height - 100) / 2);
		int buttonWidth = UiLayout.buttonWidth(this.colWidth, 2, 10);
		int footerY = this.titleY + 80;
		this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.delete.confirm").withStyle(ChatFormatting.RED),
				button -> {
					this.clearErrors();
					this.trackRequest(ClientNet.sequenceOp(this.npcName, "delete", this.sequence.name(), ""));
				})
				.bounds(this.colX, footerY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(this.colX + this.colWidth - buttonWidth, footerY, buttonWidth, 20)
				.build());
	}

	@Override
	protected void refresh() {
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, this::goBack);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.title, this.colWidth), this.width / 2,
				this.titleY, UiColors.TEXT);
		int steps = this.sequence.stepCount();
		Component message = Component.translatable(
				"npcplayers.screen.sequence_delete.message." + (steps == 0 ? "zero" : steps == 1 ? "one" : "many"),
				this.sequence.name(), steps);
		int y = this.titleY + 18;
		for (FormattedCharSequence line : this.font.split(message, this.colWidth)) {
			graphics.centeredText(this.font, line, this.width / 2, y, UiColors.TEXT_SECONDARY);
			y += 9;
		}
		if (this.generalError != null) {
			graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.generalError, this.colWidth),
					this.width / 2, this.titleY + 66, NpcScreenText.COLOR_ERROR);
		}
	}
}
