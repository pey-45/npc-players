package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.store.NpcJson;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Editor de pasos y repetición de un NPC. */
public final class SequenceEditorScreen extends NpcScreen {
	private static final int ROW_HEIGHT = 42;

	private final NpcDefinition definition;
	private final @Nullable Consumer<Sequence> onApply;
	private Sequence sequence;
	private @Nullable NpcSummary summary;
	private boolean readOnly;
	private int currentIndex;

	private @Nullable StepListWidget listWidget;
	private @Nullable CycleButton<RepeatMode> repeatButton;
	private @Nullable EditBox timesBox;
	private @Nullable Button addButton;
	private @Nullable Button saveButton;

	public SequenceEditorScreen(Screen parent, NpcDefinition definition, @Nullable NpcSummary summary,
			@Nullable Consumer<Sequence> onApply) {
		super(Component.translatable("npcplayers.screen.sequence.title", definition.name()), parent);
		this.definition = definition;
		this.sequence = definition.sequence() == null ? Sequence.empty() : definition.sequence().copy();
		this.summary = summary;
		this.onApply = onApply;
		this.readOnly = summary != null && "running".equals(summary.state());
		this.currentIndex = summary == null ? -1 : summary.stepIndex();
	}

	@Override
	protected void build() {
		int margin = Math.max(20, this.width / 10);
		int contentWidth = this.width - margin * 2;
		this.repeatButton = CycleButton.builder(
				repeat -> Component.translatable(NpcScreenText.repeatOptionKey(repeat)), this.sequence.repeat())
				.withValues(RepeatMode.values())
				.displayOnlyValue()
				.create(margin + 70, 44, 150, 20, Component.translatable("npcplayers.screen.sequence.repeat"),
						(button, repeat) -> this.changeRepeat(repeat));
		this.addRenderableWidget(this.repeatButton);

		this.timesBox = new EditBox(this.font, margin + 270, 44, 60, 20,
				Component.translatable("npcplayers.screen.sequence.times"));
		this.timesBox.setMaxLength(9);
		this.timesBox.setValue(Integer.toString(this.sequence.times()));
		this.addRenderableWidget(this.timesBox);
		this.timesBox.visible = this.sequence.repeat() == RepeatMode.TIMES;

		this.addButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.sequence.add"), button -> this.addStep())
				.bounds(this.width - margin - 140, 44, 140, 20)
				.build());

		int listY = 84;
		int listHeight = this.height - listY - 40;
		this.listWidget = new StepListWidget(this.minecraft, contentWidth, listHeight, listY, ROW_HEIGHT);
		this.listWidget.updateSizeAndPosition(contentWidth, listHeight, margin, listY);
		this.addRenderableWidget(this.listWidget);
		this.reloadSteps();

		int footerY = this.height - 32;
		if (this.readOnly) {
			this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.pause"),
					button -> this.control("pause"))
					.bounds(margin, footerY, 120, 20)
					.build());
			this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.cancel_run"),
					button -> this.control("cancel"))
					.bounds(margin + 126, footerY, 140, 20)
					.build());
			this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
					button -> this.goBack())
					.bounds(this.width - margin - 120, footerY, 120, 20)
					.build());
		} else {
			this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
					button -> this.goBack())
					.bounds(margin, footerY, 120, 20)
					.build());
			this.saveButton = this.addRenderableWidget(Button.builder(
					Component.translatable("npcplayers.common.save"), button -> this.save())
					.bounds(this.width - margin - 120, footerY, 120, 20)
					.build());
		}
		this.updateEnabled();
	}

	private void changeRepeat(RepeatMode repeat) {
		this.sequence = new Sequence(repeat, this.sequence.times(), this.sequence.steps());
		if (this.timesBox != null) {
			this.timesBox.visible = repeat == RepeatMode.TIMES;
		}
	}

	private void updateEnabled() {
		if (this.addButton != null) {
			this.addButton.active = !this.readOnly;
		}
		if (this.saveButton != null) {
			this.saveButton.active = !this.readOnly;
		}
		if (this.repeatButton != null) {
			this.repeatButton.active = !this.readOnly;
		}
		if (this.timesBox != null) {
			this.timesBox.setEditable(!this.readOnly);
			this.timesBox.visible = this.sequence.repeat() == RepeatMode.TIMES;
		}
	}

	private void reloadSteps() {
		if (this.listWidget != null) {
			this.listWidget.setSteps(this.sequence.steps());
		}
		this.updateEnabled();
	}

	private void addStep() {
		int after = this.sequence.steps().size() - 1;
		this.minecraft.gui.setScreen(new AddStepScreen(this, after, step -> this.insertStep(after + 1, step)));
	}

	private void insertStep(int index, Step step) {
		List<Step> steps = new ArrayList<>(this.sequence.steps());
		int at = Math.max(0, Math.min(index, steps.size()));
		steps.add(at, step);
		this.sequence = new Sequence(this.sequence.repeat(), this.sequence.times(), steps);
		this.reloadSteps();
	}

	private void replaceStep(int index, Step step) {
		List<Step> steps = new ArrayList<>(this.sequence.steps());
		if (index < 0 || index >= steps.size()) {
			return;
		}
		steps.set(index, step);
		this.sequence = new Sequence(this.sequence.repeat(), this.sequence.times(), steps);
		this.reloadSteps();
	}

	private void removeStep(int index) {
		List<Step> steps = new ArrayList<>(this.sequence.steps());
		if (index < 0 || index >= steps.size()) {
			return;
		}
		steps.remove(index);
		this.sequence = new Sequence(this.sequence.repeat(), this.sequence.times(), steps);
		this.reloadSteps();
	}

	private void moveStep(int index, int delta) {
		List<Step> steps = new ArrayList<>(this.sequence.steps());
		int target = index + delta;
		if (index < 0 || index >= steps.size() || target < 0 || target >= steps.size()) {
			return;
		}
		Step step = steps.remove(index);
		steps.add(target, step);
		this.sequence = new Sequence(this.sequence.repeat(), this.sequence.times(), steps);
		this.reloadSteps();
	}

	private void save() {
		this.clearErrors();
		int times = 1;
		if (this.sequence.repeat() == RepeatMode.TIMES) {
			try {
				times = Integer.parseInt(this.timesBox == null ? "" : this.timesBox.getValue().trim());
			} catch (NumberFormatException e) {
				this.generalError = Component.translatable("npcplayers.error.times");
				return;
			}
			if (times < 1) {
				this.generalError = Component.translatable("npcplayers.error.times");
				return;
			}
		}
		this.sequence = new Sequence(this.sequence.repeat(), times, this.sequence.steps());
		if (this.onApply != null) {
			this.onApply.accept(this.sequence);
			this.goBack();
			return;
		}
		NpcDefinition updated = this.definition.withSequence(this.sequence);
		this.trackRequest(ClientNet.saveNpc(this.definition.name(), NpcJson.toJson(updated).toString()));
	}

	private void control(String op) {
		this.clearErrors();
		this.trackRequest(ClientNet.control(this.definition.name(), op));
	}

	@Override
	protected void refresh() {
		NpcSummary latest = this.findSummary();
		if (latest != null) {
			this.summary = latest;
			boolean nowReadOnly = "running".equals(latest.state());
			if (nowReadOnly != this.readOnly) {
				this.readOnly = nowReadOnly;
				this.rebuildWidgets();
				return;
			}
			if (latest.stepIndex() != this.currentIndex) {
				this.currentIndex = latest.stepIndex();
				this.reloadSteps();
			}
		}
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, this::goBack);
		}
	}

	private @Nullable NpcSummary findSummary() {
		NpcListData data = ClientNpcState.list();
		if (data == null) {
			return null;
		}
		for (NpcSummary item : data.npcs()) {
			if (item.name().equals(this.definition.name())) {
				return item;
			}
		}
		return null;
	}

	@Override
	protected boolean acceptsField(String field) {
		return "times".equals(field);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int margin = Math.max(20, this.width / 10);
		graphics.centeredText(this.font, this.title, this.width / 2, 18, 0xFFFFFF);
		graphics.text(this.font, Component.translatable("npcplayers.screen.sequence.repeat"), margin, 50, 0xDDDDDD);
		if (this.sequence.repeat() == RepeatMode.TIMES) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.sequence.times"), margin + 220, 50,
					0xDDDDDD);
		}
		if (this.readOnly) {
			graphics.centeredText(this.font, Component.translatable("npcplayers.screen.sequence.running_notice"),
					this.width / 2, 68, NpcScreenText.COLOR_PAUSED);
		} else if (this.sequence.steps().isEmpty()) {
			graphics.centeredText(this.font, Component.translatable("npcplayers.screen.sequence.empty"),
					this.width / 2, 100, NpcScreenText.COLOR_MUTED);
		}
		this.drawGeneralError(graphics, margin, this.height - 58, this.width - margin * 2);
	}

	private final class StepListWidget extends ContainerObjectSelectionList<StepEntry> {
		private StepListWidget(Minecraft minecraft, int width, int height, int y, int itemHeight) {
			super(minecraft, width, height, y, itemHeight);
		}

		private void setSteps(List<Step> steps) {
			this.clearEntries();
			for (int i = 0; i < steps.size(); i++) {
				this.addEntry(new StepEntry(i, steps.get(i)));
			}
		}

		@Override
		public int getRowWidth() {
			return Math.max(160, this.getWidth() - 14);
		}
	}

	private final class StepEntry extends ContainerObjectSelectionList.Entry<StepEntry> {
		private final int index;
		private final Step step;
		private final @Nullable NpcAction action;
		private final List<Button> buttons = new ArrayList<>();

		private StepEntry(int index, Step step) {
			this.index = index;
			this.step = step;
			this.action = step.action() == null ? null : ActionRegistry.get(step.action());
			if (!readOnly) {
				this.buttons.add(iconButton("✎", "npcplayers.screen.sequence.edit.tooltip",
						() -> this.edit()));
				this.buttons.add(iconButton("↑", "npcplayers.screen.sequence.up.tooltip",
						() -> SequenceEditorScreen.this.moveStep(this.index, -1)));
				this.buttons.add(iconButton("↓", "npcplayers.screen.sequence.down.tooltip",
						() -> SequenceEditorScreen.this.moveStep(this.index, 1)));
				this.buttons.add(iconButton("✕", "npcplayers.screen.sequence.remove.tooltip",
						() -> SequenceEditorScreen.this.removeStep(this.index)));
			}
		}

		private Button iconButton(String label, String tooltipKey, Runnable action) {
			Button button = Button.builder(Component.literal(label), ignored -> action.run())
					.bounds(0, 0, 20, 20)
					.build();
			button.setTooltip(Tooltip.create(Component.translatable(tooltipKey)));
			return button;
		}

		private void edit() {
			if (this.action == null) {
				SequenceEditorScreen.this.generalError = Component.translatable("npcplayers.error.unknown_action",
						this.step.action() == null ? "" : this.step.action().toString());
				return;
			}
			SequenceEditorScreen.this.minecraft.gui.setScreen(new StepParamsScreen(
					SequenceEditorScreen.this, this.action, this.step.params(),
					params -> SequenceEditorScreen.this.replaceStep(this.index,
							new Step(this.step.action(), params))));
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
			int x = this.getContentX() + 4;
			int y = this.getContentY() + 4;
			boolean current = SequenceEditorScreen.this.currentIndex == this.index && this.isActiveScreen();
			if (current) {
				graphics.fill(this.getContentX(), this.getContentY(), this.getContentRight(), this.getContentBottom(),
						0x40FFFFFF);
			}
			int buttonsWidth = this.buttons.size() * 20 + Math.max(0, this.buttons.size() - 1) * 2 + 4;
			int textWidth = Math.max(80, this.getContentWidth() - buttonsWidth - 8);
			Component title = Component.translatable("npcplayers.screen.sequence.step", this.index + 1);
			graphics.text(SequenceEditorScreen.this.font, title, x, y, 0xFFFFFF);
			Component description = this.describe();
			graphics.text(SequenceEditorScreen.this.font,
					ComponentRenderUtils.clipText(description, SequenceEditorScreen.this.font, textWidth), x, y + 12,
					NpcScreenText.COLOR_MUTED);
			Component status = this.statusText();
			if (status != null) {
				graphics.text(SequenceEditorScreen.this.font, status, x, y + 23,
						current ? NpcScreenText.COLOR_RUNNING : NpcScreenText.COLOR_MUTED);
			}
			int bx = this.getContentRight() - buttonsWidth + 2;
			int by = this.getContentY() + (this.getContentHeight() - 20) / 2;
			for (Button button : this.buttons) {
				button.setX(bx);
				button.setY(by);
				button.extractRenderState(graphics, mouseX, mouseY, a);
				bx += 22;
			}
		}

		private boolean isActiveScreen() {
			return SequenceEditorScreen.this.summary != null
					&& ("running".equals(SequenceEditorScreen.this.summary.state())
							|| "paused".equals(SequenceEditorScreen.this.summary.state()));
		}

		private Component describe() {
			if (this.action == null) {
				return Component.translatable("npcplayers.screen.sequence.unavailable");
			}
			try {
				return this.action.describe(this.step.params());
			} catch (RuntimeException e) {
				return Component.translatable("npcplayers.screen.sequence.unavailable");
			}
		}

		private @Nullable Component statusText() {
			if (SequenceEditorScreen.this.summary == null || SequenceEditorScreen.this.currentIndex < 0) {
				return null;
			}
			if ("paused".equals(SequenceEditorScreen.this.summary.state())
					&& this.index == SequenceEditorScreen.this.currentIndex) {
				return Component.translatable("npcplayers.screen.sequence.paused");
			}
			if (this.index < SequenceEditorScreen.this.currentIndex) {
				return Component.translatable("npcplayers.screen.sequence.done");
			}
			if (this.index == SequenceEditorScreen.this.currentIndex && this.isActiveScreen()) {
				return Component.translatable("npcplayers.screen.sequence.current");
			}
			return null;
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return this.buttons;
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return this.buttons;
		}
	}
}
