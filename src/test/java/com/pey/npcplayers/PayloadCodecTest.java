package com.pey.npcplayers;

import com.pey.npcplayers.net.ControlC2S;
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
		NpcDetailS2C payload = new NpcDetailS2C("{\"name\":\"Uno\"}", "[1,3]");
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
		assertEquals(new ControlC2S("req-3", "Dos", "resume"),
				roundTrip(ControlC2S.CODEC, new ControlC2S("req-3", "Dos", "resume")));
		assertEquals(new ControlC2S("req-3b", "Dos", "cancel"),
				roundTrip(ControlC2S.CODEC, new ControlC2S("req-3b", "Dos", "cancel")));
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
