package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.model.NpcNames;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import java.util.Locale;

/** Textos y colores puros de las pantallas (sin widgets, para poder probarlos). */
public final class NpcScreenText {
	public static final int COLOR_ERROR = UiColors.ERROR;
	public static final int COLOR_RUNNING = UiColors.RUNNING;
	public static final int COLOR_PAUSED = UiColors.PAUSED;
	public static final int COLOR_ONLINE = UiColors.ONLINE;
	public static final int COLOR_OFFLINE = UiColors.OFFLINE;
	public static final int COLOR_MUTED = UiColors.TEXT_SECONDARY;

	private NpcScreenText() {
	}

	public static String stateKey(boolean online, String state) {
		if (!online) {
			return "npcplayers.state.offline";
		}
		return switch (normalize(state)) {
			case "running" -> "npcplayers.state.running";
			case "paused" -> "npcplayers.state.paused";
			default -> "npcplayers.state.online";
		};
	}

	public static String subtitleKey(boolean online, String state) {
		if (!online) {
			return "npcplayers.state.offline.sub";
		}
		return switch (normalize(state)) {
			case "running" -> "npcplayers.state.running.sub";
			case "paused" -> "npcplayers.state.paused.sub";
			default -> "npcplayers.state.online.sub";
		};
	}

	public static String detailStatusKey(boolean online, String state) {
		if (!online) {
			return "npcplayers.detail.status.offline";
		}
		return switch (normalize(state)) {
			case "running" -> "npcplayers.detail.status.running";
			case "paused" -> "npcplayers.detail.status.paused";
			default -> "npcplayers.detail.status.online";
		};
	}

	public static int stateColor(boolean online, String state) {
		if (!online) {
			return COLOR_OFFLINE;
		}
		return switch (normalize(state)) {
			case "running" -> COLOR_RUNNING;
			case "paused" -> COLOR_PAUSED;
			default -> COLOR_ONLINE;
		};
	}

	public static String repeatSummaryKey(RepeatMode repeat) {
		return switch (repeat) {
			case ONCE -> "npcplayers.repeat.summary.once";
			case TIMES -> "npcplayers.repeat.summary.times";
			case FOREVER -> "npcplayers.repeat.summary.forever";
		};
	}

	public static String repeatSummaryKey(String repeat) {
		return switch (normalize(repeat)) {
			case "times" -> "npcplayers.repeat.summary.times";
			case "forever" -> "npcplayers.repeat.summary.forever";
			default -> "npcplayers.repeat.summary.once";
		};
	}

	public static String repeatOptionKey(RepeatMode repeat) {
		return switch (repeat) {
			case ONCE -> "npcplayers.screen.sequence.repeat.once";
			case TIMES -> "npcplayers.screen.sequence.repeat.times";
			case FOREVER -> "npcplayers.screen.sequence.repeat.forever";
		};
	}

	public static String formatNumber(double value) {
		if (value == Math.rint(value) && Math.abs(value) < 1.0E15) {
			return Long.toString((long) Math.rint(value));
		}
		return trim(String.format(Locale.ROOT, "%.2f", value));
	}

	public static String formatNumber(float value) {
		return formatNumber((double) value);
	}

	public static String formatPosition(SavedPosition position) {
		if (position == null) {
			return "";
		}
		return formatNumber(position.x()) + ", " + formatNumber(position.y()) + ", " + formatNumber(position.z())
				+ " · " + position.dimension();
	}

	/** Posición con el nombre corto de la dimensión, para las filas de detalle. */
	public static String formatPositionShort(SavedPosition position) {
		if (position == null) {
			return "";
		}
		return formatNumber(position.x()) + ", " + formatNumber(position.y()) + ", " + formatNumber(position.z())
				+ " · " + shortDimension(position.dimension());
	}

	private static String shortDimension(String dimension) {
		if (dimension == null) {
			return "";
		}
		return switch (dimension) {
			case "minecraft:overworld" -> "Overworld";
			case "minecraft:the_nether" -> "Nether";
			case "minecraft:the_end" -> "End";
			default -> dimension.contains(":") ? dimension.substring(dimension.indexOf(':') + 1) : dimension;
		};
	}

	/** Propone un nombre nuevo y válido cuando el de la plantilla ya existe. */
	public static String suggestName(String base, java.util.Collection<String> existing) {
		String original = base == null || base.isBlank() ? "NPC" : base;
		if (!exists(original, existing)) {
			return original;
		}
		for (int i = 2; i < 1000; i++) {
			String suffix = "_" + i;
			int maxStem = Math.max(1, NpcNames.MAX - suffix.length());
			String stem = original.length() > maxStem ? original.substring(0, maxStem) : original;
			if (stem.length() < 3) {
				stem = "NPC";
			}
			String candidate = stem + suffix;
			if (!exists(candidate, existing)) {
				return candidate;
			}
		}
		return original;
	}

	private static boolean exists(String name, java.util.Collection<String> existing) {
		for (String value : existing) {
			if (value.equalsIgnoreCase(name)) {
				return true;
			}
		}
		return false;
	}

	private static String trim(String value) {
		String result = value;
		while (result.contains(".") && (result.endsWith("0") || result.endsWith("."))) {
			result = result.substring(0, result.length() - 1);
		}
		return result;
	}

	private static String normalize(String value) {
		return value == null ? "" : value.toLowerCase(Locale.ROOT);
	}
}
