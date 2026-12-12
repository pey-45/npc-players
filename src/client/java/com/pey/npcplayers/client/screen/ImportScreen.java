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
	private int nameFieldY;
	private int noticeY;
	private int noticeHeight;
	private @Nullable Component previewMessage;
	private boolean previewWarn;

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
				.setY(this.panelY + 70)
				.setPlaceholder(Component.translatable("npcplayers.screen.import.hint"))
				.build(this.font, this.innerWidth, 76, Component.translatable("npcplayers.screen.import.title"));
		this.inputBox.setValueListener(value -> this.updateButtons());
		this.addRenderableWidget(this.inputBox);

		this.checkButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.import.check"), button -> this.check())
				.bounds(this.innerX + this.innerWidth - 110, this.panelY + 38, 110, 20)
				.build());

		int footerY = panel.y() + panel.height() - 28;
		this.nameFieldY = footerY - 30;
		this.nameBox = new EditBox(this.font, this.innerX, this.nameFieldY, Math.min(260, this.innerWidth), 20,
				Component.translatable("npcplayers.screen.import.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setResponder(value -> this.updateButtons());
		this.addRenderableWidget(this.nameBox);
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

	/** Reparte la altura: el texto ocupa lo que sobra y el nombre queda encima del pie. */
	private void layout() {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 500, 420);
		int footerY = panel.y() + panel.height() - 28;
		this.nameFieldY = footerY - 30;
		this.nameY = this.nameFieldY - 11;
		int noticeBottom = this.nameY - 4;

		this.previewMessage = null;
		this.previewWarn = false;
		if (this.checking) {
			this.previewMessage = Component.translatable("npcplayers.screen.import.checking");
		} else if (this.preview != null) {
			if (this.preview.ok()) {
				NpcDefinition definition = parseDefinition(this.preview.definitionJson());
				if (definition != null) {
					Sequence sequence = definition.sequence() == null ? Sequence.empty() : definition.sequence();
					Component repeat = NpcScreenText.repeatSummary(sequence.repeat(), sequence.times());
					this.previewMessage = Component.translatable(
							"npcplayers.screen.import.valid." + (sequence.steps().size() == 1 ? "one" : "many"),
							sequence.steps().size(), repeat, NpcScreenText.positionShort(definition.position()));
				} else {
					this.previewMessage = Component.translatable("npcplayers.screen.import.valid_short");
				}
				this.previewWarn = !this.preview.unavailableSteps().isEmpty();
			} else {
				this.previewMessage = this.preview.errorKey().isEmpty()
						? Component.translatable("npcplayers.screen.import.invalid")
						: Component.translatable(this.preview.errorKey());
			}
		}
		this.noticeHeight = 0;
		if (this.previewMessage != null) {
			this.noticeHeight = Math.max(30, UiDraw.wrappedHeight(this.font, this.previewMessage,
					this.innerWidth - 16) + 12) + (this.previewWarn ? 9 : 0);
		}
		this.noticeY = noticeBottom - this.noticeHeight;

		int inputY = this.panelY + 70;
		int inputBottom = (this.previewMessage != null ? this.noticeY : noticeBottom) - 4;
		int inputHeight = Math.max(34, inputBottom - inputY);
		if (this.inputBox != null) {
			this.inputBox.setX(this.innerX);
			this.inputBox.setWidth(this.innerWidth);
			this.inputBox.setY(inputY);
			this.inputBox.setHeight(inputHeight);
		}
		if (this.nameBox != null) {
			this.nameBox.setX(this.innerX);
			this.nameBox.setWidth(Math.min(260, this.innerWidth));
			this.nameBox.setY(this.nameFieldY);
		}
		if (this.checkButton != null) {
			this.checkButton.setX(this.innerX + this.innerWidth - 110);
			this.checkButton.setY(this.panelY + 38);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area panel = UiLayout.dialog(this.width, this.height, 500, 420);
		this.layout();
		UiDraw.panel(graphics, panel.x(), panel.y(), panel.width(), panel.height());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.innerX, this.panelY + 8, UiColors.TEXT);
		UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.import.paste_hint"),
				this.innerX, this.panelY + 22, this.innerWidth, UiColors.TEXT_SECONDARY, 2);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.import.paste_label"),
				this.innerX, this.panelY + 42);

		if (this.previewMessage != null) {
			boolean ok = this.preview != null && this.preview.ok();
			UiDraw.notice(graphics, this.innerX, this.noticeY, this.innerWidth, this.noticeHeight,
					ok ? UiColors.OK_BG : this.checking ? UiColors.PANEL_DARK : UiColors.ERROR_BG,
					ok ? UiColors.OK_BORDER : this.checking ? UiColors.BORDER : UiColors.ERROR_BORDER);
			int messageLines = Math.max(1, (this.noticeHeight - 12 - (this.previewWarn ? 9 : 0)) / 9);
			UiDraw.wrapped(graphics, this.font, this.previewMessage, this.innerX + 8, this.noticeY + 7,
					this.innerWidth - 16, ok ? UiColors.OK_TEXT : UiColors.ERROR_TEXT, messageLines);
			if (this.previewWarn && this.preview != null) {
				graphics.text(this.font, Component.translatable("npcplayers.screen.import.unavailable."
						+ (this.preview.unavailableSteps().size() == 1 ? "one" : "many"),
						this.preview.unavailableSteps().size()), this.innerX + 8,
						this.noticeY + this.noticeHeight - 12, UiColors.WARN_TEXT);
			}
		}

		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.import.name"), this.innerX,
				this.nameY);
		this.drawError(graphics, "name", this.innerX, this.nameFieldY + 22);
		if (this.generalError != null) {
			int titleWidth = this.font.width(this.title);
			int available = Math.max(40, this.innerWidth - titleWidth - 12);
			Component cut = UiDraw.ellipsize(this.font, this.generalError, available);
			graphics.text(this.font, cut, this.innerX + this.innerWidth - this.font.width(cut), this.panelY + 8,
					UiColors.ERROR_TEXT);
		}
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
