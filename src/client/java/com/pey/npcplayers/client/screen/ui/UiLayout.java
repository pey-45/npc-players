package com.pey.npcplayers.client.screen.ui;

/** Zonas y reparto de botones calculados a partir del tamaño de la ventana. */
public final class UiLayout {
	public static final int HEADER_HEIGHT = 28;
	public static final int FOOTER_HEIGHT = 24;
	public static final int GAP = 4;
	public static final int PADDING = 8;
	/** Y del título centrado y anchos de columna del estilo transparente. */
	public static final int TITLE_Y = 6;
	public static final int FORM_WIDTH = 310;
	public static final int WIDE_WIDTH = 380;
	public static final int LIST_WIDTH = 350;

	private UiLayout() {
	}

	public record Area(int x, int y, int width, int height) {
		public int right() {
			return this.x + this.width;
		}

		public int bottom() {
			return this.y + this.height;
		}
	}

	public static Area content(int screenWidth, int screenHeight) {
		return content(screenWidth, screenHeight, 620);
	}

	public static Area content(int screenWidth, int screenHeight, int maxWidth) {
		int width = Math.min(Math.max(0, screenWidth - 16), maxWidth);
		int x = (screenWidth - width) / 2;
		int y = HEADER_HEIGHT + 6;
		int height = Math.max(0, screenHeight - y - FOOTER_HEIGHT - 6);
		return new Area(x, y, width, height);
	}

	public static Area dialog(int screenWidth, int screenHeight, int dialogWidth, int dialogHeight) {
		int width = Math.min(Math.max(0, screenWidth - 16), dialogWidth);
		int height = Math.min(Math.max(0, screenHeight - 16), dialogHeight);
		return new Area((screenWidth - width) / 2, (screenHeight - height) / 2, width, height);
	}

	public static int footerY(int screenHeight) {
		return screenHeight - FOOTER_HEIGHT - 4;
	}

	public static int buttonWidth(int totalWidth, int count, int gap) {
		if (count <= 0) {
			return 0;
		}
		return Math.max(1, (totalWidth - gap * (count - 1)) / count);
	}

	/** Posición X del botón {@code index} de una fila repartida en {@code totalWidth}. */
	public static int buttonX(int x, int totalWidth, int count, int gap, int index) {
		return x + index * (buttonWidth(totalWidth, count, gap) + gap);
	}

	/** Columnas de una rejilla que caben con un ancho mínimo por celda. */
	public static int columns(int width, int minCellWidth, int maxColumns) {
		int columns = Math.max(1, (width + GAP) / (minCellWidth + GAP));
		return Math.min(columns, maxColumns);
	}
}
