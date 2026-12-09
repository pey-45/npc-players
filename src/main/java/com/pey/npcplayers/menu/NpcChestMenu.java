package com.pey.npcplayers.menu;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Cofre de 5 filas sobre {@link NpcInventoryContainer}, con los huecos 41–44 inutilizables. */
public final class NpcChestMenu extends ChestMenu {
	public NpcChestMenu(int containerId, Inventory playerInventory, Container container) {
		super(MenuType.GENERIC_9x5, containerId, playerInventory, container, 5);
		for (int slot = NpcInventoryContainer.BLOCKED_START; slot < NpcInventoryContainer.SIZE; slot++) {
			Slot old = this.slots.get(slot);
			this.slots.set(slot, new Slot(container, slot, old.x, old.y) {
				@Override
				public boolean mayPlace(ItemStack itemStack) {
					return false;
				}

				@Override
				public boolean mayPickup(Player player) {
					return false;
				}
			});
		}
	}
}
