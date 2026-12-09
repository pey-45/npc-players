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
		UiLayout.Area area = this.content(620);
		this.panelX = area.x();
		this.panelY = area.y();
		this.innerX = this.panelX + 12;
		this.innerWidth = area.width() - 24;
		int nameWidth = Math.min(420, this.innerWidth);
		int rowWidth = this.innerWidth;
		int columnWidth = Math.max(70, (rowWidth - GAP * 2) / 3);

		this.nameBox = new EditBox(this.font, this.innerX, this.panelY + 50, nameWidth, FIELD_HEIGHT,
				Component.translatable("npcplayers.screen.edit.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setValue(this.draft.name());
		this.nameBox.setHint(Component.translatable("npcplayers.screen.edit.name_hint_short"));
		this.nameBox.setResponder(value -> this.updateSaveState());
		this.addRenderableWidget(this.nameBox);

		int positionButtonWidth = Math.min(180, Math.max(120, this.innerWidth / 3));
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.edit.use_my_position"),
				button -> this.useMyPosition())
				.bounds(this.innerX + this.innerWidth - positionButtonWidth, this.panelY + 86, positionButtonWidth, 20)
				.build());

		this.xBox = this.addCoordinateBox(this.innerX, this.panelY + 121, columnWidth,
				Component.translatable("npcplayers.screen.edit.x"), NpcScreenText.formatNumber(position.x()));
		this.yBox = this.addCoordinateBox(this.innerX + columnWidth + GAP, this.panelY + 121, columnWidth,
				Component.translatable("npcplayers.screen.edit.y"), NpcScreenText.formatNumber(position.y()));
		this.zBox = this.addCoordinateBox(this.innerX + (columnWidth + GAP) * 2, this.panelY + 121, columnWidth,
				Component.translatable("npcplayers.screen.edit.z"), NpcScreenText.formatNumber(position.z()));
		this.yawBox = this.addCoordinateBox(this.innerX, this.panelY + 165, columnWidth,
				Component.translatable("npcplayers.screen.edit.yaw"), NpcScreenText.formatNumber(position.yaw()));
		this.pitchBox = this.addCoordinateBox(this.innerX + columnWidth + GAP, this.panelY + 165, columnWidth,
				Component.translatable("npcplayers.screen.edit.pitch"), NpcScreenText.formatNumber(position.pitch()));

		List<String> dimensions = this.knownDimensions(position.dimension());
		this.dimensionButton = CycleButton.builder(NpcEditScreen::dimensionLabel, position.dimension())
				.withValues(dimensions)
				.displayOnlyValue()
				.withTooltip(value -> Tooltip.create(Component.literal(value)))
				.create(this.innerX + (columnWidth + GAP) * 2, this.panelY + 165, columnWidth, 20,
						Component.translatable("npcplayers.screen.edit.dimension"));
		this.addRenderableWidget(this.dimensionButton);

		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.edit.edit_sequence"),
				button -> this.openSequence())
				.bounds(this.innerX + this.innerWidth - 150, this.panelY + 212, 140, 20)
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

	private EditBox addCoordinateBox(int x, int y, int width, Component narration, String value) {
		EditBox box = new EditBox(this.font, x, y, width, FIELD_HEIGHT, narration);
		box.setMaxLength(40);
		box.setValue(value);
		box.setResponder(text -> this.updateSaveState());
		this.addRenderableWidget(box);
		return box;
	}

	private NpcDefinition defaultDefinition() {
		return new NpcDefinition("", this.defaultPosition(), Sequence.empty(), null);
	}

	private SavedPosition defaultPosition() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return new SavedPosition(0.0, 64.0, 0.0, 0.0F, 0.0F, DEFAULT_DIMENSION);
		}
		return new SavedPosition(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(),
				player.level().dimension().identifier().toString());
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

	private static Component dimensionLabel(String id) {
		return switch (id) {
			case "minecraft:overworld" -> Component.translatable("npcplayers.dimension.overworld.short");
			case "minecraft:the_nether" -> Component.translatable("npcplayers.dimension.the_nether.short");
			case "minecraft:the_end" -> Component.translatable("npcplayers.dimension.the_end.short");
			default -> Component.literal(id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id);
		};
	}

	private void useMyPosition() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return;
		}
		if (this.xBox != null) {
			this.xBox.setValue(NpcScreenText.formatNumber(player.getX()));
		}
		if (this.yBox != null) {
			this.yBox.setValue(NpcScreenText.formatNumber(player.getY()));
		}
		if (this.zBox != null) {
			this.zBox.setValue(NpcScreenText.formatNumber(player.getZ()));
		}
		if (this.yawBox != null) {
			this.yawBox.setValue(NpcScreenText.formatNumber(player.getYRot()));
		}
		if (this.pitchBox != null) {
			this.pitchBox.setValue(NpcScreenText.formatNumber(player.getXRot()));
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
		Double x = this.read(this.xBox);
		Double y = this.read(this.yBox);
		Double z = this.read(this.zBox);
		Double yaw = this.read(this.yawBox);
		Double pitch = this.read(this.pitchBox);
		SavedPosition old = this.draft.position() == null ? this.defaultPosition() : this.draft.position();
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
			this.localErrors.put("name", Component.translatable("npcplayers.error.name_format"));
		}
		Double x = this.read(this.xBox);
		Double y = this.read(this.yBox);
		Double z = this.read(this.zBox);
		Double yaw = this.read(this.yawBox);
		Double pitch = this.read(this.pitchBox);
		if (x == null && this.xBox != null) {
			this.localErrors.put("x", Component.translatable("npcplayers.error.not_number"));
		}
		if (y == null && this.yBox != null) {
			this.localErrors.put("y", Component.translatable("npcplayers.error.not_number"));
		}
		if (z == null && this.zBox != null) {
			this.localErrors.put("z", Component.translatable("npcplayers.error.not_number"));
		}
		if (yaw == null && this.yawBox != null) {
			this.localErrors.put("yaw", Component.translatable("npcplayers.error.yaw"));
		} else if (yaw != null && (yaw < -180.0 || yaw > 180.0)) {
			this.localErrors.put("yaw", Component.translatable("npcplayers.error.yaw"));
		}
		if (pitch == null && this.pitchBox != null) {
			this.localErrors.put("pitch", Component.translatable("npcplayers.error.pitch"));
		} else if (pitch != null && (pitch < -90.0 || pitch > 90.0)) {
			this.localErrors.put("pitch", Component.translatable("npcplayers.error.pitch"));
		}
		String dimension = this.dimensionButton == null ? DEFAULT_DIMENSION : this.dimensionButton.getValue();
		if (!this.serverDimensions().contains(dimension)) {
			this.localErrors.put("dimension", Component.translatable("npcplayers.error.dimension_missing"));
		}
		if (y != null) {
			double minY = dimension.equals("minecraft:overworld") ? -64.0 : 0.0;
			double maxY = dimension.equals("minecraft:overworld") ? 320.0 : 256.0;
			if (y < minY || y > maxY) {
				this.localErrors.put("y", Component.translatable("npcplayers.error.y_out_of_bounds",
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
		Double x = this.read(this.xBox);
		Double y = this.read(this.yBox);
		Double z = this.read(this.zBox);
		Double yaw = this.read(this.yawBox);
		Double pitch = this.read(this.pitchBox);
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

	private @Nullable Double read(@Nullable EditBox box) {
		if (box == null) {
			return null;
		}
		String raw = box.getValue().trim().replace(',', '.');
		if (raw.isEmpty()) {
			return null;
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
			this.handleResult(result, this::goBack);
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

	private void drawFieldError(GuiGraphicsExtractor graphics, String field, int x, int y) {
		Component error = this.fieldError(field);
		if (error != null) {
			graphics.text(this.font, UiDraw.ellipsize(this.font, error, this.innerWidth), x, y, UiColors.ERROR_TEXT);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area area = this.content(620);
		UiDraw.panel(graphics, area.x(), area.y(), area.width(), area.height());
		graphics.fill(this.innerX, this.panelY + 198, this.innerX + this.innerWidth, this.panelY + 238,
				UiColors.PANEL_DARK);
		graphics.outline(this.innerX, this.panelY + 198, this.innerWidth, 40, UiColors.BORDER);
		super.extractRenderState(graphics, mouseX, mouseY, a);

		Component subtitle = this.creating ? Component.translatable("npcplayers.screen.edit.subtitle.new") : null;
		this.drawHeader(graphics, this.title, subtitle);

		if (!this.fieldErrors.isEmpty() || !this.localErrors.isEmpty()) {
			UiDraw.notice(graphics, this.innerX, this.panelY + 8, this.innerWidth, 22,
					UiColors.ERROR_BG, UiColors.ERROR_BORDER);
			graphics.text(this.font, Component.translatable("npcplayers.screen.edit.error_banner"), this.innerX + 8,
					this.panelY + 15, UiColors.ERROR_TEXT);
		}

		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.name"), this.innerX,
				this.panelY + 38);
		if (this.fieldError("name") != null) {
			this.drawFieldError(graphics, "name", this.innerX, this.panelY + 73);
		} else {
			String prefix = this.prefixFromState();
			Component hint = Component.translatable("npcplayers.screen.edit.name_hint", prefix);
			graphics.text(this.font, UiDraw.ellipsize(this.font, hint, this.innerWidth), this.innerX,
					this.panelY + 73, UiColors.TEXT_SECONDARY);
		}

		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.position"),
				this.innerX, this.panelY + 90);

		int columnWidth = Math.max(70, (this.innerWidth - GAP * 2) / 3);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.x"), this.innerX,
				this.panelY + 110);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.y"),
				this.innerX + columnWidth + GAP, this.panelY + 110);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.z"),
				this.innerX + (columnWidth + GAP) * 2, this.panelY + 110);
		this.drawFieldError(graphics, "x", this.innerX, this.panelY + 142);
		this.drawFieldError(graphics, "y", this.innerX + columnWidth + GAP, this.panelY + 142);
		this.drawFieldError(graphics, "z", this.innerX + (columnWidth + GAP) * 2, this.panelY + 142);

		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.yaw"), this.innerX,
				this.panelY + 154);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.pitch"),
				this.innerX + columnWidth + GAP, this.panelY + 154);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.dimension"),
				this.innerX + (columnWidth + GAP) * 2, this.panelY + 154);
		this.drawFieldError(graphics, "yaw", this.innerX, this.panelY + 186);
		this.drawFieldError(graphics, "pitch", this.innerX + columnWidth + GAP, this.panelY + 186);
		this.drawFieldError(graphics, "dimension", this.innerX + (columnWidth + GAP) * 2, this.panelY + 186);

		Sequence sequence = this.draft == null ? Sequence.empty() : this.draft.sequence();
		Component steps = sequence.steps().isEmpty()
				? Component.translatable("npcplayers.screen.edit.no_steps")
				: Component.translatable("npcplayers.screen.edit.steps", sequence.steps().size());
		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.edit.sequence_label"),
				this.innerX + 8, this.panelY + 205);
		graphics.text(this.font, UiDraw.ellipsize(this.font, steps, Math.max(60, this.innerWidth - 178)),
				this.innerX + 8, this.panelY + 220, UiColors.TEXT);
		UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.edit.note"), this.innerX,
				this.panelY + 246, this.innerWidth, UiColors.TEXT_SECONDARY, 3);
		this.drawGeneralError(graphics, this.innerX, this.panelY + 272, this.innerWidth);
	}

	private String prefixFromState() {
		ClientNpcState.NpcListData data = ClientNpcState.list();
		return data == null ? "[NPC]" : data.config().prefix();
	}
}
