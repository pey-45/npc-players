package com.pey.npcplayers.net;

import io.netty.buffer.ByteBufUtil;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** Registro de todos los payloads C2S/S2C del mod. */
public final class NpcNetwork {
	/** Longitud máxima de las cadenas cortas. */
	public static final int MAX_STRING = 262144;
	/** Tope en bytes UTF-8 de los campos grandes (secuencias, plantillas y lista) de un mismo paquete. */
	public static final int MAX_LARGE = 4 * 1024 * 1024;
	/** El paquete entero: los campos grandes más los cortos que los acompañan. */
	private static final int MAX_LARGE_PACKET = MAX_LARGE + 64 * 1024;

	private NpcNetwork() {
	}

	/** Si esos campos caben en un paquete grande; comprobarlo antes de enviar. */
	public static boolean fits(String... largeFields) {
		long bytes = 0;
		for (String field : largeFields) {
			bytes += ByteBufUtil.utf8Bytes(field);
		}
		return bytes <= MAX_LARGE;
	}

	public static void registerPayloads() {
		PayloadTypeRegistry.clientboundPlay().register(ManagerOpenS2C.TYPE, ManagerOpenS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(NpcListS2C.TYPE, NpcListS2C.CODEC, MAX_LARGE_PACKET);
		PayloadTypeRegistry.clientboundPlay().register(NpcDetailS2C.TYPE, NpcDetailS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ResultS2C.TYPE, ResultS2C.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(TemplateS2C.TYPE, TemplateS2C.CODEC, MAX_LARGE_PACKET);
		PayloadTypeRegistry.clientboundPlay().registerLarge(ImportPreviewS2C.TYPE, ImportPreviewS2C.CODEC,
				MAX_LARGE_PACKET);
		PayloadTypeRegistry.clientboundPlay().registerLarge(SequenceS2C.TYPE, SequenceS2C.CODEC, MAX_LARGE_PACKET);

		PayloadTypeRegistry.serverboundPlay().register(OpenManagerC2S.TYPE, OpenManagerC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CloseManagerC2S.TYPE, CloseManagerC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RequestDetailC2S.TYPE, RequestDetailC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SaveNpcC2S.TYPE, SaveNpcC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DeleteNpcC2S.TYPE, DeleteNpcC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SpawnNpcC2S.TYPE, SpawnNpcC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DespawnNpcC2S.TYPE, DespawnNpcC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ControlC2S.TYPE, ControlC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SequenceOpC2S.TYPE, SequenceOpC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().registerLarge(SaveSequenceC2S.TYPE, SaveSequenceC2S.CODEC,
				MAX_LARGE_PACKET);
		PayloadTypeRegistry.serverboundPlay().register(RequestSequenceC2S.TYPE, RequestSequenceC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OpenInventoryC2S.TYPE, OpenInventoryC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ExportC2S.TYPE, ExportC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().registerLarge(ImportPreviewC2S.TYPE, ImportPreviewC2S.CODEC,
				MAX_LARGE_PACKET);
		PayloadTypeRegistry.serverboundPlay().registerLarge(ImportC2S.TYPE, ImportC2S.CODEC, MAX_LARGE_PACKET);
		PayloadTypeRegistry.serverboundPlay().register(DuplicateC2S.TYPE, DuplicateC2S.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SaveConfigC2S.TYPE, SaveConfigC2S.CODEC);
	}
}
