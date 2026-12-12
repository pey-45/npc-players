# Tarea I — pruebas de juego de jugador real, API, borrado, plantillas y dimensiones

Proyecto Fabric 26.3 (nombres Mojang). Java 25: `export JAVA_HOME="C:/Users/pey/.jdks/temurin-25"`.
Ejecuta las pruebas con `./gradlew runGameTest` (servidor de pruebas, `max-players = 1`).

## Objetivo

Crear `src/gametest/java/com/pey/npcplayers/gametest/NpcBehaviorGameTest.java` con pruebas de juego
(`@GameTest(maxTicks = 3000)`) y registrarla en `src/gametest/resources/fabric.mod.json` (entrada `fabric-gametest`).

Copia el patrón de `NpcActionsGameTest.java`: `NpcTestSlot.acquire(helper, ...)` antes de hacer aparecer al NPC,
`NpcTestSlot.release(helper)` antes de `helper.succeed()`, creación con `NpcManager.create` + `spawn`.
Nombres de NPC con prefijo `Beh` (máx. 16 caracteres). Lee `docs/REQUISITOS.md` para el significado de cada R.

Pruebas a escribir:

1. R2 mobs: un zombi (`helper.spawn(EntityType.ZOMBIE, ...)`) junto al NPC acaba con `getTarget()` == NPC.
   El NPC no pierde vida (R3).
2. R2 empujable: el NPC se puede empujar (p. ej. `npc.push(...)` o `isPushable()` true) y su posición cambia.
3. R2 dormir: con el NPC en el mundo, `ServerLevel` cuenta al NPC entre los jugadores para dormir
   (busca en `.ref/mc-common` cómo lo calcula `SleepStatus` y comprueba que el NPC está incluido en la cuenta).
4. R2 carga de chunks: el chunk del NPC está cargado como chunk de jugador (`ChunkMap`/`DistanceManager`; busca la API
   en `.ref/mc-common`; p. ej. que el chunk a 4–5 chunks del NPC esté cargado y en entidad-tickeo).
5. R2 estadísticas: tras andar con un paso Mover, `npc.getStats().getValue(Stats.CUSTOM.get(Stats.WALK_ONE_CM))` > 0.
6. R2 logros: `npc.getAdvancements()` existe y se puede conceder uno con `award` sin error.
7. R3/R4: aparece en `GameType.SURVIVAL`, `getFoodData().getFoodLevel()` no baja tras correr un rato, y tras
   `hurtServer` con daño grande sigue vivo con la misma vida.
8. R5: el NPC está en el equipo del mod (`NpcTeam`) y el prefijo del equipo contiene `ModConfig.prefix()`;
   el color del equipo es el de la configuración.
9. R23 API: registra una acción de prueba con `ActionRegistry.register(...)` (clase anidada que implementa
   `NpcAction`, id `npcplayers-gametest:marca`, que pone una bandera y devuelve DONE); una secuencia que la usa se
   ejecuta y la bandera queda puesta. Mira `src/test/java/com/pey/npcplayers/TestActions.java` como ejemplo.
10. R23 API: crear un NPC desde código (`NpcManager.create` + `spawn`) — ya lo hacen las demás pruebas; no repitas.
11. R28: importar una plantilla (`TemplateCodec`) con un paso de id desconocido (`otro:mod_no_existe`): se importa,
    y `TemplateCodec.unavailableSteps` devuelve ese índice; arrancar la secuencia no ejecuta ese paso como válido
    (mira qué hace el runner con pasos desconocidos: debe pausar con error o saltarlo; comprueba lo que haga el código
    y documéntalo).
12. R31: borrar (`NpcManager.delete`) un NPC con la secuencia en marcha: queda desconectado (no está en la lista de
    jugadores), el runner desaparece, la definición no está en el store.
13. R30: `despawn` con la secuencia en marcha: la cancela, la definición sigue en el store.
14. R26: con el servidor lleno (max-players = 1 y el NPC ya dentro), `spawn` de otro NPC falla con el error de
    servidor lleno (mira `SpawnResult`/claves de error) y no cambia la cuenta de jugadores.
15. Dimensiones: hacer aparecer un NPC con `SavedPosition` en `minecraft:the_nether` (obtén el nivel con
    `server.getLevel(Level.NETHER)`; pon una plataforma de piedra en esa posición) y comprobar que `npc.level()` es el
    Nether. Y una `SavedPosition` con dimensión inexistente (`npcplayers:no_existe`): `spawn` falla con un error
    claro o usa una posición por defecto — comprueba lo que haga el código y documéntalo.

Si una prueba revela un fallo real del mod (no de la prueba), NO lo arregles en `src/main`: deja la prueba
desactivada (sin `@GameTest` y con un comentario `// FALLO DEL MOD: ...`) y apúntalo en
`docs/tareas/pruebas-i-resultado.md`.

## Hecho cuando

- `./gradlew runGameTest` pasa 3 veces seguidas.
- `docs/tareas/pruebas-i-resultado.md` lista cada prueba (pasa / desactivada y por qué).
- No tocas nada fuera de `src/gametest` y `docs/tareas`. No haces commit.
