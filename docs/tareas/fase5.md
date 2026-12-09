# Fase 5 — Red, sincronización e inventario como cofre

Lee `AGENTS.md`, `docs/PLAN.md` («Red», «Inventario del NPC») y el código existente. Fabric Networking API de 26.3:
`.ref/fabric-api/fabric-networking-api-v1/src/` (`PayloadTypeRegistry`, `ServerPlayNetworking`, `ClientPlayNetworking`,
`CustomPacketPayload`, `StreamCodec`). La grabación (R29) está aplazada: no la implementes. Esta fase NO crea pantallas:
solo el lado de red del cliente (recepción y estado) para que la fase 6 dibuje.

## 1. Payloads — paquete `net` (código común, `src/main`)

Cada payload es un `record … implements CustomPacketPayload` con `TYPE` (`npcplayers:<nombre>`) y `CODEC`
(`StreamCodec<RegistryFriendlyByteBuf, …>` o `FriendlyByteBuf`). Los datos estructurados viajan como JSON en texto
(usa `NpcJson`, y para el resumen un JSON propio) para no escribir codecs a mano; limita la longitud de cadenas a 262144.
Regístralos todos en `NpcNetwork.registerPayloads()` desde `onInitialize`.

S2C:
- `ManagerOpenS2C(boolean canUse, boolean isOp)`
- `NpcListS2C(String json)` — `{ "config": {nonOpsAllowed, prefix, color}, "isOp": bool, "maxPlayers": n, "players": n,
  "npcs": [ { name, online, state, stepIndex, stepCount, loop, repeat, times, error, position:{…}, stepSummary,
  occupiedSlots } ] }` donde `stepSummary` es el texto descriptivo del paso actual ya resuelto a clave+args o, más
  sencillo, la clave de traducción de la acción actual (`npcplayers.action.<id>`), y `occupiedSlots` el número de
  ranuras no vacías del inventario (solo si está conectado, si no -1).
- `NpcDetailS2C(String definitionJson, String unavailableStepsJson)`
- `ResultS2C(String requestId, boolean ok, String errorsJson)` — `errorsJson` = lista de `FieldError` (`field`, `key`, `args`).
- `TemplateS2C(String name, String text)`
- `ImportPreviewS2C(String json)` — `{ ok, errorKey, definition, unavailableSteps, suggestedName }`

C2S (todas con `String requestId` generado por el cliente para casar la respuesta `ResultS2C`):
- `OpenManagerC2S`, `CloseManagerC2S`, `RequestDetailC2S(name)`
- `SaveNpcC2S(requestId, @Nullable originalName → "" si es nuevo, definitionJson)`
- `DeleteNpcC2S(requestId, name)`, `SpawnNpcC2S(requestId, name, atPlayer)`, `DespawnNpcC2S(requestId, name)`
- `ControlC2S(requestId, name, op)` con op `start|pause|resume|cancel`
- `OpenInventoryC2S(requestId, name)`, `ExportC2S(name)`, `ImportPreviewC2S(text)`, `ImportC2S(requestId, text, newName)`,
  `DuplicateC2S(requestId, name, newName)`, `SaveConfigC2S(requestId, configJson)`

## 2. Servidor — `net/ServerNetHandlers`

- Cada manejador se ejecuta en el hilo del servidor (`context.server().execute(...)` o lo que ofrezca la API) y comprueba
  primero `canUse` (y `isOp` para la configuración). Sin permiso → `ResultS2C` con error `npcplayers.error.no_permission`.
- Reutiliza `NpcManager` (y `validateOnServer` de la fase 4) para crear, editar (con renombrado), borrar, aparecer
  (`atPlayer` → posición, giro y dimensión del jugador que lo pide), desconectar y controlar. Editar la secuencia con el NPC
  RUNNING → error. Guardar una edición de un NPC conectado no lo reinicia; la nueva secuencia se usa en el siguiente `start`.
- `ManagerViewers`: conjunto de jugadores con el gestor abierto (alta en `OpenManagerC2S`, baja en `CloseManagerC2S` y al
  desconectarse). Envía `NpcListS2C` a todos ellos: al abrir, tras cualquier cambio y cada 10 ticks si algún runner cambió
  de estado, paso o vuelta (compara con el último resumen enviado; no envíes si no cambió nada).
- `OpenManagerC2S` de un jugador sin permiso → solo `ManagerOpenS2C(false, …)`.

## 3. Inventario del NPC (R20) — paquete `menu`

`NpcInventoryContainer implements Container` que envuelve el `Inventory` del NPC conectado: huecos 0–35 = inventario
principal y barra, 36–39 = armadura (pies, piernas, pecho, cabeza; comprueba cómo accede `Inventory` a la armadura en 26.3),
40 = otra mano, 41–44 = bloqueados (vacíos, `canPlaceItem` falso y no se pueden sacar). `stillValid` falso si el NPC se
desconecta. Abre con `player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.fiveRows(id, inv, container), título))`
(comprueba el nombre exacto de la fábrica de 5 filas en `ChestMenu`) con título «Inventario de [NPC] nombre». Si el
contenedor de cofre no impide meter objetos en los huecos bloqueados, crea un `ChestMenu` con una subclase mínima de
`Slot` para esos huecos. Solo con el NPC conectado (si no, error `npcplayers.error.npc_offline`).

## 4. Cliente — `src/client/java/com/pey/npcplayers/client/net`

- `ClientNet.register()` (desde `NpcPlayersClient`): receptores S2C que guardan los datos en `ClientNpcState` (último
  `NpcListS2C` parseado a records `NpcSummary`/`ConfigView`, detalle actual, último resultado por `requestId`, plantilla,
  vista previa de importación) y avisan a un oyente opcional (`Runnable` que la pantalla abierta registra para refrescarse).
- Métodos de envío tipados: `ClientNet.openManager()`, `saveNpc(...)`, etc. Cada uno devuelve el `requestId`.
- Nada de pantallas todavía.

## 5. Pruebas

- JUnit: ida y vuelta de los codecs de varios payloads (codifica en un `FriendlyByteBuf` de Netty y decodifica).
- Gametest `NpcNetworkGameTest`: llama directamente a los métodos de `ServerNetHandlers` (separa la lógica del envío para
  poder probarla sin red, p. ej. métodos que devuelven la lista de `FieldError` y un método que construye el JSON de
  `NpcListS2C`) y comprueba crear/editar/renombrar/borrar, errores de validación y el JSON del resumen. Prueba
  `NpcInventoryContainer`: poner un objeto en el hueco 0 lo pone en el inventario del NPC; los huecos 41–44 no aceptan objetos.

## Hecho cuando

`./gradlew build` y `./gradlew runGameTest` pasan (todas las pruebas). No hagas commit.
