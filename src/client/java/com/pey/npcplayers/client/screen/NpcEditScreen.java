package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcNames;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.store.NpcJson;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Crear o editar un NPC. */
public final class NpcEditScreen extends NpcScreen {
	private static final String DEFAULT_DIMENSION = "minecraft:overworld";
	private static final int FIELD_HEIGHT = 20;
	private static final int FIELD_GAP = 5;
	private static final int SEQUENCE_BUTTON_WIDTH = 115;

	private final @Nullable NpcDefinition initial;
	private @Nullable NpcDefinition draft;
	private boolean creating;
	private final Map<String, Component> localErrors = new LinkedHashMap<>();
	/** Texto escrito en cada campo numérico, para conservarlo al reconstruir la pantalla. */
	private final Map<String, String> rawValues = new LinkedHashMap<>();
	/** Valor que toma un campo numérico vacío; es lo que muestra su pista en las coordenadas. */
	private @Nullable SavedPosition fallback;

	private @Nullable EditBox nameBox;
	private @Nullable EditBox xBox;
	private @Nullable EditBox yBox;
	private @Nullable EditBox zBox;
	private @Nullable EditBox yawBox;
	private @Nullable EditBox pitchBox;
	private @Nullable CycleButton<String> dimensionButton;
	private @Nullable Button saveButton;
	private int innerX;
	private int innerWidth;
	private int nameLabelY;
	private int nameFieldY;
	private int nameLineY;
	private int coordinateLabelY;
	private int coordinateFieldY;
	private int angleLabelY;
	private int angleFieldY;
	private int coordinateErrorY;
	private int dimensionY;
	private int separatorY;
	private int sequenceY;
	private int mouseX;
	private int mouseY;

	public NpcEditScreen(Screen parent, @Nullable NpcDefinition definition) {
		super(Component.translatable(definition == null ? "npcplayers.screen.edit.title.new"
				: "npcplayers.screen.edit.title", definition == null ? "" : definition.name()), parent);
		this.initial = definition;
		this.draft = definition;
		this.creating = definition == null;
	}

	@Override
	protected void build() {
		if (this.draft == null) {
			this.draft = this.defaultDefinition();
		}
		SavedPosition position = this.draft.position() == null ? this.defaultPosition() : this.draft.position();
		if (this.fallback == null) {
			this.fallback = this.creating ? this.defaultPosition() : position;
		}
		SavedPosition fallback = this.fallback;
		UiLayout.Area area = this.content(UiLayout.FORM_WIDTH);
		this.innerX = area.x();
		this.innerWidth = area.width();
		this.computeLayout(area.y(), 0);
		if (this.sequenceY + FIELD_HEIGHT > UiLayout.footerY(this.height) - 4) {
			this.computeLayout(area.y(), 2);
		}

		this.nameBox = new EditBox(this.font, this.innerX, this.nameFieldY, this.innerWidth, FIELD_HEIGHT,
				Component.translatable("npcplayers.screen.edit.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setValue(this.draft.name());
		UiDraw.hint(this.nameBox, this.font, Component.translatable("npcplayers.screen.edit.name_hint_short"));
		this.nameBox.setResponder(value -> this.updateSaveState());
		this.addRenderableWidget(this.nameBox);

		// Posición: X Y Z en una fila de tres; Giro e Inclinación debajo, en dos
		int third = UiLayout.buttonWidth(this.innerWidth, 3, FIELD_GAP);
		int half = UiLayout.buttonWidth(this.innerWidth, 2, FIELD_GAP);
		this.xBox = this.addCoordinateBox("x", this.columnX(0, 3), this.coordinateFieldY, third,
				Component.translatable("npcplayers.screen.edit.x"),
				Component.literal(NpcScreenText.formatNumber(fallback.x())), position.x());
		this.yBox = this.addCoordinateBox("y", this.columnX(1, 3), this.coordinateFieldY, third,
				Component.translatable("npcplayers.screen.edit.y"),
				Component.literal(NpcScreenText.formatNumber(fallback.y())), position.y());
		this.zBox = this.addCoordinateBox("z", this.columnX(2, 3), this.coordinateFieldY, this.lastWidth(3),
				Component.translatable("npcplayers.screen.edit.z"),
				Component.literal(NpcScreenText.formatNumber(fallback.z())), position.z());
		this.yawBox = this.addCoordinateBox("yaw", this.columnX(0, 2), this.angleFieldY, half,
				Component.translatable("npcplayers.screen.edit.yaw"),
				Component.translatable("npcplayers.screen.edit.yaw_hint"), position.yaw());
		this.pitchBox = this.addCoordinateBox("pitch", this.columnX(1, 2), this.angleFieldY, this.lastWidth(2),
				Component.translatable("npcplayers.screen.edit.pitch"),
				Component.translatable("npcplayers.screen.edit.pitch_hint"), position.pitch());

		int halfWidth = half;
		List<String> dimensions = this.knownDimensions(position.dimension());
		this.dimensionButton = CycleButton.builder(NpcScreenText::dimensionName, position.dimension())
				.withValues(dimensions)
				.withTooltip(value -> Tooltip.create(Component.literal(value)))
				.create(this.innerX, this.dimensionY, halfWidth, FIELD_HEIGHT,
						Component.translatable("npcplayers.screen.edit.dimension"),
						(button, value) -> this.updateSaveState());
		this.addRenderableWidget(this.dimensionButton);

		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.edit.use_my_position"),
				button -> this.useMyPosition())
				.bounds(UiLayout.buttonX(this.innerX, this.innerWidth, 2, FIELD_GAP, 1), this.dimensionY, halfWidth,
						FIELD_HEIGHT)
				.build());

		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.edit.edit_sequence"),
				button -> this.openSequence())
				.bounds(this.innerX + this.innerWidth - SEQUENCE_BUTTON_WIDTH, this.sequenceY,
						SEQUENCE_BUTTON_WIDTH, FIELD_HEIGHT)
				.build());

		int footerY = UiLayout.footerY(this.height);
		this.saveButton = this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.save"),
				button -> this.save())
				.bounds(this.innerX, footerY, halfWidth, FIELD_HEIGHT)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(UiLayout.buttonX(this.innerX, this.innerWidth, 2, FIELD_GAP, 1), footerY, halfWidth,
						FIELD_HEIGHT)
				.build());
		this.updateSaveState();
	}

	/**
	 * Filas compactas: etiqueta 9 + hueco 2 + campo 20, con una línea reservada de 11 bajo Nombre y Posición.
	 * En ventanas bajas (squeeze 2) se recortan los huecos entre filas para que la secuencia no pise el pie.
	 */
	private void computeLayout(int topY, int squeeze) {
		this.nameLabelY = topY;
		this.nameFieldY = this.nameLabelY + 11;
		this.nameLineY = this.nameFieldY + FIELD_HEIGHT + 2;
		this.coordinateLabelY = this.nameLineY + 11 + 4 - squeeze;
		this.coordinateFieldY = this.coordinateLabelY + 11;
		this.angleLabelY = this.coordinateFieldY + FIELD_HEIGHT + 4 - squeeze;
		this.angleFieldY = this.angleLabelY + 11;
		this.coordinateErrorY = this.angleFieldY + FIELD_HEIGHT + 2;
		this.dimensionY = this.coordinateErrorY + 11 + 1 - squeeze / 2;
		this.separatorY = this.dimensionY + FIELD_HEIGHT + 8 - squeeze * 2;
		this.sequenceY = this.separatorY + 1 + 6 - squeeze * 2;
	}

	/** Inicio de la columna index de una fila con count columnas iguales. */
	private int columnX(int index, int count) {
		return this.innerX + index * (UiLayout.buttonWidth(this.innerWidth, count, FIELD_GAP) + FIELD_GAP);
	}

	/** La última columna se queda con el sobrante del redondeo para acabar en el borde derecho. */
	private int lastWidth(int count) {
		return this.innerX + this.innerWidth - this.columnX(count - 1, count);
	}

	/**
	 * Campo numérico. Al crear empieza vacío y su pista dice qué valor tomará; al editar muestra el valor guardado.
	 * Lo que se haya escrito se conserva al reconstruir la pantalla.
	 */
	private EditBox addCoordinateBox(String field, int x, int y, int width, Component narration, Component hint,
			double value) {
		EditBox box = new EditBox(this.font, x, y, width, FIELD_HEIGHT, narration);
		box.setMaxLength(40);
		String raw = this.rawValues.get(field);
		box.setValue(raw != null ? raw : this.creating ? "" : NpcScreenText.formatNumber(value));
		UiDraw.hint(box, this.font, hint);
		box.setResponder(text -> {
			this.rawValues.put(field, text);
			this.updateSaveState();
		});
		this.addRenderableWidget(box);
		return box;
	}

	private NpcDefinition defaultDefinition() {
		return new NpcDefinition("", this.defaultPosition(), Sequence.empty(), null);
	}

	/** Posición del jugador truncada a bloque entero, sin giro ni inclinación. */
	private SavedPosition defaultPosition() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return new SavedPosition(0.0, 64.0, 0.0, 0.0F, 0.0F, DEFAULT_DIMENSION);
		}
		return new SavedPosition(Math.floor(player.getX()), Math.floor(player.getY()), Math.floor(player.getZ()),
				0.0F, 0.0F, player.level().dimension().identifier().toString());
	}

	private List<String> serverDimensions() {
		Set<String> ids = new LinkedHashSet<>();
		ids.add(DEFAULT_DIMENSION);
		ids.add("minecraft:the_nether");
		ids.add("minecraft:the_end");
		if (this.minecraft.getConnection() != null) {
			for (ResourceKey<Level> key : this.minecraft.getConnection().levels()) {
				ids.add(key.identifier().toString());
			}
		}
		if (this.minecraft.player != null) {
			ids.add(this.minecraft.player.level().dimension().identifier().toString());
		}
		return new ArrayList<>(ids);
	}

	private List<String> knownDimensions(String current) {
		Set<String> ids = new LinkedHashSet<>();
		if (current != null && !current.isEmpty()) {
			ids.add(current);
		}
		ids.addAll(this.serverDimensions());
		return new ArrayList<>(ids);
	}

	private void useMyPosition() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return;
		}
		if (this.xBox != null) {
			this.xBox.setValue(NpcScreenText.formatNumber(Math.floor(player.getX())));
		}
		if (this.yBox != null) {
			this.yBox.setValue(NpcScreenText.formatNumber(Math.floor(player.getY())));
		}
		if (this.zBox != null) {
			this.zBox.setValue(NpcScreenText.formatNumber(Math.floor(player.getZ())));
		}
		if (this.yawBox != null) {
			this.yawBox.setValue(NpcScreenText.formatNumber(Math.round(SavedPosition.normalizeYaw(player.getYRot()))));
		}
		if (this.pitchBox != null) {
			this.pitchBox.setValue(NpcScreenText.formatNumber(Math.round(SavedPosition.normalizePitch(player.getXRot()))));
		}
		String dimension = player.level().dimension().identifier().toString();
		if (this.dimensionButton != null) {
			this.dimensionButton.setValue(dimension);
		}
		this.updateSaveState();
	}

	private void openSequence() {
		this.syncDraft();
		if (this.draft == null) {
			return;
		}
		NpcDefinition current = this.draft;
		this.minecraft.gui.setScreen(new SequenceEditorScreen(this, current, null,
				sequence -> this.draft = current.withSequence(sequence)));
	}

	private void syncDraft() {
		if (this.draft == null) {
			return;
		}
		String name = this.nameBox == null ? this.draft.name() : this.nameBox.getValue().trim();
		SavedPosition old = this.draft.position() == null ? this.defaultPosition() : this.draft.position();
		Double x = this.read(this.xBox, this.fallbackX());
		Double y = this.read(this.yBox, this.fallbackY());
		Double z = this.read(this.zBox, this.fallbackZ());
		Double yaw = this.read(this.yawBox, this.fallbackYaw());
		Double pitch = this.read(this.pitchBox, this.fallbackPitch());
		SavedPosition position = new SavedPosition(
				x == null ? old.x() : x,
				y == null ? old.y() : y,
				z == null ? old.z() : z,
				yaw == null ? old.yaw() : yaw.floatValue(),
				pitch == null ? old.pitch() : pitch.floatValue(),
				this.dimensionButton == null ? old.dimension() : this.dimensionButton.getValue());
		this.draft = this.draft.withName(name).withPosition(position);
	}

	private void updateSaveState() {
		this.updateLocalErrors();
		if (this.saveButton != null) {
			this.saveButton.active = this.localErrors.isEmpty()
					&& this.nameBox != null && !this.nameBox.getValue().trim().isEmpty();
		}
	}

	private void updateLocalErrors() {
		this.localErrors.clear();
		String name = this.nameBox == null ? "" : this.nameBox.getValue().trim();
		if (!name.isEmpty() && !NpcNames.isValidFormat(name)) {
			this.localErrors.put("name", Component.translatable("npcplayers.error.name_format.short"));
		}
		Double x = this.read(this.xBox, this.fallbackX());
		Double y = this.read(this.yBox, this.fallbackY());
		Double z = this.read(this.zBox, this.fallbackZ());
		Double yaw = this.read(this.yawBox, this.fallbackYaw());
		Double pitch = this.read(this.pitchBox, this.fallbackPitch());
		if (x == null && this.xBox != null) {
			this.localErrors.put("x", Component.translatable("npcplayers.error.not_number.short"));
		}
		if (y == null && this.yBox != null) {
			this.localErrors.put("y", Component.translatable("npcplayers.error.not_number.short"));
		}
		if (z == null && this.zBox != null) {
			this.localErrors.put("z", Component.translatable("npcplayers.error.not_number.short"));
		}
		if (yaw == null && this.yawBox != null) {
			this.localErrors.put("yaw", Component.translatable("npcplayers.error.not_number.short"));
		} else if (yaw != null && (yaw < -180.0 || yaw > 180.0)) {
			this.localErrors.put("yaw", Component.translatable("npcplayers.error.range.short", "-180", "180"));
		}
		if (pitch == null && this.pitchBox != null) {
			this.localErrors.put("pitch", Component.translatable("npcplayers.error.not_number.short"));
		} else if (pitch != null && (pitch < -90.0 || pitch > 90.0)) {
			this.localErrors.put("pitch", Component.translatable("npcplayers.error.range.short", "-90", "90"));
		}
		String dimension = this.dimensionButton == null ? DEFAULT_DIMENSION : this.dimensionButton.getValue();
		if (!this.serverDimensions().contains(dimension)) {
			this.localErrors.put("dimension", Component.translatable("npcplayers.error.dimension_missing.short"));
		}
		if (y != null) {
			double minY = dimension.equals("minecraft:overworld") ? -64.0 : 0.0;
			double maxY = dimension.equals("minecraft:overworld") ? 320.0 : 256.0;
			if (y < minY || y > maxY) {
				this.localErrors.put("y", Component.translatable("npcplayers.error.range.short",
						NpcScreenText.formatNumber(minY), NpcScreenText.formatNumber(maxY)));
			}
		}
	}

	private void save() {
		this.clearErrors();
		this.updateLocalErrors();
		if (!this.localErrors.isEmpty()) {
			return;
		}
		String name = this.nameBox == null ? "" : this.nameBox.getValue().trim();
		Double x = this.read(this.xBox, this.fallbackX());
		Double y = this.read(this.yBox, this.fallbackY());
		Double z = this.read(this.zBox, this.fallbackZ());
		Double yaw = this.read(this.yawBox, this.fallbackYaw());
		Double pitch = this.read(this.pitchBox, this.fallbackPitch());
		if (x == null || y == null || z == null || yaw == null || pitch == null) {
			this.updateSaveState();
			return;
		}
		String dimension = this.dimensionButton == null ? DEFAULT_DIMENSION : this.dimensionButton.getValue();
		Sequence sequence = this.draft == null ? Sequence.empty() : this.draft.sequence();
		NpcDefinition definition = new NpcDefinition(name,
				new SavedPosition(x, y, z, yaw.floatValue(), pitch.floatValue(), dimension), sequence, null);
		this.draft = definition;
		this.trackRequest(ClientNet.saveNpc(this.creating ? null : this.originalName(), NpcJson.toJson(definition).toString()));
	}

	private String originalName() {
		return this.initial == null ? "" : this.initial.name();
	}

	private SavedPosition fallbackPosition() {
		return this.fallback != null ? this.fallback : this.defaultPosition();
	}

	private double fallbackX() {
		return this.fallbackPosition().x();
	}

	private double fallbackY() {
		return this.fallbackPosition().y();
	}

	private double fallbackZ() {
		return this.fallbackPosition().z();
	}

	private double fallbackYaw() {
		return this.fallbackPosition().yaw();
	}

	private double fallbackPitch() {
		return this.fallbackPosition().pitch();
	}

	/** Número del campo; vacío toma el valor de reserva y un texto que no es número da null. */
	private @Nullable Double read(@Nullable EditBox box, double whenEmpty) {
		if (box == null) {
			return null;
		}
		String raw = box.getValue().trim().replace(',', '.');
		if (raw.isEmpty()) {
			return whenEmpty;
		}
		try {
			double value = Double.parseDouble(raw);
			return Double.isFinite(value) ? value : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	@Override
	protected void refresh() {
		ClientNpcState.ResultView result = this.pollResult();
		if (result != null) {
			this.handleResult(result, () -> {
				if (this.parent instanceof ManagerScreen manager && this.draft != null) {
					manager.selectNpc(this.draft.name());
				}
				this.goBack();
			});
		}
	}

	@Override
	protected boolean acceptsField(String field) {
		return switch (field) {
			case "name", "x", "y", "z", "yaw", "pitch", "dimension" -> true;
			default -> false;
		};
	}

	@Override
	protected void afterBuild() {
		if (this.nameBox != null) {
			this.setInitialFocus(this.nameBox);
		}
	}

	private @Nullable Component fieldError(String field) {
		Component error = this.fieldErrors.get(field);
		return error != null ? error : this.localErrors.get(field);
	}

	/** Error de posición con el nombre del campo delante («Y: De -64 a 320»); los del servidor ya lo explican. */
	private @Nullable Component positionErrorLine(String field) {
		Component server = this.fieldErrors.get(field);
		if (server != null) {
			return server;
		}
		Component local = this.localErrors.get(field);
		if (local != null) {
			return Component.empty().append(this.fieldName(field)).append(Component.literal(": ")).append(local);
		}
		return null;
	}

	private Component fieldName(String field) {
		return switch (field) {
			case "x" -> Component.translatable("npcplayers.screen.edit.x");
			case "y" -> Component.translatable("npcplayers.screen.edit.y");
			case "z" -> Component.translatable("npcplayers.screen.edit.z");
			case "yaw" -> Component.translatable("npcplayers.screen.edit.yaw");
			case "pitch" -> Component.translatable("npcplayers.screen.edit.pitch");
			case "dimension" -> Component.translatable("npcplayers.screen.edit.dimension");
			default -> Component.literal(field);
		};
	}

	/** Borde rojo si el campo tiene error. */
	private void drawErrorBorder(GuiGraphicsExtractor graphics, String field) {
		FieldBounds target = this.widgetFor(field);
		if (target != null) {
			graphics.outline(target.x() - 1, target.y() - 1, target.width() + 2, target.height() + 2,
					UiColors.ERROR_BORDER);
		}
	}

	private record FieldBounds(int x, int y, int width, int height) {
	}

	private @Nullable FieldBounds widgetFor(String field) {
		net.minecraft.client.gui.components.AbstractWidget widget = switch (field) {
			case "name" -> this.nameBox;
			case "x" -> this.xBox;
			case "y" -> this.yBox;
			case "z" -> this.zBox;
			case "yaw" -> this.yawBox;
			case "pitch" -> this.pitchBox;
			case "dimension" -> this.dimensionButton;
			default -> null;
		};
		return widget == null ? null
				: new FieldBounds(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
	}

	private boolean overWidget(String field) {
		FieldBounds target = this.widgetFor(field);
		return target != null && this.mouseX >= target.x() && this.mouseX < target.x() + target.width()
				&& this.mouseY >= target.y() && this.mouseY < target.y() + target.height();
	}

	private @Nullable Component headerError() {
		if (this.generalError != null) {
			return this.generalError;
		}
		if (!this.fieldErrors.isEmpty() || !this.localErrors.isEmpty()) {
			return Component.translatable("npcplayers.screen.edit.error_banner");
		}
		return null;
	}

	/** Título con el prefijo de configuración delante del nombre, como en el gestor. */
	private Component headerTitle() {
		if (this.creating) {
			return Component.translatable("npcplayers.screen.edit.title.new");
		}
		Component name = Component.empty()
				.append(Component.literal(this.prefixFromState() + " ")
						.withStyle(style -> style.withColor(NpcScreenText.displayColor(this.colorFromState()))))
				.append(Component.literal(this.originalName()).withStyle(style -> style.withColor(UiColors.TEXT)));
		return Component.translatable("npcplayers.screen.edit.title", name);
	}

	/** Línea bajo Nombre: error, ayuda corta si aún no hay nombre o vista previa del nombre con su prefijo. */
	private void drawNameLine(GuiGraphicsExtractor graphics) {
		Component error = this.fieldError("name");
		if (error != null) {
			this.drawErrorBorder(graphics, "name");
			graphics.text(this.font, UiDraw.ellipsize(this.font, error, this.innerWidth), this.innerX,
					this.nameLineY, NpcScreenText.COLOR_ERROR);
			boolean overText = this.mouseX >= this.innerX && this.mouseX < this.innerX + this.innerWidth
					&& this.mouseY >= this.nameLineY && this.mouseY < this.nameLineY + 10;
			if ((overText || this.overWidget("name")) && this.font.width(error) > this.innerWidth) {
				graphics.setTooltipForNextFrame(this.font, error, this.mouseX, this.mouseY);
			}
			return;
		}
		String name = this.nameBox == null ? "" : this.nameBox.getValue().trim();
		if (name.isEmpty()) {
			Component help = Component.translatable("npcplayers.screen.edit.name_hint_short");
			graphics.text(this.font, UiDraw.ellipsize(this.font, help, this.innerWidth), this.innerX,
					this.nameLineY, UiColors.TEXT_SECONDARY);
			return;
		}
		Component first = Component.empty()
				.append(Component.translatable("npcplayers.screen.edit.will_look")
						.withStyle(style -> style.withColor(UiColors.TEXT_SECONDARY)))
				.append(Component.literal(" ").withStyle(style -> style.withColor(UiColors.TEXT_SECONDARY)));
		Component second = Component.literal(this.prefixFromState() + " " + name)
				.withStyle(style -> style.withColor(NpcScreenText.displayColor(this.colorFromState())));
		graphics.text(this.font, UiDraw.twoPartLine(this.font, first, second, this.innerWidth), this.innerX,
				this.nameLineY, UiColors.TEXT_SECONDARY);
	}

	/** Borde rojo de cada campo con error y una sola línea con el primer error de la fila de posición. */
	private void drawPositionErrors(GuiGraphicsExtractor graphics) {
		Component shown = null;
		for (String field : new String[] {"x", "y", "z", "yaw", "pitch", "dimension"}) {
			if (this.fieldError(field) != null) {
				this.drawErrorBorder(graphics, field);
			}
			if (shown == null) {
				shown = this.positionErrorLine(field);
			}
		}
		if (shown == null) {
			return;
		}
		graphics.text(this.font, UiDraw.ellipsize(this.font, shown, this.innerWidth), this.innerX,
				this.coordinateErrorY, NpcScreenText.COLOR_ERROR);
		boolean overText = this.mouseX >= this.innerX && this.mouseX < this.innerX + this.innerWidth
				&& this.mouseY >= this.coordinateErrorY && this.mouseY < this.coordinateErrorY + 10;
		boolean overField = false;
		for (String field : new String[] {"x", "y", "z", "yaw", "pitch", "dimension"}) {
			if (this.overWidget(field)) {
				overField = true;
			}
		}
		if ((overText || overField) && this.font.width(shown) > this.innerWidth) {
			graphics.setTooltipForNextFrame(this.font, shown, this.mouseX, this.mouseY);
		}
	}

	/** Fila de secuencia: resumen a la izquierda y botón para abrir el editor a la derecha. */
	private void drawSequenceRow(GuiGraphicsExtractor graphics) {
		Sequence sequence = this.draft == null ? Sequence.empty() : this.draft.sequence();
		int textWidth = Math.max(1, this.innerWidth - SEQUENCE_BUTTON_WIDTH - 8);
		int textY = this.sequenceY + 5;
		if (sequence.steps().isEmpty()) {
			graphics.text(this.font,
					UiDraw.ellipsize(this.font, Component.translatable("npcplayers.screen.edit.no_steps"), textWidth),
					this.innerX, textY, UiColors.TEXT);
			return;
		}
		Component label = Component.translatable("npcplayers.screen.edit.sequence_label");
		graphics.text(this.font, label, this.innerX, textY, UiColors.TEXT_SECONDARY);
		int valueX = this.innerX + this.font.width(label) + 4;
		Component value = Component.translatable("npcplayers.screen.manager.detail.sequence_value",
				NpcScreenText.count(sequence.steps().size(), "npcplayers.common.steps"),
				NpcScreenText.repeatSummary(sequence.repeat(), sequence.times()));
		graphics.text(this.font, UiDraw.ellipsize(this.font, value, Math.max(1, textWidth - (valueX - this.innerX))),
				valueX, textY, UiColors.TEXT);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		super.extractRenderState(graphics, mouseX, mouseY, a);

		this.drawHeader(graphics, this.headerTitle(), null);
		this.drawHeaderError(graphics, this.title, this.headerError(), UiLayout.FORM_WIDTH);

		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.name"), this.innerX,
				this.nameLabelY);
		this.drawNameLine(graphics);

		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.x"),
				this.columnX(0, 3), this.coordinateLabelY);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.y"),
				this.columnX(1, 3), this.coordinateLabelY);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.z"),
				this.columnX(2, 3), this.coordinateLabelY);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.yaw"),
				this.columnX(0, 2), this.angleLabelY);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.pitch"),
				this.columnX(1, 2), this.angleLabelY);
		this.drawPositionErrors(graphics);

		UiDraw.separator(graphics, this.innerX, this.separatorY, this.innerWidth);
		this.drawSequenceRow(graphics);
	}

	private String prefixFromState() {
		ClientNpcState.NpcListData data = ClientNpcState.list();
		return data == null ? "[NPC]" : data.config().prefix();
	}

	private String colorFromState() {
		ClientNpcState.NpcListData data = ClientNpcState.list();
		return data == null ? "aqua" : data.config().color();
	}
}
