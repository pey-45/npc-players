package com.pey.npcplayers.menu;

import com.pey.npcplayers.npc.NpcPlayer;
import java.util.function.IntSupplier;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Menú del inventario del NPC: modo cerca (con el jugador debajo) o modo a distancia (solo el NPC). */
public final class NpcInventoryMenu extends AbstractContainerMenu {
	public record OpenData(int entityId, boolean remote) {
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenData> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, OpenData::entityId, ByteBufCodecs.BOOL, OpenData::remote, OpenData::new);
	}

	public static final int NPC_SLOTS = 41;
	public static final int NEAR_IMAGE_HEIGHT = 258;
	public static final int REMOTE_IMAGE_HEIGHT = 166;
	public static final int VIEWER_TOP = 162;

	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final Identifier[] ARMOR_ICONS = {
			InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
			InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};

	private final LivingEntity owner;
	private final boolean remote;
	private final int entityId;
	private final DataSlot selectedSlot;

	/** Constructor de cliente: el contenedor real lo rellena el servidor con los paquetes de ranuras. */
	public NpcInventoryMenu(int containerId, Inventory viewerInventory, OpenData data) {
		this(containerId, viewerInventory, new SimpleContainer(NPC_SLOTS),
				resolveOwner(viewerInventory, data.entityId()), data.remote(), data.entityId(), () -> 0);
	}

	private NpcInventoryMenu(int containerId, Inventory viewerInventory, Container npcContainer,
			@Nullable LivingEntity owner, boolean remote, int entityId, IntSupplier selected) {
		super(NpcMenus.INVENTORY, containerId);
		this.owner = owner != null ? owner : viewerInventory.player;
		this.remote = remote;
		this.entityId = entityId;

		for (int i = 0; i < 4; i++) {
			this.addSlot(new ArmorSlot(npcContainer, this.owner, ARMOR_SLOTS[i], 39 - i, 8, 8 + i * 18,
					ARMOR_ICONS[i]) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return !remote && super.mayPlace(stack);
				}

				@Override
				public boolean mayPickup(Player player) {
					return !remote && super.mayPickup(player);
				}

				@Override
				public boolean isHighlightable() {
					return !remote;
				}
			});
		}

		this.addSlot(new NpcSlot(npcContainer, 40, 77, 62, Slot.Section.EQUIPMENT, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD));

		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 9; column++) {
				this.addSlot(new NpcSlot(npcContainer, 9 + row * 9 + column, 8 + column * 18, 84 + row * 18, Slot.Section.CONTAINER, null));
			}
		}
		for (int column = 0; column < 9; column++) {
			this.addSlot(new NpcSlot(npcContainer, column, 8 + column * 18, 142, Slot.Section.CONTAINER, null));
		}

		if (!remote) {
			this.addStandardInventorySlots(viewerInventory, 8, 176);
		}

		this.selectedSlot = this.addDataSlot(new DataSlot() {
			private int synced;

			@Override
			public int get() {
				// En el cliente el valor llega sincronizado; en el servidor se lee del inventario del NPC.
				return viewerInventory.player.level().isClientSide() ? this.synced : selected.getAsInt();
			}

			@Override
			public void set(int value) {
				this.synced = value;
			}
		});
	}

	private static LivingEntity resolveOwner(Inventory viewerInventory, int entityId) {
		// En cliente las reglas de armadura salen de la entidad real si está cargada; si no, del que mira.
		if (viewerInventory.player.level().getEntity(entityId) instanceof LivingEntity living) {
			return living;
		}
		return viewerInventory.player;
	}

	public static void open(ServerPlayer viewer, NpcPlayer npc, boolean remote) {
		viewer.openMenu(new ExtendedMenuProvider<OpenData>() {
			@Override
			public Component getDisplayName() {
				return Component.translatable("npcplayers.inventory.title", npc.getPlainTextName());
			}

			@Override
			public OpenData getScreenOpeningData(ServerPlayer player) {
				return new OpenData(npc.getId(), remote);
			}

			@Override
			public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
				return new NpcInventoryMenu(containerId, playerInventory, npc.getInventory(), npc, remote,
						npc.getId(), () -> npc.getInventory().getSelectedSlot());
			}
		});
	}

	public boolean isRemote() {
		return this.remote;
	}

	public int npcEntityId() {
		return this.entityId;
	}

	public int selectedSlot() {
		return this.selectedSlot.get();
	}

	@Override
	public boolean stillValid(Player player) {
		if (player.level().isClientSide()) {
			return true;
		}
		if (!(this.owner instanceof NpcPlayer npc) || npc.hasDisconnected() || npc.isRemoved()) {
			return false;
		}
		return this.remote || player.isWithinEntityInteractionRange(npc, 2.0);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		Slot slot = this.slots.get(slotIndex);
		if (this.remote || !slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack clicked = stack.copy();

		if (slotIndex < NPC_SLOTS) {
			if (!this.moveItemStackTo(stack, NPC_SLOTS, this.slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (this.moveToArmorSlot(player, stack)) {
			// Primero a la armadura del NPC si la pieza es equipable y el hueco está libre.
		} else if (!this.moveItemStackTo(stack, 5, NPC_SLOTS, false)) {
			return ItemStack.EMPTY;
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == clicked.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return clicked;
	}

	private boolean moveToArmorSlot(Player player, ItemStack stack) {
		EquipmentSlot equipmentSlot = player.getEquipmentSlotForItem(stack);
		if (equipmentSlot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
			return false;
		}
		int target = 3 - equipmentSlot.getIndex();
		if (this.slots.get(target).hasItem()) {
			return false;
		}
		return this.moveItemStackTo(stack, target, target + 1, false);
	}

	/** A distancia solo se mira: ningún clic, arrastre ni tecla hace nada. */
	@Override
	public void clicked(int slotIndex, int buttonNum, ContainerInput containerInput, Player player) {
		if (!this.remote) {
			super.clicked(slotIndex, buttonNum, containerInput, player);
		}
	}

	/** La rueda sobre un saco tampoco puede tocar los objetos del NPC. */
	@Override
	public void setSelectedBundleItemIndex(int slotIndex, int selectedItemIndex) {
		if (!this.remote) {
			super.setSelectedBundleItemIndex(slotIndex, selectedItemIndex);
		}
	}

	/** Ranura del NPC: a distancia no deja coger ni poner, y no se resalta. */
	private final class NpcSlot extends Slot {
		private final @Nullable Identifier emptyIcon;

		private NpcSlot(Container container, int slot, int x, int y, Slot.Section section, @Nullable Identifier emptyIcon) {
			super(container, slot, x, y, section);
			this.emptyIcon = emptyIcon;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return !NpcInventoryMenu.this.remote;
		}

		@Override
		public boolean mayPickup(Player player) {
			return !NpcInventoryMenu.this.remote;
		}

		@Override
		public boolean isHighlightable() {
			return !NpcInventoryMenu.this.remote;
		}

		@Override
		public @Nullable Identifier getNoItemIcon() {
			return this.emptyIcon;
		}
	}
}
