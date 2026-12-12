# Tarea H — resultado de las pruebas de juego de las variantes

Clase: `src/gametest/java/com/pey/npcplayers/gametest/NpcActionVariantsGameTest.java`
Registrada en `src/gametest/resources/fabric.mod.json` (`fabric-gametest`).

Comando: `export JAVA_HOME=C:/Users/pey/.jdks/temurin-25 && ./gradlew runGameTest --console=plain`

Resultado: **3 ejecuciones seguidas correctas**. En las tres, el servidor de pruebas terminó con
`39 GAME TESTS COMPLETE` y `All 39 required tests passed :)` (las 19 nuevas más las 20 que ya existían).

## Pruebas

| # | Prueba | Método | Estado |
|---|--------|--------|--------|
| 1 | Mover hasta coordenada (`mode=coordinate`), acaba a ≤ 0,5 bloques | `moveReachesCoordinate` | Pasa |
| 2 | Mover corriendo (`gait=sprint`), se le ve corriendo y llega | `moveSprints` | Pasa |
| 3 | Mover agachado (`gait=sneak`), se le ve agachado y llega | `moveSneaks` | Pasa |
| 4 | Saltar (`jump=true`), la Y sube en algún tick | `moveJumps` | Pasa |
| 5 | Nadar en piscina de 2 de profundidad, cruza y avanza ≥ 3 bloques | `moveSwims` | Pasa |
| 6 | Mirar a un ángulo (yaw 90, pitch 30) con tolerancia de 1º | `lookAtAngle` | Pasa |
| 7 | Mirar a un bloque, el vector de vista apunta a su centro (< 5º) | `lookAtBlock` | Pasa |
| 8 | Mirar a una vaca sin IA | `lookAtEntity` | Pasa |
| 9 | Mirar a una entidad inexistente, PAUSED con `run.no_entity` | `lookAtMissingEntityPauses` | Pasa |
| 10 | Atacar una vez, la vaca recibe daño | `attackOnceDamages` | Pasa |
| 11 | Atacar cada 10 ticks durante 60, la vaca recibe ≥ 2 golpes | `attackIntervalHitsTwice` | Pasa |
| 12 | Usar sobre una palanca, queda `POWERED` | `useLeverPowersIt` | Pasa |
| 13 | Usar una bola de nieve, baja la cuenta al lanzarla | `useSnowballThrowsIt` | Pasa |
| 14 | `swap_hands`, el objeto pasa de la mano principal a la secundaria | `swapHandsMovesItem` | Pasa |
| 15 | `drop` sin `stack`, suelta 1 y el inventario baja en 1 | `dropOneItem` | Pasa |
| 16 | `drop` con `stack=true`, suelta el stack entero | `dropWholeStack` | Pasa |
| 17 | `equip`, un casco de hierro acaba en `EquipmentSlot.HEAD` | `equipHelmet` | Pasa |
| 18 | `equip` con un objeto no equipable, PAUSED con `run.not_equippable` | `equipNotEquippablePauses` | Pasa |
| 19 | Repetir «siempre», sigue en marcha con ≥ 3 vueltas y `cancelRun` lo para | `repeatForeverKeepsRunning` | Pasa |

No hubo que desactivar ninguna prueba: no se detectó ningún fallo real del mod.

## Decisiones

- La prueba de mirar a una entidad inexistente usa `minecraft:ender_dragon`: es un tipo válido registrado pero
  nunca aparece cerca del área de pruebas, así que el error `run.no_entity` es determinista y no depende de que otra
  prueba haya dejado una vaca cerca.
- Para contar los golpes de la prueba de ataque por intervalos se usa una vaca con 200 de vida y resistencia al
  empuje 1,0; así no muere ni sale del alcance y cada bajada de vida se cuenta como un golpe.
- La piscina de natación se construye con agua en dos capas (`y=2` y `y=3`) sobre el suelo de piedra.
