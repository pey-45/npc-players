package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.net.ClientNpcState.SequenceSummary;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.NpcValidator;
import com.pey.npcplayers.model.Sequence;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Diálogo con el nombre de una secuencia: nueva ({@code oldName} null) o renombrada. */
public final class SequenceNameScreen extends NpcScreen {
	private final SequencesScreen sequences;
	private final String npcName;
	private final @Nullable String oldName;
	private String value = "";
	private @Nullable EditBox nameBox;
	private @Nullable Button confirmButton;
	private @Nullable Component nameError;
	private int colX;
	private int colWidth;
	private int titleY;

	SequenceNameScreen(SequencesScreen parent, String npcName, @Nullable String oldName) {
		super(oldName == null ? Component.translatable("npcplayers.screen.sequence_name.new")
				: Component.translatable("npcplayers.screen.sequence_name.rename", oldName), parent);
		this.sequences = parent;
		this.npcName = npcName;
		this.oldName = oldName;
		this.value = oldName == null ? "" : oldName;
	}

	/** Las demás secuencias del NPC, para comprobar que el nombre no se repite. */
	private List<Sequence> others() {
		List<Sequence> others = new ArrayList<>();
		NpcSummary summary = this.sequences.summary();
		if (summary != null) {
			for (SequenceSummary sequence : summary.sequences()) {
				if (!sequence.name().equals(this.oldName)) {
					others.add(Sequence.empty(sequence.name()));
				}
			}
		}
		return others;
	}

	@Override
	protected void build() {
		this.colWidth = Math.min(UiLayout.FORM_WIDTH, Math.max(0, this.width - 16));
		this.colX = (this.width - this.colWidth) / 2;
		this.titleY = Math.max(4, (this.height - 110) / 2);
		if (this.value.isEmpty() && this.oldName == null) {
			// Propone «Secuencia N» con el primer N libre
			List<Sequence> others = this.others();
			for (int n = 1; this.value.isEmpty()
					|| NpcValidator.sequenceNameError(this.value, others) != null; n++) {
				this.value = Component.translatable("npcplayers.screen.sequence_name.default", n).getString();
			}
		}

		this.nameBox = new EditBox(this.font, this.colX, this.titleY + 32, this.colWidth, 20,
				Component.translatable("npcplayers.screen.sequence_name.name"));
		this.nameBox.setMaxLength(NpcValidator.MAX_SEQUENCE_NAME);
		this.nameBox.setValue(this.value);
		this.nameBox.setResponder(text -> {
			this.value = text;
			this.clearErrors();
			this.validate();
		});
		this.addRenderableWidget(this.nameBox);

		int buttonWidth = UiLayout.buttonWidth(this.colWidth, 2, 10);
		int footerY = this.titleY + 90;
		this.confirmButton = this.addRenderableWidget(Button.builder(Component.translatable(this.oldName == null
				? "npcplayers.screen.sequence_name.create" : "npcplayers.screen.sequence_name.confirm"),
				button -> this.confirm())
				.bounds(this.colX, footerY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(this.colX + this.colWidth - buttonWidth, footerY, buttonWidth, 20)
				.build());
		this.validate();
	}

	private void validate() {
		String key = NpcValidator.sequenceNameError(this.value.strip(), this.others());
		this.nameError = key == null ? null : Component.translatable(key);
		if (this.confirmButton != null) {
			this.confirmButton.active = key == null;
		}
	}

	private void confirm() {
		if (this.confirmButton == null || !this.confirmButton.active || this.pendingRequest() != null) {
			return;
		}
		this.clearErrors();
		String name = this.value.strip();
		this.trackRequest(this.oldName == null ? ClientNet.sequenceOp(this.npcName, "create", name, "")
				: ClientNet.sequenceOp(this.npcName, "rename", this.oldName, name));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isConfirmation() && this.getFocused() == this.nameBox) {
			this.confirm();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	protected void refresh() {
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, () -> {
				// Al crear se pasa directamente a su editor
				if (this.oldName == null) {
					this.sequences.openEditor(this.value.strip());
				}
				this.goBack();
			});
		}
	}

	@Override
	protected boolean acceptsField(String field) {
		return "name".equals(field);
	}

	@Override
	protected void afterBuild() {
		if (this.nameBox != null) {
			this.setInitialFocus(this.nameBox);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(this.font, UiDraw.ellipsize(this.font, this.title, this.colWidth), this.width / 2,
				this.titleY, UiColors.TEXT);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.sequence_name.name"),
				this.colX, this.titleY + 20);
		Component error = this.fieldErrors.containsKey("name") ? this.fieldErrors.get("name")
				: this.generalError != null ? this.generalError : this.nameError;
		if (error != null && this.nameBox != null) {
			graphics.outline(this.nameBox.getX() - 1, this.nameBox.getY() - 1, this.nameBox.getWidth() + 2,
					this.nameBox.getHeight() + 2, UiColors.ERROR_BORDER);
			UiDraw.wrapped(graphics, this.font, error, this.colX, this.titleY + 57, this.colWidth,
					NpcScreenText.COLOR_ERROR, 3);
		}
	}
}
