package com.pey.npcplayers.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.net.SaveSequenceC2S;
import com.pey.npcplayers.store.NpcJson;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** Editor de pasos y repetición de un NPC. */
public final class SequenceEditorScreen extends NpcScreen {
	private static final int ROW_HEIGHT = 19;
	private static final int ROW_VISUAL_HEIGHT = 18;
	private static final int ICON_SIZE = 16;
	private static final int ICON_GAP = 2;
	private static final int GAP_RUNNING = 6;
	private static final int ACTIVE_FILL = (UiColors.ROW_ACTIVE & 0x00FFFFFF) | 0x40000000;
	private static final int PAUSED_FILL = (UiColors.PAUSED & 0x00FFFFFF) | 0x40000000;
	private static final int INFO_GLASS = (UiColors.INFO_BG & 0x00FFFFFF) | 0xBF000000;

	/** Ticks sin teclear antes de guardar el número de veces. */
	private static final int TIMES_DELAY = 10;

	private final String npcName;
	private final SaveTracker saves;
	private Sequence sequence;
	/** Último contenido que el servidor tiene o va a recibir. */
	private String lastSent;
	private @Nullable String lastRequest;
	private int saveDelay;
	private boolean timesInvalid;
	/** La secuencia estaba en la lista del NPC: solo entonces su ausencia significa que ya no existe. */
	private boolean seen;
	private boolean gone;
	private @Nullable NpcSummary summary;
	private boolean readOnly;
	private int currentIndex;
	private int selectedIndex = -1;
	private int listY;
	private int listHeight;

	private @Nullable StepListWidget listWidget;
	private @Nullable CycleButton<RepeatMode> repeatButton;
	private @Nullable EditBox timesBox;
	private @Nullable Button addButton;

	public SequenceEditorScreen(Screen parent, String npcName, Sequence sequence, @Nullable NpcSummary summary) {
		this(parent, npcName, sequence, summary, new SaveTracker());
	}

	SequenceEditorScreen(Screen parent, String npcName, Sequence sequence, @Nullable NpcSummary summary,
			SaveTracker saves) {
		super(Component.translatable("npcplayers.screen.sequence.title", sequence.name(), npcName), parent);
		this.npcName = npcName;
		this.saves = saves;
		this.sequence = sequence.copy();
		this.lastSent = json(this.sequence);
		this.summary = summary;
		this.readOnly = this.isActive(summary) && "running".equals(summary.state());
		this.currentIndex = this.isActive(summary) ? summary.stepIndex() : -1;
		this.seen = this.exists(summary);
	}

	/** Si el NPC tiene en marcha o en pausa precisamente esta secuencia. */
	private boolean isActive(@Nullable NpcSummary summary) {
		return summary != null && summary.running().equalsIgnoreCase(this.sequence.name());
	}

	@Override
	protected void build() {
		this.addButton = null;
		this.timesInvalid = false;
		this.saves.poll();
		UiLayout.Area area = this.content(UiLayout.LIST_WIDTH);
		int repeatWidth = 110;
		this.repeatButton = CycleButton.builder(
				repeat -> Component.translatable(NpcScreenText.repeatOptionKey(repeat)), this.sequence.repeat())
				.withValues(RepeatMode.values())
				.create(area.x(), area.y(), repeatWidth, 20, Component.translatable("npcplayers.screen.sequence.repeat"),
						(button, repeat) -> this.changeRepeat(repeat));
		this.addRenderableWidget(this.repeatButton);

		this.timesBox = new EditBox(this.font, area.x() + repeatWidth + 4, area.y(), 40, 20,
				Component.translatable("npcplayers.screen.sequence.times"));
		this.timesBox.setMaxLength(9);
		this.timesBox.setValue(Integer.toString(this.sequence.times()));
		UiDraw.hint(this.timesBox, this.font, Component.translatable("npcplayers.screen.sequence.times"));
		this.timesBox.setResponder(this::changeTimes);
		this.addRenderableWidget(this.timesBox);
		this.timesBox.visible = this.sequence.repeat() == RepeatMode.TIMES;

		int noticeHeight = 0;
		if (this.readOnly) {
			noticeHeight = Math.max(24, UiDraw.wrappedHeight(this.font,
					Component.translatable("npcplayers.screen.sequence.running_notice"), area.width() - 20) + 12);
		}
		int panelY = area.y() + 26 + (noticeHeight > 0 ? noticeHeight + 6 : 0);
		int footerY = UiLayout.footerY(this.height);
		int panelBottom = footerY - 6;
		int panelHeight = Math.max(40, panelBottom - panelY);
		this.listY = panelY + 4;
		this.listHeight = Math.max(32, panelHeight - 8);

		int listWidth = Math.max(40, area.width() - 8);
		this.listWidget = new StepListWidget(this.minecraft, listWidth, this.listHeight, this.listY, ROW_HEIGHT);
		this.listWidget.updateSizeAndPosition(listWidth, this.listHeight, area.x() + 4, this.listY);
		this.addRenderableWidget(this.listWidget);
		this.reloadSteps();

		if (this.readOnly) {
			int runWidth = UiLayout.buttonWidth(area.width(), 4, GAP_RUNNING);
			this.footerButton("npcplayers.screen.manager.pause", area, 4, 0, runWidth, () -> this.control("pause"));
			this.footerButton("npcplayers.screen.manager.skip", area, 4, 1, runWidth, () -> this.control("skip"))
					.setTooltip(Tooltip.create(Component.translatable("npcplayers.screen.manager.skip.tooltip")));
			this.footerButton("npcplayers.screen.manager.cancel_run.short", area, 4, 2, runWidth,
					() -> this.control("cancel"));
			this.footerButton("npcplayers.common.back", area, 4, 3, runWidth, this::goBack);
		} else {
			int buttonWidth = UiLayout.buttonWidth(area.width(), 2, GAP_RUNNING);
			this.addButton = this.addRenderableWidget(Button.builder(this.addButtonLabel(), button -> this.addStep())
					.bounds(area.x(), footerY, buttonWidth, 20)
					.build());
			this.footerButton("npcplayers.common.back", area, 2, 1, buttonWidth, this::goBack);
		}
		this.updateEnabled();
	}

	private Button footerButton(String key, UiLayout.Area area, int count, int index, int width, Runnable action) {
		return this.addRenderableWidget(Button.builder(Component.translatable(key), button -> action.run())
				.bounds(UiLayout.buttonX(area.x(), area.width(), count, GAP_RUNNING, index),
						UiLayout.footerY(this.height), width, 20)
				.build());
	}

	private Component addButtonLabel() {
		if (this.selectedIndex >= 0 && this.selectedIndex < this.sequence.steps().size()) {
			return Component.translatable("npcplayers.screen.sequence.add_after", this.selectedIndex + 1);
		}
		return Component.translatable("npcplayers.screen.sequence.add");
	}

	private void updateAddButton() {
		if (this.addButton != null) {
			this.addButton.setMessage(this.addButtonLabel());
		}
	}

	private void changeRepeat(RepeatMode repeat) {
		this.sequence = new Sequence(this.sequence.name(), repeat, this.sequence.times(), this.sequence.steps());
		if (this.timesBox != null) {
			this.timesBox.visible = repeat == RepeatMode.TIMES;
		}
		this.flush();
	}

	/** Un número no válido se marca y se conserva el último correcto. */
	private void changeTimes(String text) {
		int times;
		try {
			times = Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			times = 0;
		}
		this.timesInvalid = times < 1;
		if (this.timesBox != null) {
			this.timesBox.setTextColor(this.timesInvalid ? UiColors.ERROR : EditBox.DEFAULT_TEXT_COLOR);
		}
		if (!this.timesInvalid && times != this.sequence.times()) {
			this.sequence = new Sequence(this.sequence.name(), this.sequence.repeat(), times, this.sequence.steps());
			this.saveDelay = TIMES_DELAY;
		}
	}

	private static String json(Sequence sequence) {
		return NpcJson.sequenceToJson(sequence).toString();
	}

	/** Guarda lo que haya cambiado; tras un fallo se reintenta aunque no haya cambios nuevos. */
	private void flush() {
		this.saveDelay = 0;
		if (this.gone || this.readOnly || this.minecraft.getConnection() == null
				|| !ClientPlayNetworking.canSend(SaveSequenceC2S.TYPE)) {
			return;
		}
		String json = json(this.sequence);
		boolean failed = this.lastRequest != null && this.lastRequest.equals(this.saves.failedRequest());
		if (json.equals(this.lastSent) && !failed) {
			return;
		}
		this.lastSent = json;
		this.lastRequest = this.saves.send(this.npcName, this.sequence.name(), json);
	}

	@Override
	public void removed() {
		this.flush();
		super.removed();
	}

	@Override
	public void tick() {
		if (this.saveDelay > 0 && --this.saveDelay == 0) {
			this.flush();
		}
		this.refresh();
	}

	private void updateEnabled() {
		if (this.addButton != null) {
			this.addButton.active = !this.readOnly;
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
		int after = this.selectedIndex >= 0 && this.selectedIndex < this.sequence.steps().size()
				? this.selectedIndex
				: this.sequence.steps().size() - 1;
		this.minecraft.gui.setScreen(new AddStepScreen(this, after, step -> this.insertStep(after + 1, step)));
	}

	private void insertStep(int index, Step step) {
		List<Step> steps = new ArrayList<>(this.sequence.steps());
		int at = Math.max(0, Math.min(index, steps.size()));
		steps.add(at, step);
		this.sequence = new Sequence(this.sequence.name(), this.sequence.repeat(), this.sequence.times(), steps);
		if (this.selectedIndex >= at) {
			this.selectedIndex++;
		}
		this.reloadSteps();
		this.flush();
	}

	private void replaceStep(int index, Step step) {
		List<Step> steps = new ArrayList<>(this.sequence.steps());
		if (index < 0 || index >= steps.size()) {
			return;
		}
		steps.set(index, step);
		this.sequence = new Sequence(this.sequence.name(), this.sequence.repeat(), this.sequence.times(), steps);
		this.reloadSteps();
		this.flush();
	}

	private void removeStep(int index) {
		List<Step> steps = new ArrayList<>(this.sequence.steps());
		if (index < 0 || index >= steps.size()) {
			return;
		}
		steps.remove(index);
		this.sequence = new Sequence(this.sequence.name(), this.sequence.repeat(), this.sequence.times(), steps);
		if (this.selectedIndex == index) {
			this.selectedIndex = -1;
		} else if (this.selectedIndex > index) {
			this.selectedIndex--;
		}
		this.reloadSteps();
		this.flush();
	}

	/** Mueve el paso index a la posición target y lo deja seleccionado. */
	private void moveStep(int index, int target) {
		List<Step> steps = new ArrayList<>(this.sequence.steps());
		if (index < 0 || index >= steps.size() || target < 0 || target >= steps.size() || index == target) {
			return;
		}
		Step step = steps.remove(index);
		steps.add(target, step);
		this.sequence = new Sequence(this.sequence.name(), this.sequence.repeat(), this.sequence.times(), steps);
		this.selectedIndex = target;
		this.reloadSteps();
		this.flush();
	}

	private void control(String op) {
		this.clearErrors();
		this.trackRequest(ClientNet.control(this.npcName, op));
	}

	private boolean exists(@Nullable NpcSummary summary) {
		return summary != null && summary.sequences().stream()
				.anyMatch(item -> item.name().equalsIgnoreCase(this.sequence.name()));
	}

	@Override
	protected void refresh() {
		this.saves.poll();
		NpcSummary latest = this.findSummary();
		if (this.seen && ClientNpcState.list() != null && !this.exists(latest)) {
			this.leave(latest == null);
			return;
		}
		if (latest != null) {
			this.seen |= this.exists(latest);
			this.summary = latest;
			boolean nowReadOnly = this.isActive(latest) && "running".equals(latest.state());
			int index = this.isActive(latest) ? latest.stepIndex() : -1;
			if (nowReadOnly != this.readOnly) {
				this.readOnly = nowReadOnly;
				this.currentIndex = index;
				this.saveDelay = 0;
				this.rebuildWidgets();
				return;
			}
			if (index != this.currentIndex) {
				this.currentIndex = index;
				this.reloadSteps();
			}
		}
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, () -> {
			});
		}
	}

	/** Borrada o renombrada desde otro sitio (o el NPC): se vuelve atrás con un aviso. */
	private void leave(boolean npcGone) {
		this.gone = true;
		if (this.parent instanceof SequencesScreen sequences) {
			if (npcGone) {
				sequences.leaveNpcGone();
				return;
			}
			sequences.generalError = Component.translatable("npcplayers.screen.sequences.gone", this.sequence.name());
		}
		this.goBack();
	}

	private @Nullable NpcSummary findSummary() {
		NpcListData data = ClientNpcState.list();
		if (data == null) {
			return null;
		}
		for (NpcSummary item : data.npcs()) {
			if (item.name().equals(this.npcName)) {
				return item;
			}
		}
		return null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area area = this.content(UiLayout.LIST_WIDTH);
		UiDraw.panel(graphics, area.x(), this.listY - 4, area.width(), this.listHeight + 8);
		super.extractRenderState(graphics, mouseX, mouseY, a);

		this.drawHeader(graphics, this.headerTitle(), null);
		Component saveError = this.saves.error();
		this.drawHeaderError(graphics, this.title, saveError != null ? saveError : this.generalError,
				UiLayout.LIST_WIDTH);
		if (this.timesBox != null && this.timesBox.visible && this.timesInvalid) {
			graphics.outline(this.timesBox.getX() - 1, this.timesBox.getY() - 1, this.timesBox.getWidth() + 2,
					this.timesBox.getHeight() + 2, UiColors.ERROR_BORDER);
			graphics.text(this.font, Component.translatable("npcplayers.screen.sequence.times_invalid"),
					this.timesBox.getRight() + 6, area.y() + 6, UiColors.ERROR);
		}
		Component stepCount = NpcScreenText.count(this.sequence.steps().size(), "npcplayers.common.steps");
		graphics.text(this.font, stepCount, area.right() - this.font.width(stepCount), area.y() + 6,
				UiColors.TEXT_SECONDARY);

		if (this.readOnly) {
			int noticeHeight = Math.max(24, UiDraw.wrappedHeight(this.font,
					Component.translatable("npcplayers.screen.sequence.running_notice"), area.width() - 20) + 12);
			UiDraw.notice(graphics, area.x(), area.y() + 26, area.width(), noticeHeight, INFO_GLASS,
					UiColors.INFO_BORDER);
			UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.sequence.running_notice"),
					area.x() + 10, area.y() + 33, area.width() - 20, UiColors.INFO_TEXT, 3);
		} else if (this.sequence.steps().isEmpty()) {
			graphics.centeredText(this.font, Component.translatable("npcplayers.screen.sequence.empty"),
					area.x() + area.width() / 2, this.listY + this.listHeight / 2 - 4, UiColors.TEXT_SECONDARY);
		}
	}

	/** «Secuencia · [NPC] Nombre», recortando el nombre de la secuencia si no cabe. */
	private Component headerTitle() {
		NpcListData data = ClientNpcState.list();
		String prefix = data == null ? "[NPC]" : data.config().prefix();
		String color = data == null ? "aqua" : data.config().color();
		MutableComponent name = Component.empty();
		name.append(Component.literal(prefix + " ").withStyle(style -> style.withColor(NpcScreenText.displayColor(color))));
		name.append(Component.literal(this.npcName).withStyle(style -> style.withColor(UiColors.TEXT)));
		int available = this.width - 16
				- this.font.width(Component.translatable("npcplayers.screen.sequence.title", "", name));
		return Component.translatable("npcplayers.screen.sequence.title",
				UiDraw.ellipsize(this.font, this.sequence.name(), available), name);
	}

	private final class StepListWidget extends ContainerObjectSelectionList<StepEntry> {
		/** Paso que se está arrastrando (-1 si ninguno) y si ya se ha movido lo bastante para contar. */
		private int dragFrom = -1;
		private boolean dragMoved;
		private double dragStartY;

		private StepListWidget(Minecraft minecraft, int width, int height, int y, int itemHeight) {
			super(minecraft, width, height, y, itemHeight);
		}

		private void startDrag(int index, double mouseY) {
			this.dragFrom = index;
			this.dragMoved = false;
			this.dragStartY = mouseY;
		}

		/** Hueco de inserción (0..n) bajo la Y del ratón. */
		private boolean isHoveredRow(StepEntry entry) {
			return this.getHovered() == entry;
		}

		private boolean isDraggingStep() {
			return this.dragFrom >= 0 && this.dragMoved;
		}

		private int dropSlot(double mouseY) {
			List<StepEntry> entries = this.children();
			for (int i = 0; i < entries.size(); i++) {
				StepEntry entry = entries.get(i);
				if (mouseY < entry.getY() + entry.getHeight() / 2.0) {
					return i;
				}
			}
			return entries.size();
		}

		@Override
		public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
			if (this.dragFrom < 0) {
				return super.mouseDragged(event, dx, dy);
			}
			if (Math.abs(event.y() - this.dragStartY) > 3.0) {
				this.dragMoved = true;
			}
			// Desplaza la lista si se arrastra cerca de los bordes
			if (event.y() < this.getY() + 8) {
				this.setScrollAmount(this.scrollAmount() - 4.0);
			} else if (event.y() > this.getBottom() - 8) {
				this.setScrollAmount(this.scrollAmount() + 4.0);
			}
			return true;
		}

		@Override
		public boolean mouseReleased(MouseButtonEvent event) {
			if (this.dragFrom >= 0) {
				int from = this.dragFrom;
				boolean moved = this.dragMoved;
				this.dragFrom = -1;
				this.dragMoved = false;
				if (moved) {
					int slot = this.dropSlot(event.y());
					SequenceEditorScreen.this.moveStep(from, slot > from ? slot - 1 : slot);
					return true;
				}
			}
			return super.mouseReleased(event);
		}

		@Override
		public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
			super.extractWidgetRenderState(graphics, mouseX, mouseY, a);
			if (this.dragFrom < 0 || !this.dragMoved || this.children().isEmpty()) {
				return;
			}
			// Línea donde caerá el paso
			List<StepEntry> entries = this.children();
			int slot = this.dropSlot(mouseY);
			// Justo encima o debajo del paso arrastrado no cambia nada: sin línea
			if (slot == this.dragFrom || slot == this.dragFrom + 1) {
				return;
			}
			int lineY = slot < entries.size() ? entries.get(slot).getY() - 1
					: entries.get(entries.size() - 1).getY() + entries.get(entries.size() - 1).getHeight() - 1;
			lineY = Math.max(this.getY(), Math.min(this.getBottom() - 2, lineY));
			graphics.fill(this.getRowLeft(), lineY - 1, this.getRowLeft() + this.getRowWidth(), lineY + 1,
					UiColors.ROW_SELECTED_BORDER);
		}

		private void setSteps(List<Step> steps) {
			this.clearEntries();
			for (int i = 0; i < steps.size(); i++) {
				this.addEntry(new StepEntry(i, steps.get(i)));
			}
			if (SequenceEditorScreen.this.selectedIndex >= 0 && SequenceEditorScreen.this.selectedIndex < steps.size()) {
				this.setSelected(this.children().get(SequenceEditorScreen.this.selectedIndex));
			} else {
				this.setSelected(null);
			}
		}

		@Override
		public void setSelected(@Nullable StepEntry entry) {
			super.setSelected(entry);
			SequenceEditorScreen.this.selectedIndex = entry == null ? -1 : entry.index;
			SequenceEditorScreen.this.updateAddButton();
		}

		@Override
		protected void extractListBackground(GuiGraphicsExtractor graphics) {
		}

		@Override
		protected void extractListSeparators(GuiGraphicsExtractor graphics) {
		}

		@Override
		protected int scrollBarX() {
			return this.getRight() - this.scrollbarWidth();
		}

		@Override
		public int getRowLeft() {
			return this.getX() + 2;
		}

		@Override
		public int getRowWidth() {
			return Math.max(40, this.getWidth() - 10);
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
				this.buttons.add(iconButton(Component.literal("✎"), "npcplayers.screen.sequence.edit.tooltip",
						() -> this.edit()));
				this.buttons.add(iconButton(Component.literal("↑"), "npcplayers.screen.sequence.up.tooltip",
						() -> SequenceEditorScreen.this.moveStep(this.index, this.index - 1)));
				this.buttons.add(iconButton(Component.literal("↓"), "npcplayers.screen.sequence.down.tooltip",
						() -> SequenceEditorScreen.this.moveStep(this.index, this.index + 1)));
				this.buttons.add(iconButton(Component.literal("✕").withStyle(style -> style.withColor(UiColors.ERROR)),
						"npcplayers.screen.sequence.remove.tooltip",
						() -> SequenceEditorScreen.this.removeStep(this.index)));
			}
		}

		private Button iconButton(Component label, String tooltipKey, Runnable action) {
			Button button = Button.builder(label, ignored -> action.run())
					.bounds(0, 0, ICON_SIZE, ICON_SIZE)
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
							new Step(this.step.action(), params)), this.index + 1));
		}

		// Los botones salen en el paso seleccionado y en el que tiene el ratón encima
		private boolean showsButtons() {
			StepListWidget list = SequenceEditorScreen.this.listWidget;
			return !SequenceEditorScreen.this.readOnly && list != null && !this.buttons.isEmpty()
					&& (list.getSelected() == this || list.isHoveredRow(this) && !list.isDraggingStep());
		}

		private boolean isSelectedRow() {
			StepListWidget list = SequenceEditorScreen.this.listWidget;
			return !SequenceEditorScreen.this.readOnly && list != null && list.getSelected() == this;
		}

		private boolean isCurrentRow() {
			return SequenceEditorScreen.this.summary != null
					&& SequenceEditorScreen.this.currentIndex == this.index && this.isActiveScreen();
		}

		private boolean isUnrecorded() {
			return this.action != null && "unrecorded".equals(this.action.id().getPath());
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			if (super.mouseClicked(event, doubleClick)) {
				return true;
			}
			if (SequenceEditorScreen.this.readOnly || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
				return false;
			}
			if (doubleClick) {
				this.edit();
			} else if (SequenceEditorScreen.this.listWidget != null) {
				SequenceEditorScreen.this.listWidget.startDrag(this.index, event.y());
			}
			return true;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
			var font = SequenceEditorScreen.this.font;
			int x = this.getX();
			int y = this.getY();
			int width = this.getWidth();
			int height = ROW_VISUAL_HEIGHT;
			boolean selected = this.isSelectedRow();
			UiDraw.glassRow(graphics, x, y, width, height, selected);
			// Al arrastrar solo se resalta el hueco de destino
			if (hovered && !selected && !SequenceEditorScreen.this.readOnly
					&& !SequenceEditorScreen.this.listWidget.isDraggingStep()) {
				graphics.fill(x, y, x + width, y + height, 0x14FFFFFF);
			}
			boolean current = this.isCurrentRow();
			boolean paused = current && SequenceEditorScreen.this.summary != null
					&& "paused".equals(SequenceEditorScreen.this.summary.state());
			if (current) {
				graphics.fill(x, y, x + width, y + height, paused ? PAUSED_FILL : ACTIVE_FILL);
				graphics.outline(x, y, width, height, paused ? UiColors.PAUSED : UiColors.ROW_ACTIVE_BORDER);
			}

			int textY = y + 5;
			graphics.text(font, String.valueOf(this.index + 1), x + 5, textY, UiColors.TEXT_SECONDARY);
			int nameX = x + 23;
			int nameWidth = 60;
			Component actionName = this.action == null
					? Component.translatable("npcplayers.screen.sequence.unavailable")
					: Component.translatable("npcplayers.action." + this.action.id().getPath());
			boolean unrecorded = this.isUnrecorded();
			int nameColor = this.action == null ? UiColors.TEXT_SECONDARY
					: unrecorded ? UiColors.WARN_TEXT : UiColors.ONLINE;
			graphics.text(font, UiDraw.ellipsize(font, actionName, nameWidth), nameX, textY, nameColor);

			boolean showButtons = this.showsButtons();
			int buttonsWidth = this.buttons.size() * ICON_SIZE
					+ Math.max(0, this.buttons.size() - 1) * ICON_GAP;
			Component status = showButtons ? null : this.statusText();
			int reserve = showButtons ? buttonsWidth + 8 : status != null ? font.width(status) + 10 : 4;
			int descX = nameX + nameWidth + 6;
			int descWidth = Math.max(12, x + width - reserve - descX);
			Component description = this.describe();
			int descColor = unrecorded ? UiColors.WARN_TEXT
					: this.action == null ? UiColors.TEXT_SECONDARY : UiColors.TEXT;
			graphics.text(font, UiDraw.ellipsize(font, description, descWidth), descX, textY, descColor);

			if (showButtons) {
				int bx = x + width - 4 - buttonsWidth;
				int by = y + 1;
				for (Button button : this.buttons) {
					button.setX(bx);
					button.setY(by);
					button.extractRenderState(graphics, mouseX, mouseY, a);
					bx += ICON_SIZE + ICON_GAP;
				}
			} else if (status != null) {
				graphics.text(font, status, x + width - 6 - font.width(status), textY, this.statusColor(current));
			}
		}

		private int statusColor(boolean current) {
			if (current) {
				return SequenceEditorScreen.this.summary != null
						&& "paused".equals(SequenceEditorScreen.this.summary.state())
						? UiColors.PAUSED : UiColors.RUNNING;
			}
			return UiColors.DONE_TEXT;
		}

		private boolean isActiveScreen() {
			return SequenceEditorScreen.this.isActive(SequenceEditorScreen.this.summary)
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
			if (!this.isActiveScreen() || SequenceEditorScreen.this.currentIndex < 0) {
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
			return this.showsButtons() ? this.buttons : List.of();
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return this.showsButtons() ? this.buttons : List.of();
		}
	}
}
