package com.pey.npcplayers.client.screen;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.ConfigView;
import com.pey.npcplayers.client.net.ClientNpcState.ImportPreviewView;
import com.pey.npcplayers.client.net.ClientNpcState.NpcListData;
import com.pey.npcplayers.client.net.ClientNpcState.NpcSummary;
import com.pey.npcplayers.client.net.ClientNpcState.TemplateView;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.store.NpcJson;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Capturas automáticas de todas las pantallas para revisar el diseño sin abrir el juego. */
public final class NpcScreensClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("npcplayers-gametest");
	private static final String SAMPLE_TEMPLATE = "npcplantilla:v1:eyJub21icmUiOiJHcmFuamVybyIsInBvc2ljaW9uIjpbMTIwLjUsNjQsLTM0MC41LDkwLDAsIm92ZXJ3b3JsZCJdLCJyZXBldGlyIjoic2llbXByZSIsInBhc29zIjpbXX0=";
	private static final java.nio.file.Path SCREENSHOT_DIR = FabricLoader.getInstance().getGameDir().toAbsolutePath()
			.getParent().getParent().resolve("screenshots").resolve("client");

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

			applySize(context, 960, 720, 3, 320, 240, "-320");
			applySize(context, 960, 540, 2, 480, 270, "-480");
			applySize(context, 1024, 560, 2, 512, 280, "-512");
			verifyAddStepRightCardClicks(context);
		}
	}

	/** Comprueba que las tarjetas de la columna derecha abren los parámetros del paso. */
	private void verifyAddStepRightCardClicks(ClientGameTestContext context) {
		context.setScreen(() -> new AddStepScreen(null, 3, step -> {
		}));
		context.waitTicks(2);
		context.runOnClient(client -> {
			Screen screen = client.gui.screen();
			if (screen == null) {
				throw new AssertionError("No hay pantalla de Añadir paso");
			}
			GuiEventListener target = null;
			for (GuiEventListener child : screen.children()) {
				if (child instanceof ContainerObjectSelectionList<?> list) {
					for (Object raw : list.children()) {
						if (raw instanceof ContainerEventHandler row && row.children().size() > 1) {
							target = row.children().getLast();
							break;
						}
					}
				}
			}
			if (target == null) {
				throw new AssertionError("No se encontró una tarjeta de la columna derecha");
			}
			ScreenRectangle rectangle = target.getRectangle();
			client.gui.screen().mouseClicked(new MouseButtonEvent(
					rectangle.left() + rectangle.width() / 2.0, rectangle.top() + rectangle.height() / 2.0,
					new MouseButtonInfo(1, 0)), false);
			if (!(client.gui.screen() instanceof StepParamsScreen)) {
				throw new AssertionError("La tarjeta derecha no abrió los parámetros del paso");
			}
			LOGGER.info("Comprobado: la tarjeta derecha de Añadir paso abre los parámetros");
		});
	}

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

		loadStateOne();
		capture(context, "gestor-uno" + suffix, ManagerScreen::new);

		loadStateEmpty();
		capture(context, "gestor-vacio" + suffix, ManagerScreen::new);

		loadState(5, true);
		capture(context, "sin-permiso" + suffix, NoPermissionScreen::new);
		capture(context, "editar" + suffix, () -> new NpcEditScreen(null, granjero));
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

	private void capture(ClientGameTestContext context, String name, java.util.function.Supplier<Screen> supplier) {
		capture(context, name, supplier, null);
	}

	private void capture(ClientGameTestContext context, String name, java.util.function.Supplier<Screen> supplier,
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

	private static void loadState(int players, boolean isOp) {
		SavedPosition farmer = new SavedPosition(120.5, 64.0, -340.5, 90.0F, 0.0F, "minecraft:overworld");
		SavedPosition miner = new SavedPosition(-52.0, 71.0, 210.0, 180.0F, 0.0F, "minecraft:overworld");
		SavedPosition fisher = new SavedPosition(15.0, 63.0, -8.0, 45.0F, 0.0F, "minecraft:overworld");
		SavedPosition guard = new SavedPosition(-52.0, 71.0, 210.0, 180.0F, 0.0F, "minecraft:overworld");
		List<NpcSummary> npcs = List.of(
				new NpcSummary("Granjero", true, "running", 2, 8, 13, "forever", 1, "", farmer,
						"npcplayers.action.block", 4),
				new NpcSummary("Minero", true, "paused", 4, 12, 3, "times", 3, "npcplayers.error.run.stuck", miner,
						"npcplayers.action.move", 3),
				new NpcSummary("Pescador", true, "stopped", 0, 5, 0, "once", 1, "", fisher,
						"npcplayers.action.wait", 0),
				new NpcSummary("Guardia", false, "stopped", 0, 5, 0, "once", 1, "", guard,
						"npcplayers.action.look", -1));
		ClientNpcState.loadForTest(listData(players, isOp, npcs, npcs), null, null, null);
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
				"npcplayers.action.block", slots);
	}

	private static NpcDefinition definition() {
		return new NpcDefinition("Granjero",
				new SavedPosition(120.5, 64.0, -340.5, 90.0F, 0.0F, "minecraft:overworld"),
				new Sequence(RepeatMode.FOREVER, 1, List.of(
						step("move", moveParams()),
						step("look", lookParams()),
						step("block", blockParams()),
						step("inventory", inventoryParams()),
						step("block", blockParams()),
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

	private static JsonObject blockParams() {
		JsonObject params = new JsonObject();
		params.addProperty("op", "break");
		params.addProperty("x", 124);
		params.addProperty("y", 63);
		params.addProperty("z", -341);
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
