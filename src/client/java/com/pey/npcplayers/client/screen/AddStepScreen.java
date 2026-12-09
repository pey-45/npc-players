package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.model.Step;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Rejilla para elegir la acción de un paso nuevo. */
public final class AddStepScreen extends NpcScreen {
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
		int margin = Math.max(20, this.width / 12);
		int columns = this.width >= 560 ? 3 : 2;
		int gap = 8;
		int cardWidth = Math.max(120, (this.width - margin * 2 - gap * (columns - 1)) / columns);
		int cardHeight = 46;
		int startY = 62;
		for (int i = 0; i < actions.size(); i++) {
			NpcAction action = actions.get(i);
			int column = i % columns;
			int row = i / columns;
			int x = margin + column * (cardWidth + gap);
			int y = startY + row * (cardHeight + gap);
			if (y + cardHeight > this.height - 40) {
				break;
			}
			Component name = Component.translatable("npcplayers.action." + action.id().getPath());
			this.addRenderableWidget(Button.builder(name, button -> this.choose(action))
					.bounds(x, y, cardWidth, 20)
					.build());
			MultiLineTextWidget description = new MultiLineTextWidget(x + 2, y + 22,
					Component.translatable("npcplayers.action." + action.id().getPath() + ".desc"), this.font)
					.setMaxWidth(cardWidth - 4)
					.setMaxRows(2);
			this.addRenderableOnly(description);
		}
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds((this.width - 120) / 2, this.height - 32, 120, 20)
				.build());
	}

	private void choose(NpcAction action) {
		this.minecraft.gui.setScreen(new StepParamsScreen(this.parent, action, action.defaultParams(), params -> {
			this.onChosen.accept(new Step(action.id(), params));
		}));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(this.font, this.title, this.width / 2, 18, 0xFFFFFF);
		graphics.centeredText(this.font, Component.translatable("npcplayers.screen.addstep.after",
				this.addAfterIndex + 1), this.width / 2, 38, NpcScreenText.COLOR_MUTED);
	}
}
