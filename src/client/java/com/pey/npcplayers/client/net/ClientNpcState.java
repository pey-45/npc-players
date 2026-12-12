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

	public record NpcSummary(String name, boolean online, String state, int stepIndex, int stepCount, int loop,
			String repeat, int times, String error, @Nullable SavedPosition position, String stepSummary,
			int occupiedSlots) {
	}

	public record NpcListData(ConfigView config, boolean isOp, int maxPlayers, int players, List<NpcSummary> npcs) {
	}

	public record ResultView(String requestId, boolean ok, String errorsJson, List<FieldError> errors) {
	}

	public record TemplateView(String name, String text) {
	}

	public record ImportPreviewView(boolean ok, String errorKey, String definitionJson,
			List<Integer> unavailableSteps, String suggestedName) {
	}

	private static final int MAX_RESULTS = 32;

	private static @Nullable NpcListData list;
	private static int listVersion;
	/** NPC cuyo diálogo de borrar se reabre al cerrar su inventario; -1 = aún no se ha pedido el gestor. */
	private static @Nullable String deleteReturnName;
	private static int deleteReturnVersion = -1;
	private static boolean managerOpenReceived;
	private static boolean managerCanUse;
	private static boolean managerIsOp;
	private static @Nullable String detailDefinitionJson;
	private static List<Integer> unavailableSteps = List.of();
	private static final Map<String, ResultView> results = new LinkedHashMap<>();
	private static @Nullable ResultView lastResult;
	private static @Nullable TemplateView template;
	private static @Nullable ImportPreviewView importPreview;
	private static @Nullable Runnable listener;

	private ClientNpcState() {
	}

	// --- Lectura ----------------------------------------------------------------

	/** Al cerrar el inventario abierto desde el diálogo de borrar, se vuelve a ese diálogo. */
	public static void returnToDeleteAfterInventory(@Nullable String name) {
		deleteReturnName = name;
		deleteReturnVersion = -1;
	}

	/** Devuelve el NPC si hay que pedir el gestor para volver al diálogo de borrar (una sola vez). */
	public static @Nullable String requestDeleteReturn() {
		if (deleteReturnName == null || deleteReturnVersion >= 0) {
			return null;
		}
		deleteReturnVersion = listVersion;
		return deleteReturnName;
	}

	/** Resumen actualizado del NPC a borrar, en cuanto llega una lista posterior a la petición del gestor. */
	public static @Nullable NpcSummary takeDeleteReturn() {
		if (deleteReturnName == null || deleteReturnVersion < 0 || listVersion <= deleteReturnVersion || list == null) {
			return null;
		}
		String name = deleteReturnName;
		deleteReturnName = null;
		deleteReturnVersion = -1;
		for (NpcSummary summary : list.npcs()) {
			if (summary.name().equals(name)) {
				return summary;
			}
		}
		return null;
	}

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

	public static List<Integer> unavailableSteps() {
		return unavailableSteps;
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
		unavailableSteps = List.of();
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
		unavailableSteps = List.of();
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
		listVersion++;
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

	static void setDetail(String definitionJson, String unavailableStepsJson) {
		detailDefinitionJson = definitionJson;
		unavailableSteps = parseIndexes(unavailableStepsJson);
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
					parseIndexes(root.get("unavailableSteps")),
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
				integer(json, "occupiedSlots", -1));
	}

	private static List<Integer> parseIndexes(String json) {
		try {
			return parseIndexes(JsonParser.parseString(json));
		} catch (RuntimeException e) {
			return List.of();
		}
	}

	private static List<Integer> parseIndexes(@Nullable JsonElement element) {
		if (element == null || !element.isJsonArray()) {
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
