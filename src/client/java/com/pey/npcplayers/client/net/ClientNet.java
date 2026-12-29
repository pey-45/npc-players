package com.pey.npcplayers.client.net;

import com.pey.npcplayers.client.screen.ManagerScreen;
import com.pey.npcplayers.client.screen.NoPermissionScreen;
import com.pey.npcplayers.net.CloseManagerC2S;
import com.pey.npcplayers.net.ControlC2S;
import com.pey.npcplayers.net.DeleteNpcC2S;
import com.pey.npcplayers.net.DespawnNpcC2S;
import com.pey.npcplayers.net.DuplicateC2S;
import com.pey.npcplayers.net.ExportC2S;
import com.pey.npcplayers.net.ImportC2S;
import com.pey.npcplayers.net.ImportPreviewC2S;
import com.pey.npcplayers.net.ImportPreviewS2C;
import com.pey.npcplayers.net.ManagerOpenS2C;
import com.pey.npcplayers.net.NpcDetailS2C;
import com.pey.npcplayers.net.NpcListS2C;
import com.pey.npcplayers.net.NpcNetwork;
import com.pey.npcplayers.net.OpenInventoryC2S;
import com.pey.npcplayers.net.OpenManagerC2S;
import com.pey.npcplayers.net.RequestDetailC2S;
import com.pey.npcplayers.net.RequestSequenceC2S;
import com.pey.npcplayers.net.ResultS2C;
import com.pey.npcplayers.net.SaveConfigC2S;
import com.pey.npcplayers.net.SaveNpcC2S;
import com.pey.npcplayers.net.SaveSequenceC2S;
import com.pey.npcplayers.net.SequenceOpC2S;
import com.pey.npcplayers.net.SequenceS2C;
import com.pey.npcplayers.net.SpawnNpcC2S;
import com.pey.npcplayers.net.TemplateS2C;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Receptores S2C y envíos tipados C2S. */
public final class ClientNet {
	private ClientNet() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(ManagerOpenS2C.TYPE, (payload, context) -> {
			ClientNpcState.setManagerOpen(payload.canUse(), payload.isOp());
			ClientNpcState.notifyListener();
			Minecraft minecraft = context.client();
			Screen current = minecraft.gui.screen();
			if (current == null || (!(current instanceof ManagerScreen) && !(current instanceof NoPermissionScreen))) {
				minecraft.gui.setScreen(payload.canUse() ? new ManagerScreen() : new NoPermissionScreen());
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(NpcListS2C.TYPE, (payload, context) -> {
			ClientNpcState.setListJson(payload.json());
			ClientNpcState.notifyListener();
		});
		ClientPlayNetworking.registerGlobalReceiver(NpcDetailS2C.TYPE, (payload, context) -> {
			ClientNpcState.setDetail(payload.definitionJson());
			ClientNpcState.notifyListener();
		});
		ClientPlayNetworking.registerGlobalReceiver(SequenceS2C.TYPE, (payload, context) -> {
			ClientNpcState.setSequence(payload.requestId(), payload.npc(), payload.sequenceJson(),
					payload.unavailableStepsJson());
			ClientNpcState.notifyListener();
		});
		ClientPlayNetworking.registerGlobalReceiver(ResultS2C.TYPE, (payload, context) -> {
			ClientNpcState.setResult(payload.requestId(), payload.ok(), payload.errorsJson());
			ClientNpcState.notifyListener();
		});
		ClientPlayNetworking.registerGlobalReceiver(TemplateS2C.TYPE, (payload, context) -> {
			ClientNpcState.setTemplate(payload.name(), payload.text());
			ClientNpcState.notifyListener();
		});
		ClientPlayNetworking.registerGlobalReceiver(ImportPreviewS2C.TYPE, (payload, context) -> {
			ClientNpcState.setImportPreview(payload.json());
			ClientNpcState.notifyListener();
		});
	}

	// --- Envíos C2S -------------------------------------------------------------

	/** Con un servidor sin el mod o con una versión anterior solo avisa: sus paquetes cortarían la conexión. */
	public static String openManager() {
		String requestId = requestId();
		if (!ClientPlayNetworking.canSend(RequestSequenceC2S.TYPE)) {
			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft.player != null) {
				minecraft.player.sendSystemMessage(Component.translatable("npcplayers.error.server_version"));
			}
			return requestId;
		}
		ClientPlayNetworking.send(new OpenManagerC2S(requestId));
		return requestId;
	}

	public static String closeManager() {
		String requestId = requestId();
		ClientPlayNetworking.send(new CloseManagerC2S(requestId));
		return requestId;
	}

	public static String requestDetail(String name) {
		String requestId = requestId();
		ClientPlayNetworking.send(new RequestDetailC2S(requestId, name));
		return requestId;
	}

	public static String saveNpc(@Nullable String originalName, String definitionJson) {
		String requestId = requestId();
		ClientPlayNetworking.send(new SaveNpcC2S(requestId, originalName == null ? "" : originalName,
				definitionJson));
		return requestId;
	}

	public static String deleteNpc(String name) {
		String requestId = requestId();
		ClientPlayNetworking.send(new DeleteNpcC2S(requestId, name));
		return requestId;
	}

	public static String spawnNpc(String name, boolean atPlayer) {
		String requestId = requestId();
		ClientPlayNetworking.send(new SpawnNpcC2S(requestId, name, atPlayer));
		return requestId;
	}

	public static String despawnNpc(String name) {
		String requestId = requestId();
		ClientPlayNetworking.send(new DespawnNpcC2S(requestId, name));
		return requestId;
	}

	public static String control(String name, String op) {
		return control(name, op, "");
	}

	/** {@code sequence} solo lo usa «start»; vacío es la elegida. */
	public static String control(String name, String op, String sequence) {
		String requestId = requestId();
		ClientPlayNetworking.send(new ControlC2S(requestId, name, op, sequence));
		return requestId;
	}

	/** Pide una secuencia completa; vacío es la elegida. Llega a {@link ClientNpcState#sequence}. */
	public static String requestSequence(String npc, String sequence) {
		String requestId = requestId();
		ClientPlayNetworking.send(new RequestSequenceC2S(requestId, npc, sequence));
		return requestId;
	}

	public static String saveSequence(String npc, String sequence, String sequenceJson) {
		String requestId = requestId();
		if (fits(requestId, sequenceJson)) {
			ClientPlayNetworking.send(new SaveSequenceC2S(requestId, npc, sequence, sequenceJson));
		}
		return requestId;
	}

	/** create, rename, duplicate, delete o select; {@code arg} es el nombre nuevo al renombrar o duplicar. */
	public static String sequenceOp(String npc, String op, String sequence, String arg) {
		String requestId = requestId();
		ClientPlayNetworking.send(new SequenceOpC2S(requestId, npc, op, sequence, arg));
		return requestId;
	}

	public static String openInventory(String name) {
		String requestId = requestId();
		ClientPlayNetworking.send(new OpenInventoryC2S(requestId, name));
		return requestId;
	}

	public static String export(String name) {
		String requestId = requestId();
		ClientPlayNetworking.send(new ExportC2S(requestId, name));
		return requestId;
	}

	public static String importPreview(String text) {
		String requestId = requestId();
		if (fits(requestId, text)) {
			ClientPlayNetworking.send(new ImportPreviewC2S(requestId, text));
		}
		return requestId;
	}

	public static String importNpc(String text, @Nullable String newName) {
		String requestId = requestId();
		if (fits(requestId, text)) {
			ClientPlayNetworking.send(new ImportC2S(requestId, text, newName == null ? "" : newName));
		}
		return requestId;
	}

	public static String duplicate(String name, String newName) {
		String requestId = requestId();
		ClientPlayNetworking.send(new DuplicateC2S(requestId, name, newName));
		return requestId;
	}

	public static String saveConfig(String configJson) {
		String requestId = requestId();
		ClientPlayNetworking.send(new SaveConfigC2S(requestId, configJson));
		return requestId;
	}

	/**
	 * Si el texto no cabe en un paquete no se envía: se responde en local con un error. Se hace en el siguiente ciclo
	 * para que la pantalla ya haya anotado la petición.
	 */
	private static boolean fits(String requestId, String text) {
		if (NpcNetwork.fits(text)) {
			return true;
		}
		Minecraft.getInstance().schedule(() -> {
			ClientNpcState.setResult(requestId, false,
					"[{\"field\":\"\",\"key\":\"npcplayers.error.too_large\",\"args\":[]}]");
			ClientNpcState.notifyListener();
		});
		return false;
	}

	private static String requestId() {
		return UUID.randomUUID().toString();
	}
}
