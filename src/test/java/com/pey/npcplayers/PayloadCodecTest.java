package com.pey.npcplayers;

import com.pey.npcplayers.net.ControlC2S;
import com.pey.npcplayers.net.ImportC2S;
import com.pey.npcplayers.net.NpcNetwork;
import com.pey.npcplayers.net.RequestSequenceC2S;
import com.pey.npcplayers.net.SaveSequenceC2S;
import com.pey.npcplayers.net.SequenceOpC2S;
import com.pey.npcplayers.net.SequenceS2C;
import com.pey.npcplayers.net.DespawnNpcC2S;
import com.pey.npcplayers.net.ImportPreviewC2S;
import com.pey.npcplayers.net.ImportPreviewS2C;
import com.pey.npcplayers.net.ManagerOpenS2C;
import com.pey.npcplayers.net.NpcDetailS2C;
import com.pey.npcplayers.net.NpcListS2C;
import com.pey.npcplayers.net.ResultS2C;
import com.pey.npcplayers.net.SaveNpcC2S;
import com.pey.npcplayers.net.SaveConfigC2S;
import com.pey.npcplayers.net.SpawnNpcC2S;
import com.pey.npcplayers.net.TemplateS2C;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayloadCodecTest {
	private static <T extends CustomPacketPayload> T roundTrip(StreamCodec<FriendlyByteBuf, T> codec, T payload) {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		codec.encode(buffer, payload);
		T decoded = codec.decode(buffer);
		assertEquals(0, buffer.readableBytes(), "El codec debe consumir todo el buffer");
		return decoded;
	}

	@Test
	void managerOpenRoundTrips() {
		assertEquals(new ManagerOpenS2C(true, false), roundTrip(ManagerOpenS2C.CODEC, new ManagerOpenS2C(true, false)));
		assertEquals(new ManagerOpenS2C(false, true), roundTrip(ManagerOpenS2C.CODEC, new ManagerOpenS2C(false, true)));
	}

	@Test
	void npcListRoundTripsJsonWithSpecialCharacters() {
		String json = "{\"config\":{\"nonOpsAllowed\":true,\"prefix\":\"[ÑPC]\",\"color\":\"aqua\"},"
				+ "\"npcs\":[{\"name\":\"Uno\",\"error\":\"npcplayers.error.run.stuck\"}]}";
		assertEquals(new NpcListS2C(json), roundTrip(NpcListS2C.CODEC, new NpcListS2C(json)));
	}

	@Test
	void npcDetailRoundTrips() {
		NpcDetailS2C payload = new NpcDetailS2C("{\"name\":\"Uno\"}");
		assertEquals(payload, roundTrip(NpcDetailS2C.CODEC, payload));
	}

	@Test
	void resultRoundTrips() {
		ResultS2C payload = new ResultS2C("req-1", false,
				"[{\"field\":\"name\",\"key\":\"npcplayers.error.name_format\",\"args\":[]}]");
		assertEquals(payload, roundTrip(ResultS2C.CODEC, payload));
	}

	@Test
	void templateRoundTrips() {
		TemplateS2C payload = new TemplateS2C("Uno", "npcplantilla:v1:abc");
		assertEquals(payload, roundTrip(TemplateS2C.CODEC, payload));
	}

	@Test
	void importPreviewRoundTrips() {
		ImportPreviewS2C payload = new ImportPreviewS2C("{\"ok\":true,\"unavailableSteps\":[2]}");
		assertEquals(payload, roundTrip(ImportPreviewS2C.CODEC, payload));
	}

	@Test
	void saveNpcRoundTripsWithEmptyOriginalName() {
		SaveNpcC2S payload = new SaveNpcC2S("req-2", "", "{\"name\":\"Dos\",\"sequence\":{}}");
		assertEquals(payload, roundTrip(SaveNpcC2S.CODEC, payload));
	}

	@Test
	void controlRoundTrips() {
		assertEquals(new ControlC2S("req-3", "Dos", "resume", ""),
				roundTrip(ControlC2S.CODEC, new ControlC2S("req-3", "Dos", "resume", "")));
		assertEquals(new ControlC2S("req-3b", "Dos", "cancel", ""),
				roundTrip(ControlC2S.CODEC, new ControlC2S("req-3b", "Dos", "cancel", "")));
	}

	@Test
	void sequencePayloadsRoundTrip() {
		ControlC2S start = new ControlC2S("req-8", "Dos", "start", "Minar el túnel");
		assertEquals(start, roundTrip(ControlC2S.CODEC, start));
		SequenceOpC2S op = new SequenceOpC2S("req-9", "Dos", "rename", "Vieja", "Nueva");
		assertEquals(op, roundTrip(SequenceOpC2S.CODEC, op));
		RequestSequenceC2S request = new RequestSequenceC2S("req-10", "Dos", "");
		assertEquals(request, roundTrip(RequestSequenceC2S.CODEC, request));
	}

	@Test
	void largeFieldsGoBeyondTheShortStringLimit() {
		String big = "ñ".repeat(NpcNetwork.MAX_STRING + 1);
		SaveSequenceC2S save = new SaveSequenceC2S("req-11", "Dos", "Larga", big);
		assertEquals(save, roundTrip(SaveSequenceC2S.CODEC, save));
		SequenceS2C response = new SequenceS2C("req-12", "Dos", big, "[1]");
		assertEquals(response, roundTrip(SequenceS2C.CODEC, response));
		NpcListS2C list = new NpcListS2C(big);
		assertEquals(list, roundTrip(NpcListS2C.CODEC, list));
		TemplateS2C template = new TemplateS2C("Dos", big);
		assertEquals(template, roundTrip(TemplateS2C.CODEC, template));
		ImportC2S imported = new ImportC2S("req-13", big, "");
		assertEquals(imported, roundTrip(ImportC2S.CODEC, imported));
		ImportPreviewC2S preview = new ImportPreviewC2S("req-14", big);
		assertEquals(preview, roundTrip(ImportPreviewC2S.CODEC, preview));
		ImportPreviewS2C previewed = new ImportPreviewS2C(big);
		assertEquals(previewed, roundTrip(ImportPreviewS2C.CODEC, previewed));
	}

	@Test
	void fitsCountsUtf8Bytes() {
		assertTrue(NpcNetwork.fits("a".repeat(NpcNetwork.MAX_LARGE)));
		assertFalse(NpcNetwork.fits("a".repeat(NpcNetwork.MAX_LARGE), "a"));
		assertFalse(NpcNetwork.fits("ñ".repeat(NpcNetwork.MAX_LARGE / 2 + 1)));
	}

	@Test
	void despawnRoundTrips() {
		assertEquals(new DespawnNpcC2S("req-7", "Granjero"),
				roundTrip(DespawnNpcC2S.CODEC, new DespawnNpcC2S("req-7", "Granjero")));
	}

	@Test
	void spawnRoundTripsBoolean() {
		assertEquals(new SpawnNpcC2S("req-4", "Dos", true),
				roundTrip(SpawnNpcC2S.CODEC, new SpawnNpcC2S("req-4", "Dos", true)));
	}

	@Test
	void importPreviewRequestAndConfigRoundTrip() {
		assertEquals(new ImportPreviewC2S("req-5", "texto con espacios\ny saltos"),
				roundTrip(ImportPreviewC2S.CODEC, new ImportPreviewC2S("req-5", "texto con espacios\ny saltos")));
		assertEquals(new SaveConfigC2S("req-6", "{\"prefix\":\"[NPC]\"}"),
				roundTrip(SaveConfigC2S.CODEC, new SaveConfigC2S("req-6", "{\"prefix\":\"[NPC]\"}")));
	}
}
