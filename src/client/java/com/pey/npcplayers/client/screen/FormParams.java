package com.pey.npcplayers.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Construcción del JSON de parámetros a partir de los valores del formulario. */
public final class FormParams {
	private FormParams() {
	}

	/** Visible si su selector tiene uno de los valores pedidos y ese selector también está visible. */
	public static boolean visible(List<ParamField> fields, ParamField field, Map<String, String> values) {
		if (field.showIfKey() == null) {
			return true;
		}
		String selected = values.get(field.showIfKey());
		if (selected == null || !field.showIfValues().contains(selected)) {
			return false;
		}
		for (ParamField other : fields) {
			if (other.key().equals(field.showIfKey())) {
				return other != field && visible(fields, other, values);
			}
		}
		return true;
	}

	/** Devuelve null si algún número visible no es válido. */
	public static @Nullable JsonObject build(NpcAction action, Map<String, String> values) {
		JsonObject result = action.defaultParams().deepCopy();
		for (ParamField field : action.fields()) {
			if (!visible(action.fields(), field, values)) {
				continue;
			}
			String raw = values.get(field.key());
			if (raw == null) {
				continue;
			}
			if (!apply(result, field, raw)) {
				return null;
			}
		}
		return result;
	}

	public static boolean isValid(ParamField field, String raw) {
		if (field.type() == ParamField.Type.INT || field.type() == ParamField.Type.DOUBLE) {
			return parseNumber(raw, field.type() == ParamField.Type.INT) != null;
		}
		return true;
	}

	public static String initialValue(JsonObject params, ParamField field) {
		JsonElement element = params == null ? null : params.get(field.key());
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return "";
		}
		try {
			if (element.getAsJsonPrimitive().isBoolean()) {
				return Boolean.toString(element.getAsBoolean());
			}
			if (element.getAsJsonPrimitive().isNumber()) {
				return switch (field.type()) {
					case INT -> Integer.toString(element.getAsInt());
					case DOUBLE -> NpcScreenText.formatNumber(element.getAsDouble());
					default -> element.getAsString();
				};
			}
			return element.getAsString();
		} catch (RuntimeException e) {
			return "";
		}
	}

	private static boolean apply(JsonObject target, ParamField field, String raw) {
		switch (field.type()) {
			case TEXT -> target.addProperty(field.key(), raw);
			case INT -> {
				Double parsed = parseNumber(raw, true);
				if (parsed == null) {
					return false;
				}
				target.addProperty(field.key(), parsed.intValue());
			}
			case DOUBLE -> {
				Double value = parseNumber(raw, false);
				if (value == null) {
					return false;
				}
				target.addProperty(field.key(), value);
			}
			case ENUM -> {
				List<String> options = field.options();
				if (options.isEmpty() || options.contains(raw)) {
					target.addProperty(field.key(), raw);
				} else {
					return false;
				}
			}
			case BOOL -> target.addProperty(field.key(), Boolean.parseBoolean(raw));
		}
		return true;
	}

	/** Acepta coma decimal y espacios; para INT exige un valor entero. */
	private static @Nullable Double parseNumber(String raw, boolean integer) {
		if (raw == null) {
			return null;
		}
		String normalized = raw.trim().replace(',', '.');
		if (normalized.isEmpty()) {
			return null;
		}
		try {
			double value = Double.parseDouble(normalized);
			if (!Double.isFinite(value)) {
				return null;
			}
			if (integer) {
				if (value != Math.rint(value) || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
					return null;
				}
			}
			return value;
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
