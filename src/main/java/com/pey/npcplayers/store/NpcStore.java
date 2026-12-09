package com.pey.npcplayers.store;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pey.npcplayers.model.NpcDefinition;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Definiciones de NPC por mundo. Las claves no distinguen mayúsculas, pero se conserva el nombre original. */
public final class NpcStore {
	private static final Logger LOGGER = LoggerFactory.getLogger("npcplayers");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final Comparator<NpcDefinition> BY_NAME =
			Comparator.comparing(NpcDefinition::name, String.CASE_INSENSITIVE_ORDER);

	private final Map<String, NpcDefinition> byKey = new LinkedHashMap<>();

	public void load(Path path) {
		byKey.clear();
		if (path == null || !Files.exists(path)) {
			return;
		}
		try {
			String text = Files.readString(path, StandardCharsets.UTF_8);
			if (text.isBlank()) {
				return;
			}
			JsonElement root = JsonParser.parseString(text);
			JsonArray array = root.isJsonArray() ? root.getAsJsonArray() : new JsonArray();
			if (root.isJsonObject()) {
				JsonElement npcs = root.getAsJsonObject().get("npcs");
				if (npcs != null && npcs.isJsonArray()) {
					array = npcs.getAsJsonArray();
				}
			}
			for (JsonElement element : array) {
				if (!element.isJsonObject()) {
					continue;
				}
				try {
					NpcDefinition def = NpcJson.fromJson(element.getAsJsonObject());
					byKey.put(key(def.name()), def);
				} catch (RuntimeException e) {
					LOGGER.warn("Definición de NPC inválida en {}: {}", path, e.getMessage());
				}
			}
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("No se pudo cargar {}", path, e);
		}
	}

	public void save(Path path) throws IOException {
		JsonArray array = new JsonArray();
		for (NpcDefinition def : all()) {
			array.add(NpcJson.toJson(def));
		}
		JsonObject root = new JsonObject();
		root.add("npcs", array);

		Path absolute = path.toAbsolutePath();
		Path parent = absolute.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		Path temp = Files.createTempFile(parent == null ? Path.of(".") : parent, "npcs-", ".tmp");
		try {
			Files.writeString(temp, GSON.toJson(root), StandardCharsets.UTF_8);
			try {
				Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temp);
		}
	}

	public @Nullable NpcDefinition get(String name) {
		return name == null ? null : byKey.get(key(name));
	}

	public boolean contains(String name) {
		return name != null && byKey.containsKey(key(name));
	}

	public void put(NpcDefinition def) {
		byKey.put(key(def.name()), def);
	}

	public boolean remove(String name) {
		return name != null && byKey.remove(key(name)) != null;
	}

	public boolean rename(String oldName, String newName) {
		if (oldName == null || newName == null) {
			return false;
		}
		String oldKey = key(oldName);
		String newKey = key(newName);
		NpcDefinition def = byKey.get(oldKey);
		if (def == null || (!oldKey.equals(newKey) && byKey.containsKey(newKey))) {
			return false;
		}
		byKey.remove(oldKey);
		byKey.put(newKey, def.withName(newName));
		return true;
	}

	/** Definiciones ordenadas por nombre. */
	public List<NpcDefinition> all() {
		List<NpcDefinition> result = new ArrayList<>(byKey.values());
		result.sort(BY_NAME);
		return result;
	}

	private static String key(String name) {
		return name.toLowerCase(Locale.ROOT);
	}
}
