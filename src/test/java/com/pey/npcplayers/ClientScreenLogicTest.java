package com.pey.npcplayers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.builtin.MoveAction;
import com.pey.npcplayers.client.screen.FormParams;
import com.pey.npcplayers.client.screen.NpcScreenText;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClientScreenLogicTest {
	@Test
	void stateTextAndColorFollowOnlineAndRunState() {
		assertEquals("npcplayers.state.offline", NpcScreenText.stateKey(false, "running"));
		assertEquals("npcplayers.state.online", NpcScreenText.stateKey(true, "stopped"));
		assertEquals("npcplayers.state.running", NpcScreenText.stateKey(true, "RUNNING"));
		assertEquals("npcplayers.state.paused", NpcScreenText.stateKey(true, "paused"));
		assertEquals(NpcScreenText.COLOR_OFFLINE, NpcScreenText.stateColor(false, "running"));
		assertEquals(NpcScreenText.COLOR_RUNNING, NpcScreenText.stateColor(true, "running"));
		assertEquals(NpcScreenText.COLOR_PAUSED, NpcScreenText.stateColor(true, "paused"));
		assertEquals(NpcScreenText.COLOR_ONLINE, NpcScreenText.stateColor(true, "stopped"));
	}

	@Test
	void repeatAndPositionText() {
		assertEquals("npcplayers.repeat.summary.once", NpcScreenText.repeatSummaryKey(RepeatMode.ONCE));
		assertEquals("npcplayers.repeat.summary.times", NpcScreenText.repeatSummaryKey("times"));
		assertEquals("npcplayers.repeat.summary.forever", NpcScreenText.repeatSummaryKey(RepeatMode.FOREVER));
		assertEquals("12", NpcScreenText.formatNumber(12.0));
		assertEquals("12.5", NpcScreenText.formatNumber(12.5F));
		assertEquals("120.4, 64, -3.25 · minecraft:overworld",
				NpcScreenText.formatPosition(new SavedPosition(120.4, 64.0, -3.25, 0.0F, 0.0F,
						"minecraft:overworld")));
	}

	@Test
	void formParamsRespectsVisibilityAndTypes() {
		MoveAction action = new MoveAction();
		Map<String, String> values = new HashMap<>();
		values.put("mode", "blocks");
		values.put("blocks", "5,5");
		values.put("direction", "north");
		values.put("gait", "sprint");
		values.put("jump", "true");
		values.put("x", "no es un numero");

		JsonObject params = FormParams.build(action, values);
		assertNotNull(params);
		assertEquals(5.5, params.get("blocks").getAsDouble());
		assertEquals("north", params.get("direction").getAsString());
		assertEquals("sprint", params.get("gait").getAsString());
		assertTrue(params.get("jump").getAsBoolean());
		// x/y/z están ocultos con mode=blocks: se conservan los valores por defecto.
		assertEquals(0.0, params.get("x").getAsDouble());

		values.put("mode", "coordinate");
		assertNull(FormParams.build(action, values));
		values.put("x", "1.5");
		values.put("y", "64");
		values.put("z", "-3");
		params = FormParams.build(action, values);
		assertNotNull(params);
		assertEquals(1.5, params.get("x").getAsDouble());
	}

	@Test
	void integerFieldsAcceptWholeNumbersOnly() {
		assertTrue(FormParams.isValid(ParamField.integer("ticks"), "40"));
		assertTrue(FormParams.isValid(ParamField.integer("ticks"), "40.0"));
		assertFalse(FormParams.isValid(ParamField.integer("ticks"), "40.5"));
		assertFalse(FormParams.isValid(ParamField.integer("ticks"), "texto"));
		assertTrue(FormParams.isValid(ParamField.decimal("x"), "1,25"));
		assertFalse(FormParams.isValid(ParamField.decimal("x"), ""));
	}

	@Test
	void importSuggestionAvoidsExistingNames() {
		assertEquals("Granjero", NpcScreenText.suggestName("Granjero", java.util.List.of("Minero")));
		assertEquals("Granjero_2", NpcScreenText.suggestName("Granjero", java.util.List.of("granjero")));
		assertEquals("Granjero_3",
				NpcScreenText.suggestName("Granjero", java.util.List.of("Granjero", "Granjero_2")));
		assertEquals("UnNombreMuyLar_2",
				NpcScreenText.suggestName("UnNombreMuyLargo", java.util.List.of("UnNombreMuyLargo")));
	}

	@Test
	void initialValuesAreFormattedForTheForm() {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", 40);
		params.addProperty("x", 12.5);
		params.addProperty("jump", true);
		assertEquals("40", FormParams.initialValue(params, ParamField.integer("ticks")));
		assertEquals("12.5", FormParams.initialValue(params, ParamField.decimal("x")));
		assertEquals("true", FormParams.initialValue(params, ParamField.bool("jump")));
	}
}
