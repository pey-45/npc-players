package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNet;
import com.pey.npcplayers.menu.NpcInventoryMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.Pose;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Inventario de un NPC con aspecto del inventario de jugador, sin mesa de crafteo. */
public final class NpcInventoryScreen extends AbstractContainerScreen<NpcInventoryMenu> {
	private static final Identifier CONTAINER_BACKGROUND =
			Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
	private static final Identifier HOTBAR_SELECTION = Identifier.withDefaultNamespace("hud/hotbar_selection");
	private static final int PANEL_COLOR = 0xFFC6C6C6;
	private static final int LABEL_COLOR = 0xFF404040;
	/** Velo del color de la ranura sobre los objetos a distancia. */
	private static final int REMOTE_VEIL = 0x738B8B8B;
	private static final int TEXT_AREA_X = 98;
	private static final int TEXT_AREA_WIDTH = 72;

	/** Gestor desde el que se abrió; null si fue con clic derecho sobre el NPC. */
	private final @Nullable ManagerScreen manager;

	public NpcInventoryScreen(NpcInventoryMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176,
				menu.isRemote() ? NpcInventoryMenu.REMOTE_IMAGE_HEIGHT : NpcInventoryMenu.NEAR_IMAGE_HEIGHT);
		// La etiqueta del inventario del jugador va encima de sus ranuras, en la parte inferior.
		this.inventoryLabelY = NpcInventoryMenu.VIEWER_TOP + 3;
		this.manager = menu.isRemote() && Minecraft.getInstance().gui.screen() instanceof ManagerScreen screen
				? screen : null;
	}

	@Override
	protected void init() {
		super.init();
		// En ventanas muy bajas la parte superior no debe salirse por encima de la pantalla.
		if (this.topPos < 0) {
			this.topPos = 0;
			// Las ranuras se colocan en super.init() con la posición anterior
			this.updateSlotWidgets();
		}
		if (this.manager != null) {
			this.addRenderableWidget(Button.builder(Component.translatable("npcplayers.common.back"),
					button -> this.onClose())
					.bounds(this.leftPos, this.topPos + this.imageHeight + 6, this.imageWidth, 20)
					.build());
		}
	}

	/** Abierto desde el Gestor, «Volver» y Esc regresan a él; con clic derecho se sale al juego. */
	@Override
	public void onClose() {
		if (this.manager == null) {
			super.onClose();
			return;
		}
		// Como LocalPlayer.closeContainer, pero sin pasar por el juego, que recentraría el ratón
		this.minecraft.player.connection.send(new ServerboundContainerClosePacket(this.menu.containerId));
		this.minecraft.player.containerMenu = this.minecraft.player.inventoryMenu;
		this.minecraft.gui.setScreen(this.manager);
		// Vuelve a recibir la lista, que se dejó al abrir el inventario
		ClientNet.openManager();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		int xo = this.leftPos;
		int yo = this.topPos;
		if (this.menu.isRemote()) {
			graphics.blit(GuiPipeline.TEXTURED, INVENTORY_LOCATION, xo, yo, 0.0F, 0.0F,
					this.imageWidth, this.imageHeight, 256, 256);
		} else {
			graphics.blit(GuiPipeline.TEXTURED, INVENTORY_LOCATION, xo, yo, 0.0F, 0.0F,
					this.imageWidth, NpcInventoryMenu.VIEWER_TOP, 256, 256);
			graphics.blit(GuiPipeline.TEXTURED, CONTAINER_BACKGROUND, xo, yo + NpcInventoryMenu.VIEWER_TOP,
					0.0F, 126.0F, this.imageWidth, 96, 256, 256);
		}
		// Tapa la rejilla 2×2, la flecha y el resultado de la mesa de crafteo de la textura.
		graphics.fill(xo + 96, yo + 7, xo + 172, yo + 80, PANEL_COLOR);

		// Ranura activa de la barra del NPC: el mismo recuadro que la barra de vanilla, bajo los objetos
		int selected = this.menu.selectedSlot();
		if (selected >= 0 && selected <= 8) {
			graphics.blitSprite(GuiPipeline.TEXTURED, HOTBAR_SELECTION, xo + 8 + selected * 18 - 4, yo + 142 - 4,
					24, 23);
		}

		Entity entity = this.minecraft.level == null ? null : this.minecraft.level.getEntity(this.menu.npcEntityId());
		if (entity instanceof LivingEntity living) {
			extractModel(graphics, xo + 26, yo + 8, xo + 75, yo + 78, graphics.mouseX(), graphics.mouseY(), living);
		} else {
			this.drawOutOfSight(graphics, xo, yo);
		}
	}

	/**
	 * Como {@code InventoryScreen.extractEntityInInventoryFollowsMouse} (tamaño 30), pero sin el cartel con el
	 * nombre, que en un NPC siempre está visible y se saldría del recuadro.
	 */
	private static void extractModel(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, float mouseX,
			float mouseY, LivingEntity entity) {
		float xAngle = (float) Math.atan(((x0 + x1) / 2.0F - mouseX) / 40.0F);
		float yAngle = (float) Math.atan(((y0 + y1) / 2.0F - mouseY) / 40.0F);
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf xRotation = new Quaternionf().rotateX(yAngle * 20.0F * (float) (Math.PI / 180.0));
		rotation.mul(xRotation);
		EntityRenderer<? super LivingEntity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher()
				.getRenderer(entity);
		EntityRenderState state = renderer.createRenderState(entity, 1.0F);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.nameTag = null;
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = 180.0F + xAngle * 20.0F;
			living.yRot = xAngle * 20.0F;
			living.xRot = living.pose != Pose.FALL_FLYING ? -yAngle * 20.0F : 0.0F;
			living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
			living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
			living.scale = 1.0F;
		}
		Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
		graphics.entity(state, 30, translation, rotation, xRotation, x0, y0, x1, y1);
	}

	private void drawOutOfSight(GuiGraphicsExtractor graphics, int xo, int yo) {
		Component text = Component.translatable("npcplayers.inventory.out_of_sight");
		// Recuadro del personaje: ancho 49 (26..75), alto 70 (8..78).
		int boxWidth = 47;
		List<FormattedCharSequence> lines = this.font.split(text, boxWidth);
		int y = yo + 8 + (70 - lines.size() * 9) / 2;
		int centerX = xo + 26 + 49 / 2;
		for (FormattedCharSequence line : lines) {
			graphics.centeredText(this.font, line, centerX, y, 0xFF5F5F5F);
			y += 9;
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics) {
		// «Inventario de [NPC] X» partido en líneas; sin sombra, como las etiquetas de vanilla
		this.labelLines(graphics, this.title, 8, LABEL_COLOR, 3);
		if (!this.menu.isRemote()) {
			graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
					LABEL_COLOR, false);
		}
	}

	private void labelLines(GuiGraphicsExtractor graphics, Component text, int y, int color, int maxLines) {
		List<FormattedCharSequence> lines = this.font.split(text, TEXT_AREA_WIDTH);
		for (int i = 0; i < lines.size() && i < maxLines; i++) {
			graphics.text(this.font, lines.get(i), TEXT_AREA_X, y, color, false);
			y += 9;
		}
	}

	@Override
	protected void extractSlots(GuiGraphicsExtractor graphics) {
		super.extractSlots(graphics);
		if (this.menu.isRemote()) {
			for (Slot slot : this.menu.slots) {
				int x = this.leftPos + slot.x;
				int y = this.topPos + slot.y;
				graphics.fill(x, y, x + 16, y + 16, REMOTE_VEIL);
			}
		}
	}

	/** A distancia la rueda no cambia la selección de los sacos. */
	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return !this.menu.isRemote() && super.mouseScrolled(x, y, scrollX, scrollY);
	}
}
