package com.pey.npcplayers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.builtin.ClickAction;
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
	void savedPositionWrapsYawAndClampsPitch() {
		SavedPosition wrapped = SavedPosition.normalized(1.0, 64.0, 2.0, 1234.5F, 120.0F, "minecraft:overworld");
		assertEquals(154.5F, wrapped.yaw(), 0.0001F);
		assertEquals(90.0F, wrapped.pitch(), 0.0001F);
		assertTrue(wrapped.yaw() >= -180.0F && wrapped.yaw() <= 180.0F);

		SavedPosition negative = SavedPosition.normalized(0.0, 0.0, 0.0, -900.25F, -120.0F, "minecraft:overworld");
		assertEquals(179.75F, negative.yaw(), 0.0001F);
		assertEquals(-90.0F, negative.pitch(), 0.0001F);
		assertEquals(179.0F, SavedPosition.normalizeYaw(179.0F), 0.0001F);
		assertEquals(-179.0F, SavedPosition.normalizeYaw(181.0F), 0.0001F);
		assertEquals(0.0F, SavedPosition.normalizePitch(0.0F), 0.0001F);
	}

	@Test
	void hiddenDurationDoesNotBlockTheForm() {
		ClickAction click = new ClickAction();
		Map<String, String> values = new HashMap<>();
		values.put("button", "attack");
		values.put("frequency", "continuous");
		values.put("unlimited", "false");
		values.put("durationTicks", "texto");
		values.put("interval", "texto");
		assertNull(FormParams.build(click, values));

		values.put("unlimited", "true");
		JsonObject params = FormParams.build(click, values);
		assertNotNull(params);
		assertTrue(params.get("unlimited").getAsBoolean());
		assertNull(click.validate(params));

		// Con «Una vez» se ocultan la casilla y los ticks, aunque los ticks dependan de la casilla
		values.put("frequency", "once");
		values.put("unlimited", "false");
		ParamField ticks = click.fields().stream().filter(field -> field.key().equals("durationTicks")).findFirst()
				.orElseThrow();
		assertFalse(FormParams.visible(click.fields(), ticks, values));
		assertNotNull(FormParams.build(click, values));

		MoveAction move = new MoveAction();
		values = new HashMap<>(Map.of("mode", "ticks", "unlimited", "true", "durationTicks", "x", "blocks", "x",
				"direction", "left"));
		params = FormParams.build(move, values);
		assertNotNull(params);
		assertEquals("left", params.get("direction").getAsString());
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
