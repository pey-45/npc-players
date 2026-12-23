package com.pey.npcplayers.gametest;

import com.google.gson.JsonObject;
import com.pey.npcplayers.menu.NpcInventoryMenu;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.net.ServerNetHandlers;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.npc.SpawnResult;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Pruebas del menú del inventario del NPC (modo cerca y modo a distancia). */
public class NpcInventoryMenuGameTest {
	private static final int TIMEOUT = 3000;

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("npcplayers", path);
	}

	private static NpcManager manager(GameTestHelper helper) {
		return NpcManager.get(helper.getLevel().getServer());
	}

	private static Sequence waitSequence(int ticks) {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", ticks);
		return new Sequence("Secuencia 1", RepeatMode.ONCE, 1, List.of(new Step(id("wait"), params)));
	}

	private static void ground(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 1, z, Blocks.STONE);
			}
		}
	}

	private static void onFree(GameTestHelper helper, String name, BlockPos relative, float yaw, Sequence sequence,
			Consumer<NpcPlayer> action) {
		NpcTestSlot.acquire(helper, () -> spawnNow(helper, name, relative, yaw, sequence, action));
	}

	private static void spawnNow(GameTestHelper helper, String name, BlockPos relative, float yaw, Sequence sequence,
			Consumer<NpcPlayer> action) {
		NpcManager manager = manager(helper);
		manager.delete(name);
		ServerLevel level = helper.getLevel();
		BlockPos absolute = helper.absolutePos(relative);
		SavedPosition position = new SavedPosition(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5,
				yaw, 0.0F, level.dimension().identifier().toString());
		String error = manager.create(new NpcDefinition(name, position, sequence, null));
		helper.assertTrue(error == null, "No se pudo crear " + name + ": " + error);
		SpawnResult result = manager.spawn(name, position);
		helper.assertTrue(result.success(), "No se pudo hacer aparecer " + name + ": " + result.errorKey());
		action.accept(result.player());
	}

	/** Segundo jugador (ServerPlayer) para mirar el inventario del NPC sin gastar el cupo de jugadores. */
	private static ServerPlayer mockViewer(GameTestHelper helper, NpcPlayer npc, GameType gameType) {
		ServerPlayer viewer = (ServerPlayer) helper.makeMockServerPlayer(gameType);
		// El listener falso del NPC descarta paquetes: sirve para abrir el menú sin conexión real.
		viewer.connection = npc.connection;
		viewer.setPos(npc.getX(), npc.getY(), npc.getZ());
		return viewer;
	}

	private static void finish(GameTestHelper helper) {
		NpcTestSlot.release(helper);
		helper.succeed();
	}

	private static int countItem(ServerPlayer player, Item item) {
		int total = 0;
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	/** Copia del inventario completo para comprobar que nada cambia. */
	private static List<String> snapshot(Container inventory) {
		List<String> slots = new ArrayList<>();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			slots.add(stack.getCount() + " " + stack.getItem() + " " + stack.getComponentsPatch());
		}
		return slots;
	}

	@GameTest(maxTicks = TIMEOUT)
	public void remoteChangesNothing(GameTestHelper helper) {
		ground(helper);
		String name = "MenuRemoteBlock";
		BlockPos at = new BlockPos(2, 2, 4);
		onFree(helper, name, at, 0.0F, waitSequence(200), npc -> {
			npc.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 4));
			npc.getInventory().setItem(10, new ItemStack(Items.DIAMOND_HELMET));
			npc.getInventory().setItem(1, new ItemStack(Items.STICK, 2));
			npc.getInventory().setItem(38, new ItemStack(Items.IRON_CHESTPLATE));
			npc.getInventory().setItem(40, new ItemStack(Items.SHIELD));
			List<String> before = snapshot(npc.getInventory());
			for (GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE}) {
				ServerPlayer viewer = mockViewer(helper, npc, mode);
				viewer.getInventory().clearContent();
				viewer.getInventory().setItem(0, new ItemStack(Items.STONE, 3));
				List<String> own = snapshot(viewer.getInventory());
				NpcInventoryMenu.open(viewer, npc, true);
				NpcInventoryMenu menu = (NpcInventoryMenu) viewer.containerMenu;
				helper.assertTrue(menu.isRemote(), "El menú debe estar en modo a distancia");
				helper.assertTrue(menu.npcEntityId() == npc.getId(), "Debe llevar el id del NPC");

				// Todas las ranuras (y fuera de la ventana) con todos los tipos de clic y de botón
				for (int slot = -999; slot < NpcInventoryMenu.NPC_SLOTS + 2; slot = slot == -999 ? -1 : slot + 1) {
					for (ContainerInput input : ContainerInput.values()) {
						for (int button : new int[] {0, 1, 2, 4, 5, 6, 40}) {
							menu.clicked(slot, button, input, viewer);
						}
					}
				}
				for (int slot = 0; slot < menu.slots.size(); slot++) {
					helper.assertTrue(menu.quickMoveStack(viewer, slot).isEmpty(), "Mayús + clic no debe mover");
					Slot menuSlot = menu.slots.get(slot);
					helper.assertFalse(menuSlot.mayPickup(viewer), "No se puede coger de la ranura " + slot);
					helper.assertFalse(menuSlot.mayPlace(new ItemStack(Items.DIAMOND_HELMET)),
							"No se puede poner en la ranura " + slot);
					helper.assertFalse(menuSlot.isHighlightable(), "La ranura no debe resaltarse");
				}
				helper.assertTrue(menu.getCarried().isEmpty(), "El cursor debe quedar vacío");
				menu.removed(viewer);
				helper.assertTrue(before.equals(snapshot(npc.getInventory())),
						"El inventario del NPC no debe cambiar: " + snapshot(npc.getInventory()));
				helper.assertTrue(own.equals(snapshot(viewer.getInventory())), "El del jugador tampoco");
				viewer.containerMenu = viewer.inventoryMenu;
			}
			helper.assertTrue(helper.getEntities(EntityTypes.ITEM, at, 4.0).isEmpty(),
					"No debe caer ningún objeto al suelo");
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void nearQuickMoveMovesToViewer(GameTestHelper helper) {
		ground(helper);
		String name = "MenuNearMove";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, waitSequence(200), npc -> {
			npc.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 4));
			ServerPlayer viewer = mockViewer(helper, npc, GameType.SURVIVAL);
			NpcInventoryMenu.open(viewer, npc, false);
			NpcInventoryMenu menu = (NpcInventoryMenu) viewer.containerMenu;

			helper.assertFalse(menu.isRemote(), "El menú debe estar en modo cerca");
			helper.assertTrue(menu.stillValid(viewer), "El menú cercano debe ser válido junto al NPC");

			// Ranura del NPC -> inventario del jugador.
			menu.clicked(5, 0, ContainerInput.QUICK_MOVE, viewer);
			helper.assertTrue(npc.getInventory().getItem(9).isEmpty(), "La ranura del NPC debe quedar vacía");
			helper.assertTrue(countItem(viewer, Items.IRON_INGOT) == 4,
					"El jugador debe recibir los lingotes, tiene " + countItem(viewer, Items.IRON_INGOT));

			// Ranura del jugador -> primero al hueco de armadura del NPC si es equipable.
			viewer.getInventory().setItem(9, new ItemStack(Items.DIAMOND_HELMET));
			menu.clicked(41, 0, ContainerInput.QUICK_MOVE, viewer);
			helper.assertTrue(viewer.getInventory().getItem(9).isEmpty(), "El casco debe salir del jugador");
			helper.assertTrue(npc.getInventory().getItem(39).is(Items.DIAMOND_HELMET),
					"El casco debe ir al hueco de casco del NPC");

			viewer.setPos(npc.getX() + 20.0, npc.getY(), npc.getZ());
			helper.assertFalse(menu.stillValid(viewer), "El menú cercano debe invalidarse si el jugador se aleja");
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void deleteDropsInventoryOnGround(GameTestHelper helper) {
		ground(helper);
		String name = "MenuDelete";
		BlockPos at = new BlockPos(2, 2, 4);
		onFree(helper, name, at, 0.0F, waitSequence(200), npc -> {
			npc.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 2));
			npc.getInventory().setItem(39, new ItemStack(Items.IRON_HELMET));
			npc.getInventory().setItem(40, new ItemStack(Items.SHIELD));

			NpcManager manager = manager(helper);
			List<FieldError> errors = ServerNetHandlers.deleteNpc(manager, name);
			helper.assertTrue(errors.isEmpty(), "Borrar el NPC conectado debe funcionar, errores: " + errors);
			helper.assertTrue(manager.online(name) == null, "El NPC ya no debe estar conectado");

			int diamonds = 0;
			boolean helmet = false;
			boolean shield = false;
			for (ItemEntity drop : helper.getEntities(EntityTypes.ITEM, at, 4.0)) {
				ItemStack stack = drop.getItem();
				if (stack.is(Items.DIAMOND)) {
					diamonds += stack.getCount();
				}
				if (stack.is(Items.IRON_HELMET)) {
					helmet = true;
				}
				if (stack.is(Items.SHIELD)) {
					shield = true;
				}
			}
			helper.assertTrue(diamonds == 2, "Deben soltarse los diamantes, hay " + diamonds);
			helper.assertTrue(helmet, "Debe soltarse el casco equipado");
			helper.assertTrue(shield, "Debe soltarse el escudo de la otra mano");
			helper.assertTrue(npc.getInventory().isEmpty(), "El inventario debe quedar vacío");
			finish(helper);
		});
	}
}
