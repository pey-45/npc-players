# Resultado — Tarea I

Clase creada: `src/gametest/java/com/pey/npcplayers/gametest/NpcBehaviorGameTest.java`.
Registrada en `src/gametest/resources/fabric.mod.json` (entrada `fabric-gametest`).

Ejecución (con `export JAVA_HOME=C:/Users/pey/.jdks/temurin-25`):

- `./gradlew runGameTest --console=plain` — 3 veces seguidas: **33 pruebas requeridas, todas pasan**.
- `./gradlew build --console=plain` — **BUILD SUCCESSFUL** (incluye las pruebas JUnit y `runGameTest`).
- No se ha tocado nada fuera de `src/gametest` y `docs/tareas`.

## Pruebas

| # | Requisito | Prueba | Resultado |
| --- | --- | --- | --- |
| 1 | R2 mobs / R3 | `mobTargetsNpcWithoutHurtingIt` | PASA. Un zombi junto al NPC acaba con `getTarget() == NPC` y la vida del NPC no cambia. |
| 2 | R2 empujable | `npcCanBePushed` | PASA. `npc.push(...)` mueve al NPC. `isPushable()` es false como en cualquier jugador (los jugadores son `isAlwaysTicking`), así que se comprueba el empujón real. |
| 3 | R2 dormir | `npcCountsForSleeping` | PASA. Con una cama, `startSleeping` + `ServerLevel.updateSleepingPlayerList` hacen que el `SleepStatus` real del nivel cuente 1 jugador activo y 1 durmiendo (`sleepersNeeded(100) == 1`, `amountSleeping() == 1`). `sleepStatus` no tiene getter público: se lee por reflexión desde la prueba. |
| 4 | R2 carga de chunks | `npcLoadsPlayerChunks` | PASA. El chunk del NPC y el chunk a 4 están cargados y en entidad-tickeo (`DistanceManager.inEntityTickingRange`). El `GameTestServer` crea su `PlayerList` con distancia de simulación 0, así que la prueba la sube a 5 y la restaura al terminar. |
| 5 | R2 estadísticas | `walkingCountsStats` | **DESACTIVADA — FALLO DEL MOD.** Un paso Mover no incrementa `Stats.WALK_ONE_CM`: las estadísticas de movimiento solo se suman en `ServerGamePacketListenerImpl.handleMovePlayer`, que procesa paquetes de cliente, y un NPC sin cliente no envía ninguno. El mod no llama a `ServerPlayer.checkMovementStatistics` desde sus entradas. |
| 6 | R2 logros | `advancementsCanBeAwarded` | PASA. `getAdvancements()` existe y `award` concede `minecraft:story/root` sin error. |
| 7 | R3 / R4 | `survivesAndDoesNotGetHungry` | PASA. Aparece en `SURVIVAL`, la comida sigue en 20 tras correr 200 ticks y `hurtServer` con 1000 de daño no cambia la vida. |
| 8 | R5 | `npcIsInConfiguredTeam` | PASA. Está en el equipo `npcplayers`, el prefijo contiene `ModConfig.prefix()` y el color coincide con `ModConfig.color()`. |
| 9 | R23 API | `apiRegistersAndRunsCustomAction` | PASA. Se registra `npcplayers-gametest:marca` con `ActionRegistry.register`, la secuencia la ejecuta y deja la bandera puesta (devuelve `DONE`). |
| 10 | R23 crear desde código | (sin prueba propia) | Cubierto por todas las pruebas que usan `NpcManager.create` + `spawn`, como pedía el enunciado. |
| 11 | R28 plantilla con paso desconocido | `templateWithUnknownStepPauses` | **DESACTIVADA — FALLO DEL MOD.** `TemplateCodec.decode` conserva la definición y `unavailableSteps` devuelve el índice 1, pero `ServerNetHandlers.importNpc` valida con `NpcValidator` y rechaza la acción no registrada con `npcplayers.error.unknown_action`; la plantilla no se puede importar. |
| 11b | R28 comportamiento del runner | `unknownStepPausesRun` | PASA. Con la definición decodificada guardada directamente en el store (como quedaría en un mundo sin el mod de la acción), al arrancar la secuencia el runner queda `PAUSED` con `npcplayers.error.unknown_action` en el paso 1. |
| 12 | R31 borrar | `deleteWhileRunningRemovesEverything` | PASA. Borrar con la secuencia en marcha desconecta al NPC, lo saca de `PlayerList`, deja el runner `STOPPED`/eliminado y quita la definición del store. |
| 13 | R30 desconectar | `despawnWhileRunningCancelsRun` | PASA. `despawn` cancela la secuencia y la definición sigue en el store. |
| 14 | R26 servidor lleno | `spawnFailsWhenServerIsFull` | PASA. Con `max-players = 1` y un NPC dentro, el segundo `spawn` devuelve `npcplayers.error.server_full` y la cuenta de jugadores no cambia. |
| 15 | Dimensiones | `netherPositionAndMissingDimension` | PASA. Un NPC con `SavedPosition` en `minecraft:the_nether` aparece en el nivel del Nether. Una dimensión inexistente (`npcplayers:no_existe`) se rechaza al crear con `npcplayers.error.dimension_missing` y `spawn` también devuelve ese error (no usa posición por defecto); para comprobar `spawn` la definición inválida se pone directamente en el store. |

## Fallos reales encontrados (no corregidos en `src/main`)

1. **R2 estadísticas**: los NPC no suman estadísticas de movimiento. `ServerPlayer.checkMovementStatistics` solo se
   invoca desde `ServerGamePacketListenerImpl.handleMovePlayer` (paquetes del cliente), y las entradas de `NpcInput` no
   lo llaman. Resultado: `WALK_ONE_CM` sigue en 0 tras andar.
2. **R28 importar plantillas con acciones desconocidas**: `NpcValidator.validate` marca cualquier acción no registrada
   como `npcplayers.error.unknown_action`, y tanto `ServerNetHandlers.importNpc` como `NpcManager.create` validan con
   `validateOnServer`. El `NpcValidator` impide conservar el paso como «no disponible», aunque
   `TemplateCodec.unavailableSteps` y la vista previa sí lo detecten.
