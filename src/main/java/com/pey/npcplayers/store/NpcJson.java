package com.pey.npcplayers.store;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.resources.Identifier;

/** Conversión manual entre {@link NpcDefinition} y JSON, sin adaptadores por reflexión. */
public final class NpcJson {
	private NpcJson() {
	}

	public static JsonObject toJson(NpcDefinition def) {
		JsonObject root = new JsonObject();
		root.addProperty("name", def.name());

		JsonObject position = new JsonObject();
		SavedPosition saved = def.position();
		if (saved != null) {
			position.addProperty("x", saved.x());
			position.addProperty("y", saved.y());
			position.addProperty("z", saved.z());
			position.addProperty("yaw", saved.yaw());
			position.addProperty("pitch", saved.pitch());
			position.addProperty("dimension", saved.dimension());
			root.add("position", position);
		}

		JsonObject sequence = new JsonObject();
		Sequence seq = def.sequence() == null ? Sequence.empty() : def.sequence();
		sequence.addProperty("repeat", seq.repeat().name().toLowerCase(Locale.ROOT));
		sequence.addProperty("times", seq.times());
		JsonArray steps = new JsonArray();
		for (Step step : seq.steps()) {
			JsonObject stepJson = new JsonObject();
			stepJson.addProperty("action", step.action().toString());
			stepJson.add("params", step.params().deepCopy());
			steps.add(stepJson);
		}
		sequence.add("steps", steps);
		root.add("sequence", sequence);

		if (def.owner() != null) {
			root.addProperty("owner", def.owner().toString());
		}
		return root;
	}

	/** JSON de la definición sin el propietario (plantillas). */
	public static JsonObject withoutOwner(NpcDefinition def) {
		JsonObject json = toJson(def);
		json.remove("owner");
		return json;
	}

	public static NpcDefinition fromJson(JsonObject root) {
		String name = getString(root, "name", "");

		JsonObject positionJson = getObject(root, "position");
		SavedPosition position = new SavedPosition(
				getDouble(positionJson, "x", 0.0),
				getDouble(positionJson, "y", 0.0),
				getDouble(positionJson, "z", 0.0),
				(float) getDouble(positionJson, "yaw", 0.0),
				(float) getDouble(positionJson, "pitch", 0.0),
				getString(positionJson, "dimension", "minecraft:overworld"));

		JsonObject sequenceJson = getObject(root, "sequence");
		RepeatMode repeat = parseRepeat(getString(sequenceJson, "repeat", "once"));
		int times = getInt(sequenceJson, "times", 1);
		List<Step> steps = new ArrayList<>();
		JsonElement stepsElement = sequenceJson.get("steps");
		if (stepsElement != null && stepsElement.isJsonArray()) {
			for (JsonElement element : stepsElement.getAsJsonArray()) {
				if (!element.isJsonObject()) {
					continue;
				}
				JsonObject stepJson = element.getAsJsonObject();
				Identifier action = Identifier.tryParse(getString(stepJson, "action", ""));
				if (action == null) {
					continue;
				}
				JsonObject params = getObject(stepJson, "params").deepCopy();
				steps.add(new Step(action, params));
			}
		}
		Sequence sequence = new Sequence(repeat, times, steps);

		UUID owner = null;
		String ownerText = getString(root, "owner", "");
		if (!ownerText.isEmpty()) {
			try {
				owner = UUID.fromString(ownerText);
			} catch (IllegalArgumentException ignored) {
				owner = null;
			}
		}

		return new NpcDefinition(name, position, sequence, owner);
	}

	private static RepeatMode parseRepeat(String value) {
		try {
			return RepeatMode.valueOf(value.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return RepeatMode.ONCE;
		}
	}

	private static JsonObject getObject(JsonObject parent, String key) {
		JsonElement element = parent.get(key);
		return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
	}

	private static String getString(JsonObject parent, String key, String def) {
		JsonElement element = parent.get(key);
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return def;
		}
		try {
			return element.getAsString();
		} catch (RuntimeException e) {
			return def;
		}
	}

	private static double getDouble(JsonObject parent, String key, double def) {
		JsonElement element = parent.get(key);
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return def;
		}
		try {
			return element.getAsDouble();
		} catch (RuntimeException e) {
			return def;
		}
	}

	private static int getInt(JsonObject parent, String key, int def) {
		JsonElement element = parent.get(key);
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return def;
		}
		try {
			return element.getAsInt();
		} catch (RuntimeException e) {
			return def;
		}
	}
}
