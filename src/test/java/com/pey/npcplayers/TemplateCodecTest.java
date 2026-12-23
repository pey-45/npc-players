package com.pey.npcplayers;

import com.google.gson.JsonObject;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.store.TemplateCodec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemplateCodecTest {
	private static NpcDefinition definition() {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", 40);
		return new NpcDefinition(
				"Pescador",
				new SavedPosition(10.5, 62.0, -8.25, 45.0F, 5.0F, "minecraft:overworld"),
				new Sequence("Secuencia 1", RepeatMode.TIMES, 2, List.of(
						new Step(Identifier.fromNamespaceAndPath("npcplayers", "wait"), params))),
				UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"));
	}

	@Test
	void roundTripsWithoutOwner() {
		TestActions.ensureRegistered();

		NpcDefinition original = definition();
		String encoded = TemplateCodec.encode(original);
		assertTrue(encoded.startsWith(TemplateCodec.PREFIX));

		TemplateCodec.DecodeResult result = TemplateCodec.decode(encoded);
		assertNull(result.errorKey());
		assertNotNull(result.def());
		assertNull(result.def().owner());
		assertEquals(original.name(), result.def().name());
		assertEquals(original.position(), result.def().position());
		assertEquals(original.selectedSequence(), result.def().selectedSequence());
	}

	@Test
	void rejectsTextWithoutPrefix() {
		assertEquals("npcplayers.error.template.not_template", TemplateCodec.decode("hola").errorKey());
		assertEquals("npcplayers.error.template.not_template", TemplateCodec.decode(null).errorKey());
	}

	@Test
	void rejectsOtherVersions() {
		assertEquals("npcplayers.error.template.bad_version", TemplateCodec.decode("npcplantilla:v3:AAAA").errorKey());
		assertEquals("npcplayers.error.template.bad_version", TemplateCodec.decode("npcplantilla:").errorKey());
	}

	@Test
	void rejectsCorruptPayloads() {
		assertEquals("npcplayers.error.template.corrupt",
				TemplateCodec.decode("npcplantilla:v1:no-es-base64!").errorKey());

		String notJson = Base64.getUrlEncoder().withoutPadding()
				.encodeToString("not json".getBytes(StandardCharsets.UTF_8));
		assertEquals("npcplayers.error.template.corrupt",
				TemplateCodec.decode("npcplantilla:v1:" + notJson).errorKey());
	}

	@Test
	void listsUnavailableSteps() {
		TestActions.ensureRegistered();
		JsonObject params = new JsonObject();
		NpcDefinition def = new NpcDefinition(
				"Guardia",
				new SavedPosition(0, 64, 0, 0, 0, "minecraft:overworld"),
				new Sequence("Secuencia 1", RepeatMode.ONCE, 1, List.of(
						new Step(Identifier.fromNamespaceAndPath("npcplayers", "move"), params.deepCopy()),
						new Step(Identifier.fromNamespaceAndPath("othermod", "unknown"), params.deepCopy()),
						new Step(Identifier.fromNamespaceAndPath("npcplayers", "wait"), params.deepCopy()))),
				null);

		assertEquals(List.of(1), TemplateCodec.unavailableSteps(def.selectedSequence()));
	}
}
