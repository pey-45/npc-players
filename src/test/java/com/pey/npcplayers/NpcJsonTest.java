package com.pey.npcplayers;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.builtin.ChatAction;
import com.pey.npcplayers.action.builtin.ClickAction;
import com.pey.npcplayers.action.builtin.InventoryAction;
import com.pey.npcplayers.action.builtin.LookAction;
import com.pey.npcplayers.action.builtin.MoveAction;
import com.pey.npcplayers.action.builtin.PoseAction;
import com.pey.npcplayers.action.builtin.UnrecordedAction;
import com.pey.npcplayers.action.builtin.WaitAction;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.store.NpcJson;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcJsonTest {
	@Test
	void roundTripsEveryBuiltinActionAndUnknownAction() {
		TestActions.ensureRegistered();

		List<Step> steps = new ArrayList<>();
		for (NpcAction action : List.of(new MoveAction(), new LookAction(), new ClickAction(), new PoseAction(),
				new InventoryAction(), new WaitAction(), new ChatAction(), new UnrecordedAction())) {
			steps.add(new Step(action.id(), action.defaultParams()));
		}
		JsonObject unknownParams = new JsonObject();
		unknownParams.addProperty("custom", 42);
		unknownParams.addProperty("flag", true);
		steps.add(new Step(Identifier.fromNamespaceAndPath("othermod", "custom"), unknownParams));

		NpcDefinition def = new NpcDefinition(
				"Granjero",
				new SavedPosition(124.5, 64.0, -340.25, 90.0F, -10.0F, "minecraft:overworld"),
				new Sequence("Secuencia 1", RepeatMode.TIMES, 3, steps),
				UUID.fromString("11111111-2222-3333-4444-555555555555"));

		JsonObject json = NpcJson.toJson(def);
		assertEquals("times", json.getAsJsonArray("sequences").get(0).getAsJsonObject().get("repeat").getAsString());

		NpcDefinition decoded = NpcJson.fromJson(json);
		assertEquals(def, decoded);
		assertEquals("othermod:custom", decoded.selectedSequence().steps().get(8).action().toString());
		assertEquals(42, decoded.selectedSequence().steps().get(8).params().get("custom").getAsInt());
	}

	@Test
	void omitsOwnerWhenNullAndInWithoutOwner() {
		NpcDefinition def = new NpcDefinition(
				"Minero",
				new SavedPosition(0, 1, 2, 0, 0, "minecraft:overworld"),
				Sequence.empty(),
				null);

		assertFalse(NpcJson.toJson(def).has("owner"));
		assertFalse(NpcJson.withoutOwner(def).has("owner"));
		assertNull(NpcJson.fromJson(NpcJson.toJson(def)).owner());
	}

	@Test
	void stepCopyIsDeep() {
		JsonObject params = new JsonObject();
		params.addProperty("value", 1);
		Step step = new Step(Identifier.fromNamespaceAndPath("npcplayers", "wait"), params);

		Step copy = step.copy();
		params.addProperty("value", 2);

		assertEquals(1, copy.params().get("value").getAsInt());
		assertTrue(copy.params() != step.params());
	}

	@Test
	void sequenceCopyIsDeepAndIndependent() {
		JsonObject params = new JsonObject();
		params.addProperty("x", 1);
		Sequence sequence = new Sequence("Secuencia 1", RepeatMode.FOREVER, 1,
				List.of(new Step(Identifier.fromNamespaceAndPath("npcplayers", "block"), params)));

		Sequence copy = sequence.copy();
		params.addProperty("x", 9);

		assertEquals(1, copy.steps().get(0).params().get("x").getAsInt());
		assertEquals(RepeatMode.FOREVER, copy.repeat());
	}
}
