package com.pey.npcplayers.client.screen;

import com.google.gson.JsonObject;
import com.pey.npcplayers.client.NpcPlayersClient;
import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.ConfigView;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.store.ModConfig;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import org.jspecify.annotations.Nullable;

/** Configuración del servidor de NPCs. */
public final class ConfigScreen extends NpcScreen {
	private static final List<String> COLORS = List.of(
			"aqua", "green", "yellow", "gold", "light_purple", "gray", "blue", "white");

	private final boolean isOp;
	private @Nullable CycleButton<Boolean> nonOpsButton;
	private @Nullable EditBox prefixBox;
	private String selectedColor = ModConfig.DEFAULT_COLOR;
	private @Nullable Button saveButton;
	private final List<ColorSwatch> swatches = new java.util.ArrayList<>();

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
		this.selectedColor = config.color();
		UiLayout.Area area = this.content(620);
		int x = area.x() + 12;
		int y = area.y() + 12;
		int innerWidth = area.width() - 24;

		this.nonOpsButton = CycleButton.booleanBuilder(Component.translatable("npcplayers.screen.config.nonops_yes"),
				Component.translatable("npcplayers.screen.config.nonops_no"), config.nonOpsAllowed())
				.displayOnlyValue()
				.create(x, y + 26, Math.min(220, innerWidth), 20,
						Component.translatable("npcplayers.screen.config.nonops"));
		this.addRenderableWidget(this.nonOpsButton);

		this.prefixBox = new EditBox(this.font, x, y + 88, 120, 20,
				Component.translatable("npcplayers.screen.config.prefix"));
		this.prefixBox.setMaxLength(16);
		this.prefixBox.setValue(config.prefix());
		this.addRenderableWidget(this.prefixBox);

		this.swatches.clear();
		int swatchX = x + 160;
		for (String color : COLORS) {
			ColorSwatch swatch = new ColorSwatch(swatchX, y + 88, color);
			this.swatches.add(swatch);
			this.addRenderableWidget(swatch);
			swatchX += 24;
		}

		this.nonOpsButton.active = this.isOp;
		this.prefixBox.setEditable(this.isOp);
		for (ColorSwatch swatch : this.swatches) {
			swatch.active = this.isOp;
		}

		int footerY = UiLayout.footerY(this.height);
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(area.right() - 246, footerY, 120, 20)
				.build());
		this.saveButton = this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.save"),
				button -> this.save())
				.bounds(area.right() - 120, footerY, 120, 20)
				.build());
		this.saveButton.active = this.isOp;
	}

	private void save() {
		if (!this.isOp || this.nonOpsButton == null || this.prefixBox == null) {
			return;
		}
		this.clearErrors();
		JsonObject json = new JsonObject();
		json.addProperty("nonOpsAllowed", this.nonOpsButton.getValue());
		json.addProperty("prefix", this.prefixBox.getValue());
		json.addProperty("color", this.selectedColor);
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
		UiLayout.Area area = this.content(620);
		UiDraw.panel(graphics, area.x(), area.y(), area.width(), area.height());
		super.extractRenderState(graphics, mouseX, mouseY, a);
		this.drawHeader(graphics, this.title, null);

		int x = area.x() + 12;
		int y = area.y() + 12;
		int innerWidth = area.width() - 24;
		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.config.section.permissions"),
				x, y);
		graphics.text(this.font, Component.translatable("npcplayers.screen.config.nonops"), x, y + 12,
				UiColors.TEXT);
		graphics.fill(x, y + 58, x + innerWidth, y + 59, UiColors.PANEL_DARK);

		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.config.section.name"),
				x, y + 66);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.config.prefix"), x, y + 77);
		UiDraw.fieldLabel(graphics, this.font, Component.translatable("npcplayers.screen.config.color"), x + 160,
				y + 77);
		this.drawError(graphics, "prefix", x, y + 110);

		String prefix = this.prefixBox == null ? ModConfig.DEFAULT_PREFIX : this.prefixBox.getValue();
		ChatFormatting format = parseColor(this.selectedColor);
		graphics.text(this.font, Component.translatable("npcplayers.screen.config.preview"), x, y + 124,
				UiColors.TEXT_SECONDARY);
		graphics.text(this.font, Component.literal(prefix + " ").withStyle(style -> style.withColor(UiColors.PREFIX))
				.append(Component.translatable("npcplayers.screen.config.preview_name")
						.withStyle(format == null ? ChatFormatting.WHITE : format)),
				x + 76, y + 124, UiColors.TEXT);
		graphics.fill(x, y + 140, x + innerWidth, y + 141, UiColors.PANEL_DARK);

		UiDraw.sectionLabel(graphics, this.font, Component.translatable("npcplayers.screen.config.section.shortcut"),
				x, y + 148);
		String key = NpcPlayersClient.openManagerKey() == null ? ""
				: NpcPlayersClient.openManagerKey().getTranslatedKeyMessage().getString();
		Component openLabel = Component.translatable("npcplayers.screen.config.open_manager_label");
		graphics.text(this.font, openLabel, x, y + 160, UiColors.TEXT);
		int keyX = x + this.font.width(openLabel) + 6;
		graphics.fill(keyX, y + 158, keyX + this.font.width(key) + 10, y + 174, UiColors.INPUT_BG);
		graphics.outline(keyX, y + 158, this.font.width(key) + 10, 16, UiColors.INPUT_BORDER);
		graphics.text(this.font, key, keyX + 5, y + 162, UiColors.TEXT);
		UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.config.shortcut_hint"), x,
				y + 184, innerWidth, UiColors.TEXT_SECONDARY, 3);

		if (!this.isOp) {
			UiDraw.notice(graphics, x, y + 216, innerWidth, 26, UiColors.INFO_BG, UiColors.INFO_BORDER);
			UiDraw.wrapped(graphics, this.font, Component.translatable("npcplayers.screen.config.readonly"),
					x + 8, y + 223, innerWidth - 16, UiColors.INFO_TEXT, 2);
		}
		this.drawError(graphics, "color", x + 160, y + 110);
		this.drawGeneralError(graphics, x, y + 250, innerWidth);
	}

	private static ChatFormatting parseColor(String color) {
		try {
			return ChatFormatting.valueOf(color.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return ChatFormatting.AQUA;
		}
	}

	private static int rgb(String color) {
		ChatFormatting format = parseColor(color);
		TextColor textColor = TextColor.fromLegacyFormat(format);
		return 0xFF000000 | (textColor == null ? 0x7FD4FF : textColor.getValue());
	}

	private final class ColorSwatch extends AbstractWidget {
		private final String color;

		private ColorSwatch(int x, int y, String color) {
			super(x, y, 20, 20, Component.translatable("npcplayers.color." + color));
			this.color = color;
			this.setTooltip(Tooltip.create(Component.translatable("npcplayers.color." + color)));
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
			int fill = this.active ? rgb(this.color) : 0xFF4A4F59;
			graphics.fill(this.getX(), this.getY(), this.getX() + 20, this.getY() + 20, fill);
			graphics.outline(this.getX(), this.getY(), 20, 20, UiColors.BORDER);
			if (this.color.equals(selectedColor)) {
				graphics.outline(this.getX() - 2, this.getY() - 2, 24, 24, UiColors.TEXT);
			}
			if (this.isHovered() && this.active) {
				graphics.outline(this.getX(), this.getY(), 20, 20, UiColors.ROW_SELECTED_BORDER);
			}
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			if (ConfigScreen.this.isOp) {
				ConfigScreen.this.selectedColor = this.color;
			}
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			output.add(NarratedElementType.TITLE, this.getMessage());
		}
	}
}
