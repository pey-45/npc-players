package com.pey.npcplayers.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pey.npcplayers.menu.NpcInventoryMenu;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcRunState;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.npc.Permissions;
import com.pey.npcplayers.npc.SpawnResult;
import com.pey.npcplayers.run.SequenceRunner;
import com.pey.npcplayers.store.ModConfig;
import com.pey.npcplayers.store.NpcJson;
import com.pey.npcplayers.store.TemplateCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Manejadores C2S en el servidor y lógica reutilizable sin red para las pruebas. */
public final class ServerNetHandlers {
	private static final Logger LOGGER = LoggerFactory.getLogger("npcplayers");
	private static final int MAX_ERRORS = 32;

	private ServerNetHandlers() {
	}

	public static void register() {
		ServerPlayNetworking.registerGlobalReceiver(OpenManagerC2S.TYPE,
				(payload, context) -> openManager(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(CloseManagerC2S.TYPE,
				(payload, context) -> closeManager(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(RequestDetailC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (requireUse(player, payload.requestId())) {
				requestDetail(player, payload.requestId(), payload.name());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(SaveNpcC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!requireUse(player, payload.requestId())) {
				return;
			}
			String originalName = payload.originalName().isEmpty() ? null : payload.originalName();
			List<FieldError> errors = saveNpc(manager(player), player.getUUID(), originalName,
					payload.definitionJson());
			sendResult(player, payload.requestId(), errors);
			if (errors.isEmpty()) {
				broadcast(player.level().getServer());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(DeleteNpcC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!requireUse(player, payload.requestId())) {
				return;
			}
			runChange(player, payload.requestId(), deleteNpc(manager(player), payload.name()));
		});
		ServerPlayNetworking.registerGlobalReceiver(SpawnNpcC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!requireUse(player, payload.requestId())) {
				return;
			}
			runChange(player, payload.requestId(),
					spawnNpc(manager(player), player, payload.name(), payload.atPlayer()));
		});
		ServerPlayNetworking.registerGlobalReceiver(DespawnNpcC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!requireUse(player, payload.requestId())) {
				return;
			}
			LOGGER.debug("Desconectar «{}» pedido por {}", payload.name(), player.getPlainTextName());
			runChange(player, payload.requestId(), despawnNpc(manager(player), payload.name()));
		});
		ServerPlayNetworking.registerGlobalReceiver(ControlC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!requireUse(player, payload.requestId())) {
				return;
			}
			LOGGER.debug("Control «{}» sobre «{}» pedido por {}", payload.op(), payload.name(),
					player.getPlainTextName());
			runChange(player, payload.requestId(),
					control(manager(player), payload.name(), payload.op(), payload.sequence()));
		});
		ServerPlayNetworking.registerGlobalReceiver(SequenceOpC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (requireUse(player, payload.requestId())) {
				runChange(player, payload.requestId(), sequenceOp(manager(player), payload.npc(), payload.op(),
						payload.sequence(), payload.arg()));
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(SaveSequenceC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (requireUse(player, payload.requestId())) {
				runChange(player, payload.requestId(), saveSequence(manager(player), payload.npc(), payload.sequence(),
						payload.sequenceJson()));
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(RequestSequenceC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (requireUse(player, payload.requestId())) {
				requestSequence(player, payload.requestId(), payload.npc(), payload.sequence());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(OpenInventoryC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!requireUse(player, payload.requestId())) {
				return;
			}
			sendResult(player, payload.requestId(), openInventory(manager(player), player, payload.name()));
		});
		ServerPlayNetworking.registerGlobalReceiver(ExportC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!requireUse(player, payload.requestId())) {
				return;
			}
			export(player, payload.requestId(), payload.name());
		});
		ServerPlayNetworking.registerGlobalReceiver(ImportPreviewC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (requireUse(player, payload.requestId())) {
				String json = importPreviewJson(payload.text());
				sendLarge(player, payload.requestId(), new ImportPreviewS2C(json), json);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(ImportC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!requireUse(player, payload.requestId())) {
				return;
			}
			String newName = payload.newName().isBlank() ? null : payload.newName();
			runChange(player, payload.requestId(),
					importNpc(manager(player), player.getUUID(), payload.text(), newName));
		});
		ServerPlayNetworking.registerGlobalReceiver(DuplicateC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!requireUse(player, payload.requestId())) {
				return;
			}
			runChange(player, payload.requestId(),
					duplicate(manager(player), payload.name(), payload.newName()));
		});
		ServerPlayNetworking.registerGlobalReceiver(SaveConfigC2S.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (requireOp(player, payload.requestId())) {
				runChange(player, payload.requestId(), saveConfig(manager(player), payload.configJson()));
			}
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ManagerViewers viewers = ManagerViewers.find(server);
			if (viewers != null) {
				viewers.tick();
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ManagerViewers viewers = ManagerViewers.find(server);
			if (viewers != null) {
				viewers.close(handler.player);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(ManagerViewers::remove);
	}

	// --- C2S --------------------------------------------------------------------

	private static void openManager(ServerPlayer player) {
		// Un cliente con una versión anterior no entiende los paquetes actuales y perdería la conexión
		if (!ServerPlayNetworking.canSend(player, SequenceS2C.TYPE)) {
			player.sendSystemMessage(Component.translatableWithFallback("npcplayers.error.client_version",
					"Tu versión de NPC Players no coincide con la del servidor. Actualiza el mod en tu juego."));
			return;
		}
		ManagerViewers viewers = ManagerViewers.get(player.level().getServer());
		if (Permissions.canUse(player)) {
			viewers.open(player);
		} else {
			viewers.deny(player);
		}
	}

	private static void closeManager(ServerPlayer player) {
		ManagerViewers viewers = ManagerViewers.find(player.level().getServer());
		if (viewers != null) {
			viewers.close(player);
		}
	}

	private static void requestDetail(ServerPlayer player, String requestId, String name) {
		NpcManager manager = manager(player);
		String definitionJson = detailJson(manager, name);
		if (definitionJson == null) {
			sendResult(player, requestId, error("npcplayers.error.npc_not_found"));
			return;
		}
		send(player, new NpcDetailS2C(definitionJson));
	}

	private static void requestSequence(ServerPlayer player, String requestId, String npc, String sequence) {
		NpcManager manager = manager(player);
		NpcDefinition definition = manager.store().get(npc);
		String json = sequenceJson(manager, npc, sequence);
		if (definition == null || json == null) {
			sendResult(player, requestId, error(definition == null
					? "npcplayers.error.npc_not_found" : "npcplayers.error.sequence.not_found"));
			return;
		}
		String unavailable = unavailableStepsJson(manager, npc, sequence);
		sendLarge(player, requestId, new SequenceS2C(requestId, definition.name(), json, unavailable), json,
				unavailable);
	}

	private static void export(ServerPlayer player, String requestId, String name) {
		NpcDefinition definition = manager(player).store().get(name);
		if (definition == null) {
			sendResult(player, requestId, error("npcplayers.error.npc_not_found"));
			return;
		}
		String template = TemplateCodec.encode(definition);
		sendLarge(player, requestId, new TemplateS2C(definition.name(), template), template);
	}

	private static void runChange(ServerPlayer player, String requestId, List<FieldError> errors) {
		sendResult(player, requestId, errors);
		if (errors.isEmpty()) {
			broadcast(player.level().getServer());
		}
	}

	private static void broadcast(MinecraftServer server) {
		ManagerViewers viewers = ManagerViewers.find(server);
		if (viewers != null) {
			viewers.broadcast();
		}
	}

	private static boolean requireUse(ServerPlayer player, String requestId) {
		if (Permissions.canUse(player)) {
			return true;
		}
		sendResult(player, requestId, error("npcplayers.error.no_permission"));
		return false;
	}

	private static boolean requireOp(ServerPlayer player, String requestId) {
		if (Permissions.isOp(player)) {
			return true;
		}
		sendResult(player, requestId, error("npcplayers.error.no_permission"));
		return false;
	}

	private static NpcManager manager(ServerPlayer player) {
		return NpcManager.get(player.level().getServer());
	}

	// --- Lógica de las operaciones (probada sin red) ----------------------------

	public static List<FieldError> saveNpc(NpcManager manager, @Nullable UUID owner, @Nullable String originalName,
			String definitionJson) {
		NpcDefinition parsed;
		try {
			JsonElement root = JsonParser.parseString(definitionJson);
			if (!root.isJsonObject()) {
				return error("npcplayers.error.json");
			}
			parsed = NpcJson.fromJson(root.getAsJsonObject());
		} catch (RuntimeException e) {
			return error("npcplayers.error.json");
		}

		NpcDefinition existing = originalName == null ? null : manager.store().get(originalName);
		if (originalName != null && existing == null) {
			return error("npcplayers.error.npc_not_found");
		}
		if (existing != null) {
			SequenceRunner runner = manager.runner(existing.name());
			if (runner != null && runner.state() == NpcRunState.RUNNING) {
				return List.of(new FieldError("sequence", "npcplayers.error.run.pause_first"));
			}
		}

		// Las secuencias no se guardan por aquí: se conservan las que ya tenga y se ignoran las que lleguen
		NpcDefinition definition = new NpcDefinition(parsed.name(), parsed.position(),
				existing != null ? existing.sequences() : List.of(), existing != null ? existing.selected() : "",
				existing != null ? existing.owner() : owner);
		List<FieldError> errors = new ArrayList<>(manager.validateOnServer(
				existing == null ? null : existing.name(), definition.withSequences(List.of(), "")));
		if (!errors.isEmpty()) {
			return errors;
		}
		String failure = existing == null ? manager.create(definition) : manager.update(existing.name(), definition);
		return failure == null ? List.of() : error(failure);
	}

	public static List<FieldError> deleteNpc(NpcManager manager, String name) {
		String failure = manager.delete(name);
		return failure == null ? List.of() : error(failure);
	}

	public static List<FieldError> spawnNpc(NpcManager manager, @Nullable ServerPlayer asker, String name,
			boolean atPlayer) {
		SavedPosition at = null;
		if (atPlayer) {
			if (asker == null) {
				return error("npcplayers.error.player_only");
			}
			at = positionOf(asker);
		}
		SpawnResult result = manager.spawn(name, at);
		return result.success() ? List.of() : error(result.errorKey());
	}

	public static List<FieldError> despawnNpc(NpcManager manager, String name) {
		return manager.despawn(name) ? List.of() : error("npcplayers.error.npc_not_online");
	}

	public static List<FieldError> control(NpcManager manager, String name, String op) {
		return control(manager, name, op, "");
	}

	/** {@code sequence} solo lo usa «start»; vacío es la elegida. */
	public static List<FieldError> control(NpcManager manager, String name, String op, String sequence) {
		String failure;
		switch (op) {
			case "start" -> {
				NpcDefinition definition = manager.store().get(name);
				if (definition == null) {
					return error("npcplayers.error.npc_not_found");
				}
				// Se comprueba antes para no hacer aparecer al NPC si la secuencia no se puede iniciar
				String invalid = manager.checkStart(definition.name(), sequence);
				if (invalid != null) {
					return error(invalid);
				}
				if (manager.online(definition.name()) == null) {
					SpawnResult spawned = manager.spawn(definition.name(), null);
					if (!spawned.success()) {
						return error(spawned.errorKey());
					}
				}
				failure = manager.startRun(definition.name(), sequence);
			}
			case "pause" -> failure = manager.pauseRun(name);
			case "resume" -> failure = manager.resumeRun(name);
			case "skip" -> failure = manager.skipRun(name);
			case "cancel" -> failure = manager.cancelRun(name);
			default -> failure = "npcplayers.error.control";
		}
		return failure == null ? List.of() : error(failure);
	}

	/** Crear, renombrar, duplicar, borrar o elegir; {@code arg} es el nombre nuevo al renombrar o duplicar. */
	public static List<FieldError> sequenceOp(NpcManager manager, String npc, String op, String sequence, String arg) {
		String failure = switch (op) {
			case "create" -> manager.createSequence(npc, sequence);
			case "rename" -> manager.renameSequence(npc, sequence, arg);
			case "duplicate" -> manager.duplicateSequence(npc, sequence, arg);
			case "delete" -> manager.deleteSequence(npc, sequence);
			case "select" -> manager.selectSequence(npc, sequence);
			default -> "npcplayers.error.control";
		};
		if (failure == null) {
			return List.of();
		}
		// Los errores de nombre van al campo del nombre
		return failure.startsWith("npcplayers.error.sequence.name_")
				? List.of(new FieldError("name", failure)) : error(failure);
	}

	public static List<FieldError> saveSequence(NpcManager manager, String npc, String sequence, String sequenceJson) {
		Sequence content;
		try {
			JsonElement root = JsonParser.parseString(sequenceJson);
			// Sin lista de pasos no se guarda nada: borraría los que hay
			if (!root.isJsonObject() || root.getAsJsonObject().get("steps") == null
					|| !root.getAsJsonObject().get("steps").isJsonArray()) {
				return error("npcplayers.error.json");
			}
			content = NpcJson.sequenceFromJson(root.getAsJsonObject());
		} catch (RuntimeException e) {
			return error("npcplayers.error.json");
		}
		return manager.saveSequence(npc, sequence, content);
	}

	public static List<FieldError> openInventory(NpcManager manager, ServerPlayer player, String name) {
		NpcPlayer npc = manager.online(name);
		if (npc == null) {
			return error("npcplayers.error.npc_offline");
		}
		NpcInventoryMenu.open(player, npc, true);
		return List.of();
	}

	public static List<FieldError> importNpc(NpcManager manager, @Nullable UUID owner, String text,
			@Nullable String newName) {
		TemplateCodec.DecodeResult decoded = TemplateCodec.decode(text);
		if (!decoded.ok()) {
			return error(decoded.errorKey());
		}
		NpcDefinition source = decoded.def();
		String finalName = newName == null || newName.isBlank() ? source.name() : newName;
		if ((newName == null || newName.isBlank()) && manager.store().contains(source.name())) {
			return error("npcplayers.error.name_already_exists");
		}
		NpcDefinition definition = new NpcDefinition(finalName, source.position(), source.sequences(), source.selected(),
				owner);
		List<FieldError> errors = new ArrayList<>(manager.validateOnServer(null, definition));
		if (!errors.isEmpty()) {
			return errors;
		}
		String failure = manager.create(definition);
		return failure == null ? List.of() : error(failure);
	}

	public static List<FieldError> duplicate(NpcManager manager, String name, String newName) {
		NpcDefinition source = manager.store().get(name);
		if (source == null) {
			return error("npcplayers.error.npc_not_found");
		}
		NpcDefinition copy = new NpcDefinition(newName, source.position(), source.sequences(), source.selected(),
				source.owner());
		List<FieldError> errors = new ArrayList<>(manager.validateOnServer(null, copy));
		if (!errors.isEmpty()) {
			return errors;
		}
		String failure = manager.create(copy);
		return failure == null ? List.of() : error(failure);
	}

	public static List<FieldError> saveConfig(NpcManager manager, String configJson) {
		ModConfig current = manager.config();
		boolean nonOps = current.nonOpsAllowed();
		String prefix = current.prefix();
		String color = current.color();
		try {
			JsonElement parsed = JsonParser.parseString(configJson);
			if (!parsed.isJsonObject()) {
				return error("npcplayers.error.json");
			}
			JsonObject root = parsed.getAsJsonObject();
			if (root.has("nonOpsAllowed")) {
				nonOps = root.get("nonOpsAllowed").getAsBoolean();
			}
			if (root.has("prefix")) {
				prefix = root.get("prefix").getAsString();
			}
			if (root.has("color")) {
				color = root.get("color").getAsString();
			}
		} catch (RuntimeException e) {
			return error("npcplayers.error.json");
		}

		List<FieldError> errors = new ArrayList<>();
		if (!ModConfig.isValidPrefix(prefix)) {
			errors.add(new FieldError("prefix", "npcplayers.error.config.prefix"));
		}
		if (!ModConfig.isValidColor(color)) {
			errors.add(new FieldError("color", "npcplayers.error.config.color"));
		}
		if (!errors.isEmpty()) {
			return errors;
		}
		manager.setConfig(new ModConfig(nonOps, prefix, ModConfig.normalizeColor(color)));
		return List.of();
	}

	// --- JSON -------------------------------------------------------------------

	/** Construye el JSON de {@link NpcListS2C}. */
	public static String npcListJson(NpcManager manager, boolean isOp) {
		MinecraftServer server = manager.server();
		ModConfig config = manager.config();
		JsonObject root = new JsonObject();

		JsonObject configJson = new JsonObject();
		configJson.addProperty("nonOpsAllowed", config.nonOpsAllowed());
		configJson.addProperty("prefix", config.prefix());
		configJson.addProperty("color", config.color());
		root.add("config", configJson);
		root.addProperty("isOp", isOp);
		root.addProperty("maxPlayers", server.getPlayerList().getMaxPlayers());
		root.addProperty("players", server.getPlayerList().getPlayerCount());

		JsonArray npcs = new JsonArray();
		for (NpcDefinition definition : manager.store().all()) {
			NpcPlayer npc = manager.online(definition.name());
			SequenceRunner runner = npc == null ? null : manager.runner(npc);
			boolean active = runner != null && runner.state() != NpcRunState.STOPPED;
			// El progreso se calcula con la secuencia que se ejecuta y, si no hay, con la elegida
			Sequence sequence = active ? runner.sequence() : definition.selectedSequence();
			if (sequence == null) {
				sequence = Sequence.empty();
			}

			JsonObject entry = new JsonObject();
			entry.addProperty("name", definition.name());
			entry.addProperty("online", npc != null);
			entry.addProperty("state", (runner == null ? NpcRunState.STOPPED : runner.state())
					.name().toLowerCase(Locale.ROOT));
			entry.addProperty("stepIndex", active ? runner.stepIndex() : 0);
			entry.addProperty("stepCount", sequence.steps().size());
			entry.addProperty("loop", runner == null ? 0 : runner.loop());
			entry.addProperty("repeat", sequence.repeat().name().toLowerCase(Locale.ROOT));
			entry.addProperty("times", sequence.times());
			entry.addProperty("error", runner == null || runner.error() == null ? "" : runner.error());
			entry.add("position", positionJson(definition.position()));
			entry.addProperty("stepSummary", stepSummary(sequence, runner));
			entry.addProperty("occupiedSlots", occupiedSlots(npc));
			JsonArray sequences = new JsonArray();
			for (Sequence item : definition.sequences()) {
				JsonObject itemJson = new JsonObject();
				itemJson.addProperty("name", item.name());
				itemJson.addProperty("stepCount", item.steps().size());
				itemJson.addProperty("repeat", item.repeat().name().toLowerCase(Locale.ROOT));
				itemJson.addProperty("times", item.times());
				sequences.add(itemJson);
			}
			entry.add("sequences", sequences);
			entry.addProperty("selected", definition.selected());
			entry.addProperty("running", runner == null ? "" : runner.sequenceName());
			npcs.add(entry);
		}
		root.add("npcs", npcs);
		return root.toString();
	}

	public static @Nullable String detailJson(NpcManager manager, String name) {
		NpcDefinition definition = manager.store().get(name);
		// El editor de NPC solo necesita nombre y posición
		return definition == null ? null : NpcJson.toJson(definition.withSequences(List.of(), "")).toString();
	}

	/** JSON de una secuencia (vacío = la elegida), o null si no existe. */
	public static @Nullable String sequenceJson(NpcManager manager, String npc, String sequence) {
		Sequence found = findSequence(manager, npc, sequence);
		return found == null ? null : NpcJson.sequenceToJson(found).toString();
	}

	public static String unavailableStepsJson(NpcManager manager, String npc, String sequence) {
		JsonArray array = new JsonArray();
		Sequence found = findSequence(manager, npc, sequence);
		if (found != null) {
			for (int index : TemplateCodec.unavailableSteps(found)) {
				array.add(index);
			}
		}
		return array.toString();
	}

	private static @Nullable Sequence findSequence(NpcManager manager, String npc, String sequence) {
		NpcDefinition definition = manager.store().get(npc);
		if (definition == null) {
			return null;
		}
		return sequence.isBlank() ? definition.selectedSequence() : definition.find(sequence);
	}

	public static String importPreviewJson(String text) {
		TemplateCodec.DecodeResult decoded = TemplateCodec.decode(text);
		JsonObject root = new JsonObject();
		root.addProperty("ok", decoded.ok());
		root.addProperty("errorKey", decoded.ok() ? "" : decoded.errorKey());
		root.addProperty("suggestedName", decoded.ok() ? decoded.def().name() : "");
		if (decoded.ok()) {
			root.add("definition", NpcJson.toJson(decoded.def()));
		}
		root.addProperty("unavailableSteps", decoded.ok() ? TemplateCodec.unavailableStepCount(decoded.def()) : 0);
		return root.toString();
	}

	/** Lista de errores a JSON: cada entrada es {field, key, args}. */
	public static String errorsJson(List<FieldError> errors) {
		JsonArray array = new JsonArray();
		// Solo los primeros: una secuencia enorme con todos los pasos mal no debe pasarse del tope de la cadena
		for (FieldError error : errors.subList(0, Math.min(errors.size(), MAX_ERRORS))) {
			JsonObject entry = new JsonObject();
			entry.addProperty("field", error.field());
			entry.addProperty("key", error.key());
			JsonArray args = new JsonArray();
			for (Object arg : error.args()) {
				if (arg instanceof Number number) {
					args.add(number);
				} else if (arg instanceof Boolean bool) {
					args.add(bool);
				} else {
					args.add(String.valueOf(arg));
				}
			}
			entry.add("args", args);
			array.add(entry);
		}
		return array.toString();
	}

	private static JsonObject positionJson(@Nullable SavedPosition position) {
		JsonObject json = new JsonObject();
		if (position == null) {
			json.addProperty("x", 0.0);
			json.addProperty("y", 0.0);
			json.addProperty("z", 0.0);
			json.addProperty("yaw", 0.0);
			json.addProperty("pitch", 0.0);
			json.addProperty("dimension", "minecraft:overworld");
			return json;
		}
		json.addProperty("x", position.x());
		json.addProperty("y", position.y());
		json.addProperty("z", position.z());
		json.addProperty("yaw", position.yaw());
		json.addProperty("pitch", position.pitch());
		json.addProperty("dimension", position.dimension());
		return json;
	}

	private static String stepSummary(Sequence sequence, @Nullable SequenceRunner runner) {
		if (sequence.steps().isEmpty()) {
			return "";
		}
		int index = runner != null && runner.state() != NpcRunState.STOPPED ? runner.stepIndex() : 0;
		if (index < 0 || index >= sequence.steps().size()) {
			index = 0;
		}
		Identifier action = sequence.steps().get(index).action();
		return action == null ? "" : "npcplayers.action." + action.getPath();
	}

	private static int occupiedSlots(@Nullable NpcPlayer npc) {
		if (npc == null) {
			return -1;
		}
		Inventory inventory = npc.getInventory();
		int count = 0;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (!inventory.getItem(slot).isEmpty()) {
				count++;
			}
		}
		return count;
	}

	private static SavedPosition positionOf(ServerPlayer player) {
		return SavedPosition.normalized(player.getX(), player.getY(), player.getZ(), player.getYRot(),
				player.getXRot(), player.level().dimension().identifier().toString());
	}

	// --- Envío ------------------------------------------------------------------

	static void send(ServerPlayer player, CustomPacketPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.type())) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	/** Envía una respuesta que puede ser grande; si supera el tope se contesta con un error en su lugar. */
	private static void sendLarge(ServerPlayer player, String requestId, CustomPacketPayload payload,
			String... largeFields) {
		if (NpcNetwork.fits(largeFields)) {
			send(player, payload);
		} else {
			sendResult(player, requestId, error("npcplayers.error.too_large"));
		}
	}

	private static void sendResult(ServerPlayer player, String requestId, List<FieldError> errors) {
		send(player, new ResultS2C(requestId, errors.isEmpty(), errorsJson(errors)));
	}

	private static List<FieldError> error(@Nullable String key) {
		return key == null ? List.of() : List.of(new FieldError("", key));
	}
}
