package com.pey.npcplayers;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import com.pey.npcplayers.action.builtin.ChatAction;
import com.pey.npcplayers.action.builtin.ClickAction;
import com.pey.npcplayers.action.builtin.InventoryAction;
import com.pey.npcplayers.action.builtin.LookAction;
import com.pey.npcplayers.action.builtin.MoveAction;
import com.pey.npcplayers.action.builtin.PoseAction;
import com.pey.npcplayers.action.builtin.UnrecordedAction;
import com.pey.npcplayers.action.builtin.WaitAction;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuiltinActionsTest {
	private static final Identifier MOVE = Identifier.fromNamespaceAndPath("npcplayers", "move");

	private static String describeKey(NpcAction action, JsonObject params) {
		Component component = action.describe(params);
		assertTrue(component.getContents() instanceof TranslatableContents);
		return ((TranslatableContents) component.getContents()).getKey();
	}

	private static JsonObject with(JsonObject params, String key, boolean value) {
		params.addProperty(key, value);
		return params;
	}

	private static JsonObject with(JsonObject params, String key, Number value) {
		params.addProperty(key, value);
		return params;
	}

	private static JsonObject with(JsonObject params, String key, String value) {
		params.addProperty(key, value);
		return params;
	}

	@Test
	void registersAllBuiltinsInOrder() {
		TestActions.ensureRegistered();
		assertEquals(List.of(
				"npcplayers:move", "npcplayers:look", "npcplayers:pose", "npcplayers:click",
				"npcplayers:inventory", "npcplayers:wait", "npcplayers:chat", "npcplayers:unrecorded"),
				ActionRegistry.all().stream().map(action -> action.id().toString()).toList());
	}

	@Test
	void moveValidatesAndDescribes() {
		MoveAction action = new MoveAction();
		assertNull(action.validate(action.defaultParams()));
		assertEquals("npcplayers.step.move.blocks", describeKey(action, action.defaultParams()));

		JsonObject coordinate = action.defaultParams();
		coordinate.addProperty("mode", "coordinate");
		assertNull(action.validate(coordinate));
		assertEquals("npcplayers.step.move.coordinate", describeKey(action, coordinate));

		assertEquals("npcplayers.error.move.mode",
				action.validate(with(action.defaultParams(), "mode", "teleport")));
		assertEquals("npcplayers.error.move.blocks",
				action.validate(with(action.defaultParams(), "blocks", 0)));
		assertEquals("npcplayers.error.move.blocks",
				action.validate(with(action.defaultParams(), "blocks", 256.5)));
		assertEquals("npcplayers.error.move.direction",
				action.validate(with(action.defaultParams(), "direction", "up")));
		assertEquals("npcplayers.error.move.gait",
				action.validate(with(action.defaultParams(), "gait", "fly")));

		JsonObject badCoordinates = action.defaultParams();
		badCoordinates.addProperty("mode", "coordinate");
		badCoordinates.addProperty("x", Double.NaN);
		assertEquals("npcplayers.error.move.coordinates", action.validate(badCoordinates));
	}

	@Test
	void lookValidatesAndDescribes() {
		LookAction action = new LookAction();
		assertNull(action.validate(action.defaultParams()));
		assertEquals("npcplayers.step.look.angle", describeKey(action, action.defaultParams()));

		assertEquals("npcplayers.step.look.block",
				describeKey(action, with(action.defaultParams(), "target", "block")));
		assertEquals("npcplayers.step.look.entity",
				describeKey(action, with(action.defaultParams(), "target", "entity")));
		assertEquals("npcplayers.step.look.nearest_player",
				describeKey(action, with(action.defaultParams(), "target", "nearest_player")));

		assertEquals("npcplayers.error.look.target",
				action.validate(with(action.defaultParams(), "target", "moon")));
		assertEquals("npcplayers.error.look.yaw",
				action.validate(with(action.defaultParams(), "yaw", 200)));
		assertEquals("npcplayers.error.look.pitch",
				action.validate(with(action.defaultParams(), "pitch", -100)));

		JsonObject badEntity = action.defaultParams();
		badEntity.addProperty("target", "entity");
		badEntity.addProperty("entityType", "no es un id");
		assertEquals("npcplayers.error.look.entity", action.validate(badEntity));
	}

	@Test
	void clickValidatesAndDescribes() {
		ClickAction action = new ClickAction();
		assertNull(action.validate(action.defaultParams()));
		assertEquals("npcplayers.step.click.once", describeKey(action, action.defaultParams()));

		assertEquals("npcplayers.step.click.continuous",
				describeKey(action, with(action.defaultParams(), "frequency", "continuous")));
		assertEquals("npcplayers.step.click.interval",
				describeKey(action, with(action.defaultParams(), "frequency", "interval")));

		assertEquals("npcplayers.error.click.button",
				action.validate(with(action.defaultParams(), "button", "left")));
		assertEquals("npcplayers.error.click.frequency",
				action.validate(with(action.defaultParams(), "frequency", "always")));
		assertEquals("npcplayers.error.click.interval",
				action.validate(with(action.defaultParams(), "interval", 0)));

		JsonObject zeroDuration = action.defaultParams();
		zeroDuration.addProperty("frequency", "continuous");
		zeroDuration.addProperty("durationTicks", 0);
		assertEquals("npcplayers.error.click.duration", action.validate(zeroDuration));

		JsonObject onceZeroDuration = action.defaultParams();
		onceZeroDuration.addProperty("durationTicks", 0);
		assertNull(action.validate(onceZeroDuration));
	}

	@Test
	void clickUntilBrokenOnlyWithAttack() {
		ClickAction action = new ClickAction();
		JsonObject attack = with(with(action.defaultParams(), "button", "attack"), "frequency", "until_broken");
		attack.addProperty("durationTicks", 0);
		assertNull(action.validate(attack));
		assertEquals("npcplayers.step.click.until_broken", describeKey(action, attack));
		assertEquals("npcplayers.error.click.until_broken",
				action.validate(with(attack, "button", "use")));
	}

	@Test
	void inventoryValidatesAndDescribes() {
		InventoryAction action = new InventoryAction();
		assertNull(action.validate(action.defaultParams()));
		assertEquals("npcplayers.step.inventory.select_slot", describeKey(action, action.defaultParams()));
		assertEquals("npcplayers.step.inventory.swap_hands",
				describeKey(action, with(action.defaultParams(), "op", "swap_hands")));

		JsonObject move = action.defaultParams();
		move.addProperty("op", "move");
		move.addProperty("fromZone", "row2");
		move.addProperty("fromColumn", 4);
		move.addProperty("toZone", "head");
		assertNull(action.validate(move));
		assertEquals("npcplayers.step.inventory.move", describeKey(action, move));

		// Un id con sintaxis inválida no toca el registro de objetos, válido también en pruebas unitarias.
		JsonObject badHold = action.defaultParams();
		badHold.addProperty("op", "hold");
		badHold.addProperty("item", "no es un id");
		assertEquals("npcplayers.error.inventory.item", action.validate(badHold));
		assertEquals("npcplayers.step.inventory.hold", describeKey(action, badHold));

		JsonObject drop = action.defaultParams();
		drop.addProperty("op", "drop");
		assertNull(action.validate(drop));
		assertEquals("npcplayers.step.inventory.drop", describeKey(action, drop));
		JsonObject dropStack = action.defaultParams();
		dropStack.addProperty("op", "drop");
		dropStack.addProperty("fromZone", "row1");
		dropStack.addProperty("fromColumn", 2);
		dropStack.addProperty("stack", true);
		assertNull(action.validate(dropStack));
		assertEquals("npcplayers.step.inventory.drop_stack", describeKey(action, dropStack));

		assertEquals("npcplayers.error.inventory.op",
				action.validate(with(action.defaultParams(), "op", "throw")));
		assertEquals("npcplayers.error.inventory.op",
				action.validate(with(action.defaultParams(), "op", "equip")));
		assertEquals("npcplayers.error.inventory.slot",
				action.validate(with(action.defaultParams(), "slot", 10)));

		JsonObject badFromZone = action.defaultParams();
		badFromZone.addProperty("op", "move");
		badFromZone.addProperty("fromZone", "tail");
		assertEquals("npcplayers.error.inventory.slot", action.validate(badFromZone));

		JsonObject badFromColumn = action.defaultParams();
		badFromColumn.addProperty("op", "move");
		badFromColumn.addProperty("fromZone", "row1");
		badFromColumn.addProperty("fromColumn", 10);
		assertEquals("npcplayers.error.inventory.slot", action.validate(badFromColumn));

		JsonObject badToZone = action.defaultParams();
		badToZone.addProperty("op", "move");
		badToZone.addProperty("toZone", "tail");
		assertEquals("npcplayers.error.inventory.slot", action.validate(badToZone));

		JsonObject badToColumn = action.defaultParams();
		badToColumn.addProperty("op", "move");
		badToColumn.addProperty("toZone", "hotbar");
		badToColumn.addProperty("toColumn", 0);
		assertEquals("npcplayers.error.inventory.slot", action.validate(badToColumn));

		JsonObject sameZone = action.defaultParams();
		sameZone.addProperty("op", "move");
		sameZone.addProperty("fromZone", "head");
		sameZone.addProperty("toZone", "head");
		assertEquals("npcplayers.error.inventory.same_slot", action.validate(sameZone));

		JsonObject sameColumn = action.defaultParams();
		sameColumn.addProperty("op", "move");
		sameColumn.addProperty("fromZone", "row1");
		sameColumn.addProperty("fromColumn", 3);
		sameColumn.addProperty("toZone", "row1");
		sameColumn.addProperty("toColumn", 3);
		assertEquals("npcplayers.error.inventory.same_slot", action.validate(sameColumn));

		JsonObject otherColumn = action.defaultParams();
		otherColumn.addProperty("op", "move");
		otherColumn.addProperty("fromZone", "row1");
		otherColumn.addProperty("fromColumn", 1);
		otherColumn.addProperty("toZone", "row1");
		otherColumn.addProperty("toColumn", 2);
		assertNull(action.validate(otherColumn));

		assertNull(action.validate(with(action.defaultParams(), "op", "move")));

		JsonObject dropBadZone = action.defaultParams();
		dropBadZone.addProperty("op", "drop");
		dropBadZone.addProperty("fromZone", "tail");
		assertEquals("npcplayers.error.inventory.slot", action.validate(dropBadZone));

		JsonObject dropHandIgnoresColumn = action.defaultParams();
		dropHandIgnoresColumn.addProperty("op", "drop");
		dropHandIgnoresColumn.addProperty("fromColumn", 999);
		assertNull(action.validate(dropHandIgnoresColumn));

		JsonObject dropRowBadColumn = action.defaultParams();
		dropRowBadColumn.addProperty("op", "drop");
		dropRowBadColumn.addProperty("fromZone", "row1");
		dropRowBadColumn.addProperty("fromColumn", 0);
		assertEquals("npcplayers.error.inventory.slot", action.validate(dropRowBadColumn));
	}

	@Test
	void inventoryFieldsExposeNewOptions() {
		InventoryAction action = new InventoryAction();
		List<ParamField> fields = action.fields();
		assertEquals(List.of("op", "slot", "fromZone", "fromColumn", "toZone", "toColumn", "item", "stack"),
				fields.stream().map(ParamField::key).toList());

		assertEquals(List.of("select_slot", "swap_hands", "move", "hold", "drop"), fields.get(0).options());

		ParamField fromColumn = fields.get(3);
		assertEquals("fromZone", fromColumn.showIfKey());
		assertEquals(List.of("hotbar", "row1", "row2", "row3"), fromColumn.showIfValues());

		ParamField stack = fields.get(7);
		assertEquals("op", stack.showIfKey());
		assertEquals(List.of("drop"), stack.showIfValues());
	}

	@Test
	void waitValidatesAndDescribes() {
		WaitAction action = new WaitAction();
		assertNull(action.validate(action.defaultParams()));
		assertEquals("npcplayers.step.wait", describeKey(action, action.defaultParams()));
		assertEquals("npcplayers.error.wait.ticks", action.validate(with(action.defaultParams(), "ticks", 0)));
		assertNull(action.validate(with(action.defaultParams(), "ticks", 72001)));
	}

	@Test
	void chatValidatesAndDescribes() {
		ChatAction action = new ChatAction();
		assertEquals("npcplayers.error.chat.text", action.validate(action.defaultParams()));

		JsonObject message = action.defaultParams();
		message.addProperty("text", "Hola");
		assertNull(action.validate(message));
		assertEquals("npcplayers.step.chat.message", describeKey(action, message));
		assertEquals("npcplayers.step.chat.command",
				describeKey(action, with(message, "kind", "command")));

		assertEquals("npcplayers.error.chat.kind",
				action.validate(with(message, "kind", "shout")));
		JsonObject longText = action.defaultParams();
		longText.addProperty("text", "a".repeat(257));
		assertEquals("npcplayers.error.chat.text", action.validate(longText));
	}

	@Test
	void unrecordedAlwaysValid() {
		UnrecordedAction action = new UnrecordedAction();
		assertNull(action.validate(action.defaultParams()));
		assertNull(action.validate(new JsonObject()));
		assertEquals("npcplayers.step.unrecorded", describeKey(action, action.defaultParams()));
	}

	@Test
	void parametersAreVisibleConditionally() {
		List<ParamField> fields = new MoveAction().fields();
		ParamField blocks = fields.stream().filter(field -> field.key().equals("blocks")).findFirst()
				.orElseThrow(() -> new AssertionError("Campos: " + fields));
		assertEquals("mode", blocks.showIfKey());
		assertEquals(List.of("blocks"), blocks.showIfValues());

		ParamField mode = fields.stream().filter(field -> field.key().equals("mode")).findFirst().orElseThrow();
		assertEquals(ParamField.Type.ENUM, mode.type());
		assertEquals(List.of("blocks", "ticks", "coordinate"), mode.options());
	}

	@Test
	void walkForTicksValidatesAndDescribes() {
		MoveAction action = new MoveAction();
		JsonObject params = with(action.defaultParams(), "mode", "ticks");
		assertNull(action.validate(params));
		assertEquals("npcplayers.step.move.ticks", describeKey(action, params));
		assertEquals("npcplayers.step.move.ticks_relative", describeKey(action, with(params, "direction", "back")));
		assertEquals("npcplayers.error.move.duration", action.validate(with(params, "durationTicks", 0)));
		assertNull(action.validate(with(params, "durationTicks", 1_000_000)));
		with(params, "durationTicks", 0);
		assertNull(action.validate(with(params, "unlimited", true)));
		assertEquals("npcplayers.step.move.unlimited_relative", describeKey(action, params));
		assertEquals("npcplayers.step.move.unlimited", describeKey(action, with(params, "direction", "north")));
	}

	@Test
	void unlimitedSkipsDurationAndChangesDescription() {
		WaitAction wait = new WaitAction();
		JsonObject params = with(with(wait.defaultParams(), "ticks", 0), "unlimited", true);
		assertNull(wait.validate(params));
		assertEquals("npcplayers.step.wait_unlimited", describeKey(wait, params));

		PoseAction pose = new PoseAction();
		params = with(pose.defaultParams(), "durationTicks", 0);
		assertEquals("npcplayers.error.pose.duration", pose.validate(params));
		assertNull(pose.validate(with(pose.defaultParams(), "durationTicks", 72001)));
		with(params, "unlimited", true);
		assertNull(pose.validate(params));
		assertEquals("npcplayers.step.pose.sneak_unlimited", describeKey(pose, params));
		assertEquals("npcplayers.step.pose.jump_unlimited", describeKey(pose, with(params, "op", "jump")));

		ClickAction click = new ClickAction();
		for (String frequency : List.of("continuous", "interval")) {
			params = with(with(click.defaultParams(), "frequency", frequency), "durationTicks", 0);
			assertEquals("npcplayers.error.click.duration", click.validate(params));
			with(params, "unlimited", true);
			assertNull(click.validate(params));
			assertEquals("npcplayers.step.click." + frequency + "_unlimited", describeKey(click, params));
		}
		// Con «Una vez» la casilla no cuenta
		assertEquals("npcplayers.step.click.once",
				describeKey(click, with(click.defaultParams(), "unlimited", true)));
	}

	@Test
	void stepResultStates() {
		assertTrue(StepResult.RUNNING.isRunning());
		assertTrue(StepResult.DONE.isDone());
		assertTrue(StepResult.failed("x").isFailed());
		assertNull(StepResult.DONE.errorKey());
	}

	@Test
	void registeringTheSameActionTwiceFails() {
		TestActions.ensureRegistered();
		NpcAction action = ActionRegistry.get(MOVE);
		assertNotNull(action);
		org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
				() -> ActionRegistry.register(action));
	}
}
