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
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Rejilla para elegir la acción de un paso nuevo. */
public final class AddStepScreen extends NpcScreen {
	private static final int ACTION_HEIGHT = 20;
	private static final int ACTION_GAP = 4;
	private static final int INFO_HEIGHT = 47;

	private final int addAfterIndex;
	private final Consumer<Step> onChosen;
	private final List<ActionButton> actionButtons = new ArrayList<>();
	private @Nullable ActionList actionList;
	private int infoY;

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
		UiLayout.Area area = this.content(UiLayout.FORM_WIDTH);
		int footerY = UiLayout.footerY(this.height);
		int anchorY = footerY - 6 - INFO_HEIGHT;
		int listTop = area.y();
		int rowHeight = ACTION_HEIGHT + ACTION_GAP;
		int maxListHeight = Math.max(ACTION_HEIGHT, anchorY - 2 - listTop);
		int columns = 2;
		int buttonWidth = (area.width() - ACTION_GAP * (columns - 1)) / columns;
		int rows = Math.max(1, (actions.size() + columns - 1) / columns);
		int contentHeight = rows * rowHeight + 4;
		int listHeight = Math.min(maxListHeight, contentHeight);
		this.infoY = Math.min(anchorY, listTop + listHeight + 4);

		this.actionButtons.clear();
		ActionList list = new ActionList(this.minecraft, area.width(), listHeight, listTop, rowHeight);
		list.updateSizeAndPosition(area.width(), listHeight, area.x(), listTop);
		for (int row = 0; row < rows; row++) {
			List<ActionButton> buttons = new ArrayList<>();
			for (int column = 0; column < columns; column++) {
				int index = row * columns + column;
				if (index >= actions.size()) {
					break;
				}
				ActionButton button = new ActionButton(actions.get(index), buttonWidth);
				buttons.add(button);
				this.actionButtons.add(button);
			}
			list.addRow(new ActionRow(buttons));
		}
		this.actionList = list;
		this.addRenderableWidget(list);

		int cancelWidth = 150;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(area.x() + (area.width() - cancelWidth) / 2, footerY, cancelWidth, 20)
				.build());
	}

	private void choose(NpcAction action) {
		this.minecraft.gui.setScreen(new StepParamsScreen(this, action, action.defaultParams(), params -> {
			this.onChosen.accept(new Step(action.id(), params));
		}, this.parent, null));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		UiLayout.Area area = this.content(UiLayout.FORM_WIDTH);
		int infoY = this.infoY;
		this.drawHeader(graphics, this.title, null);
		Component subtitle = this.addAfterIndex < 0
				? Component.translatable("npcplayers.screen.addstep.first")
				: Component.translatable("npcplayers.screen.addstep.after", this.addAfterIndex + 1);
		Component shown = UiDraw.ellipsize(this.font, subtitle, area.width());
		graphics.centeredText(this.font, shown, this.width / 2, UiLayout.TITLE_Y + 12, UiColors.TEXT_SECONDARY);

		UiDraw.panel(graphics, area.x(), infoY, area.width(), INFO_HEIGHT);
		ActionButton info = this.infoButton(mouseX, mouseY);
		if (info != null) {
			int textX = area.x() + 7;
			int textWidth = area.width() - 14;
			graphics.text(this.font, UiDraw.ellipsize(this.font, info.name, textWidth), textX, infoY + 6,
					UiColors.TEXT);
			UiDraw.wrappedEllipsized(graphics, this.font, info.description, textX, infoY + 19, textWidth,
					UiColors.TEXT_SECONDARY, 3);
		}
	}

	/** Acción con el foco o bajo el cursor; si no hay ninguna, la primera. */
	private @Nullable ActionButton infoButton(int mouseX, int mouseY) {
		for (ActionButton button : this.actionButtons) {
			if (button.isFocused()) {
				return button;
			}
		}
		if (this.actionList != null && this.actionList.getRectangle().containsPoint(mouseX, mouseY)) {
			for (ActionButton button : this.actionButtons) {
				if (button.isMouseOver(mouseX, mouseY)) {
					return button;
				}
			}
		}
		return this.actionButtons.isEmpty() ? null : this.actionButtons.getFirst();
	}

	private final class ActionList extends ContainerObjectSelectionList<ActionRow> {
		private ActionList(Minecraft minecraft, int width, int height, int y, int itemHeight) {
			super(minecraft, width, height, y, itemHeight);
		}

		private void addRow(ActionRow row) {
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
			return this.getWidth();
		}
	}

	private final class ActionRow extends ContainerObjectSelectionList.Entry<ActionRow> {
		private final List<ActionButton> buttons;

		private ActionRow(List<ActionButton> buttons) {
			this.buttons = buttons;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
			int x = this.getX();
			int y = this.getContentY();
			for (ActionButton button : this.buttons) {
				button.setX(x);
				button.setY(y);
				button.extractRenderState(graphics, mouseX, mouseY, a);
				x += button.getWidth() + ACTION_GAP;
			}
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return this.buttons;
		}

		@Override
		public List<? extends net.minecraft.client.gui.narration.NarratableEntry> narratables() {
			return this.buttons;
		}

		@Override
		public boolean isMouseOver(double mx, double my) {
			for (ActionButton button : this.buttons) {
				if (button.isMouseOver(mx, my)) {
					return true;
				}
			}
			return super.isMouseOver(mx, my);
		}
	}

	private final class ActionButton extends Button.Plain {
		private final Component name;
		private final Component description;

		private ActionButton(NpcAction action, int width) {
			super(0, 0, width, ACTION_HEIGHT,
					Component.translatable("npcplayers.action." + action.id().getPath()),
					button -> AddStepScreen.this.choose(action), DEFAULT_NARRATION);
			this.name = Component.translatable("npcplayers.action." + action.id().getPath());
			this.description = Component.translatable("npcplayers.action." + action.id().getPath() + ".desc");
		}

		@Override
		public void updateWidgetNarration(NarrationElementOutput output) {
			output.add(NarratedElementType.TITLE, this.name);
			output.add(NarratedElementType.HINT, this.description);
		}
	}
}
