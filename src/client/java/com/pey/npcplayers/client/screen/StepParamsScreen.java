package com.pey.npcplayers.client.screen;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/** Formulario genérico generado a partir de los campos de una acción. */
public final class StepParamsScreen extends NpcScreen {
	private static final int ROW_HEIGHT = 30;

	private final NpcAction action;
	private final JsonObject initial;
	private final Consumer<JsonObject> onAccept;
	private final Map<String, ParamField> fields = new LinkedHashMap<>();
	private final Map<String, AbstractWidget> widgets = new LinkedHashMap<>();
	private final Map<String, Integer> labelY = new LinkedHashMap<>();
	private @Nullable Component preview;
	private @Nullable EditBox firstEdit;

	public StepParamsScreen(Screen parent, NpcAction action, JsonObject initial, Consumer<JsonObject> onAccept) {
		super(Component.translatable("npcplayers.screen.params.title",
				Component.translatable("npcplayers.action." + action.id().getPath())), parent);
		this.action = action;
		this.initial = initial == null ? action.defaultParams() : initial.deepCopy();
		this.onAccept = onAccept;
	}

	@Override
	protected void build() {
		this.fields.clear();
		this.widgets.clear();
		this.labelY.clear();
		this.firstEdit = null;
		int x = this.formX();
		int labelWidth = 140;
		int fieldX = x + labelWidth;
		int fieldWidth = Math.max(120, Math.min(240, this.width - fieldX - x));
		int y = 56;
		for (ParamField field : this.action.fields()) {
			this.fields.put(field.key(), field);
			this.labelY.put(field.key(), y);
			Component label = Component.translatable("npcplayers.param." + this.action.id().getPath() + "."
					+ field.key());
			String value = FormParams.initialValue(this.initial, field);
			AbstractWidget widget = switch (field.type()) {
				case TEXT -> {
					EditBox box = new EditBox(this.font, fieldX, y, fieldWidth, 20, label);
					box.setMaxLength(256);
					box.setValue(value);
					box.setResponder(text -> this.updatePreview());
					yield box;
				}
				case INT, DOUBLE -> {
					EditBox box = new EditBox(this.font, fieldX, y, fieldWidth, 20, label);
					box.setMaxLength(24);
					box.setValue(value.isEmpty() ? "0" : value);
					box.setResponder(text -> this.updatePreview());
					yield box;
				}
				case ENUM -> {
					String selected = value.isEmpty() && !field.options().isEmpty() ? field.options().getFirst()
							: value;
					yield CycleButton.builder(option -> this.optionLabel(field, option), selected)
							.withValues(field.options())
							.displayOnlyValue()
							.create(fieldX, y, fieldWidth, 20, label, (button, option) -> {
								this.updateVisibility();
								this.updatePreview();
							});
				}
				case BOOL -> CycleButton.booleanBuilder(Component.translatable("npcplayers.common.yes"),
						Component.translatable("npcplayers.common.no"), Boolean.parseBoolean(value))
						.displayOnlyValue()
						.create(fieldX, y, fieldWidth, 20, label, (button, selected) -> this.updatePreview());
			};
			if (widget instanceof EditBox box && this.firstEdit == null) {
				this.firstEdit = box;
			}
			this.widgets.put(field.key(), widget);
			this.addRenderableWidget(widget);
			y += ROW_HEIGHT;
		}

		if (this.hasPositionFields()) {
			String key = this.hasBlockTarget() ? "npcplayers.screen.params.looked_block"
					: "npcplayers.screen.params.my_position";
			this.addRenderableWidget(Button.builder(Component.translatable(key), button -> this.fillPosition())
					.bounds(this.width - x - 180, 24, 180, 20)
					.build());
		}

		int footerY = this.height - 32;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(x, footerY, 120, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.params.accept"),
				button -> this.accept())
				.bounds(this.width - x - 120, footerY, 120, 20)
				.build());
		this.updateVisibility();
		this.updatePreview();
	}

	private int formX() {
		return Math.max(24, this.width / 8);
	}

	private boolean hasPositionFields() {
		return this.fields.containsKey("x") && this.fields.containsKey("y") && this.fields.containsKey("z");
	}

	private boolean hasBlockTarget() {
		return this.minecraft.hitResult instanceof BlockHitResult
				&& this.minecraft.hitResult.getType() == HitResult.Type.BLOCK;
	}

	private Component optionLabel(ParamField field, String option) {
		return Component.translatable("npcplayers.param." + this.action.id().getPath() + "." + field.key() + "."
				+ option);
	}

	private Map<String, String> collectValues() {
		Map<String, String> values = new LinkedHashMap<>();
		for (Map.Entry<String, AbstractWidget> entry : this.widgets.entrySet()) {
			AbstractWidget widget = entry.getValue();
			if (widget instanceof EditBox box) {
				values.put(entry.getKey(), box.getValue());
			} else if (widget instanceof CycleButton<?> cycle) {
				values.put(entry.getKey(), String.valueOf(cycle.getValue()));
			}
		}
		return values;
	}

	private void updateVisibility() {
		Map<String, String> values = this.collectValues();
		for (Map.Entry<String, ParamField> entry : this.fields.entrySet()) {
			AbstractWidget widget = this.widgets.get(entry.getKey());
			if (widget != null) {
				widget.visible = FormParams.visible(entry.getValue(), values);
			}
		}
	}

	private void updatePreview() {
		JsonObject params = FormParams.build(this.action, this.collectValues());
		this.preview = params == null ? null : this.action.describe(params);
	}

	private void fillPosition() {
		Double x;
		Double y;
		Double z;
		if (this.hasBlockTarget()) {
			BlockHitResult hit = (BlockHitResult) this.minecraft.hitResult;
			x = (double) hit.getBlockPos().getX();
			y = (double) hit.getBlockPos().getY();
			z = (double) hit.getBlockPos().getZ();
		} else if (this.minecraft.player != null) {
			x = this.minecraft.player.getX();
			y = this.minecraft.player.getY();
			z = this.minecraft.player.getZ();
		} else {
			return;
		}
		this.setValue("x", NpcScreenText.formatNumber(x));
		this.setValue("y", NpcScreenText.formatNumber(y));
		this.setValue("z", NpcScreenText.formatNumber(z));
		this.updatePreview();
	}

	private void setValue(String key, String value) {
		if (this.widgets.get(key) instanceof EditBox box) {
			box.setValue(value);
		}
	}

	private void accept() {
		this.clearErrors();
		Map<String, String> values = this.collectValues();
		boolean invalid = false;
		for (ParamField field : this.fields.values()) {
			if (!FormParams.visible(field, values)) {
				continue;
			}
			if (!FormParams.isValid(field, values.get(field.key()))) {
				this.fieldErrors.put(field.key(), Component.translatable("npcplayers.error.not_number"));
				invalid = true;
			}
		}
		if (invalid) {
			return;
		}
		JsonObject params = FormParams.build(this.action, values);
		if (params == null) {
			this.generalError = Component.translatable("npcplayers.error.not_number");
			return;
		}
		String errorKey = this.action.validate(params);
		if (errorKey != null) {
			this.generalError = Component.translatable(errorKey);
			return;
		}
		this.onAccept.accept(params);
		this.goBack();
	}

	@Override
	protected void afterBuild() {
		if (this.firstEdit != null) {
			this.setInitialFocus(this.firstEdit);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int x = this.formX();
		int labelWidth = 140;
		graphics.text(this.font, this.title, x, 18, 0xFFFFFF);
		for (ParamField field : this.fields.values()) {
			AbstractWidget widget = this.widgets.get(field.key());
			Integer y = this.labelY.get(field.key());
			if (widget == null || y == null || !widget.visible) {
				continue;
			}
			Component label = Component.translatable("npcplayers.param." + this.action.id().getPath() + "."
					+ field.key());
			graphics.text(this.font, label, x, y + 6, 0xDDDDDD);
			this.drawError(graphics, field.key(), x + labelWidth, y + 21);
		}
		int previewY = 30;
		Component previewText = this.preview == null
				? Component.translatable("npcplayers.screen.params.no_preview")
				: Component.translatable("npcplayers.screen.params.preview", this.preview);
		graphics.textWithWordWrap(this.font, previewText, x, previewY, this.width - x * 2, 0xDDDDDD);
		this.drawGeneralError(graphics, x, this.height - 52, this.width - x * 2);
	}
}
