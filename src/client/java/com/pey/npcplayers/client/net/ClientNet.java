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
import com.pey.npcplayers.net.OpenInventoryC2S;
import com.pey.npcplayers.net.OpenManagerC2S;
import com.pey.npcplayers.net.RequestDetailC2S;
import com.pey.npcplayers.net.ResultS2C;
import com.pey.npcplayers.net.SaveConfigC2S;
import com.pey.npcplayers.net.SaveNpcC2S;
import com.pey.npcplayers.net.SpawnNpcC2S;
import com.pey.npcplayers.net.TemplateS2C;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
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
			ClientNpcState.setDetail(payload.definitionJson(), payload.unavailableStepsJson());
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

	public static String openManager() {
		String requestId = requestId();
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
		String requestId = requestId();
		ClientPlayNetworking.send(new ControlC2S(requestId, name, op));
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
		ClientPlayNetworking.send(new ImportPreviewC2S(requestId, text));
		return requestId;
	}

	public static String importNpc(String text, @Nullable String newName) {
		String requestId = requestId();
		ClientPlayNetworking.send(new ImportC2S(requestId, text, newName == null ? "" : newName));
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

	private static String requestId() {
		return UUID.randomUUID().toString();
	}
}
