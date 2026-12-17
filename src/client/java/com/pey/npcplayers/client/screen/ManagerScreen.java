package com.pey.npcplayers.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.store.NpcJson;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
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
	private int separatorY;
	private int kv1Y;
	private int kv2Y;
	private int actions1Y;
	private int actions2Y;
	private int deleteY;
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
	private @Nullable PendingOpen pendingOpen;
	private @Nullable String pendingSelection;

	private @Nullable Button runButton;
	private @Nullable Button cancelButton;
	private @Nullable Button editButton;
	private @Nullable Button sequenceButton;
	private @Nullable Button inventoryButton;
	private @Nullable Button duplicateButton;
	private @Nullable Button exportButton;
	private @Nullable Button deleteButton;
	private @Nullable Button spawnButton;
	private @Nullable Button despawnButton;

	private enum PendingOpen {
		EDIT,
		SEQUENCE
	}

	public ManagerScreen() {
		super(Component.translatable("npcplayers.screen.manager.title"), null);
	}

	@Override
	protected void build() {
		NpcListData data = ClientNpcState.list();
		this.hadData = data != null && !data.npcs().isEmpty();
		this.runButton = null;
		this.cancelButton = null;
		this.editButton = null;
		this.sequenceButton = null;
		this.inventoryButton = null;
		this.duplicateButton = null;
		this.exportButton = null;
		this.deleteButton = null;
		this.spawnButton = null;
		this.despawnButton = null;
		this.listWidget = null;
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

		// Botones bajo la lista; el panel translúcido ocupa el hueco superior.
		int leftButtonY = this.bottom - 20;
		int panelBottom = leftButtonY - 4;
		this.panelHeight = Math.max(40, panelBottom - this.top);
		int listX = area.x();
		int listY = this.top + 4;
		int listHeight = Math.max(20, this.panelHeight - 8);
		this.listWidget = new NpcListWidget(this.minecraft, this.listWidth, listHeight, listY, ROW_HEIGHT);
		this.listWidget.updateSizeAndPosition(this.listWidth, listHeight, listX, listY);
		this.addRenderableWidget(this.listWidget);

		boolean compact = area.height() < 196;
		this.spawnWidth = 75;
		this.spawnY = this.top;
		this.titleY = this.top;
		if (compact) {
			this.statusY = this.top + 21;
			this.loopY = this.top + 31;
			this.progressY = this.top + 44;
			this.runY = this.top + 50;
			this.separatorY = this.top + 74;
			this.kv1Y = this.top + 78;
			this.kv2Y = this.top + 89;
			this.actions1Y = this.top + 102;
			this.actions2Y = this.top + 125;
			this.deleteY = this.top + 148;
		} else {
			this.statusY = this.top + 25;
			this.loopY = this.top + 36;
			this.progressY = this.top + 50;
			this.runY = this.top + 59;
			this.separatorY = this.top + 85;
			this.kv1Y = this.top + 90;
			this.kv2Y = this.top + 101;
			this.actions1Y = this.top + 116;
			this.actions2Y = this.top + 141;
			this.deleteY = this.top + 166;
		}

		int spawnX = this.detailX + this.detailWidth - this.spawnWidth;
		this.spawnButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.spawn"), button -> this.spawnSelected())
				.bounds(spawnX, this.spawnY, this.spawnWidth, 20)
				.build());
		this.despawnButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.despawn"), button -> this.despawnSelected())
				.bounds(spawnX, this.spawnY, this.spawnWidth, 20)
				.build());

		int runWidth = UiLayout.buttonWidth(this.detailWidth, 2, GAP);
		this.runButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.start"), button -> this.runAction())
				.bounds(this.detailX, this.runY, runWidth, 20)
				.build());
		this.cancelButton = this.addRenderableWidget(Button.builder(cancelLabel(), button -> this.control("cancel"))
				.bounds(this.detailX + runWidth + GAP, this.runY, runWidth, 20)
				.build());

		int row1Width = UiLayout.buttonWidth(this.detailWidth, 2, GAP);
		this.editButton = this.npcButton(this.detailX, this.actions1Y, row1Width, 0,
				"npcplayers.screen.manager.edit", this::editSelected);
		this.sequenceButton = this.npcButton(this.detailX, this.actions1Y, row1Width, 1,
				"npcplayers.screen.manager.sequence", this::sequenceSelected);
		// Si tres botones por fila no caben (ventana estrecha), Exportar pasa a la fila de Borrar
		int row2Width = UiLayout.buttonWidth(this.detailWidth, 3, GAP);
		boolean narrow = row2Width < 64;
		if (narrow) {
			row2Width = row1Width;
		}
		this.inventoryButton = this.npcButton(this.detailX, this.actions2Y, row2Width, 0,
				"npcplayers.screen.manager.inventory", this::inventorySelected);
		this.duplicateButton = this.npcButton(this.detailX, this.actions2Y, row2Width, 1,
				"npcplayers.screen.manager.duplicate", this::duplicateSelected);
		this.exportButton = narrow
				? this.npcButton(this.detailX, this.deleteY, row1Width, 0, "npcplayers.screen.manager.export", this::exportSelected)
				: this.npcButton(this.detailX, this.actions2Y, row2Width, 2, "npcplayers.screen.manager.export", this::exportSelected);
		int deleteWidth = narrow ? row1Width : Math.min(144, Math.max(90, this.detailWidth * 65 / 100));
		this.deleteButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.delete").append("…")
						.withStyle(ChatFormatting.RED),
				button -> this.deleteSelected())
				.bounds(this.detailX + this.detailWidth - deleteWidth, this.deleteY, deleteWidth, 20)
				.build());

		int leftWidth = UiLayout.buttonWidth(this.listWidth, 2, GAP);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.new"),
				button -> this.minecraft.gui.setScreen(new NpcEditScreen(this, null)))
				.bounds(area.x(), leftButtonY, leftWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.import"),
				button -> this.minecraft.gui.setScreen(new ImportScreen(this)))
				.bounds(area.x() + leftWidth + GAP, leftButtonY, leftWidth, 20)
				.build());
		this.addFooter(area);

		this.refreshList(data);
		this.updateButtons(data);
	}

	private static Component cancelLabel() {
		return Component.literal("■ ").append(Component.translatable("npcplayers.screen.manager.cancel_run.short"));
	}

	private static Component startLabel() {
		return Component.translatable("npcplayers.screen.manager.start").copy().append(" ▶");
	}

	private static Component pauseLabel() {
		return Component.literal("❚❚ ").append(Component.translatable("npcplayers.screen.manager.pause"));
	}

	private static Component resumeLabel() {
		return Component.literal("▶ ").append(Component.translatable("npcplayers.screen.manager.resume"));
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
			this.control("start");
		}
	}

	private Button npcButton(int x, int y, int width, int column, String key, Runnable action) {
		return this.addRenderableWidget(Button.builder(Component.translatable(key), button -> action.run())
				.bounds(x + column * (width + GAP), y, width, 20)
				.build());
	}

	private void addFooter(UiLayout.Area area) {
		int footerY = UiLayout.footerY(this.height);
		int width = Math.min(120, Math.max(96, (area.width() - 8) / 4));
		int total = width * 2 + 8;
		int x = area.x() + (area.width() - total) / 2;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.config"),
				button -> this.minecraft.gui.setScreen(new ConfigScreen(this)))
				.bounds(x, footerY, width, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.onClose())
				.bounds(x + width + 8, footerY, width, 20)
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
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, () -> {
			});
		}
		if (this.checkPendingDetail()) {
			return;
		}
		// Vuelta del inventario abierto desde el diálogo de borrar, con el resumen ya actualizado.
		NpcSummary deleteReturn = ClientNpcState.takeDeleteReturn();
		if (deleteReturn != null) {
			this.selectNpc(deleteReturn.name());
			this.minecraft.gui.setScreen(new ConfirmDeleteScreen(this, deleteReturn));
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
		int steps = exists ? summary.stepCount() : 0;

		if (this.runButton != null) {
			if (running) {
				this.runButton.setMessage(pauseLabel());
				this.runButton.active = true;
			} else if (paused) {
				this.runButton.setMessage(resumeLabel());
				this.runButton.active = true;
			} else {
				this.runButton.setMessage(startLabel());
				this.runButton.active = exists && steps > 0 && (online || summary.position() != null);
			}
		}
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
			this.requestDetail(summary.name(), PendingOpen.EDIT);
		}
	}

	private void sequenceSelected() {
		NpcSummary summary = this.selected();
		if (summary != null) {
			this.requestDetail(summary.name(), PendingOpen.SEQUENCE);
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

	private void requestDetail(String name, PendingOpen open) {
		this.clearErrors();
		ClientNpcState.clearDetail();
		this.detailRequestId = ClientNet.requestDetail(name);
		this.detailTarget = name;
		this.pendingOpen = open;
	}

	private boolean checkPendingDetail() {
		if (this.detailRequestId == null || this.detailTarget == null) {
			return false;
		}
		ClientNpcState.ResultView error = ClientNpcState.result(this.detailRequestId);
		if (error != null) {
			this.detailRequestId = null;
			this.detailTarget = null;
			this.pendingOpen = null;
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
		PendingOpen open = this.pendingOpen;
		this.detailRequestId = null;
		this.detailTarget = null;
		this.pendingOpen = null;
		NpcSummary summary = this.selected();
		if (open == PendingOpen.EDIT) {
			this.minecraft.gui.setScreen(new NpcEditScreen(this, definition));
			return true;
		}
		if (open == PendingOpen.SEQUENCE) {
			this.minecraft.gui.setScreen(new SequenceEditorScreen(this, definition, summary, null));
			return true;
		}
		return false;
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
		if (running || paused) {
			Component repeat = repeatText(summary.repeat(), summary.times());
			Component loop = Component.translatable("npcplayers.screen.manager.detail.loop", summary.loop() + 1,
					repeat);
			graphics.text(this.font, UiDraw.ellipsize(this.font, loop, this.detailWidth), this.detailX, this.loopY,
					UiColors.TEXT_SECONDARY);
		}
		if ((running || paused) && summary.stepCount() > 0) {
			this.drawProgress(graphics, summary, this.detailX, this.progressY, this.detailWidth);
		}

		UiDraw.separator(graphics, this.detailX, this.separatorY, this.detailWidth);
		Component position = summary.position() == null
				? Component.translatable("npcplayers.screen.manager.detail.no_position")
				: NpcScreenText.positionShort(summary.position());
		Component repeat = repeatText(summary.repeat(), summary.times());
		Component sequenceText = Component.translatable("npcplayers.screen.manager.detail.sequence_value",
				NpcScreenText.count(summary.stepCount(), "npcplayers.common.steps"), repeat);
		Component positionLabel = Component.translatable("npcplayers.screen.manager.kv.position");
		Component sequenceLabel = Component.translatable("npcplayers.screen.manager.section.sequence");
		int labelColumn = Math.max(this.font.width(positionLabel), this.font.width(sequenceLabel)) + 6;
		int valueWidth = Math.max(20, this.detailWidth - labelColumn);
		graphics.text(this.font, positionLabel, this.detailX, this.kv1Y, UiColors.LABEL);
		graphics.text(this.font, UiDraw.ellipsize(this.font, position, valueWidth), this.detailX + labelColumn,
				this.kv1Y, UiColors.TEXT);
		graphics.text(this.font, sequenceLabel, this.detailX, this.kv2Y, UiColors.LABEL);
		graphics.text(this.font, UiDraw.ellipsize(this.font, sequenceText, valueWidth),
				this.detailX + labelColumn, this.kv2Y, UiColors.TEXT);
	}

	private void drawDetailTitle(GuiGraphicsExtractor graphics, Component prefixPart, Component namePart, int x,
			int y, int maxWidth) {
		Component full = Component.empty().append(prefixPart).append(namePart);
		// En columnas anchas siempre va grande (recortando con «…»); en las muy estrechas cabe a tamaño normal.
		float scale = this.font.width(full) * 1.5F <= maxWidth || maxWidth >= 110 ? 1.5F : 1.0F;
		Component line = UiDraw.twoPartLine(this.font, prefixPart, namePart, Math.max(1, (int) (maxWidth / scale)));
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		graphics.text(this.font, line, 0, 0, UiColors.TEXT);
		graphics.pose().popMatrix();
	}

	private void drawProgress(GuiGraphicsExtractor graphics, NpcSummary summary, int x, int y, int width) {
		int segments = summary.stepCount();
		int current = Math.max(0, Math.min(segments - 1, summary.stepIndex()));
		int gap = segments * 3 <= width ? 2 : 0;
		for (int i = 0; i < segments; i++) {
			int x0 = x + (int) ((long) i * width / segments);
			int x1 = x + (int) ((long) (i + 1) * width / segments) - gap;
			if (x1 <= x0) {
				x1 = x0 + 1;
			}
			int color = i < current ? UiColors.RUNNING : i == current ? PROGRESS_CURRENT : PROGRESS_REST;
			graphics.fill(x0, y, x1, y + 4, color);
		}
	}

	private static Component repeatText(String repeat, int times) {
		if ("times".equals(repeat)) {
			return NpcScreenText.repeatSummary(RepeatMode.TIMES, times);
		}
		if ("forever".equals(repeat)) {
			return Component.translatable(NpcScreenText.repeatSummaryKey(RepeatMode.FOREVER));
		}
		return Component.translatable(NpcScreenText.repeatSummaryKey(RepeatMode.ONCE));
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
