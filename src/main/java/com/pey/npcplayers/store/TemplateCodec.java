package com.pey.npcplayers.store;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Codificación de plantillas de NPC (R28): prefijo + Base64 URL-safe sin relleno. */
public final class TemplateCodec {
	public static final String PREFIX = "npcplantilla:v2:";
	private static final String SCHEME = "npcplantilla:";
	private static final String ERROR_NOT_TEMPLATE = "npcplayers.error.template.not_template";
	private static final String ERROR_BAD_VERSION = "npcplayers.error.template.bad_version";
	private static final String ERROR_CORRUPT = "npcplayers.error.template.corrupt";

	public record DecodeResult(@Nullable NpcDefinition def, @Nullable String errorKey) {
		public boolean ok() {
			return def != null;
		}
	}

	private TemplateCodec() {
	}

	public static String encode(NpcDefinition def) {
		JsonObject json = NpcJson.toJson(def);
		json.remove("owner");
		byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
		return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	public static DecodeResult decode(String text) {
		if (text == null) {
			return new DecodeResult(null, ERROR_NOT_TEMPLATE);
		}
		String trimmed = text.trim();
		if (!trimmed.startsWith(SCHEME)) {
			return new DecodeResult(null, ERROR_NOT_TEMPLATE);
		}
		String rest = trimmed.substring(SCHEME.length());
		int colon = rest.indexOf(':');
		String version = colon <= 0 ? "" : rest.substring(0, colon);
		if (!version.equals("v1") && !version.equals("v2")) {
			return new DecodeResult(null, ERROR_BAD_VERSION);
		}
		String payload = rest.substring(colon + 1);
		try {
			byte[] bytes = Base64.getUrlDecoder().decode(payload);
			JsonElement element = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
			if (!element.isJsonObject()) {
				return new DecodeResult(null, ERROR_CORRUPT);
			}
			NpcDefinition def = NpcJson.fromJson(element.getAsJsonObject());
			return new DecodeResult(new NpcDefinition(def.name(), def.position(), def.sequences(), def.selected(), null), null);
		} catch (RuntimeException e) {
			return new DecodeResult(null, ERROR_CORRUPT);
		}
	}

	/** Índices de los pasos de la secuencia cuya acción no está registrada. */
	public static List<Integer> unavailableSteps(Sequence sequence) {
		List<Integer> result = new ArrayList<>();
		List<Step> steps = sequence.steps();
		for (int i = 0; i < steps.size(); i++) {
			if (ActionRegistry.get(steps.get(i).action()) == null) {
				result.add(i);
			}
		}
		return result;
	}

	/** Pasos no disponibles sumando todas las secuencias. */
	public static int unavailableStepCount(NpcDefinition def) {
		int count = 0;
		for (Sequence sequence : def.sequences()) {
			count += unavailableSteps(sequence).size();
		}
		return count;
	}
}
