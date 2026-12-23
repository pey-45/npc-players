package com.pey.npcplayers.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.net.ClientNpcState.SequenceSummary;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.store.NpcJson;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/** Gestor de NPCs: lista a la izquierda y detalle del seleccionado a la derecha. */
public final class ManagerScreen extends NpcScreen {
	private static final int ROW_HEIGHT = 25;
	private static final int GAP = 4;
	private static final int COLUMN_GAP = 8;
	private static final int PROGRESS_CURRENT = 0xFFC9F5BF;
	private static final int PROGRESS_REST = 0x2EFFFFFF;

	private @Nullable NpcListWidget listWidget;
	private String selectedName = "";
	private String prefix = "";
	private String color = "aqua";
	private boolean hadData;
	private int listWidth;
	private int detailX;
	private int detailWidth;
	private int top;
	private int bottom;
	private int panelHeight;
	private int titleY;
	private int statusY;
	private int loopY;
	private int progressY;
	private int runY;
	private int selectorY;
	private int separatorY;
	private int kv1Y;
	private int actions1Y;
	private int actions2Y;
	private int actions3Y;
	private int spawnY;
	private int spawnWidth;
	private int emptyCenterX;
	private int emptyIconY;
	private int emptyTitleY;
	private int emptyHintY;
	private int emptyHintWidth;
	private int emptyButtonY;

	private @Nullable String detailRequestId;
	private @Nullable String detailTarget;
	/** Guardados de secuencias de las pantallas abiertas desde aquí. */
	private final SaveTracker saves = new SaveTracker();
	private final PendingSelect select = new PendingSelect();
	private @Nullable AbstractWidget selector;
	/** NPC y nombres que ofrece el selector; si cambian se crea otro. */
	private @Nullable String selectorKey;
	private @Nullable String pendingSelection;

	private @Nullable Button runButton;
	private @Nullable Button skipButton;
	private @Nullable Button cancelButton;
	/** Los símbolos de la fila de ejecución se quitan si no caben. */
	private boolean runSymbols = true;
	private @Nullable Button editButton;
	private @Nullable Button sequenceButton;
	private @Nullable Button inventoryButton;
	private @Nullable Button duplicateButton;
	private @Nullable Button exportButton;
	private @Nullable Button deleteButton;
	private @Nullable Button spawnButton;
	private @Nullable Button despawnButton;

	public ManagerScreen() {
		super(Component.translatable("npcplayers.screen.manager.title"), null);
	}

	@Override
	protected void build() {
		NpcListData data = ClientNpcState.list();
		this.hadData = data != null && !data.npcs().isEmpty();
		this.runButton = null;
		this.skipButton = null;
		this.cancelButton = null;
		this.editButton = null;
		this.sequenceButton = null;
		this.inventoryButton = null;
		this.duplicateButton = null;
		this.exportButton = null;
		this.deleteButton = null;
		this.spawnButton = null;
		this.despawnButton = null;
		this.selector = null;
		this.selectorKey = null;
		this.listWidget = null;
		this.saves.poll();
		if (data != null) {
			this.prefix = data.config().prefix();
			this.color = data.config().color();
		}
		if (this.hadData) {
			this.buildFull(data);
		} else {
			this.buildEmpty();
		}
	}

	private void buildFull(NpcListData data) {
		UiLayout.Area area = this.content(UiLayout.WIDE_WIDTH);
		this.listWidth = Math.max(136, Math.min(150, area.width() * 40 / 100));
		this.top = area.y();
		this.bottom = area.bottom();
		this.detailX = area.x() + this.listWidth + COLUMN_GAP;
		this.detailWidth = area.width() - this.listWidth - COLUMN_GAP;

		// Rejilla: lista a la izquierda y detalle en dos medias columnas iguales, pegado arriba.
		// La fila inferior reparte Nuevo|Importar y Configuración|Cerrar.
		int footerY = UiLayout.footerY(this.height);
		boolean compact = this.top + 194 > this.bottom - 6;
		int[] rows = compact
				? new int[] {22, 32, 42, 47, 69, 91, 93, 104, 126, 148}
				: new int[] {26, 37, 50, 58, 81, 107, 113, 126, 150, 174};
		this.titleY = this.top + 6;
		this.spawnY = this.top;
		this.statusY = this.top + rows[0];
		this.loopY = this.top + rows[1];
		this.progressY = this.top + rows[2];
		this.selectorY = this.top + rows[3];
		this.runY = this.top + rows[4];
		this.separatorY = this.top + rows[5];
		this.kv1Y = this.top + rows[6];
		this.actions1Y = this.top + rows[7];
		this.actions2Y = this.top + rows[8];
		this.actions3Y = this.top + rows[9];
		// La lista llega hasta la fila inferior, para que Nuevo|Importar cuelguen de ella a cualquier altura
		this.panelHeight = footerY - GAP - this.top;

		int listX = area.x();
		int listY = this.top + 4;
		int listHeight = Math.max(20, this.panelHeight - 8);
		this.listWidget = new NpcListWidget(this.minecraft, this.listWidth, listHeight, listY, ROW_HEIGHT);
		this.listWidget.updateSizeAndPosition(this.listWidth, listHeight, listX, listY);
		this.addRenderableWidget(this.listWidget);

		int half = UiLayout.buttonWidth(this.detailWidth, 2, GAP);
		this.spawnWidth = half;
		int rightX = this.detailX + half + GAP;
		this.spawnButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.spawn"), button -> this.spawnSelected())
				.bounds(rightX, this.spawnY, half, 20)
				.build());
		this.despawnButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.despawn"), button -> this.despawnSelected())
				.bounds(rightX, this.spawnY, half, 20)
				.build());

		int[] runWidths = this.runRowWidths();
		int skipX = this.detailX + runWidths[0] + GAP;
		this.runButton = this.addRenderableWidget(Button.builder(this.startLabel(), button -> this.runAction())
				.bounds(this.detailX, this.runY, runWidths[0], 20)
				.build());
		this.skipButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.skip"), button -> this.control("skip"))
				.bounds(skipX, this.runY, runWidths[1], 20)
				.tooltip(Tooltip.create(Component.translatable("npcplayers.screen.manager.skip.tooltip")))
				.build());
		this.cancelButton = this.addRenderableWidget(Button.builder(this.cancelLabel(), button -> this.control("cancel"))
				.bounds(skipX + runWidths[1] + GAP, this.runY, runWidths[2], 20)
				.build());
		this.editButton = this.npcButton(this.detailX, this.actions1Y, half, 0,
				Component.translatable("npcplayers.screen.manager.edit"), this::editSelected);
		this.sequenceButton = this.npcButton(this.detailX, this.actions1Y, half, 1,
				Component.translatable("npcplayers.screen.manager.sequence"), this::sequenceSelected);
		this.inventoryButton = this.npcButton(this.detailX, this.actions2Y, half, 0,
				Component.translatable("npcplayers.screen.manager.inventory"), this::inventorySelected);
		this.duplicateButton = this.npcButton(this.detailX, this.actions2Y, half, 1,
				Component.translatable("npcplayers.screen.manager.duplicate"), this::duplicateSelected);
		this.exportButton = this.npcButton(this.detailX, this.actions3Y, half, 0,
				Component.translatable("npcplayers.screen.manager.export"), this::exportSelected);
		this.deleteButton = this.npcButton(this.detailX, this.actions3Y, half, 1,
				Component.translatable("npcplayers.screen.manager.delete").append("…").withStyle(ChatFormatting.RED),
				this::deleteSelected);

		int leftWidth = UiLayout.buttonWidth(this.listWidth, 2, GAP);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.new"),
				button -> this.minecraft.gui.setScreen(new NpcEditScreen(this, null)))
				.bounds(area.x(), footerY, leftWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.import"),
				button -> this.minecraft.gui.setScreen(new ImportScreen(this)))
				.bounds(area.x() + leftWidth + GAP, footerY, leftWidth, 20)
				.build());
		this.addFooterButtons(this.detailX, half, footerY);

		this.refreshList(data);
		this.updateButtons(data);
	}

	/**
	 * Anchos de Iniciar/Pausar/Reanudar, Siguiente y Cancelar: tercios si todo cabe; si no, según el texto. El
	 * primero cuenta con su etiqueta más larga para que nada se mueva al cambiar de estado.
	 */
	private int[] runRowWidths() {
		int available = this.detailWidth - GAP * 2;
		this.runSymbols = true;
		int[] need = this.runTextWidths();
		if (need[0] + need[1] + need[2] > available) {
			this.runSymbols = false;
			need = this.runTextWidths();
		}
		int third = available / 3;
		if (need[0] <= third && need[1] <= third && need[2] <= third) {
			return new int[] {third, third, available - third * 2};
		}
		int spare = (available - need[0] - need[1] - need[2]) / 3;
		return new int[] {need[0] + spare, need[1] + spare, available - need[0] - need[1] - spare * 2};
	}

	private int[] runTextWidths() {
		// 4 px: el margen que un botón deja a su texto antes de desplazarlo
		int first = Math.max(this.font.width(this.startLabel()),
				Math.max(this.font.width(this.pauseLabel()), this.font.width(this.resumeLabel())));
		return new int[] {first + 4,
				this.font.width(Component.translatable("npcplayers.screen.manager.skip")) + 4,
				this.font.width(this.cancelLabel()) + 4};
	}

	private Component runLabel(String symbol, String key) {
		Component text = Component.translatable(key);
		return this.runSymbols ? Component.literal(symbol).append(text) : text;
	}

	private Component cancelLabel() {
		return this.runLabel("■ ", "npcplayers.screen.manager.cancel_run.short");
	}

	private Component startLabel() {
		return this.runLabel("▶ ", "npcplayers.screen.manager.start");
	}

	private Component pauseLabel() {
		return this.runLabel("❚❚ ", "npcplayers.screen.manager.pause");
	}

	private Component resumeLabel() {
		return this.runLabel("▶ ", "npcplayers.screen.manager.resume");
	}

	private void runAction() {
		NpcSummary summary = this.selected();
		if (summary == null) {
			return;
		}
		boolean online = summary.online();
		if (online && "running".equals(summary.state())) {
			this.control("pause");
		} else if (online && "paused".equals(summary.state())) {
			this.control("resume");
		} else {
			this.clearErrors();
			this.trackRequest(ClientNet.control(summary.name(), "start", this.shownSequence(summary)));
		}
	}

	private Button npcButton(int x, int y, int width, int column, Component label, Runnable action) {
		return this.addRenderableWidget(Button.builder(label, button -> action.run())
				.bounds(x + column * (width + GAP), y, width, 20)
				.build());
	}

	private void addFooter(UiLayout.Area area) {
		int width = Math.min(120, Math.max(96, (area.width() - 8) / 4));
		int total = width * 2 + 8;
		this.addFooterButtons(area.x() + (area.width() - total) / 2, width, UiLayout.footerY(this.height));
	}

	private void addFooterButtons(int x, int width, int footerY) {
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.config"),
				button -> this.minecraft.gui.setScreen(new ConfigScreen(this)))
				.bounds(x, footerY, width, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.onClose())
				.bounds(x + width + GAP, footerY, width, 20)
				.build());
	}

	private void buildEmpty() {
		UiLayout.Area area = this.content(UiLayout.FORM_WIDTH);
		this.emptyCenterX = area.x() + area.width() / 2;
		this.emptyHintWidth = Math.max(40, area.width() - 8);
		Component hint = Component.translatable("npcplayers.screen.manager.empty_hint");
		int hintHeight = UiDraw.wrappedHeight(this.font, hint, this.emptyHintWidth);
		int total = 44 + 8 + 14 + 6 + hintHeight + 14 + 20;
		int startY = area.y() + Math.max(6, (area.height() - total) / 2);
		this.emptyIconY = startY;
		this.emptyTitleY = startY + 44 + 8;
		this.emptyHintY = this.emptyTitleY + 14 + 6;
		this.emptyButtonY = this.emptyHintY + hintHeight + 14;
		if (this.emptyButtonY + 20 > area.bottom()) {
			this.emptyButtonY = area.bottom() - 20;
		}
		int buttonWidth = UiLayout.buttonWidth(area.width(), 2, 8);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.new"),
				button -> this.minecraft.gui.setScreen(new NpcEditScreen(this, null)))
				.bounds(area.x(), this.emptyButtonY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.import_template"),
				button -> this.minecraft.gui.setScreen(new ImportScreen(this)))
				.bounds(area.x() + buttonWidth + 8, this.emptyButtonY, buttonWidth, 20)
				.build());
		this.addFooter(area);
	}

	@Override
	protected void refresh() {
		this.saves.poll();
		List<FieldError> rejected = this.select.poll();
		if (rejected != null) {
			this.showErrors(rejected);
		}
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, () -> {
			});
		}
		if (this.checkPendingDetail()) {
			return;
		}
		NpcListData data = ClientNpcState.list();
		boolean hasData = data != null && !data.npcs().isEmpty();
		if (hasData != this.hadData) {
			this.rebuildWidgets();
			return;
		}
		if (!hasData) {
			return;
		}
		this.prefix = data.config().prefix();
		this.color = data.config().color();
		this.refreshList(data);
		this.updateButtons(data);
	}

	private void refreshList(NpcListData data) {
		if (this.listWidget == null) {
			return;
		}
		this.listWidget.setSummaries(data.npcs());
		if (this.pendingSelection != null) {
			if (exists(data, this.pendingSelection)) {
				this.selectedName = this.pendingSelection;
				this.pendingSelection = null;
			} else {
				// Todavía no ha llegado el NPC nuevo: no cambies la selección.
				this.listWidget.select(this.selectedName);
				return;
			}
		}
		boolean found = exists(data, this.selectedName);
		if (!found) {
			this.selectedName = data.npcs().isEmpty() ? "" : data.npcs().getFirst().name();
		}
		this.listWidget.select(this.selectedName);
	}

	private static boolean exists(NpcListData data, String name) {
		for (NpcSummary summary : data.npcs()) {
			if (summary.name().equals(name)) {
				return true;
			}
		}
		return false;
	}

	/** Selecciona un NPC aunque todavía no haya llegado en la lista (tras crearlo o renombrarlo). */
	void selectNpc(String name) {
		if (name == null || name.isEmpty()) {
			return;
		}
		this.pendingSelection = name;
		NpcListData data = ClientNpcState.list();
		if (data != null && exists(data, name)) {
			this.selectedName = name;
			this.pendingSelection = null;
		}
		if (this.listWidget != null) {
			this.listWidget.select(this.selectedName);
		}
		if (data != null) {
			this.updateButtons(data);
		}
	}

	/** Recalcula los botones con el estado actual (por ejemplo al cambiar de NPC en la lista). */
	private void updateButtons() {
		NpcListData data = ClientNpcState.list();
		if (data != null) {
			this.updateButtons(data);
		}
	}

	private void updateButtons(NpcListData data) {
		NpcSummary summary = this.selected(data);
		boolean exists = summary != null;
		boolean online = exists && summary.online();
		String state = exists ? summary.state() : "stopped";
		boolean running = online && "running".equals(state);
		boolean paused = online && "paused".equals(state);
		int steps = exists ? this.shownStepCount(summary) : 0;
		this.updateSelector(summary);

		if (this.runButton != null) {
			if (running) {
				this.runButton.setMessage(this.pauseLabel());
				this.runButton.active = true;
			} else if (paused) {
				this.runButton.setMessage(this.resumeLabel());
				this.runButton.active = true;
			} else {
				this.runButton.setMessage(this.startLabel());
				this.runButton.active = exists && steps > 0 && (online || summary.position() != null);
			}
		}
		this.setActive(this.skipButton, running || paused);
		this.setActive(this.cancelButton, running || paused);
		this.setActive(this.editButton, exists);
		this.setActive(this.sequenceButton, exists);
		this.setActive(this.duplicateButton, exists);
		this.setActive(this.exportButton, exists);
		this.setActive(this.deleteButton, exists);
		this.setActive(this.inventoryButton, online);
		this.setActive(this.despawnButton, online);
		this.setActive(this.spawnButton, exists && !online && summary.position() != null);

		if (this.inventoryButton != null) {
			this.inventoryButton.setTooltip(online ? null
					: Tooltip.create(Component.translatable("npcplayers.screen.manager.inventory.tooltip")));
		}
		if (this.spawnButton != null) {
			this.spawnButton.setTooltip(exists && summary.position() == null
					? Tooltip.create(Component.translatable("npcplayers.screen.manager.spawn.no_position"))
					: null);
		}
		if (this.spawnButton != null) {
			this.spawnButton.visible = !online;
			this.despawnButton.visible = online;
		}
	}

	/** La que se está ejecutando o, si no hay, la elegida; vacío si no tiene ninguna. */
	private String shownSequence(NpcSummary summary) {
		return summary.running().isEmpty() ? this.select.selected(summary) : summary.running();
	}

	private @Nullable SequenceSummary sequenceSummary(NpcSummary summary) {
		String shown = this.shownSequence(summary);
		for (SequenceSummary sequence : summary.sequences()) {
			if (sequence.name().equalsIgnoreCase(shown)) {
				return sequence;
			}
		}
		return null;
	}

	/** En marcha manda la copia que se ejecuta; parado, la secuencia que se muestra. */
	private int shownStepCount(NpcSummary summary) {
		if (!summary.running().isEmpty()) {
			return summary.stepCount();
		}
		SequenceSummary sequence = this.sequenceSummary(summary);
		return sequence == null ? 0 : sequence.stepCount();
	}

	/** Selector de la secuencia que ejecuta «Iniciar»: clic avanza; Mayús o la rueda, atrás. */
	private void updateSelector(@Nullable NpcSummary summary) {
		List<String> names = summary == null ? List.of()
				: summary.sequences().stream().map(SequenceSummary::name).toList();
		String key = (summary == null ? "" : summary.name()) + "\n" + String.join("\n", names);
		SequenceSummary shown = summary == null ? null : this.sequenceSummary(summary);
		if (!key.equals(this.selectorKey)) {
			if (this.selector != null) {
				this.removeWidget(this.selector);
			}
			this.selectorKey = key;
			this.selector = this.addRenderableWidget(shown == null
					? Button.builder(Component.translatable("npcplayers.screen.manager.no_sequences"), button -> {
					}).bounds(this.detailX, this.selectorY, this.detailWidth, 20).build()
					: this.sequenceCycle(names, shown.name()));
		}
		if (shown == null) {
			this.selector.active = false;
			return;
		}
		@SuppressWarnings("unchecked")
		CycleButton<String> cycle = (CycleButton<String>) this.selector;
		if (!cycle.getValue().equals(shown.name())) {
			cycle.setValue(shown.name());
		}
		cycle.active = summary.running().isEmpty();
		MutableComponent tooltip = Component.literal(shown.name());
		if (!cycle.active) {
			tooltip.append("\n").append(Component.translatable("npcplayers.screen.manager.selector_running"));
		}
		cycle.setTooltip(Tooltip.create(tooltip));
	}

	private CycleButton<String> sequenceCycle(List<String> names, String value) {
		Component label = Component.translatable("npcplayers.screen.manager.section.sequence");
		int valueWidth = this.detailWidth - 8 - this.font.width(label) - this.font.width(": ");
		return CycleButton.<String>builder(
				name -> Component.literal(UiDraw.ellipsize(this.font, name, valueWidth)), value)
				.withValues(names)
				.create(this.detailX, this.selectorY, this.detailWidth, 20, label, (button, name) -> {
					NpcSummary summary = this.selected();
					if (summary != null) {
						this.clearErrors();
						this.select.choose(summary.name(), name);
						this.updateButtons();
					}
				});
	}

	private void setActive(@Nullable Button button, boolean active) {
		if (button != null) {
			button.active = active;
		}
	}

	private @Nullable NpcSummary selected(NpcListData data) {
		for (NpcSummary summary : data.npcs()) {
			if (summary.name().equals(this.selectedName)) {
				return summary;
			}
		}
		return null;
	}

	private @Nullable NpcSummary selected() {
		NpcListData data = ClientNpcState.list();
		return data == null ? null : this.selected(data);
	}

	private void control(String op) {
		NpcSummary summary = this.selected();
		if (summary == null) {
			return;
		}
		this.clearErrors();
		this.trackRequest(ClientNet.control(summary.name(), op));
	}

	private void spawnSelected() {
		NpcSummary summary = this.selected();
		if (summary != null) {
			this.minecraft.gui.setScreen(new SpawnDialogScreen(this, summary));
		}
	}

	private void despawnSelected() {
		NpcSummary summary = this.selected();
		if (summary == null) {
			return;
		}
		this.clearErrors();
		this.trackRequest(ClientNet.despawnNpc(summary.name()));
	}

	private void inventorySelected() {
		NpcSummary summary = this.selected();
		if (summary == null || !summary.online()) {
			return;
		}
		this.clearErrors();
		ClientNet.closeManager();
		this.trackRequest(ClientNet.openInventory(summary.name()));
	}

	private void editSelected() {
		NpcSummary summary = this.selected();
		if (summary != null) {
			this.requestDetail(summary.name());
		}
	}

	private void sequenceSelected() {
		NpcSummary summary = this.selected();
		if (summary != null) {
			this.clearErrors();
			this.minecraft.gui.setScreen(new SequencesScreen(this, summary.name(), this.saves));
		}
	}

	private void duplicateSelected() {
		NpcSummary summary = this.selected();
		if (summary != null) {
			this.minecraft.gui.setScreen(new DuplicateScreen(this, summary.name()));
		}
	}

	private void exportSelected() {
		NpcSummary summary = this.selected();
		if (summary != null) {
			this.minecraft.gui.setScreen(new ExportScreen(this, summary.name()));
		}
	}

	private void deleteSelected() {
		NpcSummary summary = this.selected();
		if (summary != null) {
			this.minecraft.gui.setScreen(new ConfirmDeleteScreen(this, summary));
		}
	}

	private void requestDetail(String name) {
		this.clearErrors();
		ClientNpcState.clearDetail();
		this.detailRequestId = ClientNet.requestDetail(name);
		this.detailTarget = name;
	}

	private boolean checkPendingDetail() {
		if (this.detailRequestId == null || this.detailTarget == null) {
			return false;
		}
		ClientNpcState.ResultView error = ClientNpcState.result(this.detailRequestId);
		if (error != null) {
			this.detailRequestId = null;
			this.detailTarget = null;
			this.showErrors(error.errors());
			return false;
		}
		String json = ClientNpcState.detailDefinitionJson();
		if (json == null || json.isEmpty()) {
			return false;
		}
		NpcDefinition definition = parseDefinition(json);
		if (definition == null || !definition.name().equals(this.detailTarget)) {
			return false;
		}
		this.detailRequestId = null;
		this.detailTarget = null;
		this.minecraft.gui.setScreen(new NpcEditScreen(this, definition));
		return true;
	}

	private static @Nullable NpcDefinition parseDefinition(String json) {
		try {
			JsonElement element = JsonParser.parseString(json);
			return element.isJsonObject() ? NpcJson.fromJson(element.getAsJsonObject()) : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	@Override
	public void onClose() {
		ClientNet.closeManager();
		super.onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		NpcListData data = ClientNpcState.list();
		boolean hasData = data != null && !data.npcs().isEmpty();
		UiLayout.Area area = hasData ? this.content(UiLayout.WIDE_WIDTH) : this.content(UiLayout.FORM_WIDTH);
		if (hasData) {
			UiDraw.panel(graphics, area.x(), this.top, this.listWidth, this.panelHeight);
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
		if (data == null || data.npcs().isEmpty()) {
			this.drawHeader(graphics, this.title,
					Component.translatable("npcplayers.screen.manager.empty_count"));
			this.drawHeaderError(graphics, this.title, this.displayedError(), UiLayout.FORM_WIDTH);
			this.drawEmpty(graphics);
			return;
		}
		int online = 0;
		for (NpcSummary summary : data.npcs()) {
			if (summary.online()) {
				online++;
			}
		}
		Component summaryText = Component.translatable("npcplayers.screen.manager.summary_comma",
				NpcScreenText.count(data.npcs().size(), "npcplayers.common.npcs"),
				NpcScreenText.count(online, "npcplayers.common.online"));
		this.drawHeader(graphics, this.title, summaryText);
		this.drawHeaderError(graphics, this.title, this.displayedError(), UiLayout.WIDE_WIDTH);
		this.drawDetail(graphics, data);
	}

	/** Error visible en la cabecera: primero el motivo del estado y luego un fallo de acción. */
	@Nullable Component displayedError() {
		Component saveError = this.saves.errorWithName();
		if (saveError != null) {
			return saveError;
		}
		NpcListData data = ClientNpcState.list();
		NpcSummary summary = data == null ? null : this.selected(data);
		if (summary != null && !summary.error().isEmpty()) {
			return Component.translatable("npcplayers.screen.manager.detail.error",
					Component.translatable(summary.error()));
		}
		return this.generalError;
	}

	private void drawEmpty(GuiGraphicsExtractor graphics) {
		int center = this.emptyCenterX;
		int iconY = this.emptyIconY;
		graphics.fill(center - 14, iconY, center + 14, iconY + 26, 0xBF5D636E);
		graphics.fill(center - 8, iconY + 7, center - 3, iconY + 12, UiColors.GLASS);
		graphics.fill(center + 3, iconY + 7, center + 8, iconY + 12, UiColors.GLASS);
		graphics.fill(center - 18, iconY + 32, center + 18, iconY + 44, 0xBF5D636E);
		UiDraw.bigCenteredTitle(graphics, this.font, Component.translatable("npcplayers.screen.manager.empty"),
				center, this.emptyTitleY, UiColors.TEXT);
		Component hint = Component.translatable("npcplayers.screen.manager.empty_hint");
		int y = this.emptyHintY;
		for (FormattedCharSequence line : this.font.split(hint, this.emptyHintWidth)) {
			graphics.centeredText(this.font, line, center, y, UiColors.TEXT_SECONDARY);
			y += 9;
		}
	}

	private void drawDetail(GuiGraphicsExtractor graphics, NpcListData data) {
		NpcSummary summary = this.selected(data);
		if (summary == null) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.manager.no_selection"),
					this.detailX, this.top, UiColors.TEXT_SECONDARY);
			return;
		}
		boolean online = summary.online();
		boolean running = online && "running".equals(summary.state());
		boolean paused = online && "paused".equals(summary.state());
		ChatFormatting format = NpcScreenText.displayColor(this.color);
		Component prefixPart = Component.literal(this.prefix + " ")
				.withStyle(style -> style.withColor(format));
		Component namePart = Component.literal(summary.name()).withStyle(style -> style.withColor(format));
		int titleMaxWidth = Math.max(20, this.detailWidth - this.spawnWidth - 8);
		this.drawDetailTitle(graphics, prefixPart, namePart, this.detailX, this.titleY, titleMaxWidth);

		// Estado en dos líneas, sin recortar.
		int stateColor = NpcScreenText.stateColor(online, summary.state());
		Component status;
		if (running) {
			status = Component.translatable("npcplayers.command.list.state.running", summary.stepIndex() + 1,
					summary.stepCount());
		} else if (paused) {
			status = Component.literal("❚❚ ").append(Component.translatable("npcplayers.detail.status.paused",
					summary.stepIndex() + 1, summary.stepCount()));
		} else if (online) {
			status = Component.literal("■ ")
					.append(Component.translatable("npcplayers.detail.status.online"));
		} else {
			status = Component.translatable("npcplayers.state.offline");
		}
		graphics.text(this.font,
				this.font.width(status) > this.detailWidth ? UiDraw.ellipsize(this.font, status, this.detailWidth)
						: status,
				this.detailX, this.statusY, stateColor);
		SequenceSummary sequence = this.sequenceSummary(summary);
		int stepCount = this.shownStepCount(summary);
		// La segunda línea y la barra siempre ocupan su sitio, para que nada salte al cambiar de estado.
		Component loop;
		if (running || paused) {
			loop = Component.translatable("npcplayers.screen.manager.detail.loop", summary.loop() + 1,
					NpcScreenText.repeatText(summary.repeat(), summary.times()));
		} else if (sequence != null) {
			loop = Component.translatable("npcplayers.screen.manager.detail.sequence_value",
					NpcScreenText.count(stepCount, "npcplayers.common.steps"),
					NpcScreenText.repeatText(sequence.repeat(), sequence.times()));
		} else {
			loop = Component.empty();
		}
		graphics.text(this.font, UiDraw.ellipsize(this.font, loop, this.detailWidth), this.detailX, this.loopY,
				UiColors.TEXT_SECONDARY);
		if (stepCount > 0) {
			this.drawProgress(graphics, summary, stepCount, this.detailX, this.progressY, this.detailWidth,
					running || paused);
		}

		UiDraw.separator(graphics, this.detailX, this.separatorY, this.detailWidth);
		Component position = summary.position() == null
				? Component.translatable("npcplayers.screen.manager.detail.no_position")
				: NpcScreenText.positionShort(summary.position());
		Component positionLabel = Component.translatable("npcplayers.screen.manager.kv.position");
		int labelColumn = this.font.width(positionLabel) + 6;
		int valueWidth = Math.max(20, this.detailWidth - labelColumn);
		graphics.text(this.font, positionLabel, this.detailX, this.kv1Y, UiColors.LABEL);
		graphics.text(this.font, UiDraw.ellipsize(this.font, position, valueWidth), this.detailX + labelColumn,
				this.kv1Y, UiColors.TEXT);
	}

	private void drawDetailTitle(GuiGraphicsExtractor graphics, Component prefixPart, Component namePart, int x,
			int y, int maxWidth) {
		Component full = Component.empty().append(prefixPart).append(namePart);
		Component line = this.font.width(full) <= maxWidth ? full
				: UiDraw.twoPartLine(this.font, prefixPart, namePart, maxWidth);
		graphics.text(this.font, line, x, y, UiColors.TEXT);
	}

	private void drawProgress(GuiGraphicsExtractor graphics, NpcSummary summary, int segments, int x, int y,
			int width, boolean active) {
		int current = Math.max(0, Math.min(segments - 1, summary.stepIndex()));
		int gap = segments * 3 <= width ? 2 : 0;
		for (int i = 0; i < segments; i++) {
			int x0 = x + (int) ((long) i * width / segments);
			int x1 = x + (int) ((long) (i + 1) * width / segments) - gap;
			if (x1 <= x0) {
				x1 = x0 + 1;
			}
			int color = !active ? PROGRESS_REST : i < current ? UiColors.RUNNING : i == current ? PROGRESS_CURRENT : PROGRESS_REST;
			graphics.fill(x0, y, x1, y + 4, color);
		}
	}

	@Override
	protected boolean acceptsField(String field) {
		return false;
	}

	private final class NpcListWidget extends ObjectSelectionList<NpcEntry> {
		private NpcListWidget(Minecraft minecraft, int width, int height, int y, int itemHeight) {
			super(minecraft, width, height, y, itemHeight);
		}

		private void setSummaries(List<NpcSummary> summaries) {
			this.clearEntries();
			for (NpcSummary summary : summaries) {
				this.addEntry(new NpcEntry(summary));
			}
		}

		private void select(String name) {
			NpcEntry current = this.getSelected();
			if (current != null && current.summary.name().equals(name)) {
				return;
			}
			for (NpcEntry entry : this.children()) {
				if (entry.summary.name().equals(name)) {
					this.setSelected(entry);
					return;
				}
			}
		}

		@Override
		protected void extractListBackground(GuiGraphicsExtractor graphics) {
			// El panel lo pinta la pantalla.
		}

		@Override
		protected void extractListSeparators(GuiGraphicsExtractor graphics) {
		}

		@Override
		public void setSelected(@Nullable NpcEntry entry) {
			super.setSelected(entry);
			if (entry != null) {
				selectedName = entry.summary.name();
			}
			ManagerScreen.this.updateButtons();
		}

		@Override
		protected int scrollBarX() {
			// Dentro del panel de la lista, pegada a su borde derecho interior.
			return this.getRight() - this.scrollbarWidth();
		}

		@Override
		public int getRowLeft() {
			// Filas alineadas a la izquierda para que la barra no las pise.
			return this.getX() + 2;
		}

		@Override
		public int getRowWidth() {
			return Math.max(40, this.getWidth() - 10);
		}
	}

	private final class NpcEntry extends ObjectSelectionList.Entry<NpcEntry> {
		private final NpcSummary summary;

		private NpcEntry(NpcSummary summary) {
			this.summary = summary;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
			int rowX = this.getX();
			int rowY = this.getY();
			int rowWidth = this.getWidth();
			boolean selected = this == listWidget.getSelected();
			UiDraw.glassRow(graphics, rowX, rowY + 1, rowWidth, this.getHeight() - 2, selected);
			if (hovered && !selected) {
				graphics.fill(rowX, rowY + 1, rowX + rowWidth, rowY + this.getHeight() - 1, 0x14FFFFFF);
			}

			int x = rowX + 8;
			int textWidth = Math.max(1, rowWidth - 16);
			ChatFormatting format = NpcScreenText.displayColor(ManagerScreen.this.color);
			boolean offline = !this.summary.online();
			ChatFormatting nameColor = offline ? ChatFormatting.GRAY : format;
			Component state = Component.translatable(NpcScreenText.stateKey(this.summary.online(), this.summary.state()));
			String stateText = state.getString();
			int space = stateText.indexOf(' ');
			String icon = space > 0 ? stateText.substring(0, space) : stateText;
			int iconWidth = ManagerScreen.this.font.width(icon);
			int stateColor = NpcScreenText.stateColor(this.summary.online(), this.summary.state());
			graphics.text(ManagerScreen.this.font, Component.literal(icon), x + textWidth - iconWidth, rowY + 4,
					stateColor);

			String prefixText = ManagerScreen.this.prefix + " ";
			int prefixWidth = ManagerScreen.this.font.width(prefixText);
			Component prefixPart = Component.literal(prefixText).withStyle(style -> style.withColor(format));
			Component namePart = Component.literal(this.summary.name())
					.withStyle(style -> style.withColor(nameColor));
			int nameWidth = textWidth - iconWidth - 6;
			int minimum = ManagerScreen.this.font.width("abc") + ManagerScreen.this.font.width("…");
			Component line;
			if (nameWidth < prefixWidth + minimum) {
				// Sin sitio para el prefijo: el nombre manda, con al menos tres caracteres.
				line = UiDraw.ellipsizeStyled(ManagerScreen.this.font, namePart, Math.max(minimum, nameWidth));
			} else {
				line = prefixPart.copy().append(UiDraw.ellipsizeStyled(ManagerScreen.this.font, namePart,
						nameWidth - prefixWidth));
			}
			graphics.text(ManagerScreen.this.font, line, x, rowY + 4, UiColors.TEXT);

			Component subtitle;
			if ("running".equals(this.summary.state()) && this.summary.online()) {
				String step = this.summary.stepSummary().isEmpty() ? ""
						: Component.translatable(this.summary.stepSummary()).getString();
				subtitle = step.isEmpty()
						? Component.translatable("npcplayers.state.running.sub.nostep",
								this.summary.stepIndex() + 1, this.summary.stepCount())
						: Component.translatable(NpcScreenText.subtitleKey(true, "running"),
								this.summary.stepIndex() + 1, this.summary.stepCount(), step);
			} else {
				subtitle = Component.translatable(NpcScreenText.subtitleKey(this.summary.online(), this.summary.state()));
			}
			graphics.text(ManagerScreen.this.font, UiDraw.ellipsize(ManagerScreen.this.font, subtitle, textWidth),
					x, rowY + 14, stateColor);
		}

		@Override
		public Component getNarration() {
			return Component.literal(this.summary.name());
		}
	}
}
