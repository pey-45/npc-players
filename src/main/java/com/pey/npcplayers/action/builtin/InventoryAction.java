package com.pey.npcplayers.action.builtin;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import com.pey.npcplayers.npc.NpcPlayer;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import org.jspecify.annotations.Nullable;

public final class InventoryAction implements NpcAction {
	private static final List<String> OPS = List.of("select_slot", "swap_hands", "move", "hold", "drop");
	private static final String[] ZONE_OPTIONS = {
			"hand", "hotbar", "row1", "row2", "row3", "head", "chest", "legs", "feet", "offhand"
	};
	private static final List<String> ZONES = List.of(ZONE_OPTIONS);

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "inventory");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("op", "select_slot");
		params.addProperty("slot", 1);
		params.addProperty("fromZone", "hand");
		params.addProperty("fromColumn", 1);
		params.addProperty("toZone", "head");
		params.addProperty("toColumn", 1);
		params.addProperty("item", "minecraft:bread");
		params.addProperty("stack", false);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("op", "select_slot", "swap_hands", "move", "hold", "drop"),
				ParamField.integer("slot").showIf("op", "select_slot"),
				ParamField.choice("fromZone", ZONE_OPTIONS).showIf("op", "move", "drop"),
				ParamField.integer("fromColumn").showIf("fromZone", "hotbar", "row1", "row2", "row3"),
				ParamField.choice("toZone", ZONE_OPTIONS).showIf("op", "move"),
				ParamField.integer("toColumn").showIf("toZone", "hotbar", "row1", "row2", "row3"),
				ParamField.text("item").showIf("op", "hold"),
				ParamField.bool("stack").showIf("op", "drop")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String op = Params.getString(params, "op", "select_slot");
		return switch (op) {
			case "swap_hands" -> Component.translatable("npcplayers.step.inventory.swap_hands");
			case "move" -> Component.translatable("npcplayers.step.inventory.move",
					slotName(Params.getString(params, "fromZone", "hand"), Params.getInt(params, "fromColumn", 1)),
					slotName(Params.getString(params, "toZone", "head"), Params.getInt(params, "toColumn", 1)));
			case "hold" -> {
				String raw = Params.getString(params, "item", "minecraft:bread");
				Item item = resolveItem(raw);
				Component name = item == null ? Component.literal(raw)
						: Component.translatable(item.getDescriptionId());
				yield Component.translatable("npcplayers.step.inventory.hold", name);
			}
			case "drop" -> Component.translatable(
					Params.getBool(params, "stack", false) ? "npcplayers.step.inventory.drop_stack"
							: "npcplayers.step.inventory.drop",
					slotName(Params.getString(params, "fromZone", "hand"), Params.getInt(params, "fromColumn", 1)));
			default -> Component.translatable("npcplayers.step.inventory.select_slot",
					Params.getInt(params, "slot", 1));
		};
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String op = Params.getString(params, "op", "select_slot");
		if (!Params.oneOf(op, OPS)) {
			return "npcplayers.error.inventory.op";
		}
		if (op.equals("select_slot")) {
			int slot = Params.getInt(params, "slot", 1);
			if (slot < 1 || slot > 9) {
				return "npcplayers.error.inventory.slot";
			}
		}
		String fromZone = Params.getString(params, "fromZone", "hand");
		int fromColumn = Params.getInt(params, "fromColumn", 1);
		String toZone = Params.getString(params, "toZone", "head");
		int toColumn = Params.getInt(params, "toColumn", 1);
		if (op.equals("move") || op.equals("drop")) {
			if (!validSlot(fromZone, fromColumn)) {
				return "npcplayers.error.inventory.slot";
			}
		}
		if (op.equals("move")) {
			if (!validSlot(toZone, toColumn)) {
				return "npcplayers.error.inventory.slot";
			}
			if (sameSlot(fromZone, fromColumn, toZone, toColumn)) {
				return "npcplayers.error.inventory.same_slot";
			}
		}
		if (op.equals("hold") && resolveItem(Params.getString(params, "item", "minecraft:bread")) == null) {
			return "npcplayers.error.inventory.item";
		}
		return null;
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		NpcPlayer npc = ctx.npc();
		Inventory inventory = npc.getInventory();
		String op = Params.getString(params, "op", "select_slot");
		switch (op) {
			case "select_slot" -> inventory.setSelectedSlot(Params.getInt(params, "slot", 1) - 1);
			case "swap_hands" -> {
				ItemStack main = npc.getItemInHand(InteractionHand.MAIN_HAND);
				ItemStack off = npc.getItemInHand(InteractionHand.OFF_HAND);
				npc.setItemInHand(InteractionHand.OFF_HAND, main);
				npc.setItemInHand(InteractionHand.MAIN_HAND, off);
			}
			case "move" -> {
				StepResult result = move(npc, params);
				if (result != null) {
					return result;
				}
			}
			case "hold" -> {
				StepResult result = hold(npc, params);
				if (result != null) {
					return result;
				}
			}
			case "drop" -> {
				StepResult result = drop(npc, params);
				if (result != null) {
					return result;
				}
			}
			default -> {
				return StepResult.failed("npcplayers.error.inventory.op");
			}
		}
		npc.resetLastActionTime();
		return StepResult.DONE;
	}

	private static boolean usesColumn(String zone) {
		return zone.equals("hotbar") || zone.equals("row1") || zone.equals("row2") || zone.equals("row3");
	}

	private static boolean validSlot(String zone, int column) {
		if (!ZONES.contains(zone)) {
			return false;
		}
		return !usesColumn(zone) || (column >= 1 && column <= 9);
	}

	private static boolean sameSlot(String fromZone, int fromColumn, String toZone, int toColumn) {
		if (!fromZone.equals(toZone)) {
			return false;
		}
		return !usesColumn(fromZone) || fromColumn == toColumn;
	}

	/** Índice en el Inventory del NPC para una zona y columna; -1 si la zona no existe. */
	private static int slotIndex(Inventory inventory, String zone, int column) {
		return switch (zone) {
			case "hand" -> inventory.getSelectedSlot();
			case "hotbar" -> column - 1;
			case "row1" -> 9 + column - 1;
			case "row2" -> 18 + column - 1;
			case "row3" -> 27 + column - 1;
			case "head" -> 39;
			case "chest" -> 38;
			case "legs" -> 37;
			case "feet" -> 36;
			case "offhand" -> 40;
			default -> -1;
		};
	}

	/** Hueco de armadura que exige la zona, o null si acepta cualquier objeto. */
	private static @Nullable EquipmentSlot armorSlot(String zone) {
		return switch (zone) {
			case "head" -> EquipmentSlot.HEAD;
			case "chest" -> EquipmentSlot.CHEST;
			case "legs" -> EquipmentSlot.LEGS;
			case "feet" -> EquipmentSlot.FEET;
			default -> null;
		};
	}

	private static boolean accepts(String zone, ItemStack stack) {
		if (stack.isEmpty()) {
			return true;
		}
		EquipmentSlot required = armorSlot(zone);
		if (required == null) {
			return true;
		}
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		return equippable != null && equippable.slot() == required;
	}

	private static @Nullable Item resolveItem(String raw) {
		Identifier id = Identifier.tryParse(raw);
		if (id == null) {
			return null;
		}
		Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
		return item == null || item == Items.AIR ? null : item;
	}

	private static Component slotName(String zone, int column) {
		return switch (zone) {
			case "hotbar" -> Component.translatable("npcplayers.slot.hotbar", column);
			case "row1" -> Component.translatable("npcplayers.slot.row", 1, column);
			case "row2" -> Component.translatable("npcplayers.slot.row", 2, column);
			case "row3" -> Component.translatable("npcplayers.slot.row", 3, column);
			default -> Component.translatable("npcplayers.slot." + zone);
		};
	}

	/** Intercambia el contenido de dos ranuras si cada objeto cabe en su destino. */
	private static @Nullable StepResult move(NpcPlayer npc, JsonObject params) {
		Inventory inventory = npc.getInventory();
		String fromZone = Params.getString(params, "fromZone", "hand");
		int fromColumn = Params.getInt(params, "fromColumn", 1);
		String toZone = Params.getString(params, "toZone", "head");
		int toColumn = Params.getInt(params, "toColumn", 1);
		int from = slotIndex(inventory, fromZone, fromColumn);
		int to = slotIndex(inventory, toZone, toColumn);
		if (from < 0 || to < 0) {
			return StepResult.failed("npcplayers.error.inventory.slot");
		}
		ItemStack source = inventory.getItem(from);
		if (source.isEmpty()) {
			return StepResult.failed("npcplayers.error.run.slot_empty");
		}
		ItemStack target = inventory.getItem(to);
		if (!accepts(toZone, source) || !accepts(fromZone, target)) {
			return StepResult.failed("npcplayers.error.run.slot_rejects");
		}
		inventory.setItem(from, target);
		inventory.setItem(to, source);
		return null;
	}

	/** Busca el objeto: en la barra lo selecciona y en las filas u otra mano lo cambia por el seleccionado. */
	private static @Nullable StepResult hold(NpcPlayer npc, JsonObject params) {
		Inventory inventory = npc.getInventory();
		Item item = resolveItem(Params.getString(params, "item", "minecraft:bread"));
		if (item == null) {
			return StepResult.failed("npcplayers.error.run.item_not_found");
		}
		for (int i = 0; i < 9; i++) {
			if (inventory.getItem(i).is(item)) {
				inventory.setSelectedSlot(i);
				return null;
			}
		}
		int found = -1;
		for (int i = 9; i < 36 && found < 0; i++) {
			if (inventory.getItem(i).is(item)) {
				found = i;
			}
		}
		if (found < 0 && inventory.getItem(40).is(item)) {
			found = 40;
		}
		if (found < 0) {
			return StepResult.failed("npcplayers.error.run.item_not_found");
		}
		int selected = inventory.getSelectedSlot();
		ItemStack held = inventory.getItem(selected);
		inventory.setItem(selected, inventory.getItem(found));
		inventory.setItem(found, held);
		return null;
	}

	/** Suelta 1 objeto (o la pila) de la zona de origen, como al pulsar Q. */
	private static @Nullable StepResult drop(NpcPlayer npc, JsonObject params) {
		Inventory inventory = npc.getInventory();
		boolean all = Params.getBool(params, "stack", false);
		String zone = Params.getString(params, "fromZone", "hand");
		int column = Params.getInt(params, "fromColumn", 1);
		int index = slotIndex(inventory, zone, column);
		if (index < 0) {
			return StepResult.failed("npcplayers.error.inventory.slot");
		}
		ItemStack inSlot = inventory.getItem(index);
		if (inSlot.isEmpty()) {
			return StepResult.failed("npcplayers.error.run.slot_empty");
		}
		if (zone.equals("hand")) {
			npc.drop(all);
			return null;
		}
		if (all) {
			inventory.setItem(index, ItemStack.EMPTY);
			npc.drop(inSlot, true, Prediction.PREDICTED);
		} else {
			ItemStack dropped = inSlot.split(1);
			inventory.setItem(index, inSlot.isEmpty() ? ItemStack.EMPTY : inSlot);
			npc.drop(dropped, true, Prediction.PREDICTED);
		}
		return null;
	}
}
