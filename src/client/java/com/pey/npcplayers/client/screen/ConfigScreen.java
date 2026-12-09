package com.pey.npcplayers.client.screen;

import com.google.gson.JsonObject;
import com.pey.npcplayers.client.NpcPlayersClient;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.ConfigView;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.store.ModConfig;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Configuración del servidor de NPCs. */
public final class ConfigScreen extends NpcScreen {
	private static final List<String> COLORS = List.of(
			"black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
			"gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple",
			"yellow", "white");

	private final boolean isOp;
	private @Nullable CycleButton<Boolean> nonOpsButton;
	private @Nullable EditBox prefixBox;
	private @Nullable CycleButton<String> colorButton;
	private @Nullable Button saveButton;

	public ConfigScreen(Screen parent) {
		super(Component.translatable("npcplayers.screen.config.title"), parent);
		NpcListData data = ClientNpcState.list();
		this.isOp = data != null && data.isOp();
	}

	@Override
	protected void build() {
		NpcListData data = ClientNpcState.list();
		ConfigView config = data == null
				? new ConfigView(ModConfig.DEFAULT_NON_OPS_ALLOWED, ModConfig.DEFAULT_PREFIX, ModConfig.DEFAULT_COLOR)
				: data.config();
		int x = Math.max(30, this.width / 8);
		int fieldX = x + 220;

		this.nonOpsButton = CycleButton.booleanBuilder(Component.translatable("npcplayers.common.yes"),
				Component.translatable("npcplayers.common.no"), config.nonOpsAllowed())
				.displayOnlyValue()
				.create(fieldX, 58, 150, 20, Component.translatable("npcplayers.screen.config.nonops"));
		this.addRenderableWidget(this.nonOpsButton);

		this.prefixBox = new EditBox(this.font, fieldX, 90, 150, 20,
				Component.translatable("npcplayers.screen.config.prefix"));
		this.prefixBox.setMaxLength(16);
		this.prefixBox.setValue(config.prefix());
		this.addRenderableWidget(this.prefixBox);

		this.colorButton = CycleButton.builder(ConfigScreen::colorLabel, config.color())
				.withValues(COLORS)
				.displayOnlyValue()
				.create(fieldX, 122, 150, 20, Component.translatable("npcplayers.screen.config.color"));
		this.addRenderableWidget(this.colorButton);

		this.nonOpsButton.active = this.isOp;
		this.prefixBox.setEditable(this.isOp);
		this.colorButton.active = this.isOp;

		int footerY = this.height - 32;
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(x, footerY, 120, 20)
				.build());
		this.saveButton = this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.save"),
				button -> this.save())
				.bounds(this.width - x - 120, footerY, 120, 20)
				.build());
		this.saveButton.active = this.isOp;
	}

	private static Component colorLabel(String color) {
		return Component.translatable("npcplayers.color." + color).withStyle(parseColor(color));
	}

	private void save() {
		if (!this.isOp || this.nonOpsButton == null || this.prefixBox == null || this.colorButton == null) {
			return;
		}
		this.clearErrors();
		JsonObject json = new JsonObject();
		json.addProperty("nonOpsAllowed", this.nonOpsButton.getValue());
		json.addProperty("prefix", this.prefixBox.getValue());
		json.addProperty("color", this.colorButton.getValue());
		this.trackRequest(ClientNet.saveConfig(json.toString()));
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
		return "prefix".equals(field) || "color".equals(field);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		int x = Math.max(30, this.width / 8);
		graphics.text(this.font, this.title, x, 20, 0xFFFFFF);
		graphics.text(this.font, Component.translatable("npcplayers.screen.config.nonops"), x, 64, 0xDDDDDD);
		graphics.text(this.font, Component.translatable("npcplayers.screen.config.prefix"), x, 96, 0xDDDDDD);
		graphics.text(this.font, Component.translatable("npcplayers.screen.config.color"), x, 128, 0xDDDDDD);

		String prefix = this.prefixBox == null ? ModConfig.DEFAULT_PREFIX : this.prefixBox.getValue();
		String color = this.colorButton == null ? ModConfig.DEFAULT_COLOR : this.colorButton.getValue();
		Component preview = Component.literal(prefix + " "
				+ Component.translatable("npcplayers.screen.config.preview_name").getString())
				.withStyle(parseColor(color));
		graphics.text(this.font, Component.translatable("npcplayers.screen.config.preview"), x, 164, 0xDDDDDD);
		graphics.text(this.font, preview, x + 90, 164, 0xFFFFFF);

		String key = NpcPlayersClient.openManagerKey() == null ? ""
				: NpcPlayersClient.openManagerKey().getTranslatedKeyMessage().getString();
		graphics.text(this.font, Component.translatable("npcplayers.screen.config.shortcut", key), x, 188,
				NpcScreenText.COLOR_MUTED);
		if (!this.isOp) {
			graphics.textWithWordWrap(this.font, Component.translatable("npcplayers.screen.config.readonly"),
					x, 212, this.width - x * 2, NpcScreenText.COLOR_PAUSED);
		}
		this.drawError(graphics, "prefix", x, 110);
		this.drawError(graphics, "color", x, 142);
		this.drawGeneralError(graphics, x, 236, this.width - x * 2);
	}

	private static ChatFormatting parseColor(String color) {
		try {
			return ChatFormatting.valueOf(color.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return ChatFormatting.AQUA;
		}
	}
}
