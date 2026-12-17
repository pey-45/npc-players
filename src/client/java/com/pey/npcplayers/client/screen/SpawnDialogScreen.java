package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.model.SavedPosition;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Elegir dónde aparece un NPC desconectado. */
public final class SpawnDialogScreen extends NpcScreen {
	private static final int COLUMN_WIDTH = 250;

	private final NpcSummary summary;
	private final int maxPlayers;
	private final int players;
	private final boolean full;
	private int colX;
	private int colWidth;
	private int titleY;
	private int questionY;
	private int noticeY;
	private int noticeHeight;
	private int savedButtonY;
	private int savedDetailY;
	private int hereButtonY;
	private int hereDetailY;
	private int errorY;
	private int footerY;

	public SpawnDialogScreen(Screen parent, NpcSummary summary) {
		super(Component.translatable("npcplayers.screen.spawn.title", summary.name()), parent);
		this.summary = summary;
		NpcListData data = ClientNpcState.list();
		this.maxPlayers = data == null ? 0 : data.maxPlayers();
		this.players = data == null ? 0 : data.players();
		this.full = this.maxPlayers > 0 && this.players >= this.maxPlayers;
	}

	@Override
	protected void build() {
		this.colWidth = Math.min(COLUMN_WIDTH, Math.max(0, this.width - 16));
		this.colX = (this.width - this.colWidth) / 2;
		int noticeHeight = this.full
				? Math.max(24, this.linesHeight(this.fullText(), this.colWidth - 12, 5) + 8)
				: 0;

		int contentHeight = 9 + 3 + 9
				+ (this.full ? 8 + noticeHeight : 0)
				+ 12 + 20 + 2 + 9
				+ 8 + 20 + 2 + 9
				+ 4 + 18
				+ 8 + 20;
		int y = Math.max(4, (this.height - contentHeight) / 2);
		this.titleY = y;
		y += 9 + 3;
		this.questionY = y;
		y += 9;
		if (this.full) {
			y += 8;
			this.noticeY = y;
			this.noticeHeight = noticeHeight;
			y += noticeHeight;
		}
		y += 12;
		this.savedButtonY = y;
		this.savedDetailY = y + 20 + 2;
		y += 20 + 2 + 9;
		y += 8;
		this.hereButtonY = y;
		this.hereDetailY = y + 20 + 2;
		y += 20 + 2 + 9;
		this.errorY = y + 4;
		y = this.errorY + 18;
		this.footerY = y + 8;

		Button saved = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.spawn.saved.action"), button -> this.spawn(false))
				.bounds(this.colX, this.savedButtonY, this.colWidth, 20)
				.build());
		saved.active = !this.full && this.summary.position() != null;
		Button here = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.spawn.here.action"), button -> this.spawn(true))
				.bounds(this.colX, this.hereButtonY, this.colWidth, 20)
				.build());
		here.active = !this.full;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(this.colX, this.footerY, this.colWidth, 20)
				.build());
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
		if (this.full) {
			UiDraw.notice(graphics, this.colX, this.noticeY, this.colWidth, this.noticeHeight,
					UiColors.WARN_GLASS, UiColors.WARN_BORDER);
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.title, this.colWidth), this.width / 2,
				this.titleY, UiColors.TEXT);
		Component question = UiDraw.ellipsize(this.font,
				Component.translatable("npcplayers.screen.spawn.question"), this.colWidth);
		graphics.centeredText(this.font, question, this.width / 2, this.questionY, UiColors.TEXT_SECONDARY);
		if (this.full) {
			UiDraw.wrapped(graphics, this.font, this.fullText(), this.colX + 6, this.noticeY + 4,
					Math.max(1, this.colWidth - 12), UiColors.WARN_TEXT, 5);
		}
		graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.savedDetail(), this.colWidth),
				this.width / 2, this.savedDetailY, UiColors.TEXT_SECONDARY);
		graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.hereDetail(), this.colWidth),
				this.width / 2, this.hereDetailY, UiColors.TEXT_SECONDARY);
		if (this.generalError != null) {
			this.drawCenteredWrapped(graphics, this.generalError, this.errorY, 2);
		}
	}

	private Component fullText() {
		return Component.translatable("npcplayers.screen.spawn.full." + (this.players == 1 ? "one" : "many"),
				this.players, this.maxPlayers);
	}

	private Component savedDetail() {
		if (this.summary.position() == null) {
			return Component.translatable("npcplayers.screen.manager.detail.no_position");
		}
		return Component.translatable("npcplayers.screen.spawn.saved.detail",
				NpcScreenText.positionShort(this.summary.position()));
	}

	private Component hereDetail() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return Component.translatable("npcplayers.screen.spawn.here.detail.none");
		}
		// Igual que la que usará el servidor: truncada a bloque entero
		SavedPosition position = SavedPosition.normalized(player.getX(), player.getY(), player.getZ(), 0.0F, 0.0F,
				player.level().dimension().identifier().toString());
		return Component.translatable("npcplayers.screen.spawn.saved.detail",
				NpcScreenText.positionShort(position));
	}

	private int linesHeight(Component text, int width, int maxLines) {
		return Math.min(maxLines, this.font.split(text, Math.max(1, width)).size()) * 9;
	}

	private void drawCenteredWrapped(GuiGraphicsExtractor graphics, Component text, int y, int maxLines) {
		int drawn = 0;
		for (FormattedCharSequence line : this.font.split(text, Math.max(1, this.colWidth))) {
			if (drawn >= maxLines) {
				break;
			}
			graphics.centeredText(this.font, line, this.width / 2, y, NpcScreenText.COLOR_ERROR);
			y += 9;
			drawn++;
		}
	}
}
