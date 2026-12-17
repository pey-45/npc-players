package com.pey.npcplayers.client.screen;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.mojang.blaze3d.platform.InputConstants;
import com.pey.npcplayers.client.NpcPlayersClient;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.ConfigView;
import com.pey.npcplayers.client.net.ClientNpcState.ImportPreviewView;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.net.ClientNpcState.TemplateView;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcRunState;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.net.ServerNetHandlers;
import com.pey.npcplayers.menu.NpcInventoryMenu;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.store.NpcJson;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Capturas de las pantallas y comprobación de que todos sus botones reciben el clic. */
public final class NpcScreensClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("npcplayers-gametest");
	private static final String SAMPLE_TEMPLATE = "npcplantilla:v1:eyJub21icmUiOiJHcmFuamVybyIsInBvc2ljaW9uIjpbMTIwLjUsNjQsLTM0MC41LDkwLDAsIm92ZXJ3b3JsZCJdLCJyZXBldGlyIjoic2llbXByZSIsInBhc29zIjpbXX0=";
	/** Nombre de 16 caracteres: el máximo permitido. */
	private static final String LONG_NAME = "GranjeroDelValle";
	private static final java.nio.file.Path SCREENSHOT_DIR = FabricLoader.getInstance().getGameDir().toAbsolutePath()
			.getParent().getParent().resolve("screenshots").resolve("client");
	private static final String[] MANAGER_BUTTONS = {
			"npcplayers.screen.manager.spawn",
			"npcplayers.screen.manager.despawn",
			"npcplayers.screen.manager.start",
			"npcplayers.screen.manager.pause",
			"npcplayers.screen.manager.resume",
			"npcplayers.screen.manager.cancel_run.short",
			"npcplayers.screen.manager.edit",
			"npcplayers.screen.manager.sequence",
			"npcplayers.screen.manager.inventory",
			"npcplayers.screen.manager.duplicate",
			"npcplayers.screen.manager.export",
			"npcplayers.screen.manager.delete",
			"npcplayers.screen.manager.new",
			"npcplayers.screen.manager.import",
			"npcplayers.screen.manager.config",
			"npcplayers.common.close"
	};

	@Override
	public void runTest(ClientGameTestContext context) {
		clearOldScreenshots();
		try (TestSingleplayerContext singleplayer = context.worldBuilder()
				.adjustSettings(creator -> creator.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
				.create()) {
			singleplayer.getConnection().waitForChunksRender();
			context.waitFor(client -> client.player != null);
			singleplayer.getServer().waitFor(server -> !server.isCurrentlySaving());
			context.waitTicks(20);
			context.runOnClient(client -> {
				client.options.languageCode = "es_es";
				client.getLanguageManager().setSelected("es_es");
				client.reloadResourcePacks();
			});
			context.waitTicks(140);

			// Capturas de diseño en los tres tamaños habituales.
			applySize(context, 960, 720, 3, 320, 240, "-320");
			applySize(context, 1920, 1012, 4, 480, 253, "-480");
			applySize(context, 2048, 1096, 4, 512, 274, "-512");
			verifyListNameUsesFullWidth(context);

			// El gestor real del informe: ventana grande con escala automática (compacto).
			captureManagerAtAutoSize(context, 1862, 1387, 372, 277, "-1862");

			// Clics reales en los tamaños del informe (el gestor maximizado usa escala automática).
			applyClickSize(context, 2560, 1369, 0, "-auto");
			verifyAllScreenClicks(context);
			applyClickSize(context, 1920, 1009, 0, "-1920");
			verifyAllScreenClicks(context);
			applyClickSize(context, 960, 720, 3, "-320");
			verifyAllScreenClicks(context);

			// Regresiones del gestor y flujo real con paquetes al servidor.
			verifyManagerSelectionRefreshesButtons(context);
			verifyNewNpcStaysSelected(context);
			verifyManagerErrorPriority(context);
			verifyRealFlow(context, singleplayer);
			verifyRebindedKey(context);
			verifyInventoryAndDelete(context, singleplayer);
		}
	}

	// --- Comprobaciones de clic -------------------------------------------------

	private void verifyAllScreenClicks(ClientGameTestContext context) {
		verifyManagerClicks(context);
		verifyAddStepClicks(context);
		verifySequenceClicks(context);
		verifySequenceDrag(context);
	}

	/** Pulsa con ratón real cada botón activo del gestor en sus cuatro estados. */
	private void verifyManagerClicks(ClientGameTestContext context) {
		for (String state : List.of("running", "paused", "stopped", "offline")) {
			for (String key : MANAGER_BUTTONS) {
				loadManagerState(state);
				context.setScreen(ManagerScreen::new);
				context.waitTicks(1);
				Screen before = context.computeOnClient(client -> client.gui.screen());
				Button button = findButton(before, Component.translatable(key).getString());
				if (button == null || !button.visible || !button.active) {
					continue;
				}
				assertRoutesTo(before, button, key);
				clickWidget(context, button);
				Screen after = context.computeOnClient(client -> client.gui.screen());
				if (after == null) {
					continue;
				}
				if (after == before && after.getFocused() != button) {
					throw new AssertionError("El botón «" + key + "» del gestor no reaccionó al clic");
				}
			}
		}
		LOGGER.info("Gestor: todos los botones activos reciben el clic");
	}

	/** Abre cada tarjeta de Añadir paso con el ratón. */
	private void verifyAddStepClicks(ClientGameTestContext context) {
		List<String> labels = new ArrayList<>();
		for (int index = 0; index < 7; index++) {
			context.setScreen(() -> new AddStepScreen(null, 3, step -> {
			}));
			context.waitTicks(1);
			Screen screen = context.computeOnClient(client -> client.gui.screen());
			List<GuiEventListener> cards = findCards(screen);
			if (index >= cards.size()) {
				break;
			}
			GuiEventListener card = cards.get(index);
			ContainerObjectSelectionList<?> list = findList(screen);
			if (list == null || !insideList(list, card)) {
				continue;
			}
			labels.add(card instanceof AbstractWidget widget ? widget.getMessage().getString() : "tarjeta");
			assertRoutesTo(screen, card, "Añadir paso " + index);
			clickWidget(context, card);
			if (!context.computeOnClient(client -> client.gui.screen() instanceof StepParamsScreen)) {
				throw new AssertionError("La tarjeta «" + labels.getLast() + "» no abrió sus parámetros");
			}
		}
		context.setScreen(() -> new AddStepScreen(null, 3, step -> {
		}));
		context.waitTicks(1);
		Screen screen = context.computeOnClient(client -> client.gui.screen());
		Button cancel = findButton(screen, Component.translatable("npcplayers.common.cancel").getString());
		if (cancel != null) {
			assertRoutesTo(screen, cancel, "Cancelar de Añadir paso");
			clickWidget(context, cancel);
		}
		LOGGER.info("Añadir paso: {} tarjetas y Cancelar reciben el clic", labels.size());
	}

	/** Pulsa ✎, ↑, ↓ y ✕ de cada fila visible del editor de secuencia. */
	private void verifySequenceClicks(ClientGameTestContext context) {
		int clicked = 0;
		for (int row = 0; row < 8; row++) {
			for (int icon = 0; icon < 4; icon++) {
				context.setScreen(() -> new SequenceEditorScreen(null, definition(), null, null));
				context.waitTicks(1);
				Screen screen = context.computeOnClient(client -> client.gui.screen());
				ContainerObjectSelectionList<?> list = findList(screen);
				if (list == null || row >= list.children().size()) {
					continue;
				}
				GuiEventListener entry = list.children().get(row);
				// Los iconos solo existen en la fila seleccionada: se pulsa antes su número
				ScreenRectangle rowRect = entry.getRectangle();
				if (!list.getRectangle().containsPoint(rowRect.left() + 8, rowRect.top() + rowRect.height() / 2)) {
					continue;
				}
				clickLogical(context, rowRect.left() + 8, rowRect.top() + rowRect.height() / 2.0);
				context.getInput().setCursorPos(0, 0);
				context.waitTicks(2);
				if (!(entry instanceof ContainerEventHandler container) || icon >= container.children().size()) {
					throw new AssertionError("La fila " + row + " seleccionada debe tener 4 iconos");
				}
				GuiEventListener button = container.children().get(icon);
				ScreenRectangle rectangle = button.getRectangle();
				double cx = rectangle.left() + rectangle.width() / 2.0;
				double cy = rectangle.top() + rectangle.height() / 2.0;
				if (!list.getRectangle().containsPoint((int) cx, (int) cy)) {
					continue;
				}
				assertRoutesTo(screen, button, "Secuencia fila " + row + " icono " + icon);
				Sequence before = sequenceOf(screen);
				int count = before.steps().size();
				clickWidget(context, button);
				clicked++;
				Screen after = context.computeOnClient(client -> client.gui.screen());
				switch (icon) {
					case 0 -> {
						if (!(after instanceof StepParamsScreen)) {
							throw new AssertionError("✎ de la fila " + row + " no abrió los parámetros");
						}
					}
					case 1 -> {
						if (row > 0) {
							Sequence moved = sequenceOf(after);
							if (moved == null || moved.steps().equals(before.steps())) {
								throw new AssertionError("↑ de la fila " + row + " no movió el paso");
							}
						}
					}
					case 2 -> {
						if (row < count - 1) {
							Sequence moved = sequenceOf(after);
							if (moved == null || moved.steps().equals(before.steps())) {
								throw new AssertionError("↓ de la fila " + row + " no movió el paso");
							}
						}
					}
					case 3 -> {
						Sequence removed = sequenceOf(after);
						if (removed == null || removed.steps().size() != count - 1) {
							throw new AssertionError("✕ de la fila " + row + " no borró el paso");
						}
					}
					default -> {
					}
				}
			}
		}
		// Botones del pie: Añadir, Cancelar y Guardar.
		verifySequenceFooter(context, "npcplayers.screen.sequence.add", true);
		verifySequenceFooter(context, "npcplayers.common.save", false);
		LOGGER.info("Secuencia: {} botones de fila y el pie reciben el clic", clicked);
	}

	private void verifySequenceFooter(ClientGameTestContext context, String key, boolean opensScreen) {
		context.setScreen(() -> new SequenceEditorScreen(null, definition(), null, null));
		context.waitTicks(1);
		Screen screen = context.computeOnClient(client -> client.gui.screen());
		Button button = findButton(screen, Component.translatable(key).getString());
		if (button == null || !button.active) {
			throw new AssertionError("Falta el botón «" + key + "» del editor de secuencia");
		}
		assertRoutesTo(screen, button, key);
		clickWidget(context, button);
		Screen after = context.computeOnClient(client -> client.gui.screen());
		if (opensScreen) {
			if (!(after instanceof AddStepScreen)) {
				throw new AssertionError("«" + key + "» no abrió Añadir paso");
			}
		} else if (after != screen || after.getFocused() != button) {
			throw new AssertionError("«" + key + "» no reaccionó al clic");
		}
	}

	/**
	 * El nombre debe ocupar todo el ancho que deje el estado a la derecha; si no cabe con el texto, solo el icono.
	 */
	private void verifyListNameUsesFullWidth(ClientGameTestContext context) {
		loadState(5, true);
		context.setScreen(ManagerScreen::new);
		context.waitTicks(1);
		context.runOnClient(client -> {
			ObjectSelectionList<?> list = findObjectList(client.gui.screen());
			if (list == null) {
				throw new AssertionError("El gestor no tiene lista de NPCs");
			}
			int textWidth = list.getRowWidth() - 4 - 12;
			int stateWidth = client.font.width(Component.translatable("npcplayers.state.running"));
			int iconWidth = client.font.width("●");
			int needed = client.font.width("[NPC] ") + client.font.width("Granjero");
			boolean withText = needed + 6 + stateWidth <= textWidth;
			int nameWidth = textWidth - 6 - (withText ? stateWidth : iconWidth);
			if (nameWidth < needed) {
				throw new AssertionError("El nombre se recorta: " + nameWidth + " px para " + needed
						+ " (estado " + (withText ? "con texto" : "con icono") + ")");
			}
		});
		LOGGER.info("Gestor: el nombre usa el ancho restante de la fila");
	}

	/** Los campos de ángulo del editor muestran su rango. */
	private void verifyEditScreenNoteAndHints(ClientGameTestContext context) {
		context.setScreen(() -> new NpcEditScreen(null, definition()));
		context.waitTicks(1);
		context.runOnClient(client -> {
			Screen screen = client.gui.screen();
			if (!(screen instanceof NpcEditScreen)) {
				throw new AssertionError("No se abrió el editor de NPC");
			}
			assertEditHint(screen, "npcplayers.screen.edit.yaw", "npcplayers.screen.edit.yaw_hint");
			assertEditHint(screen, "npcplayers.screen.edit.pitch", "npcplayers.screen.edit.pitch_hint");
		});
		LOGGER.info("Editor: Giro/Inclinación tienen pista");

		context.setScreen(() -> new NpcEditScreen(null, null));
		context.waitTicks(1);
		context.runOnClient(client -> {
			Screen screen = client.gui.screen();
			String[] coords = {
					NpcScreenText.formatNumber(Math.floor(client.player.getX())),
					NpcScreenText.formatNumber(Math.floor(client.player.getY())),
					NpcScreenText.formatNumber(Math.floor(client.player.getZ())) };
			String[] fields = { "xBox", "yBox", "zBox", "yawBox", "pitchBox" };
			for (int i = 0; i < fields.length; i++) {
				EditBox box = (EditBox) readField(screen, fields[i]);
				if (!box.getValue().isEmpty()) {
					throw new AssertionError("Al crear, " + fields[i] + " debe estar vacío: " + box.getValue());
				}
				if (i < 3) {
					Object hint = readField(box, "hint");
					String shown = hint instanceof Component component ? component.getString() : null;
					if (!coords[i].equals(shown)) {
						throw new AssertionError("La pista de " + fields[i] + " debe ser " + coords[i] + ": " + shown);
					}
				}
			}
			if (!((Map<?, ?>) readField(screen, "localErrors")).isEmpty()) {
				throw new AssertionError("Al crear no debe haber errores: " + readField(screen, "localErrors"));
			}
		});
		LOGGER.info("Editor nuevo: campos vacíos, pistas con la posición truncada y sin errores");
	}

	private static void assertEditHint(Screen screen, String labelKey, String hintKey) {
		String label = Component.translatable(labelKey).getString();
		String expected = Component.translatable(hintKey).getString();
		for (GuiEventListener child : screen.children()) {
			if (child instanceof EditBox box && box.getMessage().getString().equals(label)) {
				Object hint = readField(box, "hint");
				String shown = hint instanceof Component component ? component.getString() : null;
				if (!expected.equals(shown)) {
					throw new AssertionError("El campo «" + label + "» no tiene la pista «" + expected + "»: "
							+ shown);
				}
				return;
			}
		}
		throw new AssertionError("No se encontró el campo «" + label + "» del editor");
	}

	private static Object readField(Object target, String name) {
		try {
			Field field = target.getClass().getDeclaredField(name);
			field.setAccessible(true);
			return field.get(target);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("No se pudo leer " + name, e);
		}
	}

	/** Los botones del detalle y la barra de la lista deben quedar dentro de sus paneles. */
	private void verifyManagerPanelBounds(ClientGameTestContext context) {
		loadState(5, true);
		context.setScreen(ManagerScreen::new);
		context.waitTicks(2);
		context.runOnClient(client -> {
			Screen screen = client.gui.screen();
			if (!(screen instanceof ManagerScreen)) {
				throw new AssertionError("El gestor no se abrió para comprobar el diseño");
			}
			UiLayout.Area area = UiLayout.content(client.getWindow().getGuiScaledWidth(),
					client.getWindow().getGuiScaledHeight(), 900);
			int listWidth = Math.max(128, Math.min(330, area.width() * 38 / 100));
			int detailX = area.x() + listWidth + 10;
			for (GuiEventListener child : screen.children()) {
				if (!(child instanceof Button button) || !button.visible) {
					continue;
				}
				ScreenRectangle rectangle = button.getRectangle();
				if (rectangle.left() < detailX || rectangle.top() < area.y() || rectangle.top() >= area.bottom()) {
					continue;
				}
				if (rectangle.bottom() > area.bottom() - 6) {
					throw new AssertionError("El botón «" + button.getMessage().getString()
							+ "» invade el borde inferior del panel: " + rectangle.bottom() + " > "
							+ (area.bottom() - 6));
				}
			}
			ObjectSelectionList<?> list = findObjectList(screen);
			if (list == null) {
				throw new AssertionError("El gestor no tiene lista de NPCs");
			}
			int barX = scrollBarX(list);
			if (barX < list.getX() || barX + list.scrollbarWidth() > list.getRight()) {
				throw new AssertionError("La barra de la lista se sale del panel: " + barX + ".."
						+ (barX + list.scrollbarWidth()) + " fuera de " + list.getX() + ".." + list.getRight());
			}
			if (list.getRowRight() > barX - 2) {
				throw new AssertionError("Las filas pisan la barra: filas hasta " + list.getRowRight()
						+ ", barra desde " + barX);
			}
		});
		LOGGER.info("Gestor: botones y barra dentro de los paneles ({}x{})",
				context.computeOnClient(client -> client.getWindow().getGuiScaledWidth()),
				context.computeOnClient(client -> client.getWindow().getGuiScaledHeight()));
	}

	private static int scrollBarX(ObjectSelectionList<?> list) {
		try {
			Method method = AbstractScrollArea.class.getDeclaredMethod("scrollBarX");
			method.setAccessible(true);
			return (int) method.invoke(list);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("No se pudo leer la posición de la barra de la lista", e);
		}
	}

	/** Al cambiar de fila, los botones deben reflejar el NPC nuevo sin esperar al servidor. */
	private void verifyManagerSelectionRefreshesButtons(ClientGameTestContext context) {
		loadState(5, true);
		context.setScreen(ManagerScreen::new);
		context.waitTicks(1);
		Screen screen = context.computeOnClient(client -> client.gui.screen());
		clickListRow(context, screen, 1);
		screen = context.computeOnClient(client -> client.gui.screen());
		Button resume = findButton(screen, Component.translatable("npcplayers.screen.manager.resume").getString());
		Button cancel = findButton(screen, Component.translatable("npcplayers.screen.manager.cancel_run.short")
				.getString());
		Button despawn = findButton(screen, Component.translatable("npcplayers.screen.manager.despawn").getString());
		if (resume == null || !resume.active || cancel == null || !cancel.active) {
			throw new AssertionError("Reanudar/Cancelar siguen desactivados tras seleccionar el NPC en pausa");
		}
		if (despawn == null || !despawn.visible || !despawn.active) {
			throw new AssertionError("Desconectar no se activó tras seleccionar el NPC en pausa");
		}

		clickListRow(context, screen, 3);
		screen = context.computeOnClient(client -> client.gui.screen());
		Button spawn = findButton(screen, Component.translatable("npcplayers.screen.manager.spawn").getString());
		if (spawn == null || !spawn.visible || !spawn.active) {
			throw new AssertionError("Aparecer no se activó tras seleccionar el NPC desconectado");
		}
		assertRoutesTo(screen, spawn, "Aparecer");
		clickWidget(context, spawn);
		if (!context.computeOnClient(client -> client.gui.screen() instanceof SpawnDialogScreen)) {
			throw new AssertionError("Aparecer no abrió el diálogo de aparición");
		}
		LOGGER.info("Gestor: la selección actualiza los botones al instante");
	}

	/** Un NPC recién creado debe quedar seleccionado al volver al gestor. */
	private void verifyNewNpcStaysSelected(ClientGameTestContext context) {
		loadStateOne();
		context.setScreen(ManagerScreen::new);
		context.waitTicks(1);
		ManagerScreen manager = (ManagerScreen) context.computeOnClient(client -> client.gui.screen());
		manager.selectNpc("Nuevo");
		SavedPosition position = new SavedPosition(1.5, 64.0, 2.5, 0.0F, 0.0F, "minecraft:overworld");
		List<NpcSummary> npcs = List.of(
				new NpcSummary("Granjero", true, "stopped", 0, 1, 0, "once", 1, "", position,
						"npcplayers.action.wait", 0),
				new NpcSummary("Nuevo", false, "stopped", 0, 0, 0, "once", 1, "", position,
						"npcplayers.action.wait", -1));
		ClientNpcState.loadForTest(listData(1, true, npcs, npcs), null, null, null);
		manager.refresh();
		context.runOnClient(client -> {
			ObjectSelectionList<?> list = findObjectList(client.gui.screen());
			if (list == null || list.getSelected() == null
					|| !"Nuevo".equals(list.getSelected().getNarration().getString())) {
				throw new AssertionError("El NPC nuevo no quedó seleccionado en el gestor");
			}
		});
		LOGGER.info("Gestor: el NPC nuevo queda seleccionado");
	}

	/** El motivo de la pausa manda sobre errores viejos y aparece al llegar el estado. */
	private void verifyManagerErrorPriority(ClientGameTestContext context) {
		loadState(5, true);
		context.setScreen(ManagerScreen::new);
		context.waitTicks(1);
		ManagerScreen manager = (ManagerScreen) context.computeOnClient(client -> client.gui.screen());
		manager.generalError = Component.literal("error viejo");
		loadStatePausedFirst();
		manager.refresh();
		Component shown = manager.displayedError();
		if (shown == null || !shown.getString().contains("avanzar")) {
			throw new AssertionError("No se muestra el motivo de la pausa: " + shown);
		}
		LOGGER.info("Gestor: el motivo de la pausa aparece al llegar el estado");
	}

	/** Flujo real: iniciar, pausar desde el servidor, reanudar, cancelar y desconectar. */
	private void verifyRealFlow(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		clearNpcs(singleplayer);
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(2);
		SavedPosition position = new SavedPosition(0.5, -60.0, 0.5, 0.0F, 0.0F, "minecraft:overworld");
		singleplayer.getServer().runOnServer(server -> NpcManager.get(server)
				.create(new NpcDefinition("RealUno", position, waitSequence(6000), null)));
		context.waitTicks(5);
		context.getInput().pressKey(NpcPlayersClient.openManagerKey());
		context.waitFor(client -> client.gui.screen() instanceof ManagerScreen, 40);
		context.waitTicks(5);

		clickManagerButton(context, "npcplayers.screen.manager.start");
		singleplayer.getServer().waitFor(server -> runnerState(server, "RealUno") == NpcRunState.RUNNING, 80);

		singleplayer.getServer().runOnServer(server ->
				ServerNetHandlers.control(NpcManager.get(server), "RealUno", "pause"));
		context.waitFor(client -> activeButton(client.gui.screen(),
				"npcplayers.screen.manager.resume") != null, 80);
		clickManagerButton(context, "npcplayers.screen.manager.resume");
		singleplayer.getServer().waitFor(server -> runnerState(server, "RealUno") == NpcRunState.RUNNING, 80);

		clickManagerButton(context, "npcplayers.screen.manager.cancel_run.short");
		singleplayer.getServer().waitFor(server -> runnerState(server, "RealUno") == NpcRunState.STOPPED, 80);

		clickManagerButton(context, "npcplayers.screen.manager.despawn");
		singleplayer.getServer().waitFor(server -> NpcManager.get(server).online("RealUno") == null, 80);
		clearNpcs(singleplayer);
		LOGGER.info("Gestor real: Iniciar, Reanudar, Cancelar y Desconectar envían su paquete");
	}

	/** R21: con el atajo cambiado a J, la N ya no abre el gestor y la J sí. */
	private void verifyRebindedKey(ClientGameTestContext context) {
		KeyMapping key = NpcPlayersClient.openManagerKey();
		context.runOnClient(client -> {
			client.gui.setScreen(null);
			key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_J));
			KeyMapping.resetMapping();
		});
		try {
			context.waitTicks(2);
			context.getInput().pressKey(InputConstants.KEY_N);
			context.waitTicks(10);
			if (context.computeOnClient(client -> client.gui.screen()) != null) {
				throw new AssertionError("Con el atajo en J, la N no debe abrir el gestor");
			}
			context.getInput().pressKey(InputConstants.KEY_J);
			context.waitFor(client -> client.gui.screen() instanceof ManagerScreen, 40);
		} finally {
			context.runOnClient(client -> {
				key.setKey(key.getDefaultKey());
				KeyMapping.resetMapping();
				client.gui.setScreen(null);
			});
		}
		context.waitTicks(2);
		LOGGER.info("Atajo cambiado: la N deja de abrir el gestor y la J lo abre");
	}

	/** Inventario: a distancia desde el gestor, cerca con clic derecho, y borrar suelta los objetos. */
	private void verifyInventoryAndDelete(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		clearNpcs(singleplayer);
		context.runOnClient(client -> client.gui.setScreen(null));
		// El NPC aparece a 2 bloques del jugador para que el modo cerca siga siendo válido
		singleplayer.getServer().runOnServer(server -> {
			ServerPlayer viewer = realPlayer(server);
			SavedPosition position = new SavedPosition(viewer.getX() + 2.0, viewer.getY(), viewer.getZ(), 90.0F, 0.0F,
					"minecraft:overworld");
			NpcManager manager = NpcManager.get(server);
			manager.create(new NpcDefinition("RealDos", position, waitSequence(6000), null));
			NpcPlayer npc = manager.spawn("RealDos", null).player();
			npc.getInventory().add(new ItemStack(Items.DIAMOND, 3));
			npc.getInventory().setItem(12, new ItemStack(Items.BREAD, 16));
			npc.getInventory().setItem(39, new ItemStack(Items.IRON_HELMET));
			npc.getInventory().setItem(40, new ItemStack(Items.SHIELD));
		});
		context.waitTicks(5);
		context.getInput().pressKey(NpcPlayersClient.openManagerKey());
		context.waitFor(client -> client.gui.screen() instanceof ManagerScreen, 40);
		context.waitTicks(5);
		clickManagerButton(context, "npcplayers.screen.manager.inventory");
		context.waitFor(client -> client.gui.screen() instanceof NpcInventoryScreen screen && screen.getMenu().isRemote(),
				80);
		context.waitTicks(3);
		screenshot(context, "inventario-distancia");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitFor(client -> client.gui.screen() == null, 40);

		singleplayer.getServer().runOnServer(server -> NpcInventoryMenu.open(realPlayer(server),
				NpcManager.get(server).online("RealDos"), false));
		context.waitFor(client -> client.gui.screen() instanceof NpcInventoryScreen screen && !screen.getMenu().isRemote(),
				80);
		context.waitTicks(3);
		screenshot(context, "inventario-cerca");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitFor(client -> client.gui.screen() == null, 40);

		context.getInput().pressKey(NpcPlayersClient.openManagerKey());
		context.waitFor(client -> client.gui.screen() instanceof ManagerScreen, 40);
		context.waitTicks(5);
		clickManagerButton(context, "npcplayers.screen.manager.delete");
		context.waitFor(client -> client.gui.screen() instanceof ConfirmDeleteScreen, 40);
		context.waitTicks(2);
		screenshot(context, "borrar-con-objetos");
		clickManagerButton(context, "npcplayers.screen.delete.confirm");
		singleplayer.getServer().waitFor(server -> NpcManager.get(server).store().get("RealDos") == null, 80);
		singleplayer.getServer().waitFor(server -> realPlayer(server).level().getEntitiesOfClass(ItemEntity.class,
				realPlayer(server).getBoundingBox().inflate(8.0)).size() >= 4, 80);
		context.runOnClient(client -> client.gui.setScreen(null));
		LOGGER.info("Inventario: se abre a distancia y cerca, y al borrar el NPC suelta sus objetos");
	}

	private static ServerPlayer realPlayer(net.minecraft.server.MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player instanceof NpcPlayer)) {
				return player;
			}
		}
		throw new IllegalStateException("No hay jugador real");
	}

	private void screenshot(ClientGameTestContext context, String name) {
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(SCREENSHOT_DIR));
	}

	private static NpcRunState runnerState(net.minecraft.server.MinecraftServer server, String name) {
		NpcManager manager = NpcManager.get(server);
		NpcPlayer npc = manager.online(name);
		return npc == null ? null : manager.runner(npc).state();
	}

	private static void clearNpcs(TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runOnServer(server -> {
			NpcManager manager = NpcManager.get(server);
			for (NpcDefinition definition : manager.store().all()) {
				manager.delete(definition.name());
			}
		});
	}

	private void clickManagerButton(ClientGameTestContext context, String key) {
		Screen screen = context.computeOnClient(client -> client.gui.screen());
		Button button = activeButton(screen, key);
		if (button == null) {
			throw new AssertionError("No se encontró el botón «" + key + "» activo en el gestor");
		}
		assertRoutesTo(screen, button, key);
		clickWidget(context, button);
		context.waitTicks(2);
	}

	private static Button activeButton(Screen screen, String key) {
		if (screen == null) {
			return null;
		}
		Button button = findButton(screen, Component.translatable(key).getString());
		return button != null && button.visible && button.active ? button : null;
	}

	// --- Ayudas de ratón y widgets ---------------------------------------------

	private void clickWidget(ClientGameTestContext context, GuiEventListener widget) {
		ScreenRectangle rectangle = widget.getRectangle();
		clickLogical(context, rectangle.left() + rectangle.width() / 2.0,
				rectangle.top() + rectangle.height() / 2.0);
	}

	private void clickListRow(ClientGameTestContext context, Screen screen, int index) {
		AbstractSelectionList<?> list = findSelectionList(screen);
		if (list == null || index >= list.children().size()) {
			throw new AssertionError("No existe la fila " + index + " del gestor");
		}
		GuiEventListener row = list.children().get(index);
		assertRoutesTo(screen, row, "fila " + index);
		clickWidget(context, row);
		context.waitTicks(1);
	}

	/** Arrastra el primer paso hasta debajo del cuarto: debe quedar en la posición 4 y seleccionado. */
	private void verifySequenceDrag(ClientGameTestContext context) {
		context.setScreen(() -> new SequenceEditorScreen(null, definition(), null, null));
		context.waitTicks(1);
		Screen screen = context.computeOnClient(client -> client.gui.screen());
		ContainerObjectSelectionList<?> list = findList(screen);
		if (list == null || list.children().size() < 5) {
			throw new AssertionError("El editor de secuencia debe tener al menos 5 pasos");
		}
		Sequence before = sequenceOf(screen);
		ScreenRectangle first = list.children().get(0).getRectangle();
		ScreenRectangle fourth = list.children().get(3).getRectangle();
		double x = first.left() + first.width() / 3.0;
		moveCursorLogical(context, x, first.top() + first.height() / 2.0);
		context.getInput().holdMouse(1);
		context.waitTick();
		moveCursorLogical(context, x, first.top() + first.height() / 2.0 + 6);
		moveCursorLogical(context, x, fourth.top() + fourth.height() * 0.8);
		context.getInput().releaseMouse(1);
		context.waitTick();
		Sequence after = sequenceOf(context.computeOnClient(client -> client.gui.screen()));
		if (after == null || !after.steps().get(3).equals(before.steps().get(0))
				|| !after.steps().get(0).equals(before.steps().get(1))) {
			throw new AssertionError("Arrastrar el paso 1 bajo el 4 no lo movió a la posición 4");
		}
		LOGGER.info("Secuencia: arrastrar un paso lo cambia de posición");
	}

	private void moveCursorLogical(ClientGameTestContext context, double x, double y) {
		double[] physical = context.computeOnClient(client -> new double[] {
				x * client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth(),
				y * client.getWindow().getScreenHeight() / client.getWindow().getGuiScaledHeight() });
		context.getInput().setCursorPos(physical[0], physical[1]);
		context.waitTick();
	}

	/** Mueve el cursor con la posición física que usa MouseHandler y pulsa el botón izquierdo. */
	private void clickLogical(ClientGameTestContext context, double x, double y) {
		double[] physical = context.computeOnClient(client -> new double[] {
				x * client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth(),
				y * client.getWindow().getScreenHeight() / client.getWindow().getGuiScaledHeight() });
		context.getInput().setCursorPos(physical[0], physical[1]);
		context.waitTick();
		context.getInput().pressMouse(1);
		context.waitTick();
	}

	/** Recorre la misma ruta que ContainerEventHandler.getChildAt hasta el widget objetivo. */
	private static void assertRoutesTo(Screen screen, GuiEventListener target, String label) {
		ScreenRectangle rectangle = target.getRectangle();
		double x = rectangle.left() + rectangle.width() / 2.0;
		double y = rectangle.top() + rectangle.height() / 2.0;
		GuiEventListener current = screen;
		for (int depth = 0; depth < 8; depth++) {
			if (!(current instanceof ContainerEventHandler container)) {
				break;
			}
			GuiEventListener child = container.getChildAt(x, y).orElse(null);
			if (child == null) {
				break;
			}
			if (child == target) {
				return;
			}
			current = child;
		}
		throw new AssertionError("El clic en «" + label + "» no llega al widget ("
				+ target.getClass().getSimpleName() + ")");
	}

	private static Button findButton(Screen screen, String text) {
		if (screen == null) {
			return null;
		}
		for (GuiEventListener child : screen.children()) {
			if (child instanceof Button button && button.getMessage().getString().equals(text)) {
				return button;
			}
		}
		// Los botones pueden llevar un símbolo delante o detrás («❚❚ Pausar», «Borrar…»)
		for (GuiEventListener child : screen.children()) {
			if (child instanceof Button button && button.getMessage().getString().contains(text)) {
				return button;
			}
		}
		return null;
	}

	private static ContainerObjectSelectionList<?> findList(Screen screen) {
		if (screen == null) {
			return null;
		}
		for (GuiEventListener child : screen.children()) {
			if (child instanceof ContainerObjectSelectionList<?> list) {
				return list;
			}
		}
		return null;
	}

	private static ObjectSelectionList<?> findObjectList(Screen screen) {
		if (screen == null) {
			return null;
		}
		for (GuiEventListener child : screen.children()) {
			if (child instanceof ObjectSelectionList<?> list) {
				return list;
			}
		}
		return null;
	}

	private static AbstractSelectionList<?> findSelectionList(Screen screen) {
		if (screen == null) {
			return null;
		}
		for (GuiEventListener child : screen.children()) {
			if (child instanceof AbstractSelectionList<?> list) {
				return list;
			}
		}
		return null;
	}

	private static boolean insideList(AbstractSelectionList<?> list, GuiEventListener widget) {
		ScreenRectangle rectangle = widget.getRectangle();
		double x = rectangle.left() + rectangle.width() / 2.0;
		double y = rectangle.top() + rectangle.height() / 2.0;
		return list.getRectangle().containsPoint((int) x, (int) y);
	}

	private static List<GuiEventListener> findCards(Screen screen) {
		List<GuiEventListener> cards = new ArrayList<>();
		ContainerObjectSelectionList<?> list = findList(screen);
		if (list == null) {
			return cards;
		}
		for (Object raw : list.children()) {
			if (raw instanceof ContainerEventHandler row) {
				cards.addAll(row.children());
			}
		}
		return cards;
	}

	private static Sequence sequenceOf(Screen screen) {
		if (!(screen instanceof SequenceEditorScreen)) {
			return null;
		}
		try {
			Field field = SequenceEditorScreen.class.getDeclaredField("sequence");
			field.setAccessible(true);
			return (Sequence) field.get(screen);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("No se pudo leer la secuencia del editor", e);
		}
	}

	private static void loadManagerState(String state) {
		switch (state) {
			case "paused" -> loadStatePausedFirst();
			case "stopped" -> loadStateStoppedFirst();
			case "offline" -> loadStateOfflineFirst();
			default -> loadState(5, true);
		}
	}

	// --- Tamaños y capturas -----------------------------------------------------

	private void applySize(ClientGameTestContext context, int windowWidth, int windowHeight, int guiScale,
			int logicalWidth, int logicalHeight, String suffix) {
		context.getInput().resizeWindow(windowWidth, windowHeight);
		context.waitTicks(2);
		context.runOnClient(client -> {
			client.options.guiScale().set(guiScale);
			client.resizeGui();
		});
		context.waitFor(client -> client.getWindow().getGuiScaledWidth() == logicalWidth
				&& client.getWindow().getGuiScaledHeight() == logicalHeight, 40);
		context.runOnClient(client -> {
			int width = client.getWindow().getGuiScaledWidth();
			int height = client.getWindow().getGuiScaledHeight();
			LOGGER.info("Capturas {}: ventana {}x{} escala {} → lógico {}x{}", suffix, windowWidth, windowHeight,
					guiScale, width, height);
			if (width != logicalWidth || height != logicalHeight) {
				throw new AssertionError("Tamaño lógico inesperado para " + suffix + ": " + width + "x" + height);
			}
		});
		captureAll(context, suffix);
		verifyManagerPanelBounds(context);
		verifyEditScreenNoteAndHints(context);
	}

	/** Capturas del gestor con la escala automática de una ventana grande (entra en modo compacto). */
	private void captureManagerAtAutoSize(ClientGameTestContext context, int windowWidth, int windowHeight,
			int logicalWidth, int logicalHeight, String suffix) {
		context.getInput().resizeWindow(windowWidth, windowHeight);
		context.waitTicks(2);
		context.runOnClient(client -> {
			client.options.guiScale().set(0);
			client.resizeGui();
		});
		context.waitTicks(5);
		context.runOnClient(client -> {
			int width = client.getWindow().getGuiScaledWidth();
			int height = client.getWindow().getGuiScaledHeight();
			LOGGER.info("Capturas {}: ventana {}x{} (real {}x{}) escala automática → lógico {}x{} (esperado {}x{})",
					suffix, windowWidth, windowHeight, client.getWindow().getScreenWidth(),
					client.getWindow().getScreenHeight(), width, height, logicalWidth, logicalHeight);
			if (width > 480 || height > 320) {
				throw new AssertionError("La ventana automática no entró en modo compacto: " + width + "x" + height);
			}
		});

		loadState(5, true);
		capture(context, "gestor" + suffix, ManagerScreen::new);
		capture(context, "gestor-largo" + suffix, ManagerScreen::new,
				screen -> ((ManagerScreen) screen).selectNpc(LONG_NAME));
		loadStatePausedFirst();
		capture(context, "gestor-pausa" + suffix, ManagerScreen::new);
		verifyManagerPanelBounds(context);
		verifyEditScreenNoteAndHints(context);
	}

	private void applyClickSize(ClientGameTestContext context, int windowWidth, int windowHeight, int guiScale,
			String suffix) {
		context.getInput().resizeWindow(windowWidth, windowHeight);
		context.waitTicks(2);
		context.runOnClient(client -> {
			client.options.guiScale().set(guiScale);
			client.resizeGui();
		});
		context.waitTicks(5);
		context.runOnClient(client -> LOGGER.info("Clics {}: ventana {}x{} escala {} → lógico {}x{}", suffix,
				windowWidth, windowHeight, guiScale, client.getWindow().getGuiScaledWidth(),
				client.getWindow().getGuiScaledHeight()));
	}

	private static void clearOldScreenshots() {
		if (!Files.isDirectory(SCREENSHOT_DIR)) {
			return;
		}
		try (var files = Files.list(SCREENSHOT_DIR)) {
			files.filter(path -> path.toString().endsWith(".png")).forEach(path -> {
				try {
					Files.deleteIfExists(path);
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			});
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private void captureAll(ClientGameTestContext context, String suffix) {
		NpcDefinition granjero = definition();
		NpcSummary granjeroSummary = granjeroSummary(13);
		loadState(5, true);

		capture(context, "gestor" + suffix, ManagerScreen::new);
		capture(context, "gestor-largo" + suffix, ManagerScreen::new,
				screen -> ((ManagerScreen) screen).selectNpc(LONG_NAME));

		loadStateOne();
		capture(context, "gestor-uno" + suffix, ManagerScreen::new);

		loadStateEmpty();
		capture(context, "gestor-vacio" + suffix, ManagerScreen::new);

		loadStatePausedFirst();
		capture(context, "gestor-pausa" + suffix, ManagerScreen::new);

		loadState(5, true);
		capture(context, "sin-permiso" + suffix, NoPermissionScreen::new);
		capture(context, "editar" + suffix, () -> new NpcEditScreen(null, granjero));
		capture(context, "nuevo" + suffix, () -> new NpcEditScreen(null, null));
		capture(context, "editar-errores" + suffix, () -> new NpcEditScreen(null, invalidDefinition()));
		capture(context, "aparecer" + suffix, () -> new SpawnDialogScreen(null, granjeroSummary));

		loadState(20, true);
		capture(context, "aparecer-lleno" + suffix, () -> new SpawnDialogScreen(null, granjeroSummary));

		loadState(5, true);
		capture(context, "borrar" + suffix, () -> new ConfirmDeleteScreen(null, granjeroSummary));
		capture(context, "secuencia" + suffix, () -> new SequenceEditorScreen(null, granjero, null, null));
		capture(context, "secuencia-en-marcha" + suffix,
				() -> new SequenceEditorScreen(null, granjero, granjeroSummary, null));
		capture(context, "anadir-paso" + suffix, () -> new AddStepScreen(null, 3, step -> {
		}));
		capture(context, "anadir-paso-vacio" + suffix, () -> new AddStepScreen(null, -1, step -> {
		}));
		capture(context, "parametros-mover" + suffix, () -> new StepParamsScreen(null, action("move"), moveParams(),
				params -> {
				}, 7));
		capture(context, "parametros-mover-coordenada" + suffix,
				() -> new StepParamsScreen(null, action("move"), moveCoordinateParams(), params -> {
				}, 4));
		capture(context, "parametros-clic" + suffix, () -> new StepParamsScreen(null, action("click"), clickParams(),
				params -> {
				}, 3));
		// Una captura por variante de cada acción, para comparar la colocación de campos
		for (String[] variant : new String[][] { { "look", "target", "angle" }, { "look", "target", "turn" },
				{ "look", "target", "block" }, { "look", "target", "entity" }, { "click", "frequency", "continuous" },
				{ "click", "frequency", "interval" }, { "inventory", "op", "drop" }, { "inventory", "op", "move" }, { "inventory", "op", "hold" },
				{ "pose", "op", "sneak" },
				{ "chat", "kind", "message" }, { "wait", null, null } }) {
			NpcAction variantAction = action(variant[0]);
			JsonObject variantParams = variantAction.defaultParams().deepCopy();
			if (variant[1] != null) {
				variantParams.addProperty(variant[1], variant[2]);
			}
			capture(context, "parametros-" + variant[0] + (variant[2] == null ? "" : "-" + variant[2]) + suffix,
					() -> new StepParamsScreen(null, variantAction, variantParams, params -> {
					}, 2));
		}

		String json = NpcJson.toJson(granjero).toString();
		ClientNpcState.loadForTest(listData(5, true, List.of(granjeroSummary), List.of()), null,
				new TemplateView("Granjero", SAMPLE_TEMPLATE), null);
		capture(context, "exportar" + suffix, () -> new ExportScreen(null, "Granjero"));

		loadState(5, true);
		capture(context, "importar" + suffix, () -> new ImportScreen(null));
		capture(context, "importar-valido" + suffix, () -> {
			ImportScreen screen = new ImportScreen(null);
			ClientNpcState.loadForTest(listData(5, true, List.of(granjeroSummary), List.of()), null, null, null);
			return screen;
		}, screen -> ((ImportScreen) screen).applyTestState(SAMPLE_TEMPLATE,
				new ImportPreviewView(true, "", json, List.of(), "Granjero2")));

		loadState(5, true);
		capture(context, "configuracion" + suffix, () -> new ConfigScreen(null));
		loadState(5, false);
		capture(context, "configuracion-no-op" + suffix, () -> new ConfigScreen(null));
	}

	private void capture(ClientGameTestContext context, String name, Supplier<Screen> supplier) {
		capture(context, name, supplier, null);
	}

	private void capture(ClientGameTestContext context, String name, Supplier<Screen> supplier,
			java.util.function.Consumer<Screen> afterOpen) {
		context.setScreen(supplier);
		context.waitTicks(2);
		if (afterOpen != null) {
			context.runOnClient(client -> {
				Screen screen = client.gui.screen();
				if (screen != null) {
					afterOpen.accept(screen);
				}
			});
			context.waitTicks(2);
		}
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix()
				.withDestinationDir(SCREENSHOT_DIR));
	}

	// --- Estados de prueba ------------------------------------------------------

	private static void loadState(int players, boolean isOp) {
		SavedPosition farmer = new SavedPosition(120.5, 64.0, -340.5, 90.0F, 0.0F, "minecraft:overworld");
		SavedPosition miner = new SavedPosition(-52.0, 71.0, 210.0, 180.0F, 0.0F, "minecraft:overworld");
		SavedPosition fisher = new SavedPosition(15.0, 63.0, -8.0, 45.0F, 0.0F, "minecraft:overworld");
		SavedPosition guard = new SavedPosition(-52.0, 71.0, 210.0, 180.0F, 0.0F, "minecraft:overworld");
		List<NpcSummary> npcs = List.of(
				new NpcSummary("Granjero", true, "running", 2, 8, 13, "forever", 1, "", farmer,
						"npcplayers.action.click", 4),
				new NpcSummary("Minero", true, "paused", 4, 12, 3, "times", 3, "npcplayers.error.run.stuck", miner,
						"npcplayers.action.move", 3),
				new NpcSummary("Pescador", true, "stopped", 0, 5, 0, "once", 1, "", fisher,
						"npcplayers.action.wait", 0),
				new NpcSummary("Guardia", false, "stopped", 0, 5, 0, "once", 1, "", guard,
						"npcplayers.action.look", -1),
				new NpcSummary(LONG_NAME, false, "stopped", 0, 3, 0, "once", 1, "", guard,
						"npcplayers.action.wait", -1));
		ClientNpcState.loadForTest(listData(players, isOp, npcs, npcs), null, null, null);
	}

	private static void loadStatePausedFirst() {
		SavedPosition miner = new SavedPosition(-52.0, 71.0, 210.0, 180.0F, 0.0F, "minecraft:overworld");
		List<NpcSummary> npcs = List.of(
				new NpcSummary("Minero", true, "paused", 4, 12, 3, "times", 3, "npcplayers.error.run.stuck", miner,
						"npcplayers.action.move", 3));
		ClientNpcState.loadForTest(listData(5, true, npcs, npcs), null, null, null);
	}

	private static void loadStateStoppedFirst() {
		SavedPosition fisher = new SavedPosition(15.0, 63.0, -8.0, 45.0F, 0.0F, "minecraft:overworld");
		List<NpcSummary> npcs = List.of(
				new NpcSummary("Pescador", true, "stopped", 0, 5, 0, "once", 1, "", fisher,
						"npcplayers.action.wait", 0));
		ClientNpcState.loadForTest(listData(5, true, npcs, npcs), null, null, null);
	}

	private static void loadStateOfflineFirst() {
		SavedPosition guard = new SavedPosition(-52.0, 71.0, 210.0, 180.0F, 0.0F, "minecraft:overworld");
		List<NpcSummary> npcs = List.of(
				new NpcSummary("Guardia", false, "stopped", 0, 5, 0, "once", 1, "", guard,
						"npcplayers.action.look", -1));
		ClientNpcState.loadForTest(listData(5, true, npcs, npcs), null, null, null);
	}

	private static void loadStateOne() {
		SavedPosition farmer = new SavedPosition(120.5, 64.0, -340.5, 90.0F, 0.0F, "minecraft:overworld");
		List<NpcSummary> npcs = List.of(new NpcSummary("Granjero", true, "stopped", 0, 1, 0, "once", 1, "",
				farmer, "npcplayers.action.wait", 0));
		ClientNpcState.loadForTest(listData(1, true, npcs, npcs), null, null, null);
	}

	private static void loadStateEmpty() {
		ClientNpcState.loadForTest(listData(0, true, List.of(), List.of()), null, null, null);
	}

	private static NpcListData listData(int players, boolean isOp, List<NpcSummary> npcs,
			List<NpcSummary> ignored) {
		return new NpcListData(new ConfigView(true, "[NPC]", "gold"), isOp, 20, players, npcs);
	}

	private static NpcSummary granjeroSummary(int slots) {
		SavedPosition farmer = new SavedPosition(120.5, 64.0, -340.5, 90.0F, 0.0F, "minecraft:overworld");
		return new NpcSummary("Granjero", true, "running", 2, 8, 14, "forever", 1, "", farmer,
				"npcplayers.action.click", slots);
	}

	private static Sequence waitSequence(int ticks) {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", ticks);
		return new Sequence(RepeatMode.ONCE, 1, List.of(
				new Step(Identifier.fromNamespaceAndPath("npcplayers", "wait"), params)));
	}

	private static NpcDefinition definition() {
		return new NpcDefinition("Granjero",
				new SavedPosition(120.5, 64.0, -340.5, 90.0F, 0.0F, "minecraft:overworld"),
				new Sequence(RepeatMode.FOREVER, 1, List.of(
						step("move", moveParams()),
						step("look", lookParams()),
						step("click", breakParams()),
						step("inventory", inventoryParams()),
						step("click", breakParams()),
						step("wait", waitParams()),
						step("move", moveParams()),
						step("chat", chatParams()))), null);
	}

	private static NpcDefinition invalidDefinition() {
		return new NpcDefinition("Mi NPC!",
				new SavedPosition(12.0, 400.0, -340.0, 90.0F, 0.0F, "mundo_borrado"),
				Sequence.empty(), null);
	}

	private static Step step(String path, JsonObject params) {
		return new Step(Identifier.fromNamespaceAndPath("npcplayers", path), params);
	}

	private static NpcAction action(String path) {
		return ActionRegistry.get(Identifier.fromNamespaceAndPath("npcplayers", path));
	}

	private static JsonObject moveParams() {
		JsonObject params = new JsonObject();
		params.addProperty("mode", "blocks");
		params.addProperty("blocks", 6.0);
		params.addProperty("direction", "east");
		params.addProperty("gait", "sprint");
		params.addProperty("jump", true);
		return params;
	}

	private static JsonObject moveCoordinateParams() {
		JsonObject params = new JsonObject();
		params.addProperty("mode", "coordinate");
		params.addProperty("x", 124.5);
		params.addProperty("y", 64.0);
		params.addProperty("z", -341.0);
		params.addProperty("gait", "walk");
		params.addProperty("jump", false);
		return params;
	}

	private static JsonObject lookParams() {
		JsonObject params = new JsonObject();
		params.addProperty("target", "block");
		params.addProperty("x", 124);
		params.addProperty("y", 63);
		params.addProperty("z", -341);
		return params;
	}

	private static JsonObject breakParams() {
		JsonObject params = new JsonObject();
		params.addProperty("button", "attack");
		params.addProperty("frequency", "until_broken");
		return params;
	}

	private static JsonObject inventoryParams() {
		JsonObject params = new JsonObject();
		params.addProperty("op", "select_slot");
		params.addProperty("slot", 2);
		return params;
	}

	private static JsonObject waitParams() {
		JsonObject params = new JsonObject();
		params.addProperty("ticks", 40);
		return params;
	}

	private static JsonObject clickParams() {
		JsonObject params = new JsonObject();
		params.addProperty("button", "use");
		params.addProperty("frequency", "interval");
		params.addProperty("interval", 20);
		params.addProperty("durationTicks", 200);
		return params;
	}

	private static JsonObject chatParams() {
		JsonObject params = new JsonObject();
		params.addProperty("kind", "message");
		params.addProperty("text", "Cosecha lista");
		return params;
	}
}
