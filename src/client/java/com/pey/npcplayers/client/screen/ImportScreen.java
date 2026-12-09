package com.pey.npcplayers.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.ImportPreviewView;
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

	public ImportScreen(Screen parent) {
		super(Component.translatable("npcplayers.screen.import.title"), parent);
		ClientNpcState.clearImportPreview();
	}

	@Override
	protected void build() {
		int margin = Math.max(24, this.width / 8);
		int width = this.width - margin * 2;
		this.inputBox = MultiLineEditBox.builder()
				.setX(margin)
				.setY(48)
				.setPlaceholder(Component.translatable("npcplayers.screen.import.hint"))
				.build(this.font, width, 76, Component.translatable("npcplayers.screen.import.title"));
		this.inputBox.setValueListener(value -> this.updateButtons());
		this.addRenderableWidget(this.inputBox);

		this.checkButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.import.check"), button -> this.check())
				.bounds(margin, 132, 140, 20)
				.build());

		this.nameBox = new EditBox(this.font, margin, 180, Math.min(260, width), 20,
				Component.translatable("npcplayers.screen.import.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setResponder(value -> this.updateButtons());
		this.addRenderableWidget(this.nameBox);

		int footerY = this.height - 32;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(margin, footerY, 120, 20)
				.build());
		this.createButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.import.create"), button -> this.create())
				.bounds(this.width - margin - 140, footerY, 140, 20)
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
		if (this.createButton != null) {
			this.createButton.active = this.preview != null && this.preview.ok();
		}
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
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int margin = Math.max(24, this.width / 8);
		int width = this.width - margin * 2;
		graphics.centeredText(this.font, this.title, this.width / 2, 22, 0xFFFFFF);
		graphics.text(this.font, Component.translatable("npcplayers.screen.import.paste_hint"), margin, 36,
				NpcScreenText.COLOR_MUTED);
		graphics.text(this.font, Component.translatable("npcplayers.screen.import.name"), margin, 168, 0xDDDDDD);

		int y = 208;
		if (this.checking) {
			graphics.text(this.font, Component.translatable("npcplayers.screen.import.checking"), margin, y,
					NpcScreenText.COLOR_MUTED);
		} else if (this.preview != null) {
			if (this.preview.ok()) {
				NpcDefinition definition = parseDefinition(this.preview.definitionJson());
				if (definition != null) {
					Sequence sequence = definition.sequence() == null ? Sequence.empty() : definition.sequence();
					Component repeat = sequence.repeat() == RepeatMode.TIMES
							? Component.translatable(NpcScreenText.repeatSummaryKey(RepeatMode.TIMES), sequence.times())
							: Component.translatable(NpcScreenText.repeatSummaryKey(sequence.repeat()));
					graphics.textWithWordWrap(this.font, Component.translatable("npcplayers.screen.import.valid",
							sequence.steps().size(), repeat, NpcScreenText.formatPosition(definition.position())),
							margin, y, width, NpcScreenText.COLOR_RUNNING);
				}
				if (!this.preview.unavailableSteps().isEmpty()) {
					graphics.textWithWordWrap(this.font, Component.translatable(
							"npcplayers.screen.import.unavailable", this.preview.unavailableSteps().size()),
							margin, y + 24, width, NpcScreenText.COLOR_PAUSED);
				}
			} else {
				Component error = this.preview.errorKey().isEmpty()
						? Component.translatable("npcplayers.screen.import.invalid")
						: Component.translatable(this.preview.errorKey());
				graphics.textWithWordWrap(this.font, error, margin, y, width, NpcScreenText.COLOR_ERROR);
			}
		}
		this.drawError(graphics, "name", margin, 202);
		this.drawError(graphics, "text", margin, y + 48);
		this.drawGeneralError(graphics, margin, this.height - 58, width);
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
