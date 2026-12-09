package com.pey.npcplayers.store;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Configuración del servidor. */
public record ModConfig(boolean nonOpsAllowed, String prefix, String color) {
	public static final boolean DEFAULT_NON_OPS_ALLOWED = true;
	public static final String DEFAULT_PREFIX = "[NPC]";
	public static final String DEFAULT_COLOR = "aqua";

	private static final Logger LOGGER = LoggerFactory.getLogger("npcplayers");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final int MAX_PREFIX = 16;
	private static final Set<String> COLORS = Set.of(
			"black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
			"gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple",
			"yellow", "white");

	public static ModConfig defaults() {
		return new ModConfig(DEFAULT_NON_OPS_ALLOWED, DEFAULT_PREFIX, DEFAULT_COLOR);
	}

	public static ModConfig load(Path path) {
		if (path == null || !Files.exists(path)) {
			return defaults();
		}
		try {
			JsonElement element = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
			if (!element.isJsonObject()) {
				throw new IllegalArgumentException("El JSON de configuración no es un objeto");
			}
			JsonObject root = element.getAsJsonObject();
			boolean nonOps = root.has("nonOpsAllowed") && root.get("nonOpsAllowed").getAsBoolean();
			String prefix = root.has("prefix") ? root.get("prefix").getAsString() : DEFAULT_PREFIX;
			String color = root.has("color") ? root.get("color").getAsString() : DEFAULT_COLOR;
			if (prefix.length() > MAX_PREFIX) {
				LOGGER.warn("El prefijo de NPC es demasiado largo; se usa {}", DEFAULT_PREFIX);
				prefix = DEFAULT_PREFIX;
			}
			if (!isValidColor(color)) {
				LOGGER.warn("Color de NPC inválido: {}; se usa {}", color, DEFAULT_COLOR);
				color = DEFAULT_COLOR;
			}
			return new ModConfig(nonOps, prefix, color.toLowerCase(Locale.ROOT));
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("No se pudo leer {}; se usa la configuración por defecto", path, e);
			return defaults();
		}
	}

	public void save(Path path) throws IOException {
		Path absolute = path.toAbsolutePath();
		Path parent = absolute.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		JsonObject root = new JsonObject();
		root.addProperty("nonOpsAllowed", nonOpsAllowed);
		root.addProperty("prefix", prefix);
		root.addProperty("color", color);
		Files.writeString(absolute, GSON.toJson(root), StandardCharsets.UTF_8);
	}

	public static boolean isValidPrefix(String prefix) {
		return prefix != null && prefix.length() <= MAX_PREFIX;
	}

	public static boolean isValidColor(String color) {
		if (color == null) {
			return false;
		}
		String lower = color.toLowerCase(Locale.ROOT);
		if (!COLORS.contains(lower)) {
			return false;
		}
		for (ChatFormatting format : ChatFormatting.values()) {
			if (format.name().equalsIgnoreCase(color)) {
				return true;
			}
		}
		return false;
	}

	public static String normalizeColor(String color) {
		return isValidColor(color) ? color.toLowerCase(Locale.ROOT) : DEFAULT_COLOR;
	}
}
