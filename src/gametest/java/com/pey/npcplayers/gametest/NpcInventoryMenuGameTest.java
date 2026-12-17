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
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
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
		return new Sequence(RepeatMode.ONCE, 1, List.of(new Step(id("wait"), params)));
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

	@GameTest(maxTicks = TIMEOUT)
	public void remoteBlocksLeavingItems(GameTestHelper helper) {
		ground(helper);
		String name = "MenuRemoteBlock";
		BlockPos at = new BlockPos(2, 2, 4);
		onFree(helper, name, at, 0.0F, waitSequence(200), npc -> {
			npc.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 4));
			ServerPlayer viewer = mockViewer(helper, npc, GameType.CREATIVE);
			viewer.getInventory().setItem(0, new ItemStack(Items.STONE, 3));
			NpcInventoryMenu.open(viewer, npc, true);
			NpcInventoryMenu menu = (NpcInventoryMenu) viewer.containerMenu;
			helper.assertTrue(menu.isRemote(), "El menú debe estar en modo a distancia");
			helper.assertTrue(menu.npcEntityId() == npc.getId(), "Debe llevar el id del NPC");

			// Q (soltar)
			menu.clicked(5, 0, ContainerInput.THROW, viewer);
			helper.assertTrue(npc.getInventory().getItem(9).is(Items.DIAMOND)
					&& npc.getInventory().getItem(9).getCount() == 4, "Q no debe sacar objetos del NPC");

			// Tecla numérica 1 sobre la ranura 5: intercambiaría con la barra del jugador.
			menu.clicked(5, 0, ContainerInput.SWAP, viewer);
			helper.assertTrue(npc.getInventory().getItem(9).is(Items.DIAMOND)
					&& npc.getInventory().getItem(9).getCount() == 4, "La tecla 1 no debe tocar al NPC");
			helper.assertTrue(viewer.getInventory().getItem(0).is(Items.STONE)
					&& viewer.getInventory().getItem(0).getCount() == 3, "La tecla 1 no debe tocar al jugador");

			// F (otra mano) sobre la ranura 5.
			menu.clicked(5, 40, ContainerInput.SWAP, viewer);
			helper.assertTrue(npc.getInventory().getItem(9).is(Items.DIAMOND), "F no debe sacar objetos del NPC");
			helper.assertTrue(viewer.getInventory().getItem(40).isEmpty(), "F no debe dar objetos al jugador");

			// Clic central en creativo: clonaría el objeto en el cursor.
			menu.clicked(5, 0, ContainerInput.CLONE, viewer);
			helper.assertTrue(menu.getCarried().isEmpty(), "El clic central no debe coger objetos");

			// Soltar fuera de la ventana (-999).
			menu.setCarried(new ItemStack(Items.STONE, 2));
			menu.clicked(-999, 0, ContainerInput.PICKUP, viewer);
			helper.assertTrue(menu.getCarried().is(Items.STONE) && menu.getCarried().getCount() == 2,
					"Soltar fuera no debe tirar el objeto del cursor");
			menu.setCarried(ItemStack.EMPTY);

			// Ranura que no existe en este menú.
			menu.clicked(NpcInventoryMenu.NPC_SLOTS, 0, ContainerInput.PICKUP, viewer);
			helper.assertTrue(npc.getInventory().getItem(9).is(Items.DIAMOND), "El NPC debe conservar sus objetos");
			helper.assertTrue(countItem(viewer, Items.DIAMOND) == 0, "El jugador no debe recibir nada");
			helper.assertTrue(helper.getEntities(EntityTypes.ITEM, at, 4.0).isEmpty(),
					"No debe caer ningún objeto al suelo");
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void remoteDragSplitsInsideNpc(GameTestHelper helper) {
		ground(helper);
		String name = "MenuRemoteDrag";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, waitSequence(200), npc -> {
			ServerPlayer viewer = mockViewer(helper, npc, GameType.SURVIVAL);
			NpcInventoryMenu.open(viewer, npc, true);
			NpcInventoryMenu menu = (NpcInventoryMenu) viewer.containerMenu;
			// Arrastrar con el botón izquierdo 4 diamantes sobre las ranuras 10 y 11 del NPC (6 y 7 del menú)
			menu.setCarried(new ItemStack(Items.DIAMOND, 4));
			menu.clicked(AbstractContainerMenu.SLOT_CLICKED_OUTSIDE, AbstractContainerMenu.getQuickcraftMask(0, 0),
					ContainerInput.QUICK_CRAFT, viewer);
			menu.clicked(6, AbstractContainerMenu.getQuickcraftMask(1, 0), ContainerInput.QUICK_CRAFT, viewer);
			menu.clicked(7, AbstractContainerMenu.getQuickcraftMask(1, 0), ContainerInput.QUICK_CRAFT, viewer);
			menu.clicked(AbstractContainerMenu.SLOT_CLICKED_OUTSIDE, AbstractContainerMenu.getQuickcraftMask(2, 0),
					ContainerInput.QUICK_CRAFT, viewer);
			helper.assertTrue(npc.getInventory().getItem(10).getCount() == 2 && npc.getInventory().getItem(11).getCount() == 2,
					"Arrastrar a distancia debe repartir entre ranuras del NPC");
			helper.assertTrue(menu.getCarried().isEmpty(), "El cursor debe quedar vacío");
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void remoteClosingReturnsCarriedToNpc(GameTestHelper helper) {
		ground(helper);
		String name = "MenuRemoteClose";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, waitSequence(200), npc -> {
			npc.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 5));
			ServerPlayer viewer = mockViewer(helper, npc, GameType.SURVIVAL);
			NpcInventoryMenu.open(viewer, npc, true);
			NpcInventoryMenu menu = (NpcInventoryMenu) viewer.containerMenu;

			menu.clicked(5, 0, ContainerInput.PICKUP, viewer);
			helper.assertTrue(menu.getCarried().is(Items.DIAMOND) && menu.getCarried().getCount() == 5,
					"Coger debe llevar los diamantes al cursor");
			helper.assertTrue(npc.getInventory().getItem(9).isEmpty(),
					"La ranura del NPC debe quedar vacía al coger");

			menu.removed(viewer);
			helper.assertTrue(menu.getCarried().isEmpty(), "Al cerrar el cursor debe quedar vacío");
			int inNpc = 0;
			for (int slot = 0; slot < npc.getInventory().getContainerSize(); slot++) {
				ItemStack stack = npc.getInventory().getItem(slot);
				if (stack.is(Items.DIAMOND)) {
					inNpc += stack.getCount();
				}
			}
			helper.assertTrue(inNpc == 5, "Al cerrar los diamantes deben volver al NPC, hay " + inNpc);
			helper.assertTrue(viewer.getInventory().isEmpty(), "El jugador que mira no debe recibir nada");
			finish(helper);
		});
	}

	@GameTest(maxTicks = TIMEOUT)
	public void remoteQuickMoveStaysInsideNpc(GameTestHelper helper) {
		ground(helper);
		String name = "MenuRemoteMove";
		onFree(helper, name, new BlockPos(2, 2, 4), 0.0F, waitSequence(200), npc -> {
			npc.getInventory().setItem(9, new ItemStack(Items.DIRT, 3));
			npc.getInventory().setItem(10, new ItemStack(Items.DIAMOND_HELMET));
			npc.getInventory().setItem(1, new ItemStack(Items.STICK, 2));
			ServerPlayer viewer = mockViewer(helper, npc, GameType.SURVIVAL);
			NpcInventoryMenu.open(viewer, npc, true);
			NpcInventoryMenu menu = (NpcInventoryMenu) viewer.containerMenu;

			// Fila -> barra del NPC.
			menu.clicked(5, 0, ContainerInput.QUICK_MOVE, viewer);
			helper.assertTrue(npc.getInventory().getItem(9).isEmpty(), "La fila debe quedar vacía");
			ItemStack moved = npc.getInventory().getItem(0);
			helper.assertTrue(moved.is(Items.DIRT) && moved.getCount() == 3,
					"La tierra debe pasar a la barra del NPC, es " + moved);

			// Fila con casco -> hueco de casco del NPC.
			menu.clicked(6, 0, ContainerInput.QUICK_MOVE, viewer);
			helper.assertTrue(npc.getInventory().getItem(10).isEmpty(), "La fila del casco debe quedar vacía");
			helper.assertTrue(npc.getInventory().getItem(39).is(Items.DIAMOND_HELMET),
					"El casco debe equiparse en el NPC");

			// Barra -> filas del NPC.
			menu.clicked(33, 0, ContainerInput.QUICK_MOVE, viewer);
			helper.assertTrue(npc.getInventory().getItem(1).isEmpty(), "La barra debe quedar vacía");
			helper.assertTrue(npc.getInventory().getItem(9).is(Items.STICK)
					&& npc.getInventory().getItem(9).getCount() == 2, "El palo debe pasar a las filas del NPC");

			helper.assertTrue(viewer.getInventory().isEmpty(), "El jugador que mira no debe recibir nada");
			helper.assertTrue(menu.getCarried().isEmpty(), "El cursor debe quedar vacío");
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
