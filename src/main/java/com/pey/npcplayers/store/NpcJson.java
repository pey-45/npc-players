package com.pey.npcplayers.store;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcValidator;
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

		JsonArray sequences = new JsonArray();
		for (Sequence sequence : def.sequences()) {
			sequences.add(sequenceToJson(sequence));
		}
		root.add("sequences", sequences);
		root.addProperty("selected", def.selected());

		if (def.owner() != null) {
			root.addProperty("owner", def.owner().toString());
		}
		return root;
	}

	public static JsonObject sequenceToJson(Sequence sequence) {
		JsonObject json = new JsonObject();
		json.addProperty("name", sequence.name());
		json.addProperty("repeat", sequence.repeat().name().toLowerCase(Locale.ROOT));
		json.addProperty("times", sequence.times());
		JsonArray steps = new JsonArray();
		for (Step step : sequence.steps()) {
			JsonObject stepJson = new JsonObject();
			stepJson.addProperty("action", step.action().toString());
			stepJson.add("params", step.params().deepCopy());
			steps.add(stepJson);
		}
		json.add("steps", steps);
		return json;
	}

	/** Lee una secuencia tal cual, sin arreglar el nombre. Los pasos ilegibles se omiten. */
	public static Sequence sequenceFromJson(JsonObject json) {
		List<Step> steps = new ArrayList<>();
		JsonElement stepsElement = json.get("steps");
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
		return new Sequence(getString(json, "name", ""), parseRepeat(getString(json, "repeat", "once")),
				getInt(json, "times", 1), steps);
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

		List<Sequence> read = new ArrayList<>();
		String selected = getString(root, "selected", "");
		JsonElement sequencesElement = root.get("sequences");
		if (sequencesElement != null && sequencesElement.isJsonArray()) {
			for (JsonElement element : sequencesElement.getAsJsonArray()) {
				if (element.isJsonObject()) {
					read.add(sequenceFromJson(element.getAsJsonObject()));
				}
			}
		} else if (root.has("sequence") && root.get("sequence").isJsonObject()) {
			// Formato antiguo: una única secuencia sin nombre
			read.add(sequenceFromJson(root.getAsJsonObject("sequence")).withName(Sequence.DEFAULT_NAME));
			selected = Sequence.DEFAULT_NAME;
		}
		List<Sequence> sequences = withValidNames(read);
		// La elegida se busca por el nombre leído, por si hubo que cambiárselo
		for (int i = 0; i < read.size(); i++) {
			if (read.get(i).name().equalsIgnoreCase(selected)) {
				selected = sequences.get(i).name();
				break;
			}
		}

		UUID owner = null;
		String ownerText = getString(root, "owner", "");
		if (!ownerText.isEmpty()) {
			try {
				owner = UUID.fromString(ownerText);
			} catch (IllegalArgumentException ignored) {
				owner = null;
			}
		}

		return new NpcDefinition(name, position, sequences, selected, owner);
	}

	/** Da un nombre libre a las secuencias con nombre inválido o repetido, sin descartar ninguna. */
	private static List<Sequence> withValidNames(List<Sequence> read) {
		List<Sequence> reserved = new ArrayList<>();
		boolean[] keeps = new boolean[read.size()];
		for (int i = 0; i < read.size(); i++) {
			keeps[i] = NpcValidator.sequenceNameError(read.get(i).name(), reserved) == null;
			if (keeps[i]) {
				reserved.add(read.get(i));
			}
		}
		List<Sequence> result = new ArrayList<>(read.size());
		for (int i = 0; i < read.size(); i++) {
			Sequence sequence = read.get(i);
			if (!keeps[i]) {
				String base = NpcValidator.cleanSequenceName(sequence.name());
				for (int n = 1; base.isEmpty(); n++) {
					String numbered = "Secuencia " + n;
					if (NpcValidator.sequenceNameError(numbered, reserved) == null) {
						base = numbered;
					}
				}
				sequence = sequence.withName(NpcValidator.freeSequenceName(base, reserved));
				reserved.add(sequence);
			}
			result.add(sequence);
		}
		return result;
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
