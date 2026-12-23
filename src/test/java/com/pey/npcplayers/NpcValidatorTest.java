package com.pey.npcplayers;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.builtin.ChatAction;
import com.pey.npcplayers.action.builtin.MoveAction;
import com.pey.npcplayers.action.builtin.WaitAction;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcValidator;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcValidatorTest {
	private static SavedPosition position() {
		return new SavedPosition(10, 64, -5, 45.0F, 10.0F, "minecraft:overworld");
	}

	private static List<Step> validSteps() {
		TestActions.ensureRegistered();
		JsonObject chat = new ChatAction().defaultParams();
		chat.addProperty("text", "Hola");
		return List.of(
				new Step(Identifier.fromNamespaceAndPath("npcplayers", "move"), new MoveAction().defaultParams()),
				new Step(Identifier.fromNamespaceAndPath("npcplayers", "wait"), new WaitAction().defaultParams()),
				new Step(Identifier.fromNamespaceAndPath("npcplayers", "chat"), chat));
	}

	private static NpcDefinition validDefinition() {
		return new NpcDefinition("Granjero", position(), new Sequence("Secuencia 1", RepeatMode.ONCE, 1, validSteps()), null);
	}

	private static boolean has(List<FieldError> errors, String field, String key) {
		return errors.stream().anyMatch(error -> error.field().equals(field) && error.key().equals(key));
	}

	@Test
	void validDefinitionHasNoErrors() {
		assertTrue(NpcValidator.validate(validDefinition()).isEmpty());
	}

	@Test
	void validatesName() {
		NpcDefinition def = validDefinition().withName("ab");
		assertTrue(has(NpcValidator.validate(def), "name", "npcplayers.error.name_format"));

		assertTrue(has(NpcValidator.validate(validDefinition().withName("nombre-malo")),
				"name", "npcplayers.error.name_format"));
		assertTrue(has(NpcValidator.validate(validDefinition().withName("a".repeat(17))),
				"name", "npcplayers.error.name_format"));
	}

	@Test
	void validatesCoordinates() {
		NpcDefinition def = validDefinition().withPosition(
				new SavedPosition(Double.NaN, 64, 0, 0, 0, "minecraft:overworld"));
		assertTrue(has(NpcValidator.validate(def), "x", "npcplayers.error.not_number"));

		def = validDefinition().withPosition(
				new SavedPosition(0, Double.POSITIVE_INFINITY, 0, 0, 0, "minecraft:overworld"));
		assertTrue(has(NpcValidator.validate(def), "y", "npcplayers.error.not_number"));

		def = validDefinition().withPosition(
				new SavedPosition(0, 64, Double.NEGATIVE_INFINITY, 0, 0, "minecraft:overworld"));
		assertTrue(has(NpcValidator.validate(def), "z", "npcplayers.error.not_number"));
	}

	@Test
	void validatesAnglesAndDimension() {
		NpcDefinition def = validDefinition().withPosition(
				new SavedPosition(0, 64, 0, 181, 0, "minecraft:overworld"));
		assertTrue(has(NpcValidator.validate(def), "yaw", "npcplayers.error.yaw"));

		def = validDefinition().withPosition(
				new SavedPosition(0, 64, 0, 0, -91, "minecraft:overworld"));
		assertTrue(has(NpcValidator.validate(def), "pitch", "npcplayers.error.pitch"));

		def = validDefinition().withPosition(
				new SavedPosition(0, 64, 0, 0, 0, "no es una dimensión"));
		assertTrue(has(NpcValidator.validate(def), "dimension", "npcplayers.error.dimension"));
	}

	@Test
	void validatesTimes() {
		NpcDefinition def = validDefinition().withSequence(
				new Sequence("Secuencia 1", RepeatMode.TIMES, 0, validSteps()));
		assertTrue(has(NpcValidator.validate(def), "times", "npcplayers.error.times"));

		NpcDefinition onceZero = validDefinition().withSequence(
				new Sequence("Secuencia 1", RepeatMode.ONCE, 0, validSteps()));
		assertFalse(has(NpcValidator.validate(onceZero), "times", "npcplayers.error.times"));
	}

	@Test
	void validatesSteps() {
		// Una acción desconocida no es un error: queda como paso «no disponible» y el runner se pausa en él.
		NpcDefinition unknown = validDefinition().withSequence(new Sequence("Secuencia 1", RepeatMode.ONCE, 1, List.of(
				new Step(Identifier.fromNamespaceAndPath("othermod", "desconocida"), new JsonObject()))));
		assertFalse(has(NpcValidator.validate(unknown), "step.0", "npcplayers.error.unknown_action"));

		NpcDefinition nullAction = validDefinition().withSequence(new Sequence("Secuencia 1", RepeatMode.ONCE, 1, List.of(
				new Step(null, new JsonObject()))));
		assertTrue(has(NpcValidator.validate(nullAction), "step.0", "npcplayers.error.unknown_action"));

		JsonObject waitParams = new WaitAction().defaultParams();
		waitParams.addProperty("ticks", 0);
		NpcDefinition invalidStep = validDefinition().withSequence(new Sequence("Secuencia 1", RepeatMode.ONCE, 1, List.of(
				new Step(new MoveAction().id(), new MoveAction().defaultParams()),
				new Step(new WaitAction().id(), waitParams))));
		assertTrue(has(NpcValidator.validate(invalidStep), "step.1", "npcplayers.error.wait.ticks"));
	}

	@Test
	void acceptsStepsWithMissingParameters() {
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(new MoveAction().id(), new JsonObject()));
		steps.add(new Step(new WaitAction().id(), new JsonObject()));
		NpcDefinition def = validDefinition().withSequence(new Sequence("Secuencia 1", RepeatMode.ONCE, 1, steps));
		assertTrue(NpcValidator.validate(def).isEmpty());
	}
}
