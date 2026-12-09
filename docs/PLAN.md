# Plan de implementación — NPC Players (Fabric 26.3)

Fuentes de verdad:
- Requisitos: documento «Mod de NPCs jugadores — Requisitos» (R1–R31). Resumen operativo en `docs/REQUISITOS.md`.
- Pantallas: lienzo «Mod de NPCs jugadores — Pantallas de la interfaz». Descripción textual en `docs/PANTALLAS.md`.

Versiones: Minecraft 26.3 (nombres oficiales de Mojang, sin mappings), Fabric Loader 0.20.1, Fabric API 0.169.0+26.3,
Loom 1.19, Java 25, Gradle 9.8. Compilar: `./gradlew build`. Pruebas unitarias: `./gradlew test`.
Pruebas en el juego: `./gradlew runGametest` (a partir de la fase 3).

## Arquitectura

Mod único con dos source sets (`main` común/servidor y `client`). Paquete raíz `com.pey.npcplayers`.

| Paquete | Contenido |
| --- | --- |
| `npc` | `NpcPlayer` (subclase de `ServerPlayer`), `NpcConnection` (conexión falsa), `NpcPacketListener`, `NpcManager` (aparecer, desconectar, buscar, estado), `NpcTeam` (prefijo y color) |
| `model` | `NpcDefinition`, `SavedPosition`, `RepeatMode`, `Sequence`, `Step`, `StepParams`, `NpcRunState` |
| `action` | API pública: `NpcAction` (interfaz), `ActionRegistry`, `ActionContext`, `StepResult`; acciones integradas en `action.builtin` |
| `run` | `SequenceRunner` (uno por NPC conectado), `NpcInput` (entradas por tick: movimiento, salto, agacharse, correr, clics, rotación) |
| `store` | `NpcStore` (definiciones por mundo, JSON), `ModConfig` (configuración del servidor), `TemplateCodec` (plantillas R28) |
| `command` | `/npc …` (R22) |
| `net` | Payloads C2S/S2C y sus manejadores en el servidor |
| `menu` | Inventario del NPC como cofre (R20) |
| `record` | Grabación de acciones (R29, fase 8) |
| `client` (source set client) | `NpcPlayersClient`, atajo de teclado, estado en cliente y pantallas en `client.screen` |

Reglas generales:
- El servidor es la autoridad. Cada petición del cliente se valida en el servidor (permiso R25, existencia del NPC, estado).
- Todo lo que toque el mundo se ejecuta en el hilo del servidor y dentro del tick (`ServerTickEvents.END_SERVER_TICK`).
- Nada de temporizadores fuera del tick (lección del mod anterior).
- Textos de interfaz con claves de traducción (`npcplayers.*`) en `es_es.json` y `en_us.json`.
- El NPC no tiene capacidades extra (R2): solo se anulan el daño y el hambre (R3).

## Modelo de datos

```
NpcDefinition { String name; SavedPosition position; Sequence sequence; UUID owner; }
SavedPosition { double x, y, z; float yaw, pitch; ResourceKey<Level> dimension (guardada como id "minecraft:overworld"); }
Sequence { RepeatMode repeat; int times; List<Step> steps; }        // repeat ∈ ONCE, TIMES, FOREVER
Step { Identifier action; JsonObject params; }                         // params los interpreta la acción
NpcRunState { STOPPED, RUNNING, PAUSED }  + int stepIndex, int loop, String error (opcional)
ModConfig { boolean nonOpsAllowed = true; String prefix = "[NPC]"; String color = "aqua"; }
```

- Nombre (R6): 3–16 caracteres `[A-Za-z0-9_]`, único entre NPCs (sin distinguir mayúsculas) y distinto de cualquier jugador conectado.
- Persistencia: definiciones en `<mundo>/npcplayers/npcs.json`; configuración en `config/npcplayers.json`.
  Los NPCs NO vuelven a aparecer solos al reiniciar (I2 descartada). El inventario se guarda como el de cualquier jugador
  (playerdata por UUID); al borrar un NPC (R31) se borra su fichero de playerdata.
- UUID del NPC: `UUIDUtil.createOfflinePlayerUUID(name)`.
- Plantilla (R28): `npcplantilla:v1:` + Base64(JSON de `{name, position, sequence}`), sin inventario ni owner.
  Al importar, los pasos con una acción no registrada se conservan y se marcan como no disponibles; al ejecutarlos el
  NPC se pausa con error.

## API de acciones (R23)

```java
public interface NpcAction {
    Identifier id();                                  // npcplayers:move, npcplayers:look, …
    JsonObject defaultParams();
    Component describe(JsonObject params);            // texto de una línea para listas («Andar hasta 124, 64, −340»)
    String validate(JsonObject params);               // null si es válido; si no, clave de traducción del error
    void start(ActionContext ctx, JsonObject params);
    StepResult tick(ActionContext ctx, JsonObject params);   // RUNNING, DONE o FAILED(clave de error)
    default void stop(ActionContext ctx) {}           // al pausar/cancelar: soltar teclas, cancelar minado
}
ActionRegistry.register(NpcAction)                    // otros mods lo llaman en su onInitialize
```

Acciones integradas (parámetros JSON):

| Id | Requisito | Parámetros |
| --- | --- | --- |
| `move` | R10 | `mode`: `blocks`\|`coordinate`; `blocks`, `direction` (`north`…`west`, `facing`); `x,y,z`; `gait`: `walk`\|`sprint`\|`sneak`; `jump`: bool. Línea recta, sin pathfinding. Falla si no avanza 0,05 bloques en 40 ticks. Llega con tolerancia 0,3 bloques en horizontal. En el agua mantiene el salto para nadar. |
| `look` | R11 | `target`: `angle`\|`block`\|`entity`\|`nearest_player`; `yaw`,`pitch`; `x,y,z`; `entityType` |
| `click` | R12 | `button`: `attack`\|`use`; `frequency`: `once`\|`continuous`\|`interval`; `interval` (ticks); `durationTicks` (0 = una vez) |
| `block` | R13 | `op`: `break`\|`place`; `x,y,z`. `break` dura hasta que el bloque se rompe (falla si a 6 bloques no alcanza o tras 600 ticks). `place` usa la mano principal. |
| `inventory` | R14 | `op`: `select_slot`(`slot` 1–9)\|`swap_hands`\|`drop`(`stack`: bool)\|`equip`(`slot` 0–35) |
| `wait` | R15 | `ticks` |
| `chat` | R16 | `kind`: `message`\|`command`; `text`. Los comandos se ejecutan con la fuente de comandos del propio NPC (su nivel de permiso, normalmente 0). |
| `unrecorded` | R29 | `label`. Marcador: no hace nada y termina al instante. |

La implementación física de clics y minado se inspira en `EntityPlayerActionPack` de Carpet (licencia MIT, copia local
en `.ref/fabric-carpet`): misma técnica, código propio y adaptado a 26.3.

## Ejecución (R8, R9, R17)

- `SequenceRunner` por NPC conectado; el `NpcManager` los avanza en `END_SERVER_TICK`.
- Iniciar: requiere NPC conectado y al menos un paso. Desde el gestor, «Iniciar» sobre un NPC desconectado lo hace aparecer
  antes en su posición guardada (comportamiento heredado del mod anterior).
- Pausar: llama a `stop()` de la acción actual y conserva índice y vuelta. Reanudar: vuelve a llamar a `start()` del paso actual.
- Cancelar: `stop()`, índice 0, vuelta 0, estado STOPPED.
- Al terminar la lista: ONCE → STOPPED; TIMES → repite hasta `times`; FOREVER → vuelve al paso 0 (vuelta + 1).
- Paso que falla: estado PAUSED con `error` (clave de traducción) visible en el gestor.
- Editar la secuencia solo está permitido con el NPC STOPPED o PAUSED (en marcha la pantalla es de solo lectura).

## El jugador falso (R1–R5, R26, R30)

- `NpcPlayer extends ServerPlayer`, creado con `GameProfile(uuid, name)` y `ClientInformation.createDefault()`.
- Conexión falsa (`NpcConnection extends Connection`) con un `EmbeddedChannel` que descarta los paquetes salientes; el
  listener del juego (`NpcPacketListener extends ServerGamePacketListenerImpl`) ignora `send`. Ver
  `.ref/fabric-carpet/src/main/java/carpet/patches/`.
- Aparecer: comprobar `playerList.getPlayerCount() < playerList.getMaxPlayers()` (R1, R26; si no, error «servidor lleno»),
  `placeNewPlayer`, teletransportar a la posición elegida (guardada o la del jugador que lo pide, R7), modo SURVIVAL (R4),
  vida al máximo.
- Inmortal (R3): sobrescribir `hurtServer(...)` para devolver `false` siempre y no aplicar el daño. Sin hambre:
  `causeFoodExhaustion` sin efecto y comida/saturación al máximo al aparecer. Todo lo demás, igual que un jugador (R2).
- Si un operador le cambia el modo de juego después, el mod no lo impide (R4).
- Prefijo y color (R5): equipo de marcador `npcplayers` con `playerPrefix` = prefijo + espacio y color configurado; los NPCs
  entran en el equipo al aparecer y salen al desconectarse. Se actualiza cuando cambia la configuración.
- Desconectar (R30): `connection.onDisconnect(...)` programado en el siguiente tick; el runner se cancela.
- Al parar el servidor no hay que hacer nada especial (se guardan como jugadores); al arrancar no reaparecen.

## Permisos y comandos (R22, R25)

- `Permissions.canUse(ServerPlayer)`: operador (nivel ≥ 2) o `config.nonOpsAllowed`.
- Solo operadores cambian la configuración.
- Comandos (`/npc`):
  `list` · `create <nombre>` (en tu posición) · `delete <nombre>` · `spawn <nombre> [here|saved]` · `despawn <nombre>` ·
  `start|pause|resume|cancel <nombre>` · `export <nombre>` (muestra el texto con clic para copiar) ·
  `import <texto> [nombre]` · `duplicate <nombre> <nuevo>` · `config nonops <true|false>` · `config prefix <texto>` ·
  `config color <color>`. Autocompletado de nombres según el estado (como el mod anterior).

## Red (R18–R20, R24)

Payloads con `PayloadTypeRegistry` y `ServerPlayNetworking`/`ClientPlayNetworking` (Fabric Networking API).

S2C:
- `OpenManagerS2C(boolean canUse)` — respuesta a la apertura; si no tiene permiso, el cliente muestra la pantalla «No puedes gestionar NPCs».
- `NpcListS2C(List<NpcSummary>, ModConfigView, boolean isOp)` — `NpcSummary {name, online, state, stepIndex, stepCount, loop, repeat, times, error, position}`. Se envía al abrir y cada vez que cambie algo, solo a jugadores que tengan el gestor abierto (se registra `ManagerViewers` con abrir/cerrar).
- `NpcDetailS2C(NpcDefinition)` — definición completa para el editor.
- `ActionResultS2C(boolean ok, String messageKey, String arg)` — errores de validación y confirmaciones.
- `TemplateS2C(String text)` — resultado de exportar.

C2S:
- `OpenManagerC2S`, `CloseManagerC2S`, `RequestDetailC2S(name)`
- `SaveNpcC2S(String originalName|null, NpcDefinition)` — crear o editar (valida nombre, posición y pasos).
- `DeleteNpcC2S(name)`, `SpawnNpcC2S(name, boolean atPlayer)`, `DespawnNpcC2S(name)`
- `ControlC2S(name, Op)` con `Op ∈ START, PAUSE, RESUME, CANCEL`
- `OpenInventoryC2S(name)`, `ExportC2S(name)`, `ImportC2S(text, newName)`, `DuplicateC2S(name, newName)`
- `SaveConfigC2S(ModConfig)` (solo operadores)
- `StartRecordingC2S(name)`, `StopRecordingC2S` (fase 8)

## Inventario del NPC (R20)

`ChestMenu` de 5 filas (45 huecos) sobre un `Container` que mapea: 0–35 inventario principal y barra, 36–39 armadura,
40 otra mano, 41–44 bloqueados. Se abre con `player.openMenu(new SimpleMenuProvider(...))` desde `OpenInventoryC2S`.
Funciona con la pantalla de cofre del juego. Solo se puede abrir con el NPC conectado: con él desconectado el botón
está deshabilitado.

## Cliente (R18–R21, pantallas del lienzo)

- Atajo `key.npcplayers.open_manager`, tecla N por defecto, categoría propia (se cambia en Opciones › Controles).
- `ClientNpcState`: última `NpcListS2C`, detalle cargado y config.
- Pantallas (`client.screen`), todas con widgets del juego (`Button`, `EditBox`, `CycleButton`) y estilo coherente:
  1. `ManagerScreen` — lista a la izquierda, detalle a la derecha, controles Iniciar/Pausar/Reanudar/Cancelar habilitados
     según el estado, botones Editar/Secuencia/Inventario/Duplicar/Exportar/Borrar, Aparecer/Desconectar, pie con
     Nuevo NPC/Importar/Configuración/Cerrar. Variante vacía.
  2. `NoPermissionScreen`.
  3. `NpcEditScreen` — nombre, X/Y/Z/giro/inclinación/dimensión, «Usar mi posición actual», enlace a la secuencia; errores
     bajo cada campo (respuesta del servidor).
  4. `SpawnDialogScreen` — posición guardada o la mía; aviso de servidor lleno.
  5. `ConfirmDeleteScreen` — aviso de inventario y de NPC en marcha, botón «Abrir inventario».
  6. `SequenceEditorScreen` — lista de pasos con editar/subir/bajar/quitar, selector Repetir (Una vez/N veces/Siempre),
     Añadir paso, Guardar/Cancelar (el botón Grabar no se añade hasta que se haga la fase de grabación). En marcha: solo lectura con el paso actual resaltado.
  7. `AddStepScreen` — rejilla con las 7 acciones (más las registradas por otros mods).
  8. `StepParamsScreen` — formulario genérico por acción: cada `NpcAction` integrada aporta un descriptor de campos
     (`ParamField`: texto, número, entero, enum, bool, coordenadas con botón «mi posición»).
  9. `ExportScreen` (texto + Copiar) e `ImportScreen` (pegar, validar, nombre nuevo).
  10. `ConfigScreen` — permisos, prefijo, color con vista previa; solo lectura si no es operador.

## Grabación (R29, última fase)

- Servidor: mientras un jugador graba, mixins/eventos sobre `ServerGamePacketListenerImpl` registran movimiento y giro,
  salto, agacharse, correr, minado (inicio/fin), colocar/usar sobre bloque, atacar, cambiar ranura, cambiar de mano,
  soltar y chat/comandos. Se resumen en pasos: movimiento → puntos de paso unidos por tramos rectos; pausas → `wait`
  redondeado a 10 ticks (se ignoran < 10); romper → `block break`; giros solo antes de una acción o si cambian > 15°.
- Acciones no soportadas (clics en inventarios/cofres, fabricar, montar, élitros, creativo): no se graban, se avisa al
  jugador (mensaje en la barra de acción) y se inserta un paso `unrecorded`.
- Cliente: indicador en pantalla (HUD) con tiempo y número de pasos; la tecla del gestor detiene la grabación y abre la
  revisión (`SequenceEditorScreen` en modo «Revisar grabación», con lista de objetos necesarios).

## Fases

Cada fase la implementa un subagente; el orquestador revisa el diff, compila, prueba y hace un commit en `main`.

| Fase | Entrega | Verificación |
| --- | --- | --- |
| 0 | Proyecto base, plan, guía para agentes | `./gradlew build` |
| 1 | `model` + `store` + `TemplateCodec` + `action` (API y descripción/validación de las 8 acciones, sin ejecución) | Pruebas JUnit del modelo, validación, JSON y plantillas |
| 2 | `npc`: jugador falso, aparecer/desconectar, inmortal, sin hambre, equipo prefijo/color, servidor lleno; `/npc create/spawn/despawn/list/delete` mínimos | `build` + gametest: aparece, cuenta como jugador, no recibe daño, no pierde comida |
| 3 | `run`: `SequenceRunner`, `NpcInput` y ejecución de las 8 acciones; controles | gametests por acción (moverse, romper, colocar, esperar, bucle, pausa/reanudar, fallo) |
| 4 | Comandos completos (R22) y permisos (R25), configuración | `build` + gametest de permisos |
| 5 | Red, sincronización, inventario como cofre (R20) | `build` + revisión |
| 6 | Cliente: atajo y todas las pantallas | `build` + prueba manual con `runClient` |
| 7 | Grabación (R29) — APLAZADA: no implementar hasta que se pida | — |

Fuera de alcance: persistencia de NPCs entre reinicios, skins, pathfinding, condiciones y disparadores (ideas descartadas).

## Riesgos

- La API de 26.3 puede diferir de la que conoce el modelo: consultar siempre las fuentes decompiladas (ver `AGENTS.md`).
- Un jugador real con el mismo nombre que un NPC: se impide al crear el NPC; si un jugador real entra después con ese nombre,
  el NPC se desconecta para evitar el conflicto.
- Equipos del marcador: si el servidor ya usa equipos para otra cosa, el NPC queda en el nuestro (documentarlo).
