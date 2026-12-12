# Arreglos A — Desconectar y Cancelar no funcionan en un mundo de un jugador

Lee `AGENTS.md` y `docs/PENDIENTES.md` (punto 1). Trabaja SOLO en código de servidor/red y pruebas
(`src/main/java/.../npc`, `.../net`, `.../run`, `src/gametest`). **No toques** `src/client/**` ni los archivos de idioma
(otro agente trabaja en ellos a la vez); si necesitas una clave de texto nueva, dilo en el resumen.

## Síntoma
En el cliente de desarrollo, mundo de un jugador (servidor integrado), con un NPC conectado y su secuencia PAUSADA por
error: pulsar «Desconectar» (`DespawnNpcC2S`) o «Cancelar» (`ControlC2S` op `cancel`) en el gestor no tiene ningún efecto,
ni siquiera tras cerrar y abrir el gestor. Sin errores en el log. «Iniciar» (`ControlC2S` op `start`), Borrar, Importar y
Guardar sí funcionan. Las pruebas `runGameTest` (servidor dedicado de pruebas) llaman a `NpcManager.despawn` directamente y
pasan.

## Qué hacer
1. Encuentra la causa leyendo el recorrido completo: botón de `ManagerScreen` → `ClientNet.despawnNpc/control` → registro
   del payload y su `CODEC` en `NpcNetwork` → `ServerNetHandlers` (hilo en que se ejecuta, `requireUse`, `runChange`) →
   `NpcManager.despawn` (`server.schedule(new TickTask(...))`: comprueba en `.ref/mc-common` cuándo se ejecuta un `TickTask`
   en `MinecraftServer`/`BlockableEventLoop` y si `getPlayer(uuid)` y `connection.onDisconnect` funcionan para el NPC) y
   `cancelRun` desde PAUSED (y `SequenceRunner.cancel`). Comprueba también que el `ResultS2C` con error llega y se muestra.
   Hipótesis a descartar: codec C2S que no coincide entre cliente y servidor, nombre con mayúsculas, el `requestId`,
   tareas programadas que nunca corren, el NPC que se vuelve a conectar, el runner que se recrea.
2. Corrígelo de forma sencilla (por ejemplo, desconectar directamente en el hilo del servidor si ya estás en él).
3. Añade pruebas de juego que ejecuten los **manejadores reales** (no solo `NpcManager`): para Desconectar y para Cancelar
   desde PAUSED y desde RUNNING, comprobando que el NPC sale de la lista de jugadores y que el estado pasa a STOPPED.
   Si la causa está en el codec, añade una prueba JUnit de ida y vuelta de ese payload.
4. Añade un registro `LOGGER.debug` mínimo en los manejadores de control si te ayuda, sin ensuciar el log normal.

## Hecho cuando
`./gradlew build --console=plain` y `./gradlew runGameTest --console=plain` pasan. No hagas commit. Resume la causa exacta,
el arreglo y los archivos tocados.
