package com.pey.npcplayers.menu;

import com.pey.npcplayers.npc.NpcPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Vista de cofre del inventario de un NPC conectado.
 * Huecos 0–35: inventario y barra; 36–39: armadura; 40: otra mano; 41–44: bloqueados.
 */
public final class NpcInventoryContainer implements Container {
	public static final int SIZE = 45;
	public static final int BLOCKED_START = 41;

	private final NpcPlayer npc;
	private final Inventory inventory;

	public NpcInventoryContainer(NpcPlayer npc) {
		this.npc = npc;
		this.inventory = npc.getInventory();
	}

	public NpcPlayer npc() {
		return this.npc;
	}

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	public boolean isEmpty() {
		for (int slot = 0; slot < BLOCKED_START; slot++) {
			if (!this.getItem(slot).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return isUsable(slot) ? this.inventory.getItem(slot) : ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		return isUsable(slot) ? this.inventory.removeItem(slot, count) : ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return isUsable(slot) ? this.inventory.removeItemNoUpdate(slot) : ItemStack.EMPTY;
	}

	@Override
	public void setItem(int slot, ItemStack itemStack) {
		if (isUsable(slot)) {
			this.inventory.setItem(slot, itemStack);
		}
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack itemStack) {
		return isUsable(slot);
	}

	@Override
	public boolean canTakeItem(Container into, int slot, ItemStack itemStack) {
		return isUsable(slot);
	}

	@Override
	public void setChanged() {
		this.inventory.setChanged();
	}

	@Override
	public boolean stillValid(@Nullable Player player) {
		return !this.npc.hasDisconnected() && !this.npc.isRemoved();
	}

	@Override
	public void clearContent() {
		// Solo los huecos accesibles; los bloqueados (cuerpo y silla) se conservan.
		for (int slot = 0; slot < BLOCKED_START; slot++) {
			this.inventory.setItem(slot, ItemStack.EMPTY);
		}
	}

	private static boolean isUsable(int slot) {
		return slot >= 0 && slot < BLOCKED_START;
	}
}
