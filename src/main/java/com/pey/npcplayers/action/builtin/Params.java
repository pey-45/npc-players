package com.pey.npcplayers.action.builtin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Lectura de parámetros JSON con valores por defecto. */
final class Params {
	private Params() {
	}

	static String getString(JsonObject json, String key, String def) {
		JsonElement element = json == null ? null : json.get(key);
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return def;
		}
		try {
			return element.getAsString();
		} catch (RuntimeException e) {
			return def;
		}
	}

	static int getInt(JsonObject json, String key, int def) {
		JsonElement element = json == null ? null : json.get(key);
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return def;
		}
		try {
			return element.getAsInt();
		} catch (RuntimeException e) {
			return def;
		}
	}

	static double getDouble(JsonObject json, String key, double def) {
		JsonElement element = json == null ? null : json.get(key);
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return def;
		}
		try {
			return element.getAsDouble();
		} catch (RuntimeException e) {
			return def;
		}
	}

	static boolean getBool(JsonObject json, String key, boolean def) {
		JsonElement element = json == null ? null : json.get(key);
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return def;
		}
		try {
			return element.getAsBoolean();
		} catch (RuntimeException e) {
			return def;
		}
	}

	static boolean oneOf(String value, List<String> options) {
		return options.contains(value);
	}

	static boolean finite(double... values) {
		for (double value : values) {
			if (!Double.isFinite(value)) {
				return false;
			}
		}
		return true;
	}

	static String number(double value) {
		if (Double.isFinite(value) && value == Math.rint(value) && Math.abs(value) < 1.0E15) {
			return Long.toString((long) value);
		}
		return Double.toString(value);
	}

	static Component translated(String key) {
		return Component.translatable(key);
	}
}
