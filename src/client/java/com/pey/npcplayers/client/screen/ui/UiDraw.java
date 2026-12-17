package com.pey.npcplayers.client.screen.ui;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/** Dibujo repetido de paneles, etiquetas y textos de las pantallas. */
public final class UiDraw {
	private UiDraw() {
	}

	/** Panel translúcido: un velo oscuro sin borde que deja ver el mundo. */
	public static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		if (width <= 0 || height <= 0) {
			return;
		}
		graphics.fill(x, y, x + width, y + height, UiColors.GLASS);
	}

	/** Fila de lista translúcida; la seleccionada lleva tinte azul y borde blanco. */
	public static void glassRow(GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean selected) {
		graphics.fill(x, y, x + width, y + height, selected ? UiColors.GLASS_ROW_SELECTED : UiColors.GLASS_ROW);
		if (selected) {
			graphics.outline(x, y, width, height, UiColors.GLASS_ROW_SELECTED_BORDER);
		}
	}

	/** Línea separadora horizontal de 1 px. */
	public static void separator(GuiGraphicsExtractor graphics, int x, int y, int width) {
		graphics.fill(x, y, x + width, y + 1, UiColors.SEPARATOR);
	}

	/** Título centrado a tamaño normal; el resumen opcional sigue en gris tras « · ». */
	public static void title(GuiGraphicsExtractor graphics, Font font, Component title, @Nullable Component summary, int centerX,
			int y) {
		MutableComponent line = Component.empty().append(title.copy().withStyle(style -> style.withColor(UiColors.TEXT)));
		if (summary != null) {
			line.append(Component.literal(" · ").append(summary).withStyle(style -> style.withColor(UiColors.TEXT_SECONDARY)));
		}
		graphics.centeredText(font, line, centerX, y, UiColors.TEXT);
	}

	public static void row(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
		graphics.fill(x, y, x + width, y + height, color);
	}

	public static void sectionLabel(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y) {
		String upper = text.getString().toUpperCase(Locale.ROOT);
		graphics.text(font, Component.literal(upper).withStyle(style -> style.withColor(UiColors.LABEL)), x, y,
				UiColors.LABEL);
	}

	public static void sectionLabel(GuiGraphicsExtractor graphics, Font font, String text, int x, int y) {
		sectionLabel(graphics, font, Component.literal(text), x, y);
	}

	/** Etiqueta de sección recortada al ancho disponible. */
	public static void sectionLabel(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y,
			int maxWidth) {
		String upper = text.getString().toUpperCase(Locale.ROOT);
		graphics.text(font, Component.literal(ellipsize(font, upper, maxWidth))
				.withStyle(style -> style.withColor(UiColors.LABEL)), x, y, UiColors.LABEL);
	}

	public static void fieldLabel(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y) {
		sectionLabel(graphics, font, text, x, y);
	}

	/** Dibuja un texto con salto de línea y devuelve la Y siguiente. */
	public static int wrapped(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int width, int color) {
		return wrapped(graphics, font, text, x, y, width, color, Integer.MAX_VALUE);
	}

	/** Igual, limitando el número de líneas dibujadas. */
	public static int wrapped(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int width,
			int color, int maxLines) {
		List<FormattedCharSequence> lines = font.split(text, Math.max(1, width));
		int drawn = 0;
		for (FormattedCharSequence line : lines) {
			if (drawn >= maxLines) {
				break;
			}
			graphics.text(font, line, x, y, color);
			y += 9;
			drawn++;
		}
		return y;
	}

	public static int wrappedHeight(Font font, Component text, int width) {
		return font.split(text, Math.max(1, width)).size() * 9;
	}

	/** Igual que {@link #wrapped} pero la última línea termina en «…» si el texto no cabe. */
	public static int wrappedEllipsized(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y,
			int width, int color, int maxLines) {
		List<FormattedCharSequence> lines = font.split(text, Math.max(1, width));
		int drawn = 0;
		for (FormattedCharSequence line : lines) {
			if (drawn >= maxLines) {
				break;
			}
			if (drawn == maxLines - 1 && lines.size() > maxLines) {
				String ellipsis = "…";
				String cut = font.plainSubstrByWidth(plainText(line),
						Math.max(0, width - font.width(ellipsis))) + ellipsis;
				graphics.text(font, Component.literal(cut).withStyle(text.getStyle()), x, y, color);
			} else {
				graphics.text(font, line, x, y, color);
			}
			y += 9;
			drawn++;
		}
		return y;
	}

	private static String plainText(FormattedCharSequence line) {
		StringBuilder builder = new StringBuilder();
		line.accept((index, style, codePoint) -> {
			builder.appendCodePoint(codePoint);
			return true;
		});
		return builder.toString();
	}

	public static String ellipsize(Font font, String text, int width) {
		if (font.width(text) <= width) {
			return text;
		}
		String ellipsis = "…";
		int available = Math.max(0, width - font.width(ellipsis));
		return font.plainSubstrByWidth(text, available) + ellipsis;
	}

	/** Pista del campo recortada con «…»: vanilla no la recorta y se sale del borde. */
	public static void hint(EditBox box, Font font, Component hint) {
		box.setHint(ellipsize(font, hint, box.getInnerWidth()));
	}

	public static Component ellipsize(Font font, Component text, int width) {
		if (font.width(text) <= width) {
			return text;
		}
		String raw = text.getString();
		String ellipsis = "…";
		int available = Math.max(0, width - font.width(ellipsis));
		MutableComponent cut = Component.literal(font.plainSubstrByWidth(raw, available));
		return cut.append(Component.literal(ellipsis).withStyle(style -> style.withColor(UiColors.TEXT_SECONDARY)));
	}

	/** Recorta conservando el estilo (color) del texto. */
	public static Component ellipsizeStyled(Font font, Component text, int width) {
		if (font.width(text) <= width) {
			return text;
		}
		if (width <= 0) {
			return Component.empty();
		}
		String ellipsis = "…";
		int available = Math.max(0, width - font.width(ellipsis));
		MutableComponent cut = Component.literal(font.plainSubstrByWidth(text.getString(), available))
				.withStyle(text.getStyle());
		return cut.append(Component.literal(ellipsis).withStyle(style -> style.withColor(UiColors.TEXT_SECONDARY)));
	}

	/** Une dos textos con estilo propio (prefijo y nombre) recortando por partes. */
	public static Component twoPartLine(Font font, Component first, Component second, int width) {
		if (width <= 0) {
			return Component.empty();
		}
		if (font.width(first) >= width) {
			return ellipsizeStyled(font, first, width);
		}
		MutableComponent line = Component.empty().append(first);
		line.append(ellipsizeStyled(font, second, width - font.width(first)));
		return line;
	}

	/** Título grande (escala 1,5) usado en las cabeceras. */
	public static void bigTitle(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(1.5F, 1.5F);
		graphics.text(font, text.copy().withStyle(style -> style.withColor(color)), 0, 0, color);
		graphics.pose().popMatrix();
	}

	public static void bigCenteredTitle(GuiGraphicsExtractor graphics, Font font, Component text, int centerX, int y,
			int color) {
		int width = Math.round(font.width(text) * 1.5F);
		bigTitle(graphics, font, text, centerX - width / 2, y, color);
	}

	public static void notice(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int background, int border) {
		graphics.fill(x, y, x + width, y + height, background);
		graphics.outline(x, y, width, height, border);
	}

	public static void chip(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int width, int height) {
		graphics.fill(x, y, x + width, y + height, UiColors.CHIP_BG);
		graphics.outline(x, y, width, height, UiColors.BORDER);
		graphics.centeredText(font, text, x + width / 2, y + (height - 8) / 2, UiColors.PREFIX);
	}
}
