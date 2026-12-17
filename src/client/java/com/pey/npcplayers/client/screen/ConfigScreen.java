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
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import org.jspecify.annotations.Nullable;

/** Configuración del servidor de NPCs. */
public final class ConfigScreen extends NpcScreen {
	private static final List<String> COLORS = List.of(
			"aqua", "green", "yellow", "gold", "light_purple", "gray", "blue", "white");
	private static final int SWATCH_SIZE = 20;
	private static final int SWATCH_GAP = 5;
	private static final int INFO_GLASS = (UiColors.INFO_BG & 0x00FFFFFF) | 0xBF000000;

	private final boolean isOp;
	private @Nullable CycleButton<Boolean> nonOpsButton;
	private @Nullable EditBox prefixBox;
	private String selectedColor = ModConfig.DEFAULT_COLOR;
	private @Nullable Button saveButton;
	private final List<ColorSwatch> swatches = new java.util.ArrayList<>();
	private int innerX;
	private int editX;
	private int permissionsLabelY;
	private int nonOpsY;
	private int permissionsSepY;
	private int nameLabelY;
	private int rowY;
	private int prefixErrorY;
	private int swatchY;
	private int colorErrorY;
	private int shortcutSepY;
	private int shortcutLabelY;
	private int shortcutButtonY;
	private int noteY;

	public ConfigScreen(Screen parent) {
		super(Component.translatable("npcplayers.screen.config.title_full"), parent);
		NpcListData data = ClientNpcState.list();
		this.isOp = data != null && data.isOp();
	}

	private void layout(UiLayout.Area area) {
		int y = area.y();
		this.innerX = area.x();
		this.permissionsLabelY = y;
		this.nonOpsY = y + 11;
		this.permissionsSepY = this.nonOpsY + 20 + 4;
		this.nameLabelY = this.permissionsSepY + 1 + 5;
		this.rowY = this.nameLabelY + 9 + 4;
		this.prefixErrorY = this.rowY + 21;
		this.swatchY = this.prefixErrorY + 10;
		this.colorErrorY = this.swatchY + 21;
		this.shortcutSepY = this.colorErrorY + 9 + 2;
		this.shortcutLabelY = this.shortcutSepY + 1 + 5;
		this.shortcutButtonY = this.shortcutLabelY + 11;
		this.noteY = this.shortcutButtonY + 23;
	}

	@Override
	protected void build() {
		NpcListData data = ClientNpcState.list();
		ConfigView config = data == null
				? new ConfigView(ModConfig.DEFAULT_NON_OPS_ALLOWED, ModConfig.DEFAULT_PREFIX, ModConfig.DEFAULT_COLOR)
				: data.config();
		this.selectedColor = config.color();
		UiLayout.Area area = this.content(UiLayout.FORM_WIDTH);
		this.layout(area);
		int columnWidth = area.width();

		this.nonOpsButton = CycleButton.booleanBuilder(
				Component.translatable("npcplayers.screen.config.nonops_all"),
				Component.translatable("npcplayers.screen.config.nonops_ops"), config.nonOpsAllowed())
				.displayOnlyValue()
				.create(this.innerX, this.nonOpsY, columnWidth, 20,
						Component.translatable("npcplayers.screen.config.nonops"));
		this.addRenderableWidget(this.nonOpsButton);

		Component prefixLabel = Component.translatable("npcplayers.screen.config.prefix");
		int labelWidth = this.font.width(prefixLabel.getString().toUpperCase(Locale.ROOT));
		this.editX = this.innerX + Math.max(40, labelWidth + 6);
		this.prefixBox = new EditBox(this.font, this.editX, this.rowY, 75, 20, prefixLabel);
		this.prefixBox.setMaxLength(16);
		this.prefixBox.setValue(config.prefix());
		this.addRenderableWidget(this.prefixBox);

		int totalWidth = COLORS.size() * SWATCH_SIZE + (COLORS.size() - 1) * SWATCH_GAP;
		int nextSwatchX = this.innerX + Math.max(0, (columnWidth - totalWidth) / 2);
		this.swatches.clear();
		for (String color : COLORS) {
			ColorSwatch swatch = new ColorSwatch(nextSwatchX, this.swatchY, color, SWATCH_SIZE);
			this.swatches.add(swatch);
			this.addRenderableWidget(swatch);
			nextSwatchX += SWATCH_SIZE + SWATCH_GAP;
		}

		this.nonOpsButton.active = this.isOp;
		this.prefixBox.setEditable(this.isOp);
		for (ColorSwatch swatch : this.swatches) {
			swatch.active = this.isOp;
		}

		String key = NpcPlayersClient.openManagerKey() == null ? ""
				: NpcPlayersClient.openManagerKey().getTranslatedKeyMessage().getString();
		Button shortcutButton = this.addRenderableWidget(Button.builder(
				Component.translatable("npcplayers.screen.config.open_manager", key),
				button -> this.minecraft.gui.setScreen(new KeyBindsScreen(this, this.minecraft.options)))
				.bounds(this.innerX, this.shortcutButtonY, columnWidth, 20)
				.build());
		shortcutButton.active = this.isOp;

		int footerY = UiLayout.footerY(this.height);
		int gap = 10;
		int buttonWidth = UiLayout.buttonWidth(columnWidth, 2, gap);
		this.saveButton = this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.save"),
				button -> this.save())
				.bounds(UiLayout.buttonX(this.innerX, columnWidth, 2, gap, 0), footerY, buttonWidth, 20)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.cancel"),
				button -> this.goBack())
				.bounds(UiLayout.buttonX(this.innerX, columnWidth, 2, gap, 1), footerY, buttonWidth, 20)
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

	private void drawCenteredSection(GuiGraphicsExtractor graphics, Component text, int x, int width, int y) {
		String upper = text.getString().toUpperCase(Locale.ROOT);
		int labelX = x + Math.max(0, (width - this.font.width(upper)) / 2);
		UiDraw.sectionLabel(graphics, this.font, text, labelX, y);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiLayout.Area area = this.content(UiLayout.FORM_WIDTH);
		this.layout(area);
		super.extractRenderState(graphics, mouseX, mouseY, a);
		this.drawHeader(graphics, this.title, null);
		this.drawHeaderError(graphics, this.title, this.generalError, UiLayout.FORM_WIDTH);

		int x = this.innerX;
		int width = area.width();
		this.drawCenteredSection(graphics, Component.translatable("npcplayers.screen.config.section.permissions"),
				x, width, this.permissionsLabelY);
		UiDraw.separator(graphics, x, this.permissionsSepY, width);

		this.drawCenteredSection(graphics, Component.translatable("npcplayers.screen.config.section.name"),
				x, width, this.nameLabelY);
		int textY = this.rowY + 6;
		Component prefixLabel = Component.translatable("npcplayers.screen.config.prefix");
		UiDraw.fieldLabel(graphics, this.font, prefixLabel, x, textY);

		int willX = this.editX + 75 + 8;
		Component willLook = Component.translatable("npcplayers.screen.config.will_look");
		graphics.text(this.font, willLook, willX, textY, UiColors.TEXT_SECONDARY);
		int previewX = willX + this.font.width(willLook) + 4;
		String prefix = this.prefixBox == null ? ModConfig.DEFAULT_PREFIX : this.prefixBox.getValue();
		ChatFormatting format = NpcScreenText.displayColor(this.selectedColor);
		Component preview = Component.literal(prefix + " ").withStyle(style -> style.withColor(format))
				.append(Component.translatable("npcplayers.screen.config.preview_name")
						.withStyle(style -> style.withColor(format)));
		int available = area.right() - previewX;
		if (available > 0) {
			graphics.text(this.font, UiDraw.ellipsizeStyled(this.font, preview, available), previewX, textY,
					UiColors.TEXT);
		}
		this.drawError(graphics, "prefix", x, this.prefixErrorY);
		this.drawError(graphics, "color", x, this.colorErrorY);
		UiDraw.separator(graphics, x, this.shortcutSepY, width);

		this.drawCenteredSection(graphics, Component.translatable("npcplayers.screen.config.section.shortcut"),
				x, width, this.shortcutLabelY);
		if (this.isOp) {
			graphics.centeredText(this.font, Component.translatable("npcplayers.screen.config.open_manager_note"),
					x + width / 2, this.noteY, UiColors.TEXT_SECONDARY);
		} else {
			int noticeHeight = Math.min(18, Math.max(12, area.bottom() - this.noteY));
			UiDraw.notice(graphics, x, this.noteY, width, noticeHeight, INFO_GLASS, UiColors.INFO_BORDER);
			Component readonly = UiDraw.ellipsize(this.font,
					Component.translatable("npcplayers.screen.config.readonly"), width - 16);
			graphics.text(this.font, readonly, x + 8, this.noteY + Math.max(1, (noticeHeight - 9) / 2),
					UiColors.INFO_TEXT);
		}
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

		private ColorSwatch(int x, int y, String color, int size) {
			super(x, y, size, size, Component.translatable("npcplayers.color." + color));
			this.color = color;
			this.setTooltip(Tooltip.create(Component.translatable("npcplayers.color." + color)));
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
			int size = this.getWidth();
			int fill = this.active ? rgb(this.color) : 0xFF4A4F59;
			graphics.fill(this.getX(), this.getY(), this.getX() + size, this.getY() + size, fill);
			graphics.outline(this.getX(), this.getY(), size, size, UiColors.BORDER);
			if (this.color.equals(selectedColor)) {
				graphics.outline(this.getX() - 2, this.getY() - 2, size + 4, size + 4, UiColors.TEXT);
			}
			if (this.isHovered() && this.active) {
				graphics.outline(this.getX(), this.getY(), size, size, UiColors.ROW_SELECTED_BORDER);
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
