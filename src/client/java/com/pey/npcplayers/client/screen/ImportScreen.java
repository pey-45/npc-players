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
	private static final int OK_GLASS = (UiColors.OK_BG & 0x00FFFFFF) | 0xBF000000;
	private static final int ERROR_GLASS = (UiColors.ERROR_BG & 0x00FFFFFF) | 0xBF000000;

	private @Nullable MultiLineEditBox inputBox;
	private @Nullable EditBox nameBox;
	private @Nullable Button checkButton;
	private @Nullable Button createButton;
	private @Nullable ImportPreviewView preview;
	private String checkedText = "";
	private boolean checking;
	private int innerX;
	private int innerWidth;
	private int topY;
	private int checkY;
	private int nameY;
	private int nameFieldY;
	private int nameErrorY;
	private int noticeY;
	private int noticeHeight;
	private @Nullable Component previewMessage;
	private boolean previewWarn;

	public ImportScreen(Screen parent) {
		super(Component.translatable("npcplayers.screen.import.title"), parent);
		ClientNpcState.clearImportPreview();
	}

	@Override
	protected void build() {
		UiLayout.Area area = this.content(UiLayout.WIDE_WIDTH);
		this.innerX = area.x();
		this.innerWidth = area.width();
		int footerY = UiLayout.footerY(this.height);
		this.inputBox = MultiLineEditBox.builder()
				.setX(this.innerX)
				.setY(area.y() + 36)
				.setShowBackground(false)
				.setTextColor(UiColors.TEXT)
				.setPlaceholder(Component.translatable("npcplayers.screen.import.hint"))
				.build(this.font, this.innerWidth, 76, Component.translatable("npcplayers.screen.import.title"));
		this.inputBox.setValueListener(value -> this.updateButtons());
		this.addRenderableWidget(this.inputBox);

		int checkWidth = Math.max(80,
				this.font.width(Component.translatable("npcplayers.screen.import.check")) + 24);
		this.checkButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.import.check"), button -> this.check())
				.bounds(this.innerX + this.innerWidth - checkWidth, area.y() + 12, checkWidth, 20)
				.build());

		this.nameFieldY = footerY - 33;
		this.nameBox = new EditBox(this.font, this.innerX, this.nameFieldY, this.innerWidth, 20,
				Component.translatable("npcplayers.screen.import.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setResponder(value -> this.updateButtons());
		this.addRenderableWidget(this.nameBox);

		int gap = 10;
		int buttonWidth = UiLayout.buttonWidth(this.innerWidth, 2, gap);
		this.createButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.import.create"), button -> this.create())
				.bounds(UiLayout.buttonX(this.innerX, this.innerWidth, 2, gap, 0), footerY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(UiLayout.buttonX(this.innerX, this.innerWidth, 2, gap, 1), footerY, buttonWidth, 20)
				.build());
		this.layout();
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
		UiLayout.Area area = this.content(UiLayout.WIDE_WIDTH);
		int footerY = UiLayout.footerY(this.height);
		this.topY = area.y();
		this.checkY = this.topY + 12;
		this.nameErrorY = footerY - 11;
		this.nameFieldY = this.nameErrorY - 22;
		this.nameY = this.nameFieldY - 12;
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

		int inputY = this.checkY + 24;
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
			this.nameBox.setWidth(this.innerWidth);
			this.nameBox.setY(this.nameFieldY);
		}
		if (this.checkButton != null) {
			this.checkButton.setX(this.innerX + this.innerWidth - this.checkButton.getWidth());
			this.checkButton.setY(this.checkY);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.layout();
		UiLayout.Area area = this.content(UiLayout.WIDE_WIDTH);
		if (this.inputBox != null) {
			UiDraw.panel(graphics, this.inputBox.getX(), this.inputBox.getY(), this.inputBox.getWidth(),
					this.inputBox.getHeight());
			graphics.outline(this.inputBox.getX(), this.inputBox.getY(), this.inputBox.getWidth(),
					this.inputBox.getHeight(), UiColors.INPUT_BORDER);
		}
		super.extractRenderState(graphics, mouseX, mouseY, a);
		this.drawHeader(graphics, this.title, null);
		this.drawHeaderError(graphics, this.title, this.generalError, UiLayout.WIDE_WIDTH);
		Component pasteHint = Component.translatable("npcplayers.screen.import.paste_hint");
		graphics.text(this.font, UiDraw.ellipsize(this.font, pasteHint, this.innerWidth), this.innerX, this.topY,
				UiColors.TEXT_SECONDARY);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.import.paste_label"),
				this.innerX, this.checkY + 6);

		if (this.previewMessage != null) {
			boolean ok = this.preview != null && this.preview.ok();
			int background = ok ? OK_GLASS : this.checking ? UiColors.GLASS : ERROR_GLASS;
			int border = ok ? UiColors.OK_BORDER : this.checking ? UiColors.INPUT_BORDER : UiColors.ERROR_BORDER;
			int color = ok ? UiColors.OK_TEXT : this.checking ? UiColors.TEXT_SUBTITLE : UiColors.ERROR_TEXT;
			UiDraw.notice(graphics, this.innerX, this.noticeY, this.innerWidth, this.noticeHeight, background, border);
			int messageLines = Math.max(1, (this.noticeHeight - 12 - (this.previewWarn ? 9 : 0)) / 9);
			UiDraw.wrapped(graphics, this.font, this.previewMessage, this.innerX + 8, this.noticeY + 7,
					this.innerWidth - 16, color, messageLines);
			if (this.previewWarn && this.preview != null) {
				Component warning = Component.translatable("npcplayers.screen.import.unavailable."
						+ (this.preview.unavailableSteps().size() == 1 ? "one" : "many"),
						this.preview.unavailableSteps().size());
				graphics.text(this.font, UiDraw.ellipsize(this.font, warning, this.innerWidth - 16),
						this.innerX + 8, this.noticeY + this.noticeHeight - 12, UiColors.WARN_TEXT);
			}
		}

		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.import.name"), this.innerX,
				this.nameY);
		this.drawError(graphics, "name", this.innerX, this.nameErrorY);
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
