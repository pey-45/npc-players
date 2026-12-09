package com.pey.npcplayers.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** Registro de todos los payloads C2S/S2C del mod. */
public final class NpcNetwork {
	/** Longitud máxima de las cadenas que viajan por la red (JSON incluido). */
	public static final int MAX_STRING = 262144;

	private NpcNetwork() {
	}

	public static void registerPayloads() {
		PayloadTypeRegistry.clientboundPlay().register(ManagerOpenS2C.TYPE, ManagerOpenS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(NpcListS2C.TYPE, NpcListS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(NpcDetailS2C.TYPE, NpcDetailS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ResultS2C.TYPE, ResultS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TemplateS2C.TYPE, TemplateS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ImportPreviewS2C.TYPE, ImportPreviewS2C.CODEC);

		PayloadTypeRegistry.serverboundPlay().register(OpenManagerC2S.TYPE, OpenManagerC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CloseManagerC2S.TYPE, CloseManagerC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RequestDetailC2S.TYPE, RequestDetailC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SaveNpcC2S.TYPE, SaveNpcC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DeleteNpcC2S.TYPE, DeleteNpcC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SpawnNpcC2S.TYPE, SpawnNpcC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DespawnNpcC2S.TYPE, DespawnNpcC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ControlC2S.TYPE, ControlC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OpenInventoryC2S.TYPE, OpenInventoryC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ExportC2S.TYPE, ExportC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ImportPreviewC2S.TYPE, ImportPreviewC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ImportC2S.TYPE, ImportC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DuplicateC2S.TYPE, DuplicateC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SaveConfigC2S.TYPE, SaveConfigC2S.CODEC);
	}
}
