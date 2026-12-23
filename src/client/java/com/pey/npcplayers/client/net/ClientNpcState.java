package com.pey.npcplayers.client.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.SavedPosition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Estado de red que consume el gestor en el cliente. Se actualiza en el hilo de render. */
public final class ClientNpcState {
	public record ConfigView(boolean nonOpsAllowed, String prefix, String color) {
	}

	public record SequenceSummary(String name, int stepCount, String repeat, int times) {
	}

	/**
	 * {@code stepIndex}, {@code stepCount}, {@code repeat}, {@code times} y {@code stepSummary} son los de la secuencia
	 * activa ({@code running}) y, si no hay, los de la elegida ({@code selected}).
	 */
	public record NpcSummary(String name, boolean online, String state, int stepIndex, int stepCount, int loop,
			String repeat, int times, String error, @Nullable SavedPosition position, String stepSummary,
			int occupiedSlots, List<SequenceSummary> sequences, String selected, String running) {
	}

	public record NpcListData(ConfigView config, boolean isOp, int maxPlayers, int players, List<NpcSummary> npcs) {
	}

	public record ResultView(String requestId, boolean ok, String errorsJson, List<FieldError> errors) {
	}

	public record TemplateView(String name, String text) {
	}

	public record ImportPreviewView(boolean ok, String errorKey, String definitionJson,
			int unavailableSteps, String suggestedName) {
	}

	/** Respuesta a una petición de secuencia; el JSON se lee con {@code NpcJson.sequenceFromJson}. */
	public record SequenceView(String requestId, String npc, String sequenceJson, List<Integer> unavailableSteps) {
	}

	private static final int MAX_RESULTS = 32;

	private static @Nullable NpcListData list;
	private static boolean managerOpenReceived;
	private static boolean managerCanUse;
	private static boolean managerIsOp;
	private static @Nullable String detailDefinitionJson;
	private static final Map<String, SequenceView> sequences = new LinkedHashMap<>();
	private static final Map<String, ResultView> results = new LinkedHashMap<>();
	private static @Nullable ResultView lastResult;
	private static @Nullable TemplateView template;
	private static @Nullable ImportPreviewView importPreview;
	private static @Nullable Runnable listener;

	private ClientNpcState() {
	}

	// --- Lectura ----------------------------------------------------------------

	public static @Nullable NpcListData list() {
		return list;
	}

	public static boolean managerOpenReceived() {
		return managerOpenReceived;
	}

	public static boolean managerCanUse() {
		return managerCanUse;
	}

	public static boolean managerIsOp() {
		return managerIsOp;
	}

	public static @Nullable String detailDefinitionJson() {
		return detailDefinitionJson;
	}

	public static @Nullable SequenceView sequence(String requestId) {
		return sequences.get(requestId);
	}

	public static @Nullable ResultView result(String requestId) {
		return results.get(requestId);
	}

	public static @Nullable ResultView lastResult() {
		return lastResult;
	}

	public static @Nullable TemplateView template() {
		return template;
	}

	public static @Nullable ImportPreviewView importPreview() {
		return importPreview;
	}

	public static void clearDetail() {
		detailDefinitionJson = null;
	}

	public static void clearTemplate() {
		template = null;
	}

	public static void clearImportPreview() {
		importPreview = null;
	}

	public static void setListener(@Nullable Runnable listener) {
		ClientNpcState.listener = listener;
	}

	/** Rellena el estado sin red para las capturas de las pruebas de cliente. */
	public static void loadForTest(NpcListData data, @Nullable String detailJson, @Nullable TemplateView templateView,
			@Nullable ImportPreviewView preview) {
		list = data;
		detailDefinitionJson = detailJson;
		template = templateView;
		importPreview = preview;
		managerOpenReceived = true;
		managerCanUse = data != null && data.isOp();
		managerIsOp = data != null && data.isOp();
		results.clear();
		lastResult = null;
		sequences.clear();
	}

	static void notifyListener() {
		Runnable current = listener;
		if (current != null) {
			current.run();
		}
	}

	// --- Actualización (desde ClientNet) ---------------------------------------

	static void setManagerOpen(boolean canUse, boolean isOp) {
		managerOpenReceived = true;
		managerCanUse = canUse;
		managerIsOp = isOp;
	}

	static void setListJson(String json) {
		try {
			JsonElement rootElement = JsonParser.parseString(json);
			if (!rootElement.isJsonObject()) {
				list = null;
				return;
			}
			JsonObject root = rootElement.getAsJsonObject();
			JsonObject configJson = object(root, "config");
			ConfigView config = new ConfigView(
					bool(configJson, "nonOpsAllowed", true),
					string(configJson, "prefix", ""),
					string(configJson, "color", "aqua"));

			List<NpcSummary> npcs = new ArrayList<>();
			JsonElement npcsElement = root.get("npcs");
			if (npcsElement != null && npcsElement.isJsonArray()) {
				for (JsonElement element : npcsElement.getAsJsonArray()) {
					if (element.isJsonObject()) {
						npcs.add(parseSummary(element.getAsJsonObject()));
					}
				}
			}
			list = new NpcListData(config, bool(root, "isOp", false), integer(root, "maxPlayers", 0),
					integer(root, "players", 0), List.copyOf(npcs));
		} catch (RuntimeException e) {
			list = null;
		}
	}

	static void setDetail(String definitionJson) {
		detailDefinitionJson = definitionJson;
	}

	static void setSequence(String requestId, String npc, String sequenceJson, String unavailableStepsJson) {
		sequences.put(requestId,
				new SequenceView(requestId, npc, sequenceJson, parseIndexes(unavailableStepsJson)));
		while (sequences.size() > MAX_RESULTS) {
			sequences.remove(sequences.keySet().iterator().next());
		}
	}

	static void setResult(String requestId, boolean ok, String errorsJson) {
		ResultView result = new ResultView(requestId, ok, errorsJson, parseErrors(errorsJson));
		results.put(requestId, result);
		lastResult = result;
		while (results.size() > MAX_RESULTS) {
			String oldest = results.keySet().iterator().next();
			results.remove(oldest);
		}
	}

	static void setTemplate(String name, String text) {
		template = new TemplateView(name, text);
	}

	static void setImportPreview(String json) {
		try {
			JsonElement rootElement = JsonParser.parseString(json);
			if (!rootElement.isJsonObject()) {
				importPreview = null;
				return;
			}
			JsonObject root = rootElement.getAsJsonObject();
			JsonElement definition = root.get("definition");
			importPreview = new ImportPreviewView(
					bool(root, "ok", false),
					string(root, "errorKey", ""),
					definition != null && definition.isJsonObject() ? definition.toString() : "",
					integer(root, "unavailableSteps", 0),
					string(root, "suggestedName", ""));
		} catch (RuntimeException e) {
			importPreview = null;
		}
	}

	private static NpcSummary parseSummary(JsonObject json) {
		SavedPosition position = null;
		JsonElement positionElement = json.get("position");
		if (positionElement != null && positionElement.isJsonObject()) {
			JsonObject p = positionElement.getAsJsonObject();
			position = new SavedPosition(
					number(p, "x"), number(p, "y"), number(p, "z"),
					(float) number(p, "yaw"), (float) number(p, "pitch"),
					string(p, "dimension", "minecraft:overworld"));
		}
		return new NpcSummary(
				string(json, "name", ""),
				bool(json, "online", false),
				string(json, "state", "stopped"),
				integer(json, "stepIndex", 0),
				integer(json, "stepCount", 0),
				integer(json, "loop", 0),
				string(json, "repeat", "once"),
				integer(json, "times", 1),
				string(json, "error", ""),
				position,
				string(json, "stepSummary", ""),
				integer(json, "occupiedSlots", -1),
				parseSequences(json.get("sequences")),
				string(json, "selected", ""),
				string(json, "running", ""));
	}

	private static List<SequenceSummary> parseSequences(@Nullable JsonElement element) {
		if (element == null || !element.isJsonArray()) {
			return List.of();
		}
		List<SequenceSummary> result = new ArrayList<>();
		for (JsonElement value : element.getAsJsonArray()) {
			if (value.isJsonObject()) {
				JsonObject json = value.getAsJsonObject();
				result.add(new SequenceSummary(string(json, "name", ""), integer(json, "stepCount", 0),
						string(json, "repeat", "once"), integer(json, "times", 1)));
			}
		}
		return List.copyOf(result);
	}

	private static List<Integer> parseIndexes(String json) {
		JsonElement element;
		try {
			element = JsonParser.parseString(json);
		} catch (RuntimeException e) {
			return List.of();
		}
		if (!element.isJsonArray()) {
			return List.of();
		}
		JsonArray array = element.getAsJsonArray();
		List<Integer> indexes = new ArrayList<>(array.size());
		for (JsonElement value : array) {
			try {
				indexes.add(value.getAsInt());
			} catch (RuntimeException ignored) {
				// valor no numérico: se omite
			}
		}
		return List.copyOf(indexes);
	}

	private static List<FieldError> parseErrors(String json) {
		try {
			JsonElement rootElement = JsonParser.parseString(json);
			if (!rootElement.isJsonArray()) {
				return List.of();
			}
			List<FieldError> errors = new ArrayList<>();
			for (JsonElement element : rootElement.getAsJsonArray()) {
				if (!element.isJsonObject()) {
					continue;
				}
				JsonObject entry = element.getAsJsonObject();
				List<Object> args = new ArrayList<>();
				JsonElement argsElement = entry.get("args");
				if (argsElement != null && argsElement.isJsonArray()) {
					for (JsonElement arg : argsElement.getAsJsonArray()) {
						if (!arg.isJsonPrimitive()) {
							continue;
						}
						JsonPrimitive primitive = arg.getAsJsonPrimitive();
						if (primitive.isBoolean()) {
							args.add(primitive.getAsBoolean());
						} else if (primitive.isNumber()) {
							double value = primitive.getAsDouble();
							args.add(value == Math.rint(value) ? (int) value : value);
						} else {
							args.add(primitive.getAsString());
						}
					}
				}
				errors.add(new FieldError(string(entry, "field", ""), string(entry, "key", ""),
						List.copyOf(args)));
			}
			return List.copyOf(errors);
		} catch (RuntimeException e) {
			return List.of();
		}
	}

	private static JsonObject object(JsonObject parent, String key) {
		JsonElement element = parent.get(key);
		return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
	}

	private static String string(JsonObject parent, String key, String def) {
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

	private static int integer(JsonObject parent, String key, int def) {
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

	private static double number(JsonObject parent, String key) {
		JsonElement element = parent.get(key);
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return 0.0;
		}
		try {
			return element.getAsDouble();
		} catch (RuntimeException e) {
			return 0.0;
		}
	}

	private static boolean bool(JsonObject parent, String key, boolean def) {
		JsonElement element = parent.get(key);
		if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
			return def;
		}
		try {
			return element.getAsBoolean();
		} catch (RuntimeException e) {
			return def;
		}
	}
}
