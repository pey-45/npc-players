# Arreglos G — Prueba de movimiento inestable

Lee `AGENTS.md`. Trabaja en `src/gametest/**` y, solo si la causa está en el mod, en `src/main/java/.../run` o
`.../action`. No toques `src/client/**`.

## Síntoma
`NpcActionsGameTest.moveWalksToDestination` (`move_walks_to_destination`) falla de vez en cuando con `./gradlew build` o
`./gradlew runGameTest` (unas 2 de cada 10 ejecuciones). Cuando falla, su NPC no se desconecta y, como el servidor de
pruebas tiene `max-players = 1`, las pruebas siguientes esperan sitio y fallan en cadena.

## Qué hacer
1. Ejecuta `./gradlew runGameTest` muchas veces (al menos 15) y guarda el mensaje exacto del fallo para encontrar la causa
   (plazo demasiado corto, terreno o bloques de la estructura de prueba, posición inicial no centrada, NPC que choca y
   se pausa, carga de chunks, prueba que comparte tiempo con otra...).
2. Arregla la causa. Si la prueba es la culpable, hazla determinista (suelo plano y despejado, destino alcanzable, plazo
   holgado, esperar con `succeedWhen` en lugar de un tick fijo). Si es el mod, arréglalo y dilo.
3. **Limpieza siempre:** cualquier prueba que conecte un NPC debe desconectarlo también si falla (por ejemplo, con
   `helper.onEachTick`/un `finally`, o un mecanismo común de limpieza en todas las pruebas de NPC), para que un fallo no
   arrastre a las demás. Aplícalo a todas las pruebas de juego que conectan NPCs.
4. Comprueba que ya no falla: **20 ejecuciones seguidas** de `./gradlew runGameTest` sin ningún fallo.

## Hecho cuando
`./gradlew build` pasa y las 20 ejecuciones seguidas pasan. No hagas commit. Resume la causa, el arreglo y los archivos.
