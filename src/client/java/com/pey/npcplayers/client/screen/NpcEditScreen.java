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
	private static final int GAP = 8;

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
	private int panelX;
	private int panelY;
	private int innerX;
	private int innerWidth;
	private int innerY;
	private int nameLabelY;
	private int nameFieldY;
	private int nameErrorY;
	private int positionHeaderY;
	private int usePositionY;
	private int coordinateLabelY;
	private int coordinateFieldY;
	private int coordinateErrorY;
	private int angleLabelY;
	private int angleFieldY;
	private int angleErrorY;
	private int sequenceY;
	private int noteY;
	private int noteHeight;
	private int positionButtonWidth;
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
		UiLayout.Area area = this.editorArea();
		this.panelX = area.x();
		this.panelY = area.y();
		this.innerX = this.panelX + 12;
		this.innerWidth = area.width() - 24;
		this.computeLayout();
		int nameWidth = Math.min(420, this.innerWidth);
		int columnWidth = Math.max(70, (this.innerWidth - GAP * 2) / 3);

		this.nameBox = new EditBox(this.font, this.innerX, this.nameFieldY, nameWidth, FIELD_HEIGHT,
				Component.translatable("npcplayers.screen.edit.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setValue(this.draft.name());
		this.nameBox.setHint(Component.translatable("npcplayers.screen.edit.name_hint_short"));
		this.nameBox.setResponder(value -> this.updateSaveState());
		this.addRenderableWidget(this.nameBox);

		this.positionButtonWidth = Math.min(170, Math.max(120, this.innerWidth / 2));
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.edit.use_my_position"),
				button -> this.useMyPosition())
				.bounds(this.innerX + this.innerWidth - this.positionButtonWidth, this.usePositionY,
						this.positionButtonWidth, 20)
				.build());

		this.xBox = this.addCoordinateBox("x", this.innerX, this.coordinateFieldY, columnWidth,
				Component.translatable("npcplayers.screen.edit.x"),
				Component.literal(NpcScreenText.formatNumber(fallback.x())), position.x());
		this.yBox = this.addCoordinateBox("y", this.innerX + columnWidth + GAP, this.coordinateFieldY, columnWidth,
				Component.translatable("npcplayers.screen.edit.y"),
				Component.literal(NpcScreenText.formatNumber(fallback.y())), position.y());
		this.zBox = this.addCoordinateBox("z", this.innerX + (columnWidth + GAP) * 2, this.coordinateFieldY,
				columnWidth, Component.translatable("npcplayers.screen.edit.z"),
				Component.literal(NpcScreenText.formatNumber(fallback.z())), position.z());
		this.yawBox = this.addCoordinateBox("yaw", this.innerX, this.angleFieldY, columnWidth,
				Component.translatable("npcplayers.screen.edit.yaw"),
				Component.translatable("npcplayers.screen.edit.yaw_hint"), position.yaw());
		this.pitchBox = this.addCoordinateBox("pitch", this.innerX + columnWidth + GAP, this.angleFieldY, columnWidth,
				Component.translatable("npcplayers.screen.edit.pitch"),
				Component.translatable("npcplayers.screen.edit.pitch_hint"), position.pitch());

		List<String> dimensions = this.knownDimensions(position.dimension());
		this.dimensionButton = CycleButton.builder(NpcScreenText::dimensionName, position.dimension())
				.withValues(dimensions)
				.displayOnlyValue()
				.withTooltip(value -> Tooltip.create(Component.literal(value)))
				.create(this.innerX + (columnWidth + GAP) * 2, this.angleFieldY, columnWidth, 20,
						Component.translatable("npcplayers.screen.edit.dimension"));
		this.addRenderableWidget(this.dimensionButton);

		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.edit.edit_sequence"),
				button -> this.openSequence())
				.bounds(this.innerX + this.innerWidth - 150, this.sequenceY + 5, 140, 20)
				.build());

		int footerY = UiLayout.footerY(this.height);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(this.panelX, footerY, 120, 20)
				.build());
		this.saveButton = this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.save"),
				button -> this.save())
				.bounds(this.panelX + area.width() - 120, footerY, 120, 20)
				.build());
		this.updateSaveState();
	}

	/** El editor usa 10 px más arriba del área normal para que quepa el aviso completo. */
	private UiLayout.Area editorArea() {
		UiLayout.Area area = this.content(620);
		return new UiLayout.Area(area.x(), area.y() - 10, area.width(), area.height() + 10);
	}

	/** Filas compactas: etiqueta 10 + campo 20 + error 10, y bloque Secuencia de 30. */
	private void computeLayout() {
		this.innerY = this.panelY + 6;
		this.nameLabelY = this.innerY;
		this.nameFieldY = this.nameLabelY + 10;
		this.nameErrorY = this.nameFieldY + FIELD_HEIGHT;
		this.positionHeaderY = this.nameErrorY + 11;
		this.usePositionY = this.positionHeaderY - 4;
		this.coordinateLabelY = this.positionHeaderY + 18;
		this.coordinateFieldY = this.coordinateLabelY + 10;
		this.coordinateErrorY = this.coordinateFieldY + FIELD_HEIGHT;
		this.angleLabelY = this.coordinateErrorY + 10;
		this.angleFieldY = this.angleLabelY + 10;
		this.angleErrorY = this.angleFieldY + FIELD_HEIGHT;
		this.sequenceY = this.angleErrorY + 10;
		this.noteY = this.sequenceY + 32;
		this.noteHeight = UiDraw.wrappedHeight(this.font,
				Component.translatable("npcplayers.screen.edit.note"), this.innerWidth);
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
		box.setHint(hint);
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

	/**
	 * Error bajo un campo: borde rojo en el campo y texto corto debajo. Si no cabe entero, se ve completo al pasar el
	 * ratón por el campo o por el texto.
	 */
	private void drawFieldError(GuiGraphicsExtractor graphics, String field, int x, int y, int maxWidth) {
		Component error = this.fieldError(field);
		if (error == null) {
			return;
		}
		FieldBounds target = this.widgetFor(field);
		if (target != null) {
			graphics.outline(target.x() - 1, target.y() - 1, target.width() + 2, target.height() + 2,
					UiColors.ERROR_BORDER);
		}
		graphics.text(this.font, UiDraw.ellipsize(this.font, error, maxWidth), x, y + 1, UiColors.ERROR_TEXT);
		boolean overText = this.mouseX >= x && this.mouseX < x + maxWidth && this.mouseY >= y && this.mouseY < y + 10;
		boolean overField = target != null && this.mouseX >= target.x() && this.mouseX < target.x() + target.width()
				&& this.mouseY >= target.y() && this.mouseY < target.y() + target.height();
		if ((overText || overField) && this.font.width(error) > maxWidth) {
			graphics.setTooltipForNextFrame(this.font, error, this.mouseX, this.mouseY);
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

	private @Nullable Component headerError() {
		if (this.generalError != null) {
			return this.generalError;
		}
		if (!this.fieldErrors.isEmpty() || !this.localErrors.isEmpty()) {
			return Component.translatable("npcplayers.screen.edit.error_banner");
		}
		return null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		UiLayout.Area area = this.editorArea();
		UiDraw.panel(graphics, area.x(), area.y(), area.width(), area.height());
		UiDraw.notice(graphics, this.innerX, this.sequenceY, this.innerWidth, 30, UiColors.PANEL_DARK, UiColors.BORDER);
		super.extractRenderState(graphics, mouseX, mouseY, a);

		this.drawHeader(graphics, this.title, null);
		this.drawHeaderError(graphics, this.title, this.headerError(), 620);

		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.name"), this.innerX,
				this.nameLabelY);
		int nameTextWidth = Math.max(60, this.innerWidth - this.positionButtonWidth - 10);
		if (this.fieldError("name") != null) {
			this.drawFieldError(graphics, "name", this.innerX, this.nameErrorY, nameTextWidth);
		} else {
			Component prefix = Component.literal(this.prefixFromState())
					.withStyle(style -> style.withColor(NpcScreenText.displayColor(this.colorFromState())));
			Component hint = Component.translatable("npcplayers.screen.edit.name_hint", prefix);
			graphics.text(this.font, UiDraw.ellipsize(this.font, hint, nameTextWidth), this.innerX,
					this.nameErrorY, UiColors.TEXT_SECONDARY);
		}

		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.position"),
				this.innerX, this.positionHeaderY);

		int columnWidth = Math.max(70, (this.innerWidth - GAP * 2) / 3);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.x"), this.innerX,
				this.coordinateLabelY);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.y"),
				this.innerX + columnWidth + GAP, this.coordinateLabelY);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.z"),
				this.innerX + (columnWidth + GAP) * 2, this.coordinateLabelY);
		this.drawFieldError(graphics, "x", this.innerX, this.coordinateErrorY, columnWidth);
		this.drawFieldError(graphics, "y", this.innerX + columnWidth + GAP, this.coordinateErrorY, columnWidth);
		this.drawFieldError(graphics, "z", this.innerX + (columnWidth + GAP) * 2, this.coordinateErrorY,
				columnWidth);

		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.yaw"), this.innerX,
				this.angleLabelY);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.pitch"),
				this.innerX + columnWidth + GAP, this.angleLabelY);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.dimension"),
				this.innerX + (columnWidth + GAP) * 2, this.angleLabelY);
		this.drawFieldError(graphics, "yaw", this.innerX, this.angleErrorY, columnWidth);
		this.drawFieldError(graphics, "pitch", this.innerX + columnWidth + GAP, this.angleErrorY, columnWidth);
		this.drawFieldError(graphics, "dimension", this.innerX + (columnWidth + GAP) * 2, this.angleErrorY,
				columnWidth);

		Sequence sequence = this.draft == null ? Sequence.empty() : this.draft.sequence();
		Component steps = sequence.steps().isEmpty()
				? Component.translatable("npcplayers.screen.edit.no_steps")
				: NpcScreenText.count(sequence.steps().size(), "npcplayers.common.steps");
		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.sequence_label"),
				this.innerX + 8, this.sequenceY + 4);
		graphics.text(this.font, UiDraw.ellipsize(this.font, steps, Math.max(60, this.innerWidth - 178)),
				this.innerX + 8, this.sequenceY + 15, UiColors.TEXT);
		UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.edit.note"), this.innerX,
				this.noteY, this.innerWidth, UiColors.TEXT_SECONDARY);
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
