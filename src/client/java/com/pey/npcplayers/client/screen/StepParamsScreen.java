package com.pey.npcplayers.client.screen;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
	private final Map<String, Integer> stackedLabelY = new LinkedHashMap<>();
	private final Map<String, Integer> errorY = new LinkedHashMap<>();
	private final Map<String, Integer> errorX = new LinkedHashMap<>();
	private final Map<String, Integer> errorWidth = new LinkedHashMap<>();
	private @Nullable Component preview;
	private @Nullable Button positionButton;
	private @Nullable EditBox firstEdit;

	private static final int PREVIEW_HEIGHT = 19;
	private static final int COLUMN_GAP = 10;
	private static final int ROW_GAP = 4;
	private static final int STACKED_LABEL_EXTRA = 11;
	private static final int ERROR_LINE_HEIGHT = 10;
	private int formX;
	private int formWidth;
	private int previewY;
	private int gridTop;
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
		this.stackedLabelY.clear();
		this.errorY.clear();
		this.errorX.clear();
		this.errorWidth.clear();
		this.firstEdit = null;
		UiLayout.Area area = this.content(UiLayout.FORM_WIDTH);
		this.formX = area.x();
		this.formWidth = area.width();
		this.previewY = UiLayout.TITLE_Y + 17;
		this.gridTop = this.previewY + PREVIEW_HEIGHT + 10;

		for (ParamField field : this.action.fields()) {
			this.fields.put(field.key(), field);
			Component label = this.paramLabel(field);
			String value = FormParams.initialValue(this.initial, field);
			AbstractWidget widget = switch (field.type()) {
				case TEXT -> {
					EditBox box = new EditBox(this.font, 0, 0, this.formWidth, 20, label);
					box.setMaxLength(256);
					box.setValue(value);
					box.setResponder(text -> this.updatePreview());
					yield box;
				}
				case INT, DOUBLE -> {
					EditBox box = new EditBox(this.font, 0, 0, this.formWidth, 20, label);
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
							.create(0, 0, this.formWidth, 20, label, (button, option) -> {
								this.layout();
								this.updatePreview();
							});
				}
				case BOOL -> Checkbox.builder(label, this.font)
						.pos(0, 0)
						.maxWidth(this.formWidth)
						.selected(Boolean.parseBoolean(value))
						.onValueChange((checkbox, selected) -> {
							this.layout();
							this.updatePreview();
						})
						.build();
			};
			if (widget instanceof EditBox box && this.firstEdit == null) {
				this.firstEdit = box;
			}
			this.widgets.put(field.key(), widget);
			this.addRenderableWidget(widget);
		}

		this.positionButton = this.addRenderableWidget(Button.builder(this.positionButtonLabel(),
				button -> this.fillPosition()).bounds(0, 0, this.formWidth, 20).build());

		int footerY = UiLayout.footerY(this.height);
		int buttonGap = 10;
		int buttonWidth = UiLayout.buttonWidth(area.width(), 2, buttonGap);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.params.accept"),
				button -> this.accept())
				.bounds(UiLayout.buttonX(area.x(), area.width(), 2, buttonGap, 0), footerY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(UiLayout.buttonX(area.x(), area.width(), 2, buttonGap, 1), footerY, buttonWidth, 20)
				.build());
		this.layout();
		this.updatePreview();
	}

	private Component paramLabel(ParamField field) {
		return Component.translatable("npcplayers.param." + this.action.id().getPath() + "." + field.key());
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

	/** Rejilla de dos columnas; la vista previa queda arriba, bajo el título. */
	private void layout() {
		Map<String, String> values = this.collectValues();
		List<ParamField> visible = new ArrayList<>();
		for (ParamField field : this.action.fields()) {
			AbstractWidget widget = this.widgets.get(field.key());
			if (widget == null) {
				continue;
			}
			widget.visible = FormParams.visible(this.action.fields(), field, values);
			if (widget.visible) {
				visible.add(field);
			}
		}

		this.stackedLabelY.clear();
		this.errorY.clear();
		this.errorX.clear();
		this.errorWidth.clear();
		boolean positionVisible = this.hasVisiblePositionFields(values);
		if (this.positionButton != null) {
			this.positionButton.visible = false;
		}

		// Primero los campos fijos (selector incluido) y luego los que dependen de una opción:
		// al cambiar de opción solo cambia la parte de abajo.
		List<ParamField> ordered = new ArrayList<>();
		for (ParamField field : visible) {
			if (field.showIfKey() == null) {
				ordered.add(field);
			}
		}
		for (ParamField field : visible) {
			if (field.showIfKey() != null) {
				ordered.add(field);
			}
		}

		int y = this.gridTop;
		int i = 0;
		while (i < ordered.size()) {
			ParamField field = ordered.get(i);
			List<ParamField> row = new ArrayList<>();
			boolean fullRow = false;
			boolean xyzRow = false;
			if (this.hasKeys(ordered, i, "x", "y", "z")) {
				row.add(ordered.get(i));
				row.add(ordered.get(i + 1));
				row.add(ordered.get(i + 2));
				i += 3;
				xyzRow = true;
			} else if (this.isFullRow(field)) {
				row.add(field);
				i++;
				fullRow = true;
			} else {
				// Dos columnas: campos del mismo selector, o un selector con el campo que depende de él (zona y columna)
				row.add(field);
				i++;
				ParamField next = i < ordered.size() ? ordered.get(i) : null;
				if (next != null && !this.isFullRow(next) && !this.hasKeys(ordered, i, "x", "y", "z")
						&& (field.key().equals(next.showIfKey())
								|| Objects.equals(field.showIfKey(), next.showIfKey()) && !this.hasDependents(field))) {
					row.add(next);
					i++;
				}
			}

			int count = row.size();
			int colWidth;
			if (fullRow) {
				colWidth = this.formWidth;
			} else if (count == 3) {
				colWidth = Math.max(20, (this.formWidth - COLUMN_GAP * 2) / 3);
			} else {
				colWidth = Math.max(20, (this.formWidth - COLUMN_GAP) / 2);
			}

			// Las casillas de texto llevan siempre la etiqueta encima
			int rowHeight = 20;
			for (ParamField item : row) {
				// La casilla con campo dependiente reserva el alto del campo, para no moverse al marcarla
				if (this.hasLabelAbove(item) || item.type() == ParamField.Type.BOOL && this.hasDependents(item)) {
					rowHeight = 20 + STACKED_LABEL_EXTRA;
				}
			}
			boolean rowHasError = false;
			for (ParamField item : row) {
				if (this.fieldErrors.containsKey(item.key())) {
					rowHasError = true;
				}
			}
			int widgetY = y + rowHeight - 20;
			for (int c = 0; c < count; c++) {
				ParamField item = row.get(c);
				AbstractWidget widget = this.widgets.get(item.key());
				if (widget == null) {
					continue;
				}
				int colX = this.formX + c * (colWidth + COLUMN_GAP);
				widget.setX(colX);
				widget.setWidth(colWidth);
				widget.setY(widgetY);
				if (this.hasLabelAbove(item)) {
					this.stackedLabelY.put(item.key(), widgetY - STACKED_LABEL_EXTRA);
				}
				if (rowHasError && this.fieldErrors.containsKey(item.key())) {
					this.errorY.put(item.key(), y + rowHeight + 1);
					this.errorX.put(item.key(), colX);
					this.errorWidth.put(item.key(), colWidth);
				}
			}
			y += rowHeight + (rowHasError ? ERROR_LINE_HEIGHT : 0) + ROW_GAP;

			if (xyzRow && positionVisible && this.positionButton != null) {
				this.positionButton.visible = true;
				this.positionButton.setX(this.formX);
				this.positionButton.setWidth(this.formWidth);
				this.positionButton.setY(y);
				y += 20 + ROW_GAP;
			}
		}
		this.contentBottom = visible.isEmpty() ? this.gridTop : y - ROW_GAP;
	}

	/** Fila entera: texto, casillas sueltas y los selectores que siempre se ven. */
	private boolean isFullRow(ParamField field) {
		return field.type() == ParamField.Type.TEXT
				|| field.type() == ParamField.Type.BOOL && !this.hasDependents(field)
				|| field.type() == ParamField.Type.ENUM && field.showIfKey() == null;
	}

	/** Un selector con campos que dependen de él no se junta con otros: su fila es suya y de esos campos. */
	private boolean hasDependents(ParamField field) {
		for (ParamField other : this.action.fields()) {
			if (field.key().equals(other.showIfKey())) {
				return true;
			}
		}
		return false;
	}

	private boolean hasLabelAbove(ParamField field) {
		return field.type() != ParamField.Type.ENUM && field.type() != ParamField.Type.BOOL;
	}

	private boolean hasKeys(List<ParamField> fields, int start, String first, String... rest) {
		if (start + rest.length >= fields.size()) {
			return false;
		}
		if (!fields.get(start).key().equals(first)) {
			return false;
		}
		for (int k = 0; k < rest.length; k++) {
			if (start + k + 1 >= fields.size() || !fields.get(start + k + 1).key().equals(rest[k])) {
				return false;
			}
		}
		return true;
	}

	private boolean hasVisiblePositionFields(Map<String, String> values) {
		ParamField x = this.fields.get("x");
		ParamField y = this.fields.get("y");
		ParamField z = this.fields.get("z");
		if (x == null || y == null || z == null) {
			return false;
		}
		List<ParamField> all = this.action.fields();
		return FormParams.visible(all, x, values) && FormParams.visible(all, y, values)
				&& FormParams.visible(all, z, values);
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
			// Posición actual truncada a bloque entero, como en el resto de pantallas
			x = Math.floor(this.minecraft.player.getX());
			y = Math.floor(this.minecraft.player.getY());
			z = Math.floor(this.minecraft.player.getZ());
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
			if (!FormParams.visible(this.action.fields(), field, values)) {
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
		this.layout();
		UiDraw.panel(graphics, this.formX, this.previewY, this.formWidth, PREVIEW_HEIGHT);
		super.extractRenderState(graphics, mouseX, mouseY, a);
		this.drawHeader(graphics, this.title, null);

		Component previewText = this.preview == null
				? Component.translatable("npcplayers.screen.params.no_preview")
				: this.preview;
		String previewLine = UiDraw.ellipsize(this.font, previewText.getString(), this.formWidth - 12);
		graphics.centeredText(this.font, Component.literal(previewLine), this.formX + this.formWidth / 2,
				this.previewY + 5, UiColors.OK_TEXT);

		for (ParamField field : this.fields.values()) {
			AbstractWidget widget = this.widgets.get(field.key());
			if (widget == null || !widget.visible) {
				continue;
			}
			Component label = this.paramLabel(field);
			Integer aboveY = this.stackedLabelY.get(field.key());
			if (aboveY != null) {
				UiDraw.fieldLabel(graphics, this.font, label, widget.getX(), aboveY);
			}
			Component error = this.fieldErrors.get(field.key());
			Integer ey = this.errorY.get(field.key());
			if (error != null && ey != null) {
				graphics.outline(widget.getX() - 1, widget.getY() - 1, widget.getWidth() + 2,
						widget.getHeight() + 2, UiColors.ERROR_BORDER);
				int ex = this.errorX.getOrDefault(field.key(), widget.getX());
				int ew = this.errorWidth.getOrDefault(field.key(), widget.getWidth());
				graphics.text(this.font, UiDraw.ellipsize(this.font, error, Math.max(20, ew)), ex, ey,
						NpcScreenText.COLOR_ERROR);
			}
		}

		Component note = this.note();
		int noteY = this.contentBottom + 6;
		int noteEnd = noteY;
		if (note != null) {
			int maxLines = Math.max(1, (UiLayout.footerY(this.height) - 4 - noteY) / 9);
			noteEnd = UiDraw.wrappedEllipsized(graphics, this.font, note, this.formX, noteY, this.formWidth,
					UiColors.TEXT_SECONDARY, maxLines);
		}
		if (this.generalError != null) {
			int errorY = (note != null ? noteEnd : this.contentBottom) + 4;
			graphics.text(this.font, UiDraw.ellipsize(this.font, this.generalError.getString(), this.formWidth),
					this.formX, errorY, NpcScreenText.COLOR_ERROR);
		}
	}

	private @Nullable Component note() {
		return switch (this.action.id().getPath()) {
			case "click" -> Component.translatable("npcplayers.param.click.note");
			case "wait" -> Component.translatable("npcplayers.param.wait.note");
			case "pose" -> Component.translatable("npcplayers.param.pose.note");
			default -> null;
		};
	}
}
