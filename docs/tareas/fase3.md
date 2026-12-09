# Fase 3 — Ejecución de secuencias y acciones

Lee `AGENTS.md`, `docs/PLAN.md` (secciones «API de acciones», «Ejecución») y el código existente (`model`, `store`,
`action`, `npc`). Referencia técnica: `.ref/fabric-carpet/src/main/java/carpet/helpers/EntityPlayerActionPack.java`
(movimiento, mirar, clic izquierdo/derecho, minado progresivo con `handleBlockBreakAction`, colocar con `useItemOn`,
soltar, cambiar ranura). Comprueba cada firma en `.ref/mc-common/`. Escribe código propio.

## 1. `run/NpcInput`

Estado de entrada del NPC que se aplica en cada tick ANTES de su física (llámalo desde `NpcPlayer.tick()` antes de
`super.tick()`): `forward`/`strafe` (−1..1, se asignan a `zza`/`xxa` con el factor 0,3 si va agachado, como Carpet),
`jumping` (`setJumping`), `sneaking` (`setShiftKeyDown`), `sprinting` (`setSprinting`). Métodos: `look(yaw, pitch)`,
`lookAt(Vec3)`, `setMovement(forward, strafe)`, `setJumping`, `setSneaking`, `setSprinting`, `releaseAll()`
(todo a cero/falso y aborta un minado en curso). Una instancia por `NpcPlayer` (`npc.input()`).

## 2. `ActionContext`

Amplíalo con: `NpcPlayer npc()`, `NpcInput input()`, `int ticksInStep()` (ticks desde `start` del paso actual; el runner
lo incrementa) y un `Map<String, Object> state()` que se vacía en cada `start` para guardar estado propio de la acción.
Mantén `player()`.

## 3. Implementa `start`/`tick`/`stop` de las acciones integradas (`action/builtin`)

Respeta los parámetros de la fase 1. Errores como claves `npcplayers.error.run.*` (añádelas a `es_es.json` y `en_us.json`).

- `move`: calcula el destino al empezar (`blocks` → posición actual + N bloques en la dirección; `facing` usa el giro actual
  redondeado a la dirección cardinal más cercana; `coordinate` → x, y, z). Cada tick: mira horizontalmente al destino, avanza
  (`forward = 1`), aplica la forma (sprint/sneak), salta si `jump` o si está en el agua (para nadar). DONE cuando la
  distancia horizontal ≤ 0,3 (y suelta las teclas). FAILED `run.stuck` si en 40 ticks no ha avanzado 0,05 bloques.
- `look`: `angle` → yaw/pitch; `block` → centro del bloque; `entity` → la entidad más cercana del tipo en 32 bloques
  (FAILED `run.no_entity` si no hay); `nearest_player` → el jugador real más cercano (no otros NPC) en 64 bloques
  (FAILED `run.no_player`). DONE en el mismo tick.
- `click`: `attack` / `use` como `EntityPlayerActionPack` (objetivo según el rayo de la vista: entidad, bloque o aire;
  alcance del jugador en survival). `once` → un clic y DONE. `continuous` → un clic por tick durante `durationTicks`.
  `interval` → un clic cada `interval` ticks durante `durationTicks`. Con `use` continuo sobre un objeto que se usa
  manteniendo (comer, arco), mantén el uso como Carpet. `stop` suelta el uso.
- `block`: `break` → mira al bloque; minado progresivo con `handleBlockBreakAction` START/STOP como Carpet hasta que el
  bloque sea aire (DONE). Si ya es aire → DONE. FAILED `run.out_of_reach` si está a más de 4,5 bloques del ojo;
  `run.timeout` tras 600 ticks. `stop` aborta (`ABORT_DESTROY_BLOCK`). `place` → mira al bloque destino y usa el objeto de
  la mano principal (`useItemOn`) contra una cara de un bloque vecino sólido; DONE si el bloque deja de ser aire o
  reemplazable; FAILED `run.cannot_place` (mano vacía, sin vecino sólido o fuera de alcance).
- `inventory`: `select_slot` (1–9 → `getInventory().setSelectedSlot(slot-1)`), `swap_hands`, `drop` (objeto o stack de la
  mano principal, como `drop` de Carpet), `equip` (mueve el objeto de la ranura `slot` a su hueco de armadura según su
  `EquipmentSlot`; FAILED `run.not_equippable`). DONE en el mismo tick.
- `wait`: DONE cuando `ticksInStep >= ticks`.
- `chat`: `message` → envía el mensaje al chat como lo enviaría el jugador (busca cómo emite el servidor un chat de un
  jugador, p. ej. `PlayerList.broadcastChatMessage` con un `PlayerChatMessage.system(...)` / `unsigned`); `command` →
  `server.getCommands().performPrefixedCommand(npc.createCommandSourceStack(), text)` (quita la `/` inicial). DONE.
- `unrecorded`: DONE al instante.

## 4. `run/SequenceRunner`

Uno por NPC conectado (el `NpcManager` los crea al aparecer y los elimina al desconectarse). Estado: `NpcRunState state`,
`int stepIndex`, `int loop` (vueltas completadas), `@Nullable String error`, más la acción y el contexto actuales.
- `start()`: requiere al menos un paso (si no, devuelve la clave `npcplayers.error.run.empty`); copia la secuencia de la
  definición (para que editarla no afecte a la ejecución en curso), índice 0, vuelta 0, RUNNING, llama a `start` del paso 0.
- `pause()`: solo desde RUNNING; `stop()` de la acción, `input.releaseAll()`, PAUSED.
- `resume()`: solo desde PAUSED; borra `error`, vuelve a llamar a `start()` del paso actual, RUNNING.
- `cancel()`: `stop()`, `releaseAll()`, índice 0, vuelta 0, STOPPED, borra `error`.
- `tick()` (solo RUNNING): `tick` de la acción; DONE → siguiente paso (puede encadenar como mucho un paso nuevo por tick);
  al acabar la lista según `RepeatMode` (ONCE → STOPPED; TIMES → hasta `times` vueltas; FOREVER → vuelve a 0 y
  `loop++`). FAILED → PAUSED con `error`. Acción no registrada → PAUSED con `npcplayers.error.unknown_action`.
  Cualquier excepción de una acción se registra en el log y deja el NPC PAUSED con `npcplayers.error.run.exception`.
- Getters para el gestor: `state()`, `stepIndex()`, `stepCount()`, `loop()`, `error()`.
- `NpcManager`: tick en `ServerTickEvents.END_SERVER_TICK` para todos los runners; métodos `start/pause/resume/cancel(name)`
  que devuelven `null` si va bien o una clave de error (NPC no conectado, estado no válido).
- Al desconectar o borrar un NPC: `cancel()` de su runner.

## 5. Comandos de prueba

Añade a `/npc`: `start|pause|resume|cancel <nombre>` y `step add <nombre> <json>` (añade un paso con JSON
`{"action":"npcplayers:wait","params":{"ticks":20}}`), `step clear <nombre>`, `repeat <nombre> once|forever|times <n>`.
Solo operadores por ahora.

## 6. Pruebas dentro del juego (`src/gametest/java/...`, regístralas en `src/gametest/resources/fabric.mod.json`)

Una clase `NpcActionsGameTest`. Cada prueba crea un NPC con nombre único en la zona de la prueba
(`helper.absolutePos(...)`) y usa `helper.succeedWhen`/`runAfterDelay`; desconéctalo al terminar. Casos:
1. `wait` 20 ticks → el runner pasa a STOPPED tras ~20 ticks.
2. `move` 3 bloques al este sobre suelo plano → acaba a ≤ 0,5 del destino.
3. `move` contra un muro → PAUSED con `run.stuck`.
4. `block break` de un bloque de tierra delante → el bloque es aire.
5. `block place` con tierra en la mano → aparece el bloque.
6. `inventory select_slot 3` → ranura seleccionada 2.
7. Repetir `times 3` con un `wait` de 1 tick → `loop` llega a 3 y STOPPED.
8. `pause`/`resume` conservan el índice.
9. `chat command` `say hola` no lanza excepción y termina.
Usa las plantillas de estructura vacías por defecto y coloca los bloques con `helper.setBlock`.

## Hecho cuando

`./gradlew build` y `./gradlew runGameTest` pasan (incluidas las pruebas de la fase 2). No hagas commit.
