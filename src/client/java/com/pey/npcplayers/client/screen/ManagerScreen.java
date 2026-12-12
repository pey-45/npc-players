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
import org.jspecify.annotations.Nullable;

/** Gestor de NPCs: lista a la izquierda y detalle del seleccionado a la derecha. */
public final class ManagerScreen extends NpcScreen {
	private int npcLabelY;
	private static final int ROW_HEIGHT = 40;
	private static final int GAP = 4;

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
	private boolean compact;

	private @Nullable String detailRequestId;
	private @Nullable String detailTarget;
	private @Nullable PendingOpen pendingOpen;
	private @Nullable String pendingSelection;

	private @Nullable Button startButton;
	private @Nullable Button pauseButton;
	private @Nullable Button resumeButton;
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
		this.startButton = null;
		this.pauseButton = null;
		this.resumeButton = null;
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
		UiLayout.Area area = this.content(900);
		int gap = 10;
		this.compact = area.height() < 230 || area.width() < 420;
		this.listWidth = Math.max(140, Math.min(330, area.width() * 38 / 100));
		this.top = area.y();
		this.bottom = area.bottom();
		this.detailX = area.x() + this.listWidth + gap;
		this.detailWidth = area.width() - this.listWidth - gap;

		int listHeight = this.bottom - this.top;
		this.listWidget = new NpcListWidget(this.minecraft, this.listWidth - 4, listHeight - 8, this.top + 4, ROW_HEIGHT);
		this.listWidget.updateSizeAndPosition(this.listWidth - 4, listHeight - 8, area.x() + 2, this.top + 4);
		this.addRenderableWidget(this.listWidget);

		int innerX = this.detailX + 14;
		int innerWidth = this.detailWidth - 28;
		int spawnWidth = this.compact ? Math.min(100, Math.max(70, innerWidth / 2)) : 110;
		int spawnY = this.top + (this.compact ? 8 : 12);
		this.spawnButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.spawn"), button -> this.spawnSelected())
				.bounds(this.detailX + this.detailWidth - 14 - spawnWidth, spawnY, spawnWidth, 20)
				.build());
		this.despawnButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.despawn"), button -> this.despawnSelected())
				.bounds(this.detailX + this.detailWidth - 14 - spawnWidth, spawnY, spawnWidth, 20)
				.build());

		int runY = this.top + (this.compact ? 58 : 107);
		int runButtonWidth = UiLayout.buttonWidth(innerWidth, 4, GAP);
		boolean runOneRow = runButtonWidth >= 64;
		int runRowHeight = runOneRow ? 20 : 44;
		if (runOneRow) {
			this.startButton = this.runButton(innerX, runY, runButtonWidth, "start", "npcplayers.screen.manager.start");
			this.pauseButton = this.runButton(innerX + runButtonWidth + GAP, runY, runButtonWidth, "pause",
					"npcplayers.screen.manager.pause");
			this.resumeButton = this.runButton(innerX + (runButtonWidth + GAP) * 2, runY, runButtonWidth, "resume",
					"npcplayers.screen.manager.resume");
			this.cancelButton = this.runButton(innerX + (runButtonWidth + GAP) * 3, runY, runButtonWidth, "cancel",
					"npcplayers.screen.manager.cancel_run.short");
		} else {
			int half = UiLayout.buttonWidth(innerWidth, 2, GAP);
			this.startButton = this.runButton(innerX, runY, half, "start", "npcplayers.screen.manager.start");
			this.pauseButton = this.runButton(innerX + half + GAP, runY, half, "pause",
					"npcplayers.screen.manager.pause");
			this.resumeButton = this.runButton(innerX, runY + 24, half, "resume",
					"npcplayers.screen.manager.resume");
			this.cancelButton = this.runButton(innerX + half + GAP, runY + 24, half, "cancel",
					"npcplayers.screen.manager.cancel_run.short");
		}

		int npcY = runY + runRowHeight + (this.compact ? 6 : 21);
		int npcColumns = innerWidth >= 250 ? 3 : 2;
		this.npcLabelY = npcY - (this.compact ? 11 : 13);
		int npcWidth = UiLayout.buttonWidth(innerWidth, npcColumns, GAP);
		if (npcColumns == 3) {
			this.editButton = this.npcButton(innerX, npcY, npcWidth, 0, "npcplayers.screen.manager.edit", this::editSelected);
			this.sequenceButton = this.npcButton(innerX, npcY, npcWidth, 1, "npcplayers.screen.manager.sequence",
					this::sequenceSelected);
			this.inventoryButton = this.npcButton(innerX, npcY, npcWidth, 2, "npcplayers.screen.manager.inventory",
					this::inventorySelected);
			this.duplicateButton = this.npcButton(innerX, npcY + 24, npcWidth, 0,
					"npcplayers.screen.manager.duplicate", this::duplicateSelected);
			this.exportButton = this.npcButton(innerX, npcY + 24, npcWidth, 1, "npcplayers.screen.manager.export",
					this::exportSelected);
			this.deleteButton = this.npcButton(innerX, npcY + 24, npcWidth, 2, "npcplayers.screen.manager.delete",
					this::deleteSelected);
		} else {
			this.editButton = this.npcButton(innerX, npcY, npcWidth, 0, "npcplayers.screen.manager.edit", this::editSelected);
			this.sequenceButton = this.npcButton(innerX, npcY, npcWidth, 1, "npcplayers.screen.manager.sequence",
					this::sequenceSelected);
			this.inventoryButton = this.npcButton(innerX, npcY + 24, npcWidth, 0,
					"npcplayers.screen.manager.inventory", this::inventorySelected);
			this.duplicateButton = this.npcButton(innerX, npcY + 24, npcWidth, 1,
					"npcplayers.screen.manager.duplicate", this::duplicateSelected);
			this.exportButton = this.npcButton(innerX, npcY + 48, npcWidth, 0,
					"npcplayers.screen.manager.export", this::exportSelected);
			this.deleteButton = this.npcButton(innerX, npcY + 48, npcWidth, 1,
					"npcplayers.screen.manager.delete", this::deleteSelected);
		}

		int footerY = UiLayout.footerY(this.height);
		int footerWidth = Math.min(130, Math.max(70, (area.width() - 18) / 4));
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.new"),
				button -> this.minecraft.gui.setScreen(new NpcEditScreen(this, null)))
				.bounds(area.x(), footerY, footerWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.import"),
				button -> this.minecraft.gui.setScreen(new ImportScreen(this)))
				.bounds(area.x() + footerWidth + 6, footerY, footerWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.config"),
				button -> this.minecraft.gui.setScreen(new ConfigScreen(this)))
				.bounds(area.right() - footerWidth * 2 - 6, footerY, footerWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.onClose())
				.bounds(area.right() - footerWidth, footerY, footerWidth, 20)
				.build());

		this.refreshList(data);
		this.updateButtons(data);
	}

	private Button runButton(int x, int y, int width, String op, String key) {
		return this.addRenderableWidget(Button.builder(Component.translatable(key), button -> this.control(op))
				.bounds(x, y, width, 20)
				.build());
	}

	private Button npcButton(int x, int y, int width, int column, String key, Runnable action) {
		return this.addRenderableWidget(Button.builder(Component.translatable(key), button -> action.run())
				.bounds(x + column * (width + GAP), y, width, 20)
				.build());
	}

	private void buildEmpty() {
		UiLayout.Area area = this.content(620);
		int center = area.x() + area.width() / 2;
		int iconY = area.y() + Math.max(20, area.height() / 3 - 20);
		int buttonWidth = Math.min(150, (area.width() - 8) / 2);
		int buttonY = iconY + 112;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.new"),
				button -> this.minecraft.gui.setScreen(new NpcEditScreen(this, null)))
				.bounds(center - buttonWidth - 4, buttonY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.import_template"),
				button -> this.minecraft.gui.setScreen(new ImportScreen(this)))
				.bounds(center + 4, buttonY, buttonWidth, 20)
				.build());
		int footerY = UiLayout.footerY(this.height);
		int footerWidth = Math.min(120, (area.width() - 6) / 2);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.config"),
				button -> this.minecraft.gui.setScreen(new ConfigScreen(this)))
				.bounds(area.right() - footerWidth * 2 - 6, footerY, footerWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.onClose())
				.bounds(area.right() - footerWidth, footerY, footerWidth, 20)
				.build());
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

		this.setActive(this.startButton, exists && !running && !paused && steps > 0
				&& (online || summary.position() != null));
		this.setActive(this.pauseButton, running);
		this.setActive(this.resumeButton, paused);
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
		UiLayout.Area area = ClientNpcState.list() != null && !ClientNpcState.list().npcs().isEmpty()
				? this.content(900) : this.content(620);
		boolean hasData = ClientNpcState.list() != null && !ClientNpcState.list().npcs().isEmpty();
		if (hasData) {
			UiDraw.panel(graphics, area.x(), area.y(), this.listWidth, area.height());
			UiDraw.panel(graphics, this.detailX, this.top, this.detailWidth, area.height());
		} else {
			UiDraw.panel(graphics, area.x(), area.y(), area.width(), area.height());
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
		NpcListData data = ClientNpcState.list();
		if (data == null || data.npcs().isEmpty()) {
			this.drawHeader(graphics, this.title,
					Component.translatable("npcplayers.screen.manager.empty_count"));
			this.drawEmpty(graphics, area);
			return;
		}
		int online = 0;
		for (NpcSummary summary : data.npcs()) {
			if (summary.online()) {
				online++;
			}
		}
		UiDraw.bigTitle(graphics, this.font, this.title, area.x(), 5, UiColors.TEXT);
		Component summaryText = Component.translatable("npcplayers.screen.manager.summary",
				NpcScreenText.count(data.npcs().size(), "npcplayers.common.npcs"),
				NpcScreenText.count(online, "npcplayers.common.online"));
		graphics.text(this.font, summaryText, area.right() - this.font.width(summaryText), 10,
				UiColors.TEXT_SECONDARY);
		this.drawErrorInHeader(graphics, area);
		this.drawDetail(graphics, data);
	}

	private void drawErrorInHeader(GuiGraphicsExtractor graphics, UiLayout.Area area) {
		Component error = this.displayedError();
		if (error == null) {
			return;
		}
		int titleWidth = Math.round(this.font.width(this.title) * 1.5F);
		int available = Math.max(40, area.width() - titleWidth - 10);
		Component cut = UiDraw.ellipsize(this.font, error, available);
		graphics.text(this.font, cut, area.right() - this.font.width(cut), 19, UiColors.ERROR);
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

	private void drawEmpty(GuiGraphicsExtractor graphics, UiLayout.Area area) {
		int center = area.x() + area.width() / 2;
		int iconY = area.y() + Math.max(20, area.height() / 3 - 20);
		graphics.fill(center - 14, iconY, center + 14, iconY + 26, 0xFF5D636E);
		graphics.fill(center - 8, iconY + 7, center - 3, iconY + 12, UiColors.BACKGROUND);
		graphics.fill(center + 3, iconY + 7, center + 8, iconY + 12, UiColors.BACKGROUND);
		graphics.fill(center - 18, iconY + 32, center + 18, iconY + 44, 0xFF5D636E);
		UiDraw.bigCenteredTitle(graphics, this.font, Component.translatable("npcplayers.screen.manager.empty"),
				center, iconY + 54, UiColors.TEXT);
		UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.manager.empty_hint"),
				center - Math.min(210, area.width() / 2), iconY + 78, Math.min(420, area.width() - 40),
				UiColors.TEXT_SECONDARY, 3);
	}

	private void drawDetail(GuiGraphicsExtractor graphics, NpcListData data) {
		NpcSummary summary = this.selected(data);
		if (summary == null) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.manager.no_selection"),
					this.detailX + 14, this.top + 14, UiColors.TEXT_SECONDARY);
			return;
		}
		int x = this.detailX + 14;
		int innerWidth = this.detailWidth - 28;
		int titleY = this.top + (this.compact ? 6 : 10);
		int statusY = this.top + (this.compact ? 26 : 34);
		int infoY = this.top + (this.compact ? 38 : 46);
		int spawnWidth = this.compact ? Math.min(100, Math.max(70, innerWidth / 2)) : 110;
		int nameWidth = Math.max(20, (int) ((innerWidth - spawnWidth - 8) / 1.5F));
		ChatFormatting format = NpcScreenText.displayColor(this.color);
		Component name = UiDraw.twoPartLine(this.font,
				Component.literal(this.prefix + " ").withStyle(style -> style.withColor(format)),
				Component.literal(summary.name()).withStyle(style -> style.withColor(format)), nameWidth);
		UiDraw.bigTitle(graphics, this.font, name, x, titleY, UiColors.TEXT);

		Component repeat = repeatText(summary.repeat(), summary.times());
		String stateKey = NpcScreenText.detailStatusKey(summary.online(), summary.state());
		Component status;
		if ("running".equals(summary.state()) && summary.online()) {
			status = Component.translatable(stateKey, summary.stepIndex() + 1, summary.stepCount(), summary.loop() + 1,
					repeat);
		} else if ("paused".equals(summary.state()) && summary.online()) {
			status = Component.translatable(stateKey, summary.stepIndex() + 1, summary.stepCount());
		} else {
			status = Component.translatable(stateKey);
		}
		graphics.text(this.font, UiDraw.ellipsize(this.font, status, innerWidth), x, statusY,
				NpcScreenText.stateColor(summary.online(), summary.state()));

		int column = innerWidth * 58 / 100;
		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.manager.section.position"),
				x, infoY, column - 8);
		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.manager.section.sequence"),
				x + column, infoY, innerWidth - column - 4);
		Component position = summary.position() == null
				? Component.translatable("npcplayers.screen.manager.detail.no_position")
				: NpcScreenText.positionShort(summary.position());
		graphics.text(this.font, UiDraw.ellipsize(this.font, position, column - 12), x, infoY + 11, UiColors.TEXT);
		Component sequenceText = Component.translatable("npcplayers.screen.manager.detail.sequence_value",
				NpcScreenText.count(summary.stepCount(), "npcplayers.common.steps"), repeat);
		graphics.text(this.font, UiDraw.ellipsize(this.font, sequenceText, column - 12), x + column, infoY + 11,
				UiColors.TEXT);

		if (!this.compact) {
			UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.manager.section.run"),
					x, this.top + 94);
			UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.manager.section.npc"),
					x, this.npcLabelY);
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
		public int getRowWidth() {
			return Math.max(120, this.getWidth() - 4);
		}
	}

	private final class NpcEntry extends ObjectSelectionList.Entry<NpcEntry> {
		private final NpcSummary summary;

		private NpcEntry(NpcSummary summary) {
			this.summary = summary;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
			int x = this.getContentX();
			int y = this.getContentY();
			int width = this.getContentWidth();
			int height = this.getContentHeight();
			boolean selected = this == listWidget.getSelected();
			graphics.fill(x, y, x + width, y + height, selected ? UiColors.ROW_SELECTED : UiColors.ROW);
			if (selected) {
				graphics.outline(x, y, width, height, UiColors.ROW_SELECTED_BORDER);
			} else if (hovered) {
				graphics.fill(x, y, x + width, y + height, UiColors.ROW_HOVER);
			}

			ChatFormatting format = NpcScreenText.displayColor(ManagerScreen.this.color);
			boolean offline = !this.summary.online();
			ChatFormatting nameColor = offline ? ChatFormatting.GRAY : format;
			Component state = Component.translatable(NpcScreenText.stateKey(this.summary.online(), this.summary.state()));
			int stateWidth = ManagerScreen.this.font.width(state);
			int nameWidth = Math.max(20, width - 12 - stateWidth);
			Component name = UiDraw.twoPartLine(ManagerScreen.this.font,
					Component.literal(ManagerScreen.this.prefix + " ").withStyle(style -> style.withColor(format)),
					Component.literal(this.summary.name()).withStyle(style -> style.withColor(nameColor)),
					nameWidth);
			graphics.text(ManagerScreen.this.font, name, x + 6, y + 7, UiColors.TEXT);
			graphics.text(ManagerScreen.this.font, state, x + width - 6 - stateWidth, y + 7,
					NpcScreenText.stateColor(this.summary.online(), this.summary.state()));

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
			graphics.text(ManagerScreen.this.font, UiDraw.ellipsize(ManagerScreen.this.font, subtitle, width - 12),
					x + 6, y + 23, selected ? UiColors.TEXT_SUBTITLE : UiColors.TEXT_SECONDARY);
		}

		@Override
		public Component getNarration() {
			return Component.literal(this.summary.name());
		}
	}
}
