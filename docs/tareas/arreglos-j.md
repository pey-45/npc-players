# Tarea J — arreglar los dos fallos de la ronda de cobertura

Proyecto Fabric 26.3 (nombres Mojang). Java 25: `export JAVA_HOME="C:/Users/pey/.jdks/temurin-25"`.
Fuentes de Minecraft descompiladas en `.ref/mc-common`. Detalle de los fallos en `docs/COBERTURA.md`.

## Fallo 1 — R2: los NPCs no suman estadísticas de movimiento

Minecraft solo llama a `ServerPlayer.checkMovementStatistics(dx, dy, dz)` desde
`ServerGamePacketListenerImpl.handleMovePlayer`, con paquetes del cliente. El NPC no tiene cliente.

Arreglo: en `src/main/java/com/pey/npcplayers/npc/NpcPlayer.java`, dentro de `tick()`:

1. Guarda `getX()/getY()/getZ()` antes de `super.tick()`.
2. Después de `doTick()` llama a `checkMovementStatistics` con la diferencia, solo si el NPC no va montado.

Cambio mínimo: sin clases nuevas ni helpers.

Prueba: en `src/gametest/java/com/pey/npcplayers/gametest/NpcBehaviorGameTest.java`, reactiva `walkingCountsStats`.
Vuelve a ponerle `@GameTest(maxTicks = TIMEOUT)` como a las demás y quita el comentario `// FALLO DEL MOD`.
Debe pasar: tras andar, `WALK_ONE_CM` > 0.

## Fallo 2 — R28: importar una plantilla con acciones desconocidas se rechaza

Lo que pide el requisito: las acciones desconocidas de una plantilla importada se convierten en pasos «no
disponibles». La plantilla se importa igualmente y el runner se pausa al llegar a ese paso; esto último ya funciona.

Hoy `NpcValidator.validate` añade `npcplayers.error.unknown_action` por cada acción no registrada. Como importar,
crear y guardar validan con él, la plantilla se rechaza.

Arreglo:

- En `src/main/java/com/pey/npcplayers/model/NpcValidator.java`, una acción con id válido pero no registrada deja de
  ser un error: ese paso no se valida.
  - Un paso con id `null` sigue siendo error.
  - Las acciones registradas se siguen validando igual.
- El comando `npc step add` debe seguir rechazando acciones desconocidas (lo hace aparte, en `NpcCommand.stepAdd`):
  no lo toques.
- Actualiza `src/test/java/com/pey/npcplayers/NpcValidatorTest.java` (`validatesSteps`): una acción desconocida ya
  no da error.
- Reactiva `templateWithUnknownStepPauses` en `NpcBehaviorGameTest.java` igual que la otra. Si tenías que adaptar
  lo que comprueba, que sea esto:
  1. La plantilla se importa.
  2. `TemplateCodec.unavailableSteps` marca el paso.
  3. Al arrancar, la secuencia se pausa con `npcplayers.error.unknown_action`.
- Busca otros sitios que dependan de que el validador rechace acciones desconocidas
  (`grep -rn unknown_action src`) y comprueba que siguen teniendo sentido.

## Hecho cuando

- `./gradlew build` pasa: todas las pruebas de juego requeridas, sin ninguna desactivada.
- `./gradlew runGameTest` pasa 2 veces más seguidas.
- `./gradlew runClientGameTest` pasa.
- Solo tocas los archivos nombrados aquí. No haces commit.
