package com.pey.npcplayers.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.ImportPreviewView;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcNames;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.store.NpcJson;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Importar una plantilla de texto. */
public final class ImportScreen extends NpcScreen {
	private @Nullable MultiLineEditBox inputBox;
	private @Nullable EditBox nameBox;
	private @Nullable Button checkButton;
	private @Nullable Button createButton;
	private @Nullable ImportPreviewView preview;
	private String checkedText = "";
	private boolean checking;
	private int panelY;
	private int innerX;
	private int innerWidth;
	private int nameY;

	public ImportScreen(Screen parent) {
		super(Component.translatable("npcplayers.screen.import.title"), parent);
		ClientNpcState.clearImportPreview();
	}

	@Override
	protected int backgroundColor() {
		return UiColors.DIALOG_BACKGROUND;
	}

	@Override
	protected void build() {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 500, 420);
		this.panelY = panel.y();
		this.innerX = panel.x() + 14;
		this.innerWidth = panel.width() - 28;
		this.inputBox = MultiLineEditBox.builder()
				.setX(this.innerX)
				.setY(this.panelY + 62)
				.setPlaceholder(Component.translatable("npcplayers.screen.import.hint"))
				.build(this.font, this.innerWidth, 76, Component.translatable("npcplayers.screen.import.title"));
		this.inputBox.setValueListener(value -> this.updateButtons());
		this.addRenderableWidget(this.inputBox);

		this.checkButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.import.check"), button -> this.check())
				.bounds(this.innerX, this.panelY + 144, 110, 20)
				.build());

		this.nameY = this.panelY + 220;
		this.nameBox = new EditBox(this.font, this.innerX, this.nameY + 12, Math.min(260, this.innerWidth), 20,
				Component.translatable("npcplayers.screen.import.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setResponder(value -> this.updateButtons());
		this.addRenderableWidget(this.nameBox);

		int footerY = panel.y() + panel.height() - 28;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(panel.right() - 268, footerY, 120, 20)
				.build());
		this.createButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.import.create"), button -> this.create())
				.bounds(panel.right() - 140, footerY, 126, 20)
				.build());
		this.updateButtons();
	}

	private void check() {
		if (this.inputBox == null || this.inputBox.getValue().isBlank()) {
			return;
		}
		this.clearErrors();
		this.checkedText = this.inputBox.getValue().trim();
		this.preview = null;
		this.checking = true;
		ClientNpcState.clearImportPreview();
		this.trackRequest(ClientNet.importPreview(this.checkedText));
		this.updateButtons();
	}

	private void create() {
		if (this.preview == null || !this.preview.ok() || this.nameBox == null) {
			return;
		}
		this.clearErrors();
		this.trackRequest(ClientNet.importNpc(this.checkedText, this.nameBox.getValue().trim()));
	}

	private String suggestName(String base) {
		ClientNpcState.NpcListData data = ClientNpcState.list();
		if (data == null) {
			return base;
		}
		return NpcScreenText.suggestName(base, data.npcs().stream().map(summary -> summary.name()).toList());
	}

	private void updateButtons() {
		if (this.checkButton != null) {
			this.checkButton.active = this.inputBox != null && !this.inputBox.getValue().isBlank();
		}
		boolean valid = this.preview != null && this.preview.ok();
		if (this.createButton != null) {
			this.createButton.active = valid;
		}
		if (this.nameBox != null) {
			this.nameBox.setEditable(valid);
		}
	}

	/** Solo para las capturas de las pruebas de cliente. */
	void applyTestState(String text, ImportPreviewView preview) {
		this.checkedText = text;
		this.preview = preview;
		this.checking = false;
		if (this.inputBox != null) {
			this.inputBox.setValue(text);
		}
		if (this.nameBox != null) {
			this.nameBox.setValue(this.suggestName(preview.suggestedName()));
		}
		this.updateButtons();
	}

	@Override
	protected void refresh() {
		ImportPreviewView latest = ClientNpcState.importPreview();
		if (latest != null && (this.preview == null || !latest.equals(this.preview))) {
			this.preview = latest;
			this.checking = false;
			if (latest.ok() && this.nameBox != null && this.nameBox.getValue().isBlank()) {
				this.nameBox.setValue(this.suggestName(latest.suggestedName()));
			}
			this.updateButtons();
		}
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.checking = false;
			this.handleResult(result, this::goBack);
		}
	}

	@Override
	protected boolean acceptsField(String field) {
		return "name".equals(field);
	}

	@Override
	protected void afterBuild() {
		if (this.inputBox != null) {
			this.setInitialFocus(this.inputBox);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 500, 420);
		UiDraw.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.innerX, this.panelY + 12, UiColors.TEXT);
		UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.import.paste_hint"),
				this.innerX, this.panelY + 30, this.innerWidth, UiColors.TEXT_SECONDARY, 2);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.import.paste_label"),
				this.innerX, this.panelY + 50);

		int noticeY = this.panelY + 170;
		int noticeHeight = 0;
		if (this.checking) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.import.checking"), this.innerX,
					noticeY + 8, UiColors.TEXT_SECONDARY);
		} else if (this.preview != null) {
			if (this.preview.ok()) {
				NpcDefinition definition = parseDefinition(this.preview.definitionJson());
				Component message;
				if (definition != null) {
					Sequence sequence = definition.sequence() == null ? Sequence.empty() : definition.sequence();
					Component repeat = sequence.repeat() == RepeatMode.TIMES
							? Component.translatable(NpcScreenText.repeatSummaryKey(RepeatMode.TIMES), sequence.times())
							: Component.translatable(NpcScreenText.repeatSummaryKey(sequence.repeat()));
					message = Component.translatable("npcplayers.screen.import.valid",
							sequence.steps().size(), repeat, NpcScreenText.formatPositionShort(definition.position()));
				} else {
					message = Component.translatable("npcplayers.screen.import.valid_short");
				}
				noticeHeight = Math.max(30, UiDraw.wrappedHeight(this.font, message, this.innerWidth - 16) + 12);
				UiDraw.notice(graphics, this.innerX, noticeY, this.innerWidth, noticeHeight, UiColors.OK_BG,
						UiColors.OK_BORDER);
				UiDraw.wrapped(graphics, this.font, message, this.innerX + 8, noticeY + 7, this.innerWidth - 16,
						UiColors.OK_TEXT, 3);
				if (!this.preview.unavailableSteps().isEmpty()) {
					int warnY = noticeY + noticeHeight + 4;
					UiDraw.notice(graphics, this.innerX, warnY, this.innerWidth, 26, UiColors.WARN_BG,
							UiColors.WARN_BORDER);
					graphics.text(this.font,
							Component.translatable("npcplayers.screen.import.unavailable",
									this.preview.unavailableSteps().size()),
							this.innerX + 8, warnY + 9, UiColors.WARN_TEXT);
				}
			} else {
				Component error = this.preview.errorKey().isEmpty()
						? Component.translatable("npcplayers.screen.import.invalid")
						: Component.translatable(this.preview.errorKey());
				noticeHeight = Math.max(30, UiDraw.wrappedHeight(this.font, error, this.innerWidth - 16) + 12);
				UiDraw.notice(graphics, this.innerX, noticeY, this.innerWidth, noticeHeight, UiColors.ERROR_BG,
						UiColors.ERROR_BORDER);
				UiDraw.wrapped(graphics, this.font, error, this.innerX + 8, noticeY + 7, this.innerWidth - 16,
						UiColors.ERROR_TEXT, 3);
			}
		}
		int nameLabelY = Math.max(this.nameY, noticeY + noticeHeight + 10);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.import.name"), this.innerX,
				nameLabelY);
		if (this.nameBox != null) {
			this.nameBox.setY(nameLabelY + 12);
		}
		this.drawError(graphics, "name", this.innerX, nameLabelY + 34);
		this.drawGeneralError(graphics, this.innerX, panel.y() + panel.height() - 48, this.innerWidth);
	}

	private static @Nullable NpcDefinition parseDefinition(String json) {
		try {
			JsonElement element = JsonParser.parseString(json);
			return element.isJsonObject() ? NpcJson.fromJson(element.getAsJsonObject()) : null;
		} catch (RuntimeException e) {
			return null;
		}
	}
}
