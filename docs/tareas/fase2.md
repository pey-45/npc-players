# Fase 2 — El jugador falso

Lee `AGENTS.md`, `docs/PLAN.md` (sección «El jugador falso») y el código de la fase 1 (`model`, `store`, `action`).
Referencia técnica obligatoria: `.ref/fabric-carpet/src/main/java/carpet/patches/` y los mixins de
`.ref/fabric-carpet/src/main/java/carpet/mixins/` que mencionan `EntityPlayerMPFake` (sobre todo
`PlayerList_fakePlayersMixin`, `EntityMixin` → `isLocalInstanceAuthoritative`, `Player_fakePlayersMixin`,
`ServerPlayer_fakeLastMovementMixin`). Comprueba cada firma en `.ref/mc-common/`. Escribe código propio.

## Paquete `npc`

- `NpcConnection extends Connection`: no envía nada ni maneja desconexión de red; se le asigna un `EmbeddedChannel` (con
  un accessor mixin sobre el campo `channel` de `Connection`) para que `isConnected()` sea verdadero.
- `NpcPacketListener extends ServerGamePacketListenerImpl`: `send` no hace nada útil; `disconnect` por inactividad o por
  inicio de sesión duplicado desconecta al NPC limpiamente; `teleport` como en Carpet.
- `NpcPlayer extends ServerPlayer`:
  - Constructor privado; fábrica en `NpcManager`.
  - `tick()`: como Carpet (cada 10 ticks `connection.resetPosition()` y `chunkSource.move(this)`; `super.tick()`; `doTick()`).
  - Inmortal (R3): `hurtServer(...)` devuelve `false` sin aplicar daño. Sin hambre: `causeFoodExhaustion` no hace nada;
    al aparecer, comida 20 y saturación 5.
  - `getIpAddress()` → `"127.0.0.1"`.
  - Nada más: mismas capacidades que un jugador (R2). No impidas cambios de modo de juego posteriores (R4).
- Mixins (añade `src/main/resources/npcplayers.mixins.json` y regístralo en `fabric.mod.json`, `"compatibilityLevel": "JAVA_25"`
  o el nivel que admita el Mixin incluido; búscalo en Fabric API o Carpet):
  - En `PlayerList.placeNewPlayer`: crear `NpcPacketListener` en lugar de `ServerGamePacketListenerImpl` para `NpcPlayer`, y
    aplicar la posición inicial antes de que se use el nivel (como `fixStartingPos`).
  - `Entity.isLocalInstanceAuthoritative` → `true` para `NpcPlayer` (el servidor simula su física).
  - Los equivalentes de knockback y movimiento conocido de Carpet si son necesarios para que se le pueda empujar y golpear
    como a un jugador (R2).
- `NpcManager` (una instancia por servidor, accesible con `NpcManager.get(MinecraftServer)`; créala en
  `ServerLifecycleEvents.SERVER_STARTED` y suéltala en `SERVER_STOPPED`):
  - Carga `NpcStore` de `<mundo>/npcplayers/npcs.json` (`server.getWorldPath(LevelResource.ROOT)`) y `ModConfig` de
    `config/npcplayers.json` (`FabricLoader.getInstance().getConfigDir()`). `saveStore()` tras cada cambio.
  - `SpawnResult spawn(String name, @Nullable SavedPosition at)`: errores como claves de traducción:
    NPC inexistente, ya conectado, jugador real conectado con ese nombre, servidor lleno
    (`getPlayerCount() >= getMaxPlayers()`), dimensión inexistente. Usa `UUIDUtil.createOfflinePlayerUUID(name)`,
    `placeNewPlayer(new NpcConnection(...), npc, new CommonListenerCookie(profile, 0, ClientInformation.createDefault(), false))`,
    carga de playerdata como Carpet (`loadPlayerData`), teletransporte a la posición, `GameType.SURVIVAL`, vida al máximo,
    comida llena, `STEP_HEIGHT` 0.6, capas del modelo visibles. Si `at` es null, usa la posición guardada.
  - `boolean despawn(String name)`: desconecta en el siguiente tick (`server.schedule(new TickTask(...))` y
    `connection.onDisconnect(new DisconnectionDetails(...))`).
  - `@Nullable NpcPlayer online(String name)`, `boolean isNpc(ServerPlayer)`.
  - `create(NpcDefinition)`, `update(String oldName, NpcDefinition)`, `delete(String name)` (desconecta si está conectado y
    borra `<mundo>/playerdata/<uuid>.dat` y `.dat_old` si existen), con comprobación de nombre único sin distinguir
    mayúsculas y de que no haya un jugador real conectado con ese nombre.
  - Si un jugador real entra con el nombre de un NPC conectado (`ServerPlayConnectionEvents.JOIN`), desconecta el NPC.
- `NpcTeam`: equipo del marcador `npcplayers` con prefijo `config.prefix() + " "` coloreado y color del nombre; añade el
  NPC al aparecer y lo quita al desconectarse; `refresh(ModConfig)` lo actualiza.

## Comandos mínimos para probar (se completarán en la fase 4)

`/npc create <nombre>` (en la posición del que lo ejecuta), `/npc spawn <nombre> [here|saved]`, `/npc despawn <nombre>`,
`/npc delete <nombre>`, `/npc list`. Solo operadores por ahora (`Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` o lo
que exista en 26.3). Mensajes con `Component.translatable` y claves nuevas en `es_es.json` y `en_us.json`.

## Pruebas dentro del juego

Hay una fuente de pruebas `src/gametest/` configurada por el orquestador (mira `build.gradle`). Añade en ella una clase
`NpcSpawnGameTest` con `@GameTest` (de `net.fabricmc.fabric.api.gametest.v1`) que compruebe:
1. Crear y hacer aparecer un NPC: está en `getPlayerList()`, el número de jugadores sube en 1 y está en SURVIVAL.
2. `hurtServer` con daño de caída/lava no cambia su vida.
3. Tras 200 ticks corriendo (`setSprinting`) la comida sigue en 20.
4. `despawn` lo saca de la lista.
Ejecuta `./gradlew runGameTest --console=plain` (o el nombre de tarea que exista; búscalo con `./gradlew tasks --all`).

## Hecho cuando

`./gradlew build` y las pruebas dentro del juego pasan. No hagas commit.
