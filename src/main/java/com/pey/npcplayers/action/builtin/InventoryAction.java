package com.pey.npcplayers.action.builtin;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import com.pey.npcplayers.npc.NpcPlayer;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.jspecify.annotations.Nullable;

public final class InventoryAction implements NpcAction {
	private static final List<String> OPS = List.of("select_slot", "swap_hands", "drop", "equip");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "inventory");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("op", "select_slot");
		params.addProperty("slot", 1);
		params.addProperty("stack", false);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("op", "select_slot", "swap_hands", "drop", "equip"),
				ParamField.integer("slot"),
				ParamField.bool("stack").showIf("op", "drop")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String op = Params.getString(params, "op", "select_slot");
		return Component.translatable("npcplayers.step.inventory." + op,
				Params.getInt(params, "slot", 1));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String op = Params.getString(params, "op", "select_slot");
		if (!Params.oneOf(op, OPS)) {
			return "npcplayers.error.inventory.op";
		}
		int slot = Params.getInt(params, "slot", 1);
		if (op.equals("select_slot") && (slot < 1 || slot > 9)) {
			return "npcplayers.error.inventory.slot";
		}
		if (op.equals("equip") && (slot < 0 || slot > 35)) {
			return "npcplayers.error.inventory.slot";
		}
		return null;
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		NpcPlayer npc = ctx.npc();
		String op = Params.getString(params, "op", "select_slot");
		int slot = Params.getInt(params, "slot", 1);
		switch (op) {
			case "select_slot" -> npc.getInventory().setSelectedSlot(slot - 1);
			case "swap_hands" -> {
				ItemStack main = npc.getItemInHand(InteractionHand.MAIN_HAND);
				ItemStack off = npc.getItemInHand(InteractionHand.OFF_HAND);
				npc.setItemInHand(InteractionHand.OFF_HAND, main);
				npc.setItemInHand(InteractionHand.MAIN_HAND, off);
			}
			case "drop" -> npc.drop(Params.getBool(params, "stack", false));
			case "equip" -> {
				StepResult result = equip(npc, slot);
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

	/** Mueve el objeto de la ranura del inventario a su hueco de armadura. */
	private static @Nullable StepResult equip(NpcPlayer npc, int slot) {
		Inventory inventory = npc.getInventory();
		ItemStack stack = inventory.getItem(slot);
		if (stack.isEmpty()) {
			return StepResult.failed("npcplayers.error.run.not_equippable");
		}
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		if (equippable == null || !equippable.slot().isArmor()) {
			return StepResult.failed("npcplayers.error.run.not_equippable");
		}
		EquipmentSlot equipmentSlot = equippable.slot();
		ItemStack previous = npc.getItemBySlot(equipmentSlot);
		npc.setItemSlot(equipmentSlot, stack.copy());
		inventory.setItem(slot, previous);
		return null;
	}
}
