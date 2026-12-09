package com.pey.npcplayers.client.screen;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/** Formulario genérico generado a partir de los campos de una acción. */
public final class StepParamsScreen extends NpcScreen {
	private final NpcAction action;
	private final JsonObject initial;
	private final Consumer<JsonObject> onAccept;
	private final @Nullable Screen acceptTarget;
	private final Map<String, ParamField> fields = new LinkedHashMap<>();
	private final Map<String, AbstractWidget> widgets = new LinkedHashMap<>();
	private final Map<String, Integer> labelY = new LinkedHashMap<>();
	private @Nullable Component preview;
	private @Nullable Button positionButton;
	private @Nullable EditBox firstEdit;

	private int panelX;
	private int panelY;
	private int innerX;
	private int innerWidth;
	private int contentBottom;

	public StepParamsScreen(Screen parent, NpcAction action, JsonObject initial, Consumer<JsonObject> onAccept) {
		this(parent, action, initial, onAccept, null, null);
	}

	public StepParamsScreen(Screen parent, NpcAction action, JsonObject initial, Consumer<JsonObject> onAccept,
			int stepNumber) {
		this(parent, action, initial, onAccept, null, stepNumber);
	}

	public StepParamsScreen(Screen parent, NpcAction action, JsonObject initial, Consumer<JsonObject> onAccept,
			@Nullable Screen acceptTarget, @Nullable Integer stepNumber) {
		super(Component.translatable(stepNumber == null ? "npcplayers.screen.params.title.new"
				: "npcplayers.screen.params.title",
				Component.translatable("npcplayers.action." + action.id().getPath()), stepNumber == null ? "" : stepNumber),
				parent);
		this.action = action;
		this.initial = initial == null ? action.defaultParams() : initial.deepCopy();
		this.onAccept = onAccept;
		this.acceptTarget = acceptTarget;
	}

	@Override
	protected void build() {
		this.fields.clear();
		this.widgets.clear();
		this.labelY.clear();
		this.firstEdit = null;
		UiLayout.Area area = this.content(620);
		this.panelX = area.x();
		this.panelY = area.y();
		this.innerX = this.panelX + 12;
		this.innerWidth = area.width() - 24;

		for (ParamField field : this.action.fields()) {
			this.fields.put(field.key(), field);
			Component label = Component.translatable("npcplayers.param." + this.action.id().getPath() + "."
					+ field.key());
			String value = FormParams.initialValue(this.initial, field);
			AbstractWidget widget = switch (field.type()) {
				case TEXT -> {
					EditBox box = new EditBox(this.font, 0, 0, this.innerWidth, 20, label);
					box.setMaxLength(256);
					box.setValue(value);
					box.setResponder(text -> this.updatePreview());
					yield box;
				}
				case INT, DOUBLE -> {
					EditBox box = new EditBox(this.font, 0, 0, this.innerWidth, 20, label);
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
							.create(0, 0, this.innerWidth, 20, label, (button, option) -> {
								this.layout();
								this.updatePreview();
							});
				}
				case BOOL -> Checkbox.builder(label, this.font)
						.pos(0, 0)
						.maxWidth(this.innerWidth)
						.selected(Boolean.parseBoolean(value))
						.onValueChange((checkbox, selected) -> this.updatePreview())
						.build();
			};
			if (widget instanceof EditBox box && this.firstEdit == null) {
				this.firstEdit = box;
			}
			this.widgets.put(field.key(), widget);
			this.addRenderableWidget(widget);
		}

		this.positionButton = this.addRenderableWidget(Button.builder(this.positionButtonLabel(),
				button -> this.fillPosition()).bounds(0, 0, 160, 20).build());

		int footerY = UiLayout.footerY(this.height);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(area.right() - 246, footerY, 120, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.params.accept"),
				button -> this.accept())
				.bounds(area.right() - 120, footerY, 120, 20)
				.build());
		this.layout();
		this.updatePreview();
	}

	private Component positionButtonLabel() {
		String key = this.hasBlockTarget() ? "npcplayers.screen.params.looked_block"
				: "npcplayers.screen.params.my_position";
		return Component.translatable(key);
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
			} else if (widget instanceof Checkbox checkbox) {
				values.put(entry.getKey(), Boolean.toString(checkbox.selected()));
			}
		}
		return values;
	}

	/** Recoloca solo los campos visibles para que los ocultos no ocupen sitio. */
	private void layout() {
		Map<String, String> values = this.collectValues();
		boolean positionVisible = this.hasVisiblePositionFields(values);
		int y = this.panelY + 12;
		if (positionVisible && this.positionButton != null) {
			this.positionButton.visible = true;
			this.positionButton.setX(this.innerX + this.innerWidth - 160);
			this.positionButton.setY(this.panelY + 8);
			y = this.panelY + 38;
		} else if (this.positionButton != null) {
			this.positionButton.visible = false;
		}
		this.labelY.clear();
		for (ParamField field : this.action.fields()) {
			AbstractWidget widget = this.widgets.get(field.key());
			if (widget == null) {
				continue;
			}
			boolean visible = FormParams.visible(field, values);
			widget.visible = visible;
			if (!visible) {
				continue;
			}
			widget.setX(this.innerX);
			widget.setWidth(this.innerWidth);
			if (field.type() == ParamField.Type.BOOL) {
				widget.setY(y);
				y += 26;
				continue;
			}
			this.labelY.put(field.key(), y);
			widget.setY(y + 11);
			y += 38;
		}
		this.contentBottom = y;
	}

	private boolean hasVisiblePositionFields(Map<String, String> values) {
		ParamField x = this.fields.get("x");
		ParamField y = this.fields.get("y");
		ParamField z = this.fields.get("z");
		if (x == null || y == null || z == null) {
			return false;
		}
		return FormParams.visible(x, values) && FormParams.visible(y, values) && FormParams.visible(z, values);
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
		if (this.acceptTarget != null) {
			this.minecraft.gui.setScreen(this.acceptTarget);
		} else {
			this.goBack();
		}
	}

	@Override
	protected void afterBuild() {
		if (this.firstEdit != null) {
			this.setInitialFocus(this.firstEdit);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area area = this.content(620);
		UiDraw.panel(graphics, area.x(), area.y(), area.width(), area.height());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		this.drawHeader(graphics, this.title, null);

		for (ParamField field : this.fields.values()) {
			AbstractWidget widget = this.widgets.get(field.key());
			Integer y = this.labelY.get(field.key());
			if (widget == null || y == null || !widget.visible) {
				continue;
			}
			Component label = Component.translatable("npcplayers.param." + this.action.id().getPath() + "."
					+ field.key());
			UiDraw.fieldLabel(graphics, this.font, label, this.innerX, y);
			this.drawError(graphics, field.key(), this.innerX, y + 32);
		}

		int lastY = this.panelY + 12;
		for (Integer value : this.labelY.values()) {
			lastY = Math.max(lastY, value + 38);
		}
		lastY = Math.max(lastY, this.contentBottom);
		int previewY = lastY + 4;
		int previewHeight = 38;
		UiDraw.notice(graphics, this.innerX, previewY, this.innerWidth, previewHeight, UiColors.PANEL_DARK,
				UiColors.BORDER);
		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.params.preview_label"),
				this.innerX + 8, previewY + 6);
		Component previewText = this.preview == null
				? Component.translatable("npcplayers.screen.params.no_preview")
				: this.preview;
		UiDraw.wrapped(graphics, this.font, previewText, this.innerX + 8, previewY + 18, this.innerWidth - 16,
				UiColors.TEXT, 2);

		Component note = this.note();
		if (note != null) {
			UiDraw.wrapped(graphics, this.font, note, this.innerX, previewY + previewHeight + 8,
					this.innerWidth, UiColors.TEXT_SECONDARY, 3);
		}
		this.drawGeneralError(graphics, this.innerX, UiLayout.footerY(this.height) - 16, this.innerWidth);
	}

	private @Nullable Component note() {
		return switch (this.action.id().getPath()) {
			case "click" -> Component.translatable("npcplayers.param.click.note");
			case "wait" -> Component.translatable("npcplayers.param.wait.note");
			case "block" -> Component.translatable("npcplayers.param.block.note");
			default -> null;
		};
	}
}
