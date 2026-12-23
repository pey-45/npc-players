package com.pey.npcplayers.client.screen;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.net.ClientNpcState.SequenceSummary;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.store.NpcJson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** Las secuencias de un NPC: elegir, iniciar, crear, editar, renombrar, duplicar y borrar. */
public final class SequencesScreen extends NpcScreen {
	private static final int ROW_HEIGHT = 32;
	private static final int ROW_VISUAL_HEIGHT = 30;
	private static final int ICON_SIZE = 16;
	private static final int ICON_GAP = 2;

	private final String npcName;
	private final SaveTracker saves;
	private final PendingSelect select = new PendingSelect();
	private @Nullable String openRequest;
	/** Si el NPC ha estado en la lista: solo entonces su ausencia significa que se ha borrado. */
	private boolean seen;
	private int listY;
	private int listHeight;
	private @Nullable SequenceListWidget listWidget;

	public SequencesScreen(Screen parent, String npcName) {
		this(parent, npcName, new SaveTracker());
	}

	SequencesScreen(Screen parent, String npcName, SaveTracker saves) {
		super(Component.translatable("npcplayers.screen.sequences.title", npcName), parent);
		this.npcName = npcName;
		this.saves = saves;
	}

	@Override
	protected void build() {
		UiLayout.Area area = this.content(UiLayout.LIST_WIDTH);
		int footerY = UiLayout.footerY(this.height);
		int panelHeight = Math.max(40, footerY - 6 - area.y());
		this.listY = area.y() + 4;
		this.listHeight = Math.max(32, panelHeight - 8);

		int listWidth = Math.max(40, area.width() - 8);
		double scroll = this.listWidget == null ? 0.0 : this.listWidget.scrollAmount();
		this.listWidget = new SequenceListWidget(this.minecraft, listWidth, this.listHeight, this.listY);
		this.listWidget.updateSizeAndPosition(listWidth, this.listHeight, area.x() + 4, this.listY);
		this.addRenderableWidget(this.listWidget);

		int gap = 10;
		int buttonWidth = UiLayout.buttonWidth(area.width(), 2, gap);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.sequences.new"),
				button -> this.openDialog(new SequenceNameScreen(this, this.npcName, null)))
				.bounds(UiLayout.buttonX(area.x(), area.width(), 2, gap, 0), footerY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.back"),
				button -> this.goBack())
				.bounds(UiLayout.buttonX(area.x(), area.width(), 2, gap, 1), footerY, buttonWidth, 20)
				.build());
		this.saves.poll();
		this.updateRows();
		this.listWidget.setScrollAmount(scroll);
	}

	private void openDialog(Screen dialog) {
		this.openRequest = null;
		this.clearErrors();
		this.minecraft.gui.setScreen(dialog);
	}

	@Nullable NpcSummary summary() {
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

	/** Pide la secuencia; el editor se abre cuando llega. */
	void openEditor(String sequence) {
		this.clearErrors();
		this.openRequest = ClientNet.requestSequence(this.npcName, sequence);
	}

	/** El NPC ya no existe: vuelve al Gestor avisando. */
	void leaveNpcGone() {
		if (this.parent instanceof NpcScreen manager) {
			manager.generalError = Component.translatable("npcplayers.screen.manager.npc_gone", this.npcName);
		}
		this.goBack();
	}

	@Override
	protected void refresh() {
		this.saves.poll();
		NpcSummary summary = this.summary();
		if (summary != null) {
			this.seen = true;
		} else if (this.seen && ClientNpcState.list() != null) {
			this.leaveNpcGone();
			return;
		}
		List<FieldError> rejected = this.select.poll();
		if (rejected != null) {
			this.showErrors(rejected);
		}
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, () -> {
			});
		}
		this.updateRows();
		this.checkPendingOpen();
	}

	@Override
	public void tick() {
		this.refresh();
	}

	private void checkPendingOpen() {
		if (this.openRequest == null) {
			return;
		}
		ClientNpcState.ResultView error = ClientNpcState.result(this.openRequest);
		if (error != null) {
			this.openRequest = null;
			this.showErrors(error.errors());
			return;
		}
		ClientNpcState.SequenceView view = ClientNpcState.sequence(this.openRequest);
		if (view == null) {
			return;
		}
		this.openRequest = null;
		Sequence sequence;
		try {
			sequence = NpcJson.sequenceFromJson(JsonParser.parseString(view.sequenceJson()).getAsJsonObject());
		} catch (RuntimeException e) {
			this.generalError = Component.translatable("npcplayers.screen.error.general");
			return;
		}
		this.minecraft.gui.setScreen(
				new SequenceEditorScreen(this, view.npc(), sequence, this.summary(), this.saves));
	}

	private void updateRows() {
		NpcSummary summary = this.summary();
		if (this.listWidget != null) {
			this.listWidget.setSequences(summary == null ? List.of() : summary.sequences());
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area area = this.content(UiLayout.LIST_WIDTH);
		UiDraw.panel(graphics, area.x(), this.listY - 4, area.width(), this.listHeight + 8);
		super.extractRenderState(graphics, mouseX, mouseY, a);
		this.drawHeader(graphics, this.headerTitle(), null);
		Component error = this.saves.errorWithName() != null ? this.saves.errorWithName() : this.generalError;
		this.drawHeaderError(graphics, this.title, error, UiLayout.LIST_WIDTH);
		if (this.listWidget != null && this.listWidget.children().isEmpty()) {
			int width = area.width() - 24;
			Component empty = Component.translatable("npcplayers.screen.sequences.empty");
			int y = this.listY + (this.listHeight - UiDraw.wrappedHeight(this.font, empty, width)) / 2;
			for (var line : this.font.split(empty, width)) {
				graphics.centeredText(this.font, line, this.width / 2, y, UiColors.TEXT_SECONDARY);
				y += 9;
			}
		}
	}

	private Component headerTitle() {
		NpcListData data = ClientNpcState.list();
		String prefix = data == null ? "[NPC]" : data.config().prefix();
		String color = data == null ? "aqua" : data.config().color();
		MutableComponent name = Component.empty();
		name.append(Component.literal(prefix + " ").withStyle(style -> style.withColor(NpcScreenText.displayColor(color))));
		name.append(Component.literal(this.npcName).withStyle(style -> style.withColor(UiColors.TEXT)));
		return Component.translatable("npcplayers.screen.sequences.title", name);
	}

	private final class SequenceListWidget extends ContainerObjectSelectionList<SequenceEntry> {
		private SequenceListWidget(Minecraft minecraft, int width, int height, int y) {
			super(minecraft, width, height, y, ROW_HEIGHT);
		}

		/** Con los mismos nombres se actualizan las filas en su sitio: ni el desplazamiento ni el ratón saltan. */
		private void setSequences(List<SequenceSummary> sequences) {
			boolean same = sequences.size() == this.children().size();
			for (int i = 0; same && i < sequences.size(); i++) {
				same = this.children().get(i).sequence.name().equals(sequences.get(i).name());
			}
			if (same) {
				for (int i = 0; i < sequences.size(); i++) {
					this.children().get(i).sequence = sequences.get(i);
				}
				return;
			}
			double scroll = this.scrollAmount();
			this.setFocused(null);
			this.clearEntries();
			for (SequenceSummary sequence : sequences) {
				this.addEntry(new SequenceEntry(sequence));
			}
			this.setScrollAmount(scroll);
		}

		private boolean isHoveredRow(SequenceEntry entry) {
			return this.getHovered() == entry;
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

	private final class SequenceEntry extends ContainerObjectSelectionList.Entry<SequenceEntry> {
		private SequenceSummary sequence;
		private final Button start;
		private final Button rename;
		private final Button delete;
		private final List<Button> buttons = new ArrayList<>();
		private final Map<Button, String> tooltipKeys = new HashMap<>();

		private SequenceEntry(SequenceSummary sequence) {
			this.sequence = sequence;
			this.start = this.iconButton(Component.literal("▶"), () -> {
				SequencesScreen.this.clearErrors();
				SequencesScreen.this.trackRequest(
						ClientNet.control(SequencesScreen.this.npcName, "start", this.sequence.name()));
			});
			Button edit = this.iconButton(Component.literal("✎"),
					() -> SequencesScreen.this.openEditor(this.sequence.name()));
			edit.setTooltip(tooltip("npcplayers.screen.sequences.edit.tooltip"));
			this.rename = this.iconButton(Component.literal("Aa"), () -> SequencesScreen.this.openDialog(
					new SequenceNameScreen(SequencesScreen.this, SequencesScreen.this.npcName, this.sequence.name())));
			Button duplicate = this.iconButton(Component.literal("⧉"), () -> {
				SequencesScreen.this.clearErrors();
				SequencesScreen.this.trackRequest(ClientNet.sequenceOp(SequencesScreen.this.npcName, "duplicate",
						this.sequence.name(), ""));
			});
			duplicate.setTooltip(tooltip("npcplayers.screen.sequences.duplicate.tooltip"));
			this.delete = this.iconButton(Component.literal("✕"),
					() -> SequencesScreen.this.openDialog(new DeleteSequenceScreen(SequencesScreen.this,
							SequencesScreen.this.npcName, this.sequence)));
			this.buttons.addAll(List.of(this.start, edit, this.rename, duplicate, this.delete));
		}

		private Button iconButton(Component label, Runnable action) {
			return Button.builder(label, ignored -> action.run()).bounds(0, 0, ICON_SIZE, ICON_SIZE).build();
		}

		private static Tooltip tooltip(String key) {
			return Tooltip.create(Component.translatable(key));
		}

		/** Desactiva lo que el servidor rechazaría y dice por qué en el tooltip. */
		private void updateButtons(@Nullable NpcSummary summary) {
			boolean active = this.isRunning(summary);
			boolean otherActive = summary != null && !summary.running().isEmpty() && !active;
			boolean paused = active && "paused".equals(summary.state());
			String startKey;
			if (this.sequence.stepCount() == 0) {
				startKey = "npcplayers.screen.sequences.start.empty";
			} else if (otherActive) {
				startKey = "npcplayers.error.run.other_active";
			} else if (active && !paused) {
				startKey = "npcplayers.error.run.already_running";
			} else if (summary == null || !summary.online() && summary.position() == null) {
				startKey = "npcplayers.screen.manager.spawn.no_position";
			} else {
				startKey = null;
			}
			this.start.active = startKey == null;
			this.setTooltip(this.start, startKey != null ? startKey : paused
					? "npcplayers.screen.sequences.start.restart" : "npcplayers.screen.sequences.start.tooltip");
			this.rename.active = !active;
			this.setTooltip(this.rename, active ? "npcplayers.error.sequence.in_use"
					: "npcplayers.screen.sequences.rename.tooltip");
			this.delete.active = !active;
			this.delete.setMessage(Component.literal("✕").withStyle(style -> active ? style : style.withColor(UiColors.ERROR)));
			this.setTooltip(this.delete, active ? "npcplayers.error.sequence.in_use"
					: "npcplayers.screen.sequences.delete.tooltip");
		}

		private void setTooltip(Button button, String key) {
			// Solo al cambiar, para no reiniciar la espera del tooltip en cada fotograma
			if (!key.equals(this.tooltipKeys.put(button, key))) {
				button.setTooltip(tooltip(key));
			}
		}

		private boolean isRunning(@Nullable NpcSummary summary) {
			return summary != null && summary.running().equalsIgnoreCase(this.sequence.name());
		}

		private boolean isChosen(@Nullable NpcSummary summary) {
			return summary != null && SequencesScreen.this.select.selected(summary).equalsIgnoreCase(this.sequence.name());
		}

		private boolean showsButtons() {
			SequenceListWidget list = SequencesScreen.this.listWidget;
			return list != null && (list.isHoveredRow(this) || this.isChosen(SequencesScreen.this.summary()));
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			if (super.mouseClicked(event, doubleClick)) {
				return true;
			}
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
				return false;
			}
			// Un icono desactivado no hace nada, tampoco elegir la fila
			if (this.showsButtons()) {
				for (Button button : this.buttons) {
					if (button.getRectangle().containsPoint((int) event.x(), (int) event.y())) {
						return true;
					}
				}
			}
			if (doubleClick) {
				SequencesScreen.this.openEditor(this.sequence.name());
			} else if (!this.isChosen(SequencesScreen.this.summary())) {
				SequencesScreen.this.clearErrors();
				SequencesScreen.this.select.choose(SequencesScreen.this.npcName, this.sequence.name());
			}
			return true;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
			var font = SequencesScreen.this.font;
			NpcSummary summary = SequencesScreen.this.summary();
			int x = this.getX();
			int y = this.getY();
			int width = this.getWidth();
			boolean chosen = this.isChosen(summary);
			UiDraw.glassRow(graphics, x, y, width, ROW_VISUAL_HEIGHT, chosen);
			if (hovered && !chosen) {
				graphics.fill(x, y, x + width, y + ROW_VISUAL_HEIGHT, 0x14FFFFFF);
			}

			boolean showButtons = hovered || chosen;
			int buttonsWidth = this.buttons.size() * (ICON_SIZE + ICON_GAP) - ICON_GAP;
			int nameX = x + 16;
			int nameWidth = width - 16 - 4 - (showButtons ? buttonsWidth + 4 : 0);
			graphics.text(font, chosen ? "●" : "○", x + 5, y + 6,
					chosen ? UiColors.ROW_SELECTED_BORDER : UiColors.TEXT_SECONDARY);
			Component name = Component.literal(this.sequence.name());
			graphics.text(font, UiDraw.ellipsize(font, name, nameWidth), nameX, y + 6, UiColors.TEXT);
			if (hovered && font.width(name) > nameWidth && mouseX < nameX + nameWidth) {
				graphics.setTooltipForNextFrame(font, name, mouseX, mouseY);
			}

			MutableComponent meta = Component.empty();
			if (chosen) {
				meta.append(Component.translatable("npcplayers.screen.sequences.chosen")
						.withStyle(style -> style.withColor(UiColors.ROW_SELECTED_BORDER))).append(" · ");
			}
			meta.append(NpcScreenText.count(this.sequence.stepCount(), "npcplayers.common.steps")).append(" · ")
					.append(NpcScreenText.repeatText(this.sequence.repeat(), this.sequence.times()));
			if (this.isRunning(summary)) {
				boolean paused = "paused".equals(summary.state());
				meta.append(" · ").append(Component.translatable(paused ? "npcplayers.screen.sequences.paused"
						: "npcplayers.screen.sequences.running")
						.withStyle(style -> style.withColor(paused ? UiColors.PAUSED : UiColors.RUNNING)));
			}
			int metaWidth = width - 16 - 4;
			graphics.text(font, font.width(meta) > metaWidth ? UiDraw.ellipsize(font, meta, metaWidth) : meta, nameX,
					y + 19, UiColors.TEXT_SECONDARY);

			if (showButtons) {
				this.updateButtons(summary);
				int bx = x + width - 3 - buttonsWidth;
				for (Button button : this.buttons) {
					button.setX(bx);
					button.setY(y + 2);
					button.extractRenderState(graphics, mouseX, mouseY, a);
					bx += ICON_SIZE + ICON_GAP;
				}
			}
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
