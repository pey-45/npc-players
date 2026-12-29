package com.pey.npcplayers.npc;

import com.mojang.authlib.GameProfile;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcRunState;
import com.pey.npcplayers.model.NpcValidator;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.run.SequenceRunner;
import com.pey.npcplayers.store.ModConfig;
import com.pey.npcplayers.store.NpcStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ClientDebugInfo;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Gestiona los NPC de un servidor: definiciones guardadas y jugadores falsos conectados. */
public final class NpcManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("npcplayers");
	private static final Map<MinecraftServer, NpcManager> MANAGERS = new HashMap<>();

	private final MinecraftServer server;
	private final NpcStore store;
	private final NpcTeam team;
	private final Map<UUID, SequenceRunner> runners = new HashMap<>();
	private final Path storePath;
	private final Path configPath;
	private ModConfig config;

	private NpcManager(MinecraftServer server) {
		this.server = server;
		this.storePath = server.getWorldPath(LevelResource.ROOT).resolve("npcplayers").resolve("npcs.json");
		this.configPath = FabricLoader.getInstance().getConfigDir().resolve("npcplayers.json");
		this.store = new NpcStore();
		this.store.load(this.storePath);
		this.config = ModConfig.load(this.configPath);
		this.team = new NpcTeam(server);
		this.team.refresh(this.config);
	}

	/** Registra los eventos de ciclo de vida e inicio de sesión. */
	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(NpcManager::get);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			NpcManager manager = MANAGERS.remove(server);
			if (manager != null) {
				manager.saveStore();
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			NpcManager manager = MANAGERS.get(server);
			if (manager != null) {
				manager.tick();
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.player;
			if (player instanceof NpcPlayer) {
				return;
			}
			NpcManager manager = get(server);
			if (manager.online(player.getPlainTextName()) != null) {
				manager.despawn(player.getPlainTextName());
			}
		});
	}

	public static NpcManager get(MinecraftServer server) {
		return MANAGERS.computeIfAbsent(server, NpcManager::new);
	}

	public MinecraftServer server() {
		return this.server;
	}

	public NpcStore store() {
		return this.store;
	}

	public ModConfig config() {
		return this.config;
	}

	public void setConfig(ModConfig config) {
		this.config = config;
		this.team.refresh(config);
		try {
			config.save(this.configPath);
		} catch (IOException e) {
			LOGGER.warn("No se pudo guardar {}", this.configPath, e);
		}
	}

	public SpawnResult spawn(String name, @Nullable SavedPosition at) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return SpawnResult.error("npcplayers.error.npc_not_found");
		}
		if (online(definition.name()) != null) {
			return SpawnResult.error("npcplayers.error.npc_online");
		}
		if (realPlayerOnline(definition.name())) {
			return SpawnResult.error("npcplayers.error.name_in_use");
		}
		if (this.server.getPlayerList().getPlayerCount() >= this.server.getPlayerList().getMaxPlayers()) {
			return SpawnResult.error("npcplayers.error.server_full");
		}

		SavedPosition position = at != null ? at : definition.position();
		if (position == null) {
			return SpawnResult.error("npcplayers.error.no_position");
		}
		Identifier dimensionId = Identifier.tryParse(position.dimension());
		ResourceKey<Level> dimension = dimensionId == null ? null : ResourceKey.create(Registries.DIMENSION, dimensionId);
		ServerLevel level = dimension == null ? null : this.server.getLevel(dimension);
		if (level == null) {
			return SpawnResult.error("npcplayers.error.dimension_missing");
		}

		GameProfile profile = new GameProfile(UUIDUtil.createOfflinePlayerUUID(definition.name()), definition.name());
		NpcPlayer npc = new NpcPlayer(this.server, level, profile, ClientInformation.createDefault());
		npc.fixStartingPosition = () -> npc.applyStartingPosition(position.x(), position.y(), position.z(), position.yaw(), position.pitch());
		this.server.getPlayerList().placeNewPlayer(
				new NpcConnection(PacketFlow.SERVERBOUND),
				npc,
				new CommonListenerCookie(profile, 0, npc.clientInformation(), false, new ClientDebugInfo())
		);

		loadPlayerData(npc);
		npc.stopRiding();
		npc.teleportTo(level, position.x(), position.y(), position.z(), Set.of(), position.yaw(), position.pitch(), true);
		npc.setHealth(npc.getMaxHealth());
		npc.revive();
		AttributeInstance stepHeight = npc.getAttribute(Attributes.STEP_HEIGHT);
		if (stepHeight != null) {
			stepHeight.setBaseValue(0.6F);
		}
		npc.setGameMode(GameType.SURVIVAL);
		npc.getFoodData().setFoodLevel(20);
		npc.getFoodData().setSaturation(5.0F);
		this.runners.put(npc.getUUID(), new SequenceRunner(npc));
		this.team.add(npc.getPlainTextName());
		LOGGER.info("NPC {} apareció en {} ({})", npc.getPlainTextName(), level.dimension().identifier(), position);
		return SpawnResult.ok(npc);
	}

	public boolean despawn(String name) {
		NpcPlayer npc = online(name);
		if (npc == null) {
			return false;
		}
		this.disconnectNpc(npc, new DisconnectionDetails(Component.translatable("npcplayers.npc.disconnected")));
		return true;
	}

	/** Desconexión iniciada por el propio listener del NPC (inactividad o sesión duplicada). */
	void disconnect(NpcPlayer npc, DisconnectionDetails details) {
		this.disconnectNpc(npc, details);
	}

	/**
	 * Desconecta al NPC cuanto antes: si ya estamos en el hilo del servidor se hace en el acto, para que el gestor
	 * reciba la lista actualizada en el mismo tick (aunque el servidor integrado esté en pausa y no haya ticks).
	 */
	private void disconnectNpc(NpcPlayer npc, DisconnectionDetails details) {
		this.cancelRunner(npc);
		this.team.remove(npc.getPlainTextName());
		Runnable disconnect = () -> {
			if (this.server.getPlayerList().getPlayer(npc.getUUID()) != null) {
				npc.connection.onDisconnect(details);
			}
		};
		if (this.server.isSameThread()) {
			disconnect.run();
		} else {
			this.server.execute(disconnect);
		}
	}

	public @Nullable NpcPlayer online(String name) {
		if (name == null) {
			return null;
		}
		for (ServerPlayer player : this.server.getPlayerList().getPlayers()) {
			if (player instanceof NpcPlayer npc && npc.getPlainTextName().equalsIgnoreCase(name)) {
				return npc;
			}
		}
		return null;
	}

	public boolean isNpc(ServerPlayer player) {
		return player instanceof NpcPlayer;
	}

	/** Avanza un tick todos los runners conectados. */
	void tick() {
		for (SequenceRunner runner : List.copyOf(this.runners.values())) {
			runner.tick();
		}
	}

	public @Nullable SequenceRunner runner(@Nullable String name) {
		NpcPlayer npc = online(name);
		return npc == null ? null : this.runners.get(npc.getUUID());
	}

	public @Nullable SequenceRunner runner(NpcPlayer npc) {
		return this.runners.get(npc.getUUID());
	}

	/** Inicia la secuencia indicada, o la elegida si es null o vacía. Iniciar no cambia la elegida. */
	public @Nullable String startRun(String name, @Nullable String sequenceName) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return "npcplayers.error.npc_not_found";
		}
		NpcPlayer npc = online(name);
		if (npc == null) {
			return "npcplayers.error.npc_not_online";
		}
		String invalid = checkStart(definition.name(), sequenceName);
		if (invalid != null) {
			return invalid;
		}
		return runnerFor(npc).start(sequenceToStart(definition, sequenceName));
	}

	/** Motivo por el que no se puede iniciar esa secuencia (null = la elegida), esté o no conectado el NPC. */
	public @Nullable String checkStart(String name, @Nullable String sequenceName) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return "npcplayers.error.npc_not_found";
		}
		if (definition.sequences().isEmpty()) {
			return "npcplayers.error.sequence.none";
		}
		Sequence sequence = sequenceToStart(definition, sequenceName);
		if (sequence == null) {
			return "npcplayers.error.sequence.not_found";
		}
		SequenceRunner runner = runner(definition.name());
		if (runner != null && runner.state() != NpcRunState.STOPPED) {
			if (!runner.sequenceName().equalsIgnoreCase(sequence.name())) {
				return "npcplayers.error.run.other_active";
			}
			if (runner.state() == NpcRunState.RUNNING) {
				return "npcplayers.error.run.already_running";
			}
		}
		return null;
	}

	private static @Nullable Sequence sequenceToStart(NpcDefinition definition, @Nullable String sequenceName) {
		return sequenceName == null || sequenceName.isBlank()
				? definition.selectedSequence() : definition.find(sequenceName);
	}

	/** Estado de esa secuencia: STOPPED si no es la que está en marcha o en pausa. */
	public NpcRunState sequenceState(String name, String sequenceName) {
		SequenceRunner runner = runner(name);
		return runner != null && runner.sequenceName().equalsIgnoreCase(sequenceName)
				? runner.state() : NpcRunState.STOPPED;
	}

	// --- Secuencias -------------------------------------------------------------

	public @Nullable String createSequence(String name, String sequenceName) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return "npcplayers.error.npc_not_found";
		}
		String clean = sequenceName.strip();
		String invalid = NpcValidator.sequenceNameError(clean, definition.sequences());
		if (invalid != null) {
			return invalid;
		}
		List<Sequence> list = new ArrayList<>(definition.sequences());
		list.add(Sequence.empty(clean));
		put(definition.withSequences(list, definition.selected()));
		return null;
	}

	public @Nullable String renameSequence(String name, String sequenceName, String newName) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return "npcplayers.error.npc_not_found";
		}
		Sequence sequence = definition.find(sequenceName);
		if (sequence == null) {
			return "npcplayers.error.sequence.not_found";
		}
		if (sequenceState(definition.name(), sequence.name()) != NpcRunState.STOPPED) {
			return "npcplayers.error.sequence.in_use";
		}
		String clean = newName.strip();
		List<Sequence> list = new ArrayList<>(definition.sequences());
		int index = list.indexOf(sequence);
		list.remove(index);
		String invalid = NpcValidator.sequenceNameError(clean, list);
		if (invalid != null) {
			return invalid;
		}
		list.add(index, sequence.withName(clean));
		String selected = definition.selected().equals(sequence.name()) ? clean : definition.selected();
		put(definition.withSequences(list, selected));
		return null;
	}

	/** La copia queda detrás de la original; sin nombre nuevo recibe uno libre a partir del suyo. */
	public @Nullable String duplicateSequence(String name, String sequenceName, @Nullable String newName) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return "npcplayers.error.npc_not_found";
		}
		Sequence sequence = definition.find(sequenceName);
		if (sequence == null) {
			return "npcplayers.error.sequence.not_found";
		}
		String clean = newName == null || newName.isBlank()
				? NpcValidator.freeSequenceName(sequence.name(), definition.sequences()) : newName.strip();
		String invalid = NpcValidator.sequenceNameError(clean, definition.sequences());
		if (invalid != null) {
			return invalid;
		}
		List<Sequence> list = new ArrayList<>(definition.sequences());
		list.add(list.indexOf(sequence) + 1, sequence.copy().withName(clean));
		put(definition.withSequences(list, definition.selected()));
		return null;
	}

	/** Si se borra la elegida, pasa a serlo la primera que quede. */
	public @Nullable String deleteSequence(String name, String sequenceName) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return "npcplayers.error.npc_not_found";
		}
		Sequence sequence = definition.find(sequenceName);
		if (sequence == null) {
			return "npcplayers.error.sequence.not_found";
		}
		if (sequenceState(definition.name(), sequence.name()) != NpcRunState.STOPPED) {
			return "npcplayers.error.sequence.in_use";
		}
		List<Sequence> list = new ArrayList<>(definition.sequences());
		list.remove(sequence);
		put(definition.withSequences(list, definition.selected()));
		return null;
	}

	public @Nullable String selectSequence(String name, String sequenceName) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return "npcplayers.error.npc_not_found";
		}
		if (definition.find(sequenceName) == null) {
			return "npcplayers.error.sequence.not_found";
		}
		put(definition.withSequences(definition.sequences(), sequenceName));
		return null;
	}

	/**
	 * Guarda los pasos y la repetición de una secuencia existente (el nombre de {@code content} se ignora). No toca
	 * nada más del NPC. En pausa se admite: el cambio se aplica la próxima vez que se inicie.
	 */
	public List<FieldError> saveSequence(String name, String sequenceName, Sequence content) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return List.of(new FieldError("", "npcplayers.error.npc_not_found"));
		}
		Sequence sequence = definition.find(sequenceName);
		if (sequence == null) {
			return List.of(new FieldError("", "npcplayers.error.sequence.not_found"));
		}
		if (sequenceState(definition.name(), sequence.name()) == NpcRunState.RUNNING) {
			return List.of(new FieldError("sequence", "npcplayers.error.run.pause_first"));
		}
		Sequence updated = content.withName(sequence.name());
		List<FieldError> errors = NpcValidator.validateSequence(updated);
		if (errors.isEmpty()) {
			put(definition.withSequence(updated));
		}
		return errors;
	}

	private void put(NpcDefinition definition) {
		this.store.put(definition);
		saveStore();
	}

	public @Nullable String pauseRun(String name) {
		NpcPlayer npc = online(name);
		if (npc == null) {
			return "npcplayers.error.npc_not_online";
		}
		return runnerFor(npc).pause() ? null : "npcplayers.error.run.not_running";
	}

	public @Nullable String resumeRun(String name) {
		NpcPlayer npc = online(name);
		if (npc == null) {
			return "npcplayers.error.npc_not_online";
		}
		return runnerFor(npc).resume() ? null : "npcplayers.error.run.not_paused";
	}

	public @Nullable String skipRun(String name) {
		NpcPlayer npc = online(name);
		if (npc == null) {
			return "npcplayers.error.npc_not_online";
		}
		return runnerFor(npc).skip() ? null : "npcplayers.error.run.not_active";
	}

	public @Nullable String cancelRun(String name) {
		NpcPlayer npc = online(name);
		if (npc == null) {
			return "npcplayers.error.npc_not_online";
		}
		runnerFor(npc).cancel();
		return null;
	}

	private SequenceRunner runnerFor(NpcPlayer npc) {
		return this.runners.computeIfAbsent(npc.getUUID(), id -> new SequenceRunner(npc));
	}

	private void cancelRunner(NpcPlayer npc) {
		SequenceRunner runner = this.runners.remove(npc.getUUID());
		if (runner != null) {
			runner.cancel();
		}
	}

	public @Nullable String create(NpcDefinition definition) {
		List<FieldError> errors = validateOnServer(null, definition);
		if (!errors.isEmpty()) {
			return errors.get(0).key();
		}
		this.store.put(definition);
		saveStore();
		return null;
	}

	public @Nullable String update(String oldName, NpcDefinition definition) {
		NpcDefinition old = this.store.get(oldName);
		if (old == null) {
			return "npcplayers.error.npc_not_found";
		}
		// Las secuencias sin cambios no se vuelven a validar: un paso defectuoso no impide mover o renombrar
		List<Sequence> changed = new ArrayList<>(definition.sequences());
		changed.removeAll(old.sequences());
		List<FieldError> errors = validateOnServer(old.name(), definition.withSequences(changed, definition.selected()));
		if (!errors.isEmpty()) {
			return errors.get(0).key();
		}
		this.store.remove(old.name());
		this.store.put(definition);
		saveStore();
		if (!old.name().equals(definition.name()) && online(old.name()) != null) {
			despawn(old.name());
		}
		return null;
	}

	public @Nullable String delete(String name) {
		NpcDefinition definition = this.store.get(name);
		if (definition == null) {
			return "npcplayers.error.npc_not_found";
		}
		if (realPlayerOnline(definition.name())) {
			return "npcplayers.error.name_in_use";
		}
		UUID uuid = UUIDUtil.createOfflinePlayerUUID(definition.name());
		NpcPlayer npc = online(definition.name());
		boolean wasOnline = npc != null;
		if (npc != null) {
			// Suelta todo su inventario (armadura y otra mano incluidas) a sus pies antes de desconectarlo.
			npc.getInventory().dropAll();
			despawn(definition.name());
		}
		this.store.remove(definition.name());
		saveStore();
		Runnable removeData = () -> deletePlayerData(uuid);
		if (wasOnline) {
			this.server.schedule(new TickTask(this.server.getTickCount() + 2, removeData));
		} else {
			removeData.run();
		}
		return null;
	}

	/**
	 * Validación reutilizable en servidor: formato y reglas de {@link NpcValidator}, nombre único sin distinguir
	 * mayúsculas, sin jugador real conectado, dimensión existente y Y dentro de sus límites.
	 */
	public List<FieldError> validateOnServer(@Nullable String originalName, NpcDefinition definition) {
		List<FieldError> errors = new ArrayList<>(NpcValidator.validate(definition));

		NpcDefinition existing = this.store.get(definition.name());
		if (existing != null && (originalName == null || !existing.name().equalsIgnoreCase(originalName))) {
			errors.add(new FieldError("name", "npcplayers.error.name_already_exists"));
		}
		if (realPlayerOnline(definition.name())) {
			errors.add(new FieldError("name", "npcplayers.error.name_in_use"));
		}

		SavedPosition position = definition.position();
		if (position != null && position.dimension() != null) {
			Identifier id = Identifier.tryParse(position.dimension());
			if (id != null) {
				ServerLevel level = this.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
				if (level == null) {
					errors.add(new FieldError("dimension", "npcplayers.error.dimension_missing"));
				} else if (position.y() < level.getMinY() || position.y() > level.getMaxY()) {
					errors.add(new FieldError("y", "npcplayers.error.y_out_of_bounds",
							List.<Object>of(level.getMinY(), level.getMaxY())));
				}
			}
		}
		return errors;
	}

	private boolean realPlayerOnline(String name) {
		for (ServerPlayer player : this.server.getPlayerList().getPlayers()) {
			if (!(player instanceof NpcPlayer) && player.getPlainTextName().equalsIgnoreCase(name)) {
				return true;
			}
		}
		return false;
	}

	private void deletePlayerData(UUID uuid) {
		Path directory = this.server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
		for (String suffix : new String[] {".dat", ".dat_old"}) {
			try {
				Files.deleteIfExists(directory.resolve(uuid + suffix));
			} catch (IOException e) {
				LOGGER.warn("No se pudo borrar el playerdata de {} ({})", uuid, suffix, e);
			}
		}
	}

	private void saveStore() {
		try {
			this.store.save(this.storePath);
		} catch (IOException e) {
			LOGGER.warn("No se pudo guardar {}", this.storePath, e);
		}
	}

	/** Carga la playerdata guardada como hace Carpet. */
	private void loadPlayerData(NpcPlayer player) {
		try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(player.problemPath(), LOGGER)) {
			Optional<CompoundTag> optional = this.server.getPlayerList().loadPlayerData(player.nameAndId());
			optional.ifPresent(tag -> {
				ValueInput input = TagValueInput.create(reporter, player.registryAccess(), tag);
				player.load(input);
				player.loadAndSpawnEnderPearls(input);
				player.loadAndSpawnParentVehicle(input);
			});
		}
	}
}
