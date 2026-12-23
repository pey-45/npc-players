package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.model.FieldError;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Secuencia recién elegida: se muestra ya, sin volver a la anterior mientras el servidor contesta. */
final class PendingSelect {
	private String npc = "";
	private @Nullable String name;
	private @Nullable String requestId;
	/** Lista que había al llegar la respuesta; la siguiente ya manda. */
	private @Nullable NpcListData listAtResult;

	void choose(String npc, String name) {
		this.npc = npc;
		this.name = name;
		this.listAtResult = null;
		this.requestId = ClientNet.sequenceOp(npc, "select", name, "");
	}

	/** Errores si el servidor la rechazó; si no, null. */
	@Nullable List<FieldError> poll() {
		ClientNpcState.ResultView result = this.requestId == null ? null : ClientNpcState.result(this.requestId);
		if (result == null) {
			return null;
		}
		this.requestId = null;
		if (!result.ok()) {
			this.name = null;
			return result.errors();
		}
		this.listAtResult = ClientNpcState.list();
		return null;
	}

	String selected(NpcSummary summary) {
		if (this.name == null || !this.npc.equals(summary.name())) {
			return summary.selected();
		}
		if (this.requestId == null && (ClientNpcState.list() != this.listAtResult
				|| this.name.equalsIgnoreCase(summary.selected()))) {
			this.name = null;
			return summary.selected();
		}
		return this.name;
	}
}
