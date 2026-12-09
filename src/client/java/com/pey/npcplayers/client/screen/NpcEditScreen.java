package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcNames;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.store.NpcJson;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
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

	private final @Nullable NpcDefinition initial;
	private @Nullable NpcDefinition draft;
	private boolean creating;

	private @Nullable EditBox nameBox;
	private @Nullable EditBox xBox;
	private @Nullable EditBox yBox;
	private @Nullable EditBox zBox;
	private @Nullable EditBox yawBox;
	private @Nullable EditBox pitchBox;
	private @Nullable CycleButton<String> dimensionButton;
	private @Nullable Button saveButton;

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
		int x = this.formX();
		int fieldWidth = this.fieldWidth();

		this.nameBox = new EditBox(this.font, x, 44, fieldWidth, FIELD_HEIGHT,
				Component.translatable("npcplayers.screen.edit.name"));
		this.nameBox.setMaxLength(NpcNames.MAX);
		this.nameBox.setValue(this.draft.name());
		this.nameBox.setHint(Component.translatable("npcplayers.screen.edit.name_hint_short"));
		this.nameBox.setResponder(value -> this.updateSaveState());
		this.addRenderableWidget(this.nameBox);

		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.edit.use_my_position"),
				button -> this.useMyPosition())
				.bounds(this.width - x - 160, 80, 160, 20)
				.build());

		this.xBox = this.addCoordinateBox(x, 116, Component.translatable("npcplayers.screen.edit.x"),
				NpcScreenText.formatNumber(position.x()));
		this.yBox = this.addCoordinateBox(x + 88, 116, Component.translatable("npcplayers.screen.edit.y"),
				NpcScreenText.formatNumber(position.y()));
		this.zBox = this.addCoordinateBox(x + 176, 116, Component.translatable("npcplayers.screen.edit.z"),
				NpcScreenText.formatNumber(position.z()));
		this.yawBox = this.addCoordinateBox(x, 160, Component.translatable("npcplayers.screen.edit.yaw"),
				NpcScreenText.formatNumber(position.yaw()));
		this.pitchBox = this.addCoordinateBox(x + 88, 160, Component.translatable("npcplayers.screen.edit.pitch"),
				NpcScreenText.formatNumber(position.pitch()));

		List<String> dimensions = this.knownDimensions(position.dimension());
		this.dimensionButton = CycleButton.builder(NpcEditScreen::dimensionLabel, position.dimension())
				.withValues(dimensions)
				.displayOnlyValue()
				.create(x + 176, 160, Math.max(120, Math.min(220, this.width - x * 2 - 176)), 20,
						Component.translatable("npcplayers.screen.edit.dimension"));
		this.addRenderableWidget(this.dimensionButton);

		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.screen.edit.edit_sequence"),
				button -> this.openSequence())
				.bounds(Math.min(x + 180, this.width - 180), 198, 160, 20)
				.build());

		int footerY = this.height - 32;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(x, footerY, 120, 20)
				.build());
		this.saveButton = this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.save"),
				button -> this.save())
				.bounds(this.width - x - 120, footerY, 120, 20)
				.build());
		this.updateSaveState();
	}

	private EditBox addCoordinateBox(int x, int y, Component narration, String value) {
		EditBox box = new EditBox(this.font, x, y, 80, FIELD_HEIGHT, narration);
		box.setMaxLength(40);
		box.setValue(value);
		box.setResponder(text -> this.updateSaveState());
		this.addRenderableWidget(box);
		return box;
	}

	private int formX() {
		return Math.max(24, this.width / 10);
	}

	private int fieldWidth() {
		return Math.min(240, this.width - this.formX() * 2);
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

	private List<String> knownDimensions(String current) {
		Set<String> ids = new LinkedHashSet<>();
		ids.add(current == null ? DEFAULT_DIMENSION : current);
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

	private static Component dimensionLabel(String id) {
		return switch (id) {
			case "minecraft:overworld" -> Component.translatable("npcplayers.dimension.overworld");
			case "minecraft:the_nether" -> Component.translatable("npcplayers.dimension.the_nether");
			case "minecraft:the_end" -> Component.translatable("npcplayers.dimension.the_end");
			default -> Component.literal(id);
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
		if (this.saveButton != null) {
			this.saveButton.active = this.isFormValid();
		}
	}

	private boolean isFormValid() {
		if (this.nameBox == null || !NpcNames.isValidFormat(this.nameBox.getValue().trim())) {
			return false;
		}
		if (this.read(this.xBox) == null || this.read(this.yBox) == null || this.read(this.zBox) == null
				|| this.read(this.yawBox) == null || this.read(this.pitchBox) == null) {
			return false;
		}
		Double yaw = this.read(this.yawBox);
		Double pitch = this.read(this.pitchBox);
		return yaw != null && pitch != null && yaw >= -180.0 && yaw <= 180.0 && pitch >= -90.0 && pitch <= 90.0;
	}

	private void save() {
		this.clearErrors();
		String name = this.nameBox == null ? "" : this.nameBox.getValue().trim();
		if (!NpcNames.isValidFormat(name)) {
			this.fieldErrors.put("name", Component.translatable("npcplayers.error.name_format"));
		}
		Double x = this.requireNumber(this.xBox, "x");
		Double y = this.requireNumber(this.yBox, "y");
		Double z = this.requireNumber(this.zBox, "z");
		Double yaw = this.requireNumber(this.yawBox, "yaw");
		Double pitch = this.requireNumber(this.pitchBox, "pitch");
		if (yaw != null && (yaw < -180.0 || yaw > 180.0)) {
			this.fieldErrors.put("yaw", Component.translatable("npcplayers.error.yaw"));
		}
		if (pitch != null && (pitch < -90.0 || pitch > 90.0)) {
			this.fieldErrors.put("pitch", Component.translatable("npcplayers.error.pitch"));
		}
		if (!this.fieldErrors.isEmpty() || x == null || y == null || z == null || yaw == null || pitch == null) {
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

	private @Nullable Double requireNumber(@Nullable EditBox box, String field) {
		Double value = this.read(box);
		if (value == null) {
			this.fieldErrors.put(field, Component.translatable("npcplayers.error.not_number"));
		}
		return value;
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

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int x = this.formX();
		int titleY = 14;
		int nameY = 32;
		graphics.text(this.font, this.title, x, titleY, 0xFFFFFF);
		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.name"), x, nameY, 0xDDDDDD);
		if (this.fieldErrors.containsKey("name")) {
			this.drawError(graphics, "name", x, 68);
		} else {
			String prefix = prefixFromState();
			graphics.text(this.font, Component.translatable("npcplayers.screen.edit.name_hint", prefix), x, 68,
					NpcScreenText.COLOR_MUTED);
		}
		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.position"), x, 84, 0xFFFFFF);

		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.x"), x, 104, 0xDDDDDD);
		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.y"), x + 88, 104, 0xDDDDDD);
		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.z"), x + 176, 104, 0xDDDDDD);
		this.drawError(graphics, "x", x, 138);
		this.drawError(graphics, "y", x + 88, 138);
		this.drawError(graphics, "z", x + 176, 138);

		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.yaw"), x, 148, 0xDDDDDD);
		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.pitch"), x + 88, 148, 0xDDDDDD);
		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.dimension"), x + 176, 148, 0xDDDDDD);
		this.drawError(graphics, "yaw", x, 182);
		this.drawError(graphics, "pitch", x + 88, 182);
		this.drawError(graphics, "dimension", x + 176, 182);

		Sequence sequence = this.draft == null ? Sequence.empty() : this.draft.sequence();
		Component steps = sequence.steps().isEmpty()
				? Component.translatable("npcplayers.screen.edit.no_steps")
				: Component.translatable("npcplayers.screen.edit.steps", sequence.steps().size());
		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.sequence", steps), x, 198, 0xDDDDDD);
		graphics.text(this.font, Component.translatable("npcplayers.screen.edit.note"), x, 226,
				NpcScreenText.COLOR_MUTED);
		this.drawGeneralError(graphics, x, 246, this.width - x * 2);
	}

	private String prefixFromState() {
		ClientNpcState.NpcListData data = ClientNpcState.list();
		return data == null ? "[NPC]" : data.config().prefix();
	}
}
