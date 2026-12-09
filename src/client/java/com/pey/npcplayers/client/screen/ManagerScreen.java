package com.pey.npcplayers.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.store.NpcJson;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** Gestor de NPCs: lista a la izquierda y detalle del seleccionado a la derecha. */
public final class ManagerScreen extends NpcScreen {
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

	private @Nullable String detailRequestId;
	private @Nullable String detailTarget;
	private @Nullable PendingOpen pendingOpen;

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
		this.listWidth = Math.min(310, Math.max(190, this.width * 42 / 100));
		this.top = 48;
		this.bottom = this.height - 34;
		int listHeight = this.bottom - this.top;
		this.detailX = 20 + this.listWidth + 16;
		this.detailWidth = this.width - this.detailX - 20;

		this.listWidget = new NpcListWidget(this.minecraft, this.listWidth, listHeight, this.top, ROW_HEIGHT);
		this.listWidget.updateSizeAndPosition(this.listWidth, listHeight, 20, this.top);
		this.addRenderableWidget(this.listWidget);

		int spawnWidth = 110;
		this.spawnButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.spawn"), button -> this.spawnSelected())
				.bounds(this.detailX + this.detailWidth - spawnWidth, this.top + 2, spawnWidth, 20)
				.build());
		this.despawnButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.despawn"), button -> this.despawnSelected())
				.bounds(this.detailX + this.detailWidth - spawnWidth, this.top + 2, spawnWidth, 20)
				.build());

		int runY = this.top + 96;
		int runWidth = (this.detailWidth - GAP) / 2;
		this.startButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.start"), button -> this.control("start"))
				.bounds(this.detailX, runY, runWidth, 20)
				.build());
		this.pauseButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.pause"), button -> this.control("pause"))
				.bounds(this.detailX + runWidth + GAP, runY, runWidth, 20)
				.build());
		this.resumeButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.resume"), button -> this.control("resume"))
				.bounds(this.detailX, runY + 24, runWidth, 20)
				.build());
		this.cancelButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.cancel_run"), button -> this.control("cancel"))
				.bounds(this.detailX + runWidth + GAP, runY + 24, runWidth, 20)
				.build());

		int npcY = this.top + 162;
		int npcWidth = (this.detailWidth - GAP * 2) / 3;
		this.editButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.edit"), button -> this.editSelected())
				.bounds(this.detailX, npcY, npcWidth, 20)
				.build());
		this.sequenceButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.sequence"), button -> this.sequenceSelected())
				.bounds(this.detailX + npcWidth + GAP, npcY, npcWidth, 20)
				.build());
		this.inventoryButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.inventory"), button -> this.inventorySelected())
				.bounds(this.detailX + (npcWidth + GAP) * 2, npcY, npcWidth, 20)
				.build());
		this.duplicateButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.duplicate"), button -> this.duplicateSelected())
				.bounds(this.detailX, npcY + 24, npcWidth, 20)
				.build());
		this.exportButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.export"), button -> this.exportSelected())
				.bounds(this.detailX + npcWidth + GAP, npcY + 24, npcWidth, 20)
				.build());
		this.deleteButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.manager.delete").withStyle(ChatFormatting.RED),
				button -> this.deleteSelected())
				.bounds(this.detailX + (npcWidth + GAP) * 2, npcY + 24, npcWidth, 20)
				.build());

		int footerY = this.height - 28;
		int footerWidth = Math.min(100, (this.width - 56) / 4);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.new"),
				button -> this.minecraft.gui.setScreen(new NpcEditScreen(this, null)))
				.bounds(20, footerY, footerWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.import"),
				button -> this.minecraft.gui.setScreen(new ImportScreen(this)))
				.bounds(20 + footerWidth + 6, footerY, footerWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.config"),
				button -> this.minecraft.gui.setScreen(new ConfigScreen(this)))
				.bounds(this.width - 20 - footerWidth * 2 - 6, footerY, footerWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.onClose())
				.bounds(this.width - 20 - footerWidth, footerY, footerWidth, 20)
				.build());

		this.refreshList(data);
		this.updateButtons(data);
	}

	private void buildEmpty() {
		int buttonWidth = 150;
		int center = this.width / 2;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.create_first"),
				button -> this.minecraft.gui.setScreen(new NpcEditScreen(this, null)))
				.bounds(center - buttonWidth - 4, this.height / 2 + 24, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.manager.import_template"),
				button -> this.minecraft.gui.setScreen(new ImportScreen(this)))
				.bounds(center + 4, this.height / 2 + 24, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.close"),
				button -> this.onClose())
				.bounds(center - 60, this.height - 42, 120, 20)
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
		boolean found = false;
		for (NpcSummary summary : data.npcs()) {
			if (summary.name().equals(this.selectedName)) {
				found = true;
				break;
			}
		}
		if (!found) {
			this.selectedName = data.npcs().isEmpty() ? "" : data.npcs().getFirst().name();
		}
		this.listWidget.select(this.selectedName);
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
		super.extractRenderState(graphics, mouseX, mouseY, a);
		NpcListData data = ClientNpcState.list();
		graphics.text(this.font, this.title, 20, 14, 0xFFFFFF);
		if (data == null || data.npcs().isEmpty()) {
			this.drawEmpty(graphics);
			return;
		}
		int online = 0;
		for (NpcSummary summary : data.npcs()) {
			if (summary.online()) {
				online++;
			}
		}
		graphics.text(this.font, Component.translatable("npcplayers.screen.manager.summary",
				data.npcs().size(), online), 20, 28, NpcScreenText.COLOR_MUTED);
		this.drawDetail(graphics, data);
	}

	private void drawEmpty(GuiGraphicsExtractor graphics) {
		int center = this.width / 2;
		graphics.centeredText(this.font, Component.translatable("npcplayers.screen.manager.empty"),
				center, this.height / 2 - 40, 0xFFFFFF);
		graphics.centeredText(this.font, Component.translatable("npcplayers.screen.manager.empty_hint"),
				center, this.height / 2 - 20, 0xDDDDDD);
	}

	private void drawDetail(GuiGraphicsExtractor graphics, NpcListData data) {
		NpcSummary summary = this.selected(data);
		if (summary == null) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.manager.no_selection"),
					this.detailX, this.top + 8, NpcScreenText.COLOR_MUTED);
			return;
		}
		int x = this.detailX;
		int y = this.top + 2;
		ChatFormatting color = parseColor(this.color);
		MutableComponent name = Component.literal(this.prefix + " " + summary.name())
				.withStyle(color == null ? ChatFormatting.WHITE : color);
		graphics.text(this.font, name, x, y, 0xFFFFFF);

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
		graphics.text(this.font, status, x, y + 16, NpcScreenText.stateColor(summary.online(), summary.state()));

		Component position = summary.position() == null
				? Component.translatable("npcplayers.screen.manager.detail.no_position")
				: Component.translatable("npcplayers.screen.manager.detail.position",
						NpcScreenText.formatPosition(summary.position()));
		graphics.text(this.font, position, x, y + 32, 0xDDDDDD);
		graphics.text(this.font, Component.translatable("npcplayers.screen.manager.detail.sequence",
				summary.stepCount(), repeat), x, y + 44, 0xDDDDDD);
		if (summary.online() && summary.occupiedSlots() >= 0) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.manager.detail.slots",
					summary.occupiedSlots()), x, y + 56, 0xDDDDDD);
		}
		if (!summary.error().isEmpty()) {
			graphics.textWithWordWrap(this.font,
					Component.translatable("npcplayers.screen.manager.detail.error",
							Component.translatable(summary.error())),
					x, y + 68, this.detailWidth, NpcScreenText.COLOR_ERROR);
		}
		graphics.text(this.font, Component.translatable("npcplayers.screen.manager.section.run"),
				x, this.top + 84, 0xFFFFFF);
		graphics.text(this.font, Component.translatable("npcplayers.screen.manager.section.npc"),
				x, this.top + 150, 0xFFFFFF);
		this.drawGeneralError(graphics, x, this.top + 210, this.detailWidth);
	}

	private static Component repeatText(String repeat, int times) {
		if ("times".equals(repeat)) {
			return Component.translatable(NpcScreenText.repeatSummaryKey(RepeatMode.TIMES), times);
		}
		if ("forever".equals(repeat)) {
			return Component.translatable(NpcScreenText.repeatSummaryKey(RepeatMode.FOREVER));
		}
		return Component.translatable(NpcScreenText.repeatSummaryKey(RepeatMode.ONCE));
	}

	private static @Nullable ChatFormatting parseColor(String color) {
		try {
			return ChatFormatting.valueOf(color.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return null;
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
		public void setSelected(@Nullable NpcEntry entry) {
			super.setSelected(entry);
			if (entry != null) {
				selectedName = entry.summary.name();
			}
		}

		@Override
		public int getRowWidth() {
			return Math.max(120, this.getWidth() - 14);
		}
	}

	private final class NpcEntry extends ObjectSelectionList.Entry<NpcEntry> {
		private final NpcSummary summary;

		private NpcEntry(NpcSummary summary) {
			this.summary = summary;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
			int x = this.getContentX() + 4;
			int y = this.getContentY() + 3;
			ChatFormatting color = parseColor(ManagerScreen.this.color);
			graphics.text(ManagerScreen.this.font,
					Component.literal(ManagerScreen.this.prefix + " " + this.summary.name())
							.withStyle(color == null ? ChatFormatting.WHITE : color),
					x, y, 0xFFFFFF);
			Component state = Component.translatable(NpcScreenText.stateKey(this.summary.online(), this.summary.state()));
			graphics.text(ManagerScreen.this.font, state, x, y + 13,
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
			graphics.text(ManagerScreen.this.font, subtitle, x, y + 23, NpcScreenText.COLOR_MUTED);
		}

		@Override
		public Component getNarration() {
			return Component.literal(this.summary.name());
		}
	}
}
