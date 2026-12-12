# Cobertura de pruebas — NPC Players

Fecha: 12-12-2026. Sin contar la grabación (R29), aplazada.

Leyenda:

- **A**: prueba automática. Corre con `./gradlew build` (JUnit + pruebas de juego) o con `./gradlew runClientGameTest`.
- **M**: probado a mano en el juego.
- ✅ cubierto y pasa · ⚠️ cubierto, pero hay un fallo · ⬜ sin cubrir

Pruebas automáticas que hay:

| Tipo | Dónde | Cuántas |
| --- | --- | --- |
| Unitarias (JUnit) | `src/test` | 56 |
| De juego, servidor | `src/gametest/.../gametest` | 54 |
| De juego, cliente | `NpcScreensClientGameTest` | 1, con decenas de clics y comprobaciones |

Pruebas manuales:

- **Un jugador**, sesiones anteriores: todas las pantallas a varios tamaños de ventana.
- **Servidor dedicado**, esta sesión: dos clientes, `Admin` (operador) e `Invitado` (no operador), con un máximo de 3
  jugadores, más un reinicio del servidor.

## Por requisito

| R | Requisito | A | M | Cómo se ha probado |
| --- | --- | --- | --- | --- |
| R1 | Jugador real | ✅ | ✅ | **A:** `npcSpawnsAndIsImmortal`, `spawnFailsWhenServerIsFull`.<br>**M:** sale en `/list` y en la lista de jugadores del servidor dedicado. |
| R2 | Mobs lo atacan | ✅ | ✅ | **A:** `mobTargetsNpcWithoutHurtingIt`.<br>**M:** un zombi fue directo a por el NPC y 70 slimes lo rodearon sin hacerle daño. |
| R2 | Se le puede empujar | ✅ | ✅ | **A:** `npcCanBePushed`.<br>**M:** los mobs lo movieron de su posición. |
| R2 | Cuenta para dormir | ✅ | — | **A:** `npcCountsForSleeping`. |
| R2 | Carga chunks | ✅ | — | **A:** `npcLoadsPlayerChunks`. |
| R2 | Logros | ✅ | — | **A:** `advancementsCanBeAwarded`. |
| R2 | Estadísticas | ✅ | — | **A:** `walkingCountsStats`. El fallo 1 está corregido: andar ya suma `WALK_ONE_CM`. |
| R3 | Inmortal y sin hambre | ✅ | ✅ | **A:** `npcSpawnsAndIsImmortal`, `survivesAndDoesNotGetHungry`.<br>**M:** sigue con 20 de vida entre slimes y zombis. |
| R4 | Aparece en survival | ✅ | — | **A:** `survivesAndDoesNotGetHungry`. |
| R5 | Prefijo y color | ✅ | ✅ | **A:** `npcIsInConfiguredTeam`.<br>**M:** «[NPC] Robo» en aqua sobre la cabeza, en el chat y en `/list`; cambio de color desde Configuración. |
| R6 | Reglas del nombre | ✅ | ✅ | **A:** `NpcValidatorTest`, `crudAndSummaryJson`.<br>**M:** errores en el formulario de edición. |
| R7 | Posición de aparición | ✅ | ✅ | **A:** `netherPositionAndMissingDimension` (Nether y dimensión inexistente), `NpcJsonTest`.<br>**M:** diálogo Aparecer (guardada o junto al jugador) y `spawn saved`. |
| R8 | Secuencia de pasos | ✅ | ✅ | **A:** `NpcActionsGameTest` y `NpcActionVariantsGameTest`.<br>**M:** editor de secuencias. |
| R9 | Repetir | ✅ | ✅ | **A:** `repeatsTimes` (N veces), `repeatForeverKeepsRunning` (siempre), `startSpawnsAndRunsOnce` (una vez).<br>**M:** una vez, y «siempre» en el servidor dedicado. |
| R10 | Moverse | ✅ | ✅ | **A:** `moveWalksToDestination`, `moveReachesCoordinate`, `moveSprints`, `moveSneaks`, `moveJumps`, `moveSwims`, `moveIntoWallFailsStuck`.<br>**M:** andar N bloques. |
| R11 | Mirar | ✅ | ✅ | **A:** `lookAtAngle`, `lookAtBlock`, `lookAtEntity`, `lookAtMissingEntityPauses`.<br>**M:** mirar al jugador más cercano. |
| R12 | Atacar y usar | ✅ | — | **A:** `attackOnceDamages` (también sube la estadística de daño causado), `attackIntervalHitsTwice`, `useLeverPowersIt`, `useSnowballThrowsIt`. |
| R13 | Colocar y romper bloques | ✅ | — | **A:** `placesBlock`, `breaksBlock` (también sube la estadística de bloques picados). |
| R14 | Inventario | ✅ | ✅ | **A:** `inventorySelectsSlot`, `swapHandsMovesItem`, `dropOneItem`, `dropWholeStack`, `equipHelmet`, `equipNotEquippablePauses`.<br>**M:** seleccionar ranura. |
| R15 | Esperar | ✅ | ✅ | **A:** `waitFinishesAfterTicks`.<br>**M:** espera en ticks y en segundos. |
| R16 | Chat y comando | ✅ | ✅ | **A:** `chatCommandFinishes`, `chatAndCommandRunOncePerLoop`.<br>**M:** mensajes del NPC en el chat de otros jugadores. |
| R17 | Iniciar, pausar, reanudar, cancelar | ✅ | ✅ | **A:** `pauseAndResumeKeepIndex`, `cancelHandlerStopsFromRunningAndPaused`.<br>**M:** los cuatro botones. |
| R18 | Gestor con estado en vivo | ✅ | ✅ | **A:** `inventoryAndLiveSummary` y prueba de cliente (selección, botones, errores, tamaños).<br>**M:** «Paso 2 de 3 · Esperar» en vivo. |
| R19 | Editor de secuencias | ✅ | ✅ | **A:** prueba de cliente (clics en todas las pantallas).<br>**M:** añadir, editar, subir, quitar, guardar, cancelar. |
| R20 | Inventario como cofre | ✅ | ✅ | **A:** `inventoryAndLiveSummary`.<br>**M:** abrir y sacar objetos. |
| R21 | Atajo de teclado | ✅ | ✅ | **A:** prueba de cliente: con el atajo en J, la N no abre el gestor y la J sí.<br>**M:** cambiado a J en Opciones › Controles; la N deja de abrir el gestor y la J lo abre. El otro jugador seguía con su N. |
| R22 | Comandos | ✅ | ✅ | **A:** `commandsEditStore`.<br>**M:** `create`, `spawn`, `step add`, `repeat`, `start`, `config`, `despawn` y `list` por consola en el servidor dedicado. |
| R23 | API para otros mods | ✅ | — | **A:** `apiRegistersAndRunsCustomAction` (acción registrada desde fuera); todas las pruebas crean NPCs desde código. |
| R24 | Servidor dedicado y cliente | — | ✅ | **M:** servidor dedicado con dos clientes conectados. |
| R25 | Permisos de no operadores | ✅ | ✅ | **A:** `npcCannotUseMod`.<br>**M:** un no operador abre el gestor si está permitido; Configuración es solo de lectura («Only an operator can change the settings»); con `config nonops false` sale la pantalla «You cannot manage NPCs» y `/npc` no existe para él. |
| R26 | Límite = máximo del servidor | ✅ | ✅ | **A:** `spawnFailsWhenServerIsFull`.<br>**M:** con 2 jugadores y 1 NPC en un servidor de 3, el segundo da «The server is full». |
| R27 | Fabric 26.3 | ✅ | ✅ | Todo lo anterior corre en 26.3. |
| R28 | Plantillas | ✅ | ✅ | **A:** `TemplateCodecTest`, `templateWithUnknownStepPauses` (importa con un paso desconocido, que queda «no disponible» y pausa al llegar), `unknownStepPausesRun`. El fallo 2 está corregido.<br>**M:** duplicar, exportar e importar. |
| R29 | Grabar acciones | — | — | Aplazado. |
| R30 | Desconectar | ✅ | ✅ | **A:** `despawnHandlerRemovesPlayer`, `despawnWhileRunningCancelsRun`.<br>**M:** botón Desconectar y `npc despawn`. |
| R31 | Borrar | ✅ | ✅ | **A:** `deleteWhileRunningRemovesEverything`; prueba de cliente: tras cerrar el inventario abierto desde el diálogo se vuelve a él y se borra.<br>**M:** con el NPC en marcha y objetos, avisa de las dos cosas y ofrece «Open inventory»; tras vaciarlo solo queda el primer aviso; al confirmar lo cancela, lo desconecta y lo borra. |

Otras comprobaciones:

| Qué | A | M | Notas |
| --- | --- | --- | --- |
| Interfaz en español | ✅ | ✅ | Pruebas de cliente y prueba manual. |
| Interfaz en inglés | — | ✅ | Gestor, Configuración, borrar y sin permiso, en el servidor dedicado. |
| Pantallas en ventanas pequeñas | ✅ | ✅ | Capturas a 320×240, 480×253 y 512×274, más comprobación de que los botones caben. |
| Reinicio del servidor | — | ✅ | La definición y el inventario se conservan. El NPC no reaparece solo, como dice el plan. |
| Otras dimensiones | ✅ | — | Nether, End y dimensión inexistente (`dimension_missing`). |

## Fallos encontrados (corregidos el 13-12-2026)

1. **R2: los NPCs no suman estadísticas de movimiento.**
   - **Causa:** Minecraft solo cuenta la distancia recorrida al recibir paquetes de movimiento del cliente
     (`ServerGamePacketListenerImpl.handleMovePlayer`). El NPC no tiene cliente, y `NpcInput` no llama a
     `ServerPlayer.checkMovementStatistics`.
   - **Efecto:** `WALK_ONE_CM` y las demás distancias se quedan en 0. Las estadísticas de bloques rotos, golpes, etc.
     no se han comprobado.
   - **Prueba:** `walkingCountsStats`, desactivada.
2. **R28: no se puede importar una plantilla con acciones desconocidas.**
   - **Causa:** la vista previa marca bien los pasos «no disponibles», pero al importar `NpcValidator` rechaza la
     acción con `npcplayers.error.unknown_action`.
   - **Efecto:** la plantilla no se importa, cuando debería entrar con esos pasos marcados como no disponibles.
   - Si un NPC ya guardado tiene un paso de una acción que falta, el runner se pausa con error en ese paso
     (`unknownStepPausesRun`).
   - **Prueba:** `templateWithUnknownStepPauses`, desactivada.

Observaciones menores del servidor dedicado, corregidas el 13-12-2026:

- El paso Esperar se describe ahora como «Wait 2.0 seconds» / «Esperar 2.0 segundos».
- En el diálogo de borrar, al cerrar el inventario abierto con «Open inventory» se vuelve al diálogo, con los avisos
  actualizados.
- `npc create` y `npc setpos` usan la posición del comando, así que funcionan con `execute positioned`
  (comprobado en `commandsEditStore`).

## Qué queda sin probar

- **Rendimiento con muchos NPCs** a la vez: hasta el máximo del servidor, durante horas.
- **Otros mods instalados** a la vez (compatibilidad).
- **Latencia real:** un servidor remoto, no en local.
