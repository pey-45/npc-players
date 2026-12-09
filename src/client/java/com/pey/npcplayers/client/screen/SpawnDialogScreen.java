package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Elegir dónde aparece un NPC desconectado. */
public final class SpawnDialogScreen extends NpcScreen {
	private final NpcSummary summary;
	private final int maxPlayers;
	private final int players;
	private final boolean full;
	private boolean atPlayer;
	private int panelX;
	private int panelY;
	private int innerWidth;

	public SpawnDialogScreen(Screen parent, NpcSummary summary) {
		super(Component.translatable("npcplayers.screen.spawn.title", summary.name()), parent);
		this.summary = summary;
		NpcListData data = ClientNpcState.list();
		this.maxPlayers = data == null ? 0 : data.maxPlayers();
		this.players = data == null ? 0 : data.players();
		this.full = this.maxPlayers > 0 && this.players >= this.maxPlayers;
	}

	@Override
	protected int backgroundColor() {
		return UiColors.DIALOG_BACKGROUND;
	}

	@Override
	protected void build() {
		int height = this.full ? 330 : 270;
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 380, height);
		this.panelX = panel.x();
		this.panelY = panel.y();
		this.innerWidth = panel.width() - 24;
		int x = this.panelX + 12;
		int optionsY = this.panelY + (this.full ? 84 : 48);
		this.addRenderableWidget(new SpawnOption(x, optionsY, this.innerWidth, 42, false));
		this.addRenderableWidget(new SpawnOption(x, optionsY + 50, this.innerWidth, 42, true));

		int footerY = this.panelY + panel.height() - 28;
		int buttonWidth = Math.min(120, UiLayout.buttonWidth(this.innerWidth, 2, 4));
		int rightEdge = x + this.innerWidth;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(rightEdge - buttonWidth * 2 - 4, footerY, buttonWidth, 20)
				.build());
		Button spawn = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.spawn.confirm"), button -> this.spawn(this.atPlayer))
				.bounds(rightEdge - buttonWidth, footerY, buttonWidth, 20)
				.build());
		spawn.active = !this.full;
	}

	private void spawn(boolean atPlayer) {
		this.clearErrors();
		this.trackRequest(ClientNet.spawnNpc(this.summary.name(), atPlayer));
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
		int height = this.full ? 330 : 270;
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 380, height);
		UiDraw.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.panelX + 12, this.panelY + 12, UiColors.TEXT);
		if (this.full) {
			int noticeHeight = Math.max(30, UiDraw.wrappedHeight(this.font,
					Component.translatable("npcplayers.screen.spawn.full", this.players, this.maxPlayers),
					this.innerWidth - 16) + 12);
			UiDraw.notice(graphics, this.panelX + 12, this.panelY + 30, this.innerWidth, noticeHeight,
					UiColors.WARN_BG, UiColors.WARN_BORDER);
			UiDraw.wrapped(graphics, this.font,
					Component.translatable("npcplayers.screen.spawn.full", this.players, this.maxPlayers),
					this.panelX + 20, this.panelY + 37, this.innerWidth - 16, UiColors.WARN_TEXT, 3);
		} else {
			graphics.text(this.font, Component.translatable("npcplayers.screen.spawn.question"),
					this.panelX + 12, this.panelY + 30, UiColors.TEXT_SECONDARY);
		}
		this.drawGeneralError(graphics, this.panelX + 12, this.panelY + panel.height() - 48, this.innerWidth);
	}

	private final class SpawnOption extends AbstractWidget {
		private final boolean here;

		private SpawnOption(int x, int y, int width, int height, boolean here) {
			super(x, y, width, height, Component.translatable(here ? "npcplayers.screen.spawn.here"
					: "npcplayers.screen.spawn.saved"));
			this.here = here;
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
			boolean selected = (here == atPlayer) && (here || summary.position() != null);
			graphics.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(),
					selected ? UiColors.OPTION_ON_BG : UiColors.OPTION_BG);
			graphics.outline(this.getX(), this.getY(), this.getWidth(), this.getHeight(),
					selected ? UiColors.ROW_SELECTED_BORDER : UiColors.INPUT_BORDER);
			int boxX = this.getX() + 10;
			int boxY = this.getY() + 12;
			graphics.outline(boxX, boxY, 10, 10, UiColors.TEXT_SECONDARY);
			if (selected) {
				graphics.fill(boxX + 3, boxY + 3, boxX + 7, boxY + 7, UiColors.ROW_SELECTED_BORDER);
			}
			graphics.text(SpawnDialogScreen.this.font, this.getMessage(), this.getX() + 26, this.getY() + 8,
					UiColors.TEXT);
			Component detail = this.here ? hereDetail() : savedDetail();
			graphics.text(SpawnDialogScreen.this.font,
					UiDraw.ellipsize(SpawnDialogScreen.this.font, detail, this.getWidth() - 34),
					this.getX() + 26, this.getY() + 22, UiColors.TEXT_SUBTITLE);
		}

		private Component savedDetail() {
			if (summary.position() == null) {
				return Component.translatable("npcplayers.screen.manager.detail.no_position");
			}
			return Component.translatable("npcplayers.screen.spawn.saved.detail",
					NpcScreenText.formatPositionShort(summary.position()));
		}

		private Component hereDetail() {
			if (SpawnDialogScreen.this.minecraft.player == null) {
				return Component.translatable("npcplayers.screen.spawn.here.detail.none");
			}
			return Component.translatable("npcplayers.screen.spawn.here.detail",
					NpcScreenText.formatNumber(SpawnDialogScreen.this.minecraft.player.getX()),
					NpcScreenText.formatNumber(SpawnDialogScreen.this.minecraft.player.getY()),
					NpcScreenText.formatNumber(SpawnDialogScreen.this.minecraft.player.getZ()));
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			if (here || summary.position() != null) {
				atPlayer = here;
			}
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			output.add(NarratedElementType.TITLE, this.getMessage());
		}
	}
}
