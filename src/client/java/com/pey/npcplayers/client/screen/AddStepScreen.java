package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Rejilla para elegir la acción de un paso nuevo. */
public final class AddStepScreen extends NpcScreen {
	private static final int GAP = 8;

	private final int addAfterIndex;
	private final Consumer<Step> onChosen;

	public AddStepScreen(Screen parent, int addAfterIndex, Consumer<Step> onChosen) {
		super(Component.translatable("npcplayers.screen.addstep.title"), parent);
		this.addAfterIndex = addAfterIndex;
		this.onChosen = onChosen;
	}

	@Override
	protected void build() {
		List<NpcAction> actions = ActionRegistry.all().stream()
				.filter(action -> !"unrecorded".equals(action.id().getPath()))
				.toList();
		UiLayout.Area area = this.content(760);
		int footerY = UiLayout.footerY(this.height);
		int panelBottom = footerY - 6;
		int listTop = area.y() + 4;
		int listHeight = Math.max(60, panelBottom - listTop - 4);
		int columns = UiLayout.columns(area.width() - 8, 150, 3);
		int rows = Math.max(1, (actions.size() + columns - 1) / columns);
		int cardGap = GAP;
		int cardWidth = (area.width() - 16 - cardGap * (columns - 1)) / columns;
		int cardHeight = Math.max(48, Math.min(72, (listHeight - 4 - cardGap * rows) / rows));
		int rowHeight = cardHeight + cardGap;

		CardList list = new CardList(this.minecraft, area.width() - 4, listHeight, listTop, rowHeight);
		list.updateSizeAndPosition(area.width() - 4, listHeight, area.x() + 2, listTop);
		for (int row = 0; row < rows; row++) {
			List<Card> cards = new ArrayList<>();
			for (int column = 0; column < columns; column++) {
				int index = row * columns + column;
				if (index >= actions.size()) {
					break;
				}
				cards.add(new Card(actions.get(index), cardWidth, cardHeight));
			}
			list.addRow(new CardRow(cards));
		}
		this.addRenderableWidget(list);

		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(area.right() - 120, footerY, 120, 20)
				.build());
	}

	private void choose(NpcAction action) {
		this.minecraft.gui.setScreen(new StepParamsScreen(this, action, action.defaultParams(), params -> {
			this.onChosen.accept(new Step(action.id(), params));
		}, this.parent, null));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area area = this.content(760);
		int footerY = UiLayout.footerY(this.height);
		UiDraw.panel(graphics, area.x(), area.y(), area.width(), footerY - 6 - area.y());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		UiDraw.bigTitle(graphics, this.font, this.title, area.x(), 5, UiColors.TEXT);
		Component subtitle = this.addAfterIndex < 0
				? Component.translatable("npcplayers.screen.addstep.first")
				: Component.translatable("npcplayers.screen.addstep.after", this.addAfterIndex + 1);
		Component shown = UiDraw.ellipsize(this.font, subtitle, area.width() / 2);
		graphics.text(this.font, shown, area.right() - this.font.width(shown), 10, UiColors.TEXT_SECONDARY);
	}

	private final class CardList extends ContainerObjectSelectionList<CardRow> {
		private CardList(Minecraft minecraft, int width, int height, int y, int itemHeight) {
			super(minecraft, width, height, y, itemHeight);
		}

		private void addRow(CardRow row) {
			this.addEntry(row);
		}

		@Override
		protected void extractListBackground(GuiGraphicsExtractor graphics) {
		}

		@Override
		protected void extractListSeparators(GuiGraphicsExtractor graphics) {
		}

		@Override
		public int getRowWidth() {
			return Math.max(120, this.getWidth() - 8);
		}
	}

	private final class CardRow extends ContainerObjectSelectionList.Entry<CardRow> {
		private final List<Card> cards;

		private CardRow(List<Card> cards) {
			this.cards = cards;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
			int x = this.getContentX();
			int y = this.getContentY() + 2;
			for (Card card : this.cards) {
				card.setX(x);
				card.setY(y);
				card.extractRenderState(graphics, mouseX, mouseY, a);
				x += card.getWidth() + GAP;
			}
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return this.cards;
		}

		@Override
		public List<? extends net.minecraft.client.gui.narration.NarratableEntry> narratables() {
			return this.cards;
		}

		/** La fila puede ser más estrecha que la suma de tarjetas: se comprueba cada una. */
		@Override
		public boolean isMouseOver(double mx, double my) {
			for (Card card : this.cards) {
				if (card.isMouseOver(mx, my)) {
					return true;
				}
			}
			return super.isMouseOver(mx, my);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			for (Card card : this.cards) {
				if (card.mouseClicked(event, doubleClick)) {
					return true;
				}
			}
			return super.mouseClicked(event, doubleClick);
		}
	}

	private final class Card extends AbstractWidget {
		private final NpcAction action;
		private final Component name;
		private final Component description;

		private Card(NpcAction action, int width, int height) {
			super(0, 0, width, height, Component.translatable("npcplayers.action." + action.id().getPath()));
			this.action = action;
			this.name = Component.translatable("npcplayers.action." + action.id().getPath());
			this.description = Component.translatable("npcplayers.action." + action.id().getPath() + ".desc");
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
			boolean hovered = this.isHovered();
			graphics.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(),
					hovered ? UiColors.OPTION_ON_BG : UiColors.ROW);
			graphics.outline(this.getX(), this.getY(), this.getWidth(), this.getHeight(),
					hovered ? UiColors.ROW_SELECTED_BORDER : UiColors.INPUT_BORDER);
			graphics.text(AddStepScreen.this.font, this.name, this.getX() + 8, this.getY() + 8, UiColors.TEXT);
			int lines = Math.max(1, (this.getHeight() - 28) / 9);
			UiDraw.wrappedEllipsized(graphics, AddStepScreen.this.font, this.description, this.getX() + 8,
					this.getY() + 24, this.getWidth() - 16, UiColors.TEXT_SUBTITLE, lines);
			if (hovered) {
				graphics.requestCursor(com.mojang.blaze3d.platform.cursor.CursorTypes.POINTING_HAND);
			}
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			AddStepScreen.this.choose(this.action);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			output.add(NarratedElementType.TITLE, this.name);
			output.add(NarratedElementType.HINT, this.description);
		}
	}
}
