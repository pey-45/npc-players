package com.pey.npcplayers;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import com.pey.npcplayers.action.builtin.BlockAction;
import com.pey.npcplayers.action.builtin.ChatAction;
import com.pey.npcplayers.action.builtin.ClickAction;
import com.pey.npcplayers.action.builtin.InventoryAction;
import com.pey.npcplayers.action.builtin.LookAction;
import com.pey.npcplayers.action.builtin.MoveAction;
import com.pey.npcplayers.action.builtin.UnrecordedAction;
import com.pey.npcplayers.action.builtin.WaitAction;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
				"npcplayers:move", "npcplayers:look", "npcplayers:click", "npcplayers:block",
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
	void blockValidatesAndDescribes() {
		BlockAction action = new BlockAction();
		assertNull(action.validate(action.defaultParams()));
		assertEquals("npcplayers.step.block.break", describeKey(action, action.defaultParams()));
		assertEquals("npcplayers.step.block.place",
				describeKey(action, with(action.defaultParams(), "op", "place")));
		assertEquals("npcplayers.error.block.op",
				action.validate(with(action.defaultParams(), "op", "explode")));
	}

	@Test
	void inventoryValidatesAndDescribes() {
		InventoryAction action = new InventoryAction();
		assertNull(action.validate(action.defaultParams()));
		assertEquals("npcplayers.step.inventory.select_slot", describeKey(action, action.defaultParams()));
		assertEquals("npcplayers.step.inventory.swap_hands",
				describeKey(action, with(action.defaultParams(), "op", "swap_hands")));
		assertEquals("npcplayers.step.inventory.drop",
				describeKey(action, with(action.defaultParams(), "op", "drop")));
		assertEquals("npcplayers.step.inventory.equip",
				describeKey(action, with(action.defaultParams(), "op", "equip")));

		assertEquals("npcplayers.error.inventory.op",
				action.validate(with(action.defaultParams(), "op", "throw")));
		assertEquals("npcplayers.error.inventory.slot",
				action.validate(with(action.defaultParams(), "slot", 10)));

		JsonObject equip36 = action.defaultParams();
		equip36.addProperty("op", "equip");
		equip36.addProperty("slot", 36);
		assertEquals("npcplayers.error.inventory.slot", action.validate(equip36));

		JsonObject equip35 = action.defaultParams();
		equip35.addProperty("op", "equip");
		equip35.addProperty("slot", 35);
		assertNull(action.validate(equip35));

		JsonObject drop = action.defaultParams();
		drop.addProperty("op", "drop");
		drop.addProperty("slot", 999);
		assertNull(action.validate(drop));
	}

	@Test
	void waitValidatesAndDescribes() {
		WaitAction action = new WaitAction();
		assertNull(action.validate(action.defaultParams()));
		assertEquals("npcplayers.step.wait", describeKey(action, action.defaultParams()));
		assertEquals("npcplayers.error.wait.ticks", action.validate(with(action.defaultParams(), "ticks", 0)));
		assertEquals("npcplayers.error.wait.ticks", action.validate(with(action.defaultParams(), "ticks", 72001)));
		assertNull(action.validate(with(action.defaultParams(), "ticks", 72000)));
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
		assertEquals("blocks", blocks.showIfValue());

		ParamField mode = fields.stream().filter(field -> field.key().equals("mode")).findFirst().orElseThrow();
		assertEquals(ParamField.Type.ENUM, mode.type());
		assertEquals(List.of("blocks", "coordinate"), mode.options());
	}

	@Test
	void ticksAreNotImplementedYet() {
		TestActions.ensureRegistered();
		for (NpcAction action : List.of(new MoveAction(), new LookAction(), new ClickAction(), new BlockAction(),
				new InventoryAction(), new WaitAction(), new ChatAction(), new UnrecordedAction())) {
			StepResult result = action.tick(null, action.defaultParams());
			assertTrue(result.isFailed());
			assertEquals("npcplayers.error.not_implemented", result.errorKey());
			assertFalse(result.isRunning());
		}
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
