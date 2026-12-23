package com.pey.npcplayers;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcValidator;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.store.NpcJson;
import com.pey.npcplayers.store.TemplateCodec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Varias secuencias por NPC: invariantes, nombres, formato antiguo y plantillas. */
class SequencesModelTest {
	private static final SavedPosition POSITION = new SavedPosition(1, 64, 2, 0, 0, "minecraft:overworld");
	private static final String STEP = "{\"action\":\"npcplayers:wait\",\"params\":{\"ticks\":5}}";

	private static NpcDefinition parse(String sequencesPart) {
		return NpcJson.fromJson(JsonParser.parseString("{\"name\":\"Uno\"," + sequencesPart + "}").getAsJsonObject());
	}

	private static List<String> names(NpcDefinition definition) {
		return definition.sequences().stream().map(Sequence::name).toList();
	}

	private static NpcDefinition two(String selected) {
		return new NpcDefinition("Uno", POSITION, List.of(Sequence.empty("Minar"), Sequence.empty("Pescar")), selected,
				null);
	}

	@Test
	void selectedAlwaysExistsOrIsEmpty() {
		assertEquals("Pescar", two("pescar").selected());
		assertEquals("Minar", two("otra").selected());
		assertEquals("Minar", two(null).selected());
		NpcDefinition none = new NpcDefinition("Uno", POSITION, List.of(), "Minar", null);
		assertEquals("", none.selected());
		assertNull(none.selectedSequence());
		assertEquals("Pescar", two("Minar").find("PESCAR").name());
	}

	@Test
	void readsOldFormatAsFirstSequence() {
		NpcDefinition old = parse("\"sequence\":{\"repeat\":\"times\",\"times\":4,\"steps\":[" + STEP + "]}");
		assertEquals(List.of("Secuencia 1"), names(old));
		assertEquals("Secuencia 1", old.selected());
		assertEquals(RepeatMode.TIMES, old.selectedSequence().repeat());
		assertEquals(4, old.selectedSequence().times());
		assertEquals(1, old.selectedSequence().steps().size());

		// Sin pasos también es «Secuencia 1», con su repetición
		NpcDefinition empty = parse("\"sequence\":{\"repeat\":\"forever\",\"times\":1,\"steps\":[]}");
		assertEquals(List.of("Secuencia 1"), names(empty));
		assertEquals(RepeatMode.FOREVER, empty.selectedSequence().repeat());

		JsonObject written = NpcJson.toJson(old);
		assertTrue(written.has("sequences") && written.has("selected") && !written.has("sequence"));
		assertEquals(old, NpcJson.fromJson(written));
	}

	@Test
	void defectiveNamesNeverLoseSequences() {
		NpcDefinition definition = parse("\"sequences\":[{},{\"name\":\"  \"},{\"name\":\"Minar\"},"
				+ "{\"name\":\"MINAR\",\"steps\":[" + STEP + "]},{\"name\":\"Secuencia 1\"},{\"name\":\"a§b\\n\"},"
				+ "{\"name\":\"" + "x".repeat(40) + "\"},{\"name\":\"" + "x".repeat(32) + "\"}],"
				+ "\"selected\":\"a§b\\n\"");
		assertEquals(List.of("Secuencia 2", "Secuencia 3", "Minar", "MINAR (2)", "Secuencia 1", "ab",
				"x".repeat(28) + " (2)", "x".repeat(32)), names(definition));
		assertEquals("ab", definition.selected());
		assertEquals(1, definition.sequences().get(3).steps().size());
		assertTrue(NpcValidator.validate(definition).isEmpty());
	}

	@Test
	void validatesSequenceNames() {
		List<Sequence> others = List.of(Sequence.empty("Minar"));
		assertNull(NpcValidator.sequenceNameError("a", others));
		assertNull(NpcValidator.sequenceNameError("Túnel número 2".repeat(2), others));
		assertNull(NpcValidator.sequenceNameError("x".repeat(32), others));
		for (String bad : List.of("", " a", "a ", "a\tb", "a§b", "x".repeat(33))) {
			assertEquals("npcplayers.error.sequence.name_format", NpcValidator.sequenceNameError(bad, others), bad);
		}
		assertEquals("npcplayers.error.sequence.name_exists", NpcValidator.sequenceNameError("mINAR", others));

		NpcDefinition repeated = new NpcDefinition("Uno", POSITION,
				List.of(Sequence.empty("Minar"), Sequence.empty("minar")), "Minar", null);
		List<FieldError> errors = NpcValidator.validate(repeated);
		assertEquals(List.of(new FieldError("sequence", "npcplayers.error.sequence.name_exists")), errors);
	}

	@Test
	void templatesKeepEverySequenceAndReadVersionOne() {
		TestActions.ensureRegistered();
		Step unknown = new Step(Identifier.fromNamespaceAndPath("othermod", "x"), new JsonObject());
		NpcDefinition definition = new NpcDefinition("Uno", POSITION, List.of(
				new Sequence("Minar", RepeatMode.ONCE, 1, List.of(unknown)),
				new Sequence("Pescar", RepeatMode.TIMES, 2, List.of(unknown, unknown))), "Pescar", null);
		String encoded = TemplateCodec.encode(definition);
		assertTrue(encoded.startsWith("npcplantilla:v2:"));
		assertEquals(definition, TemplateCodec.decode(encoded).def());
		assertEquals(3, TemplateCodec.unavailableStepCount(definition));

		String old = "{\"name\":\"Viejo\",\"sequence\":{\"repeat\":\"once\",\"times\":1,\"steps\":[" + STEP + "]}}";
		TemplateCodec.DecodeResult decoded = TemplateCodec.decode("npcplantilla:v1:"
				+ Base64.getUrlEncoder().withoutPadding().encodeToString(old.getBytes(StandardCharsets.UTF_8)));
		assertNotNull(decoded.def());
		assertEquals(List.of("Secuencia 1"), names(decoded.def()));
		assertEquals(1, decoded.def().selectedSequence().steps().size());
	}
}
