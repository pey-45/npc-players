package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.model.FieldError;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Guardados de secuencias sin respuesta. Lo comparten el Gestor, Secuencias y el editor, para que un fallo se vea
 * aunque ya se haya vuelto atrás.
 */
final class SaveTracker {
	/** Petición → nombre de la secuencia, en el orden de envío (que es el de las respuestas). */
	private final Map<String, String> pending = new LinkedHashMap<>();
	private @Nullable String failedRequest;
	private String failedName = "";
	private @Nullable Component reason;

	String send(String npc, String sequence, String json) {
		String requestId = ClientNet.saveSequence(npc, sequence, json);
		this.pending.put(requestId, sequence);
		return requestId;
	}

	/** Un fallo se queda hasta que un guardado posterior salga bien. */
	void poll() {
		Iterator<Map.Entry<String, String>> iterator = this.pending.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<String, String> entry = iterator.next();
			ClientNpcState.ResultView result = ClientNpcState.result(entry.getKey());
			if (result == null) {
				return;
			}
			iterator.remove();
			if (result.ok()) {
				this.failedRequest = null;
				this.reason = null;
			} else {
				this.failedRequest = entry.getKey();
				this.failedName = entry.getValue();
				this.reason = reason(result);
			}
		}
	}

	private static Component reason(ClientNpcState.ResultView result) {
		if (result.errors().isEmpty()) {
			return Component.translatable("npcplayers.screen.error.general");
		}
		FieldError error = result.errors().getFirst();
		Component message = Component.translatable(error.key(), error.args().toArray());
		if (!error.field().startsWith("step.")) {
			return message;
		}
		int step = Integer.parseInt(error.field().substring("step.".length())) + 1;
		return Component.translatable("npcplayers.screen.sequence.step", step).append(": ").append(message);
	}

	@Nullable String failedRequest() {
		return this.failedRequest;
	}

	/** Aviso dentro del editor: solo el motivo. */
	@Nullable Component error() {
		return this.reason == null ? null
				: Component.translatable("npcplayers.screen.sequence.not_saved", this.reason);
	}

	/** Aviso fuera del editor: dice además qué secuencia es. */
	@Nullable Component errorWithName() {
		return this.reason == null ? null
				: Component.translatable("npcplayers.screen.sequence.not_saved_named", this.failedName, this.reason);
	}
}
