package com.pey.npcplayers.menu;

import com.pey.npcplayers.NpcPlayersMod;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Registro del menú del inventario de los NPC. */
public final class NpcMenus {
	public static final ExtendedMenuType<NpcInventoryMenu, NpcInventoryMenu.OpenData> INVENTORY =
			new ExtendedMenuType<>(NpcInventoryMenu::new, NpcInventoryMenu.OpenData.STREAM_CODEC);

	private NpcMenus() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(NpcPlayersMod.MOD_ID, "npc_inventory"),
				INVENTORY);
	}
}
