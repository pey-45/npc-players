# Tarea H — pruebas de juego de las variantes de acciones

Proyecto Fabric 26.3 (nombres Mojang). Java 25: `export JAVA_HOME="C:/Users/pey/.jdks/temurin-25"`.
Ejecuta las pruebas con `./gradlew runGameTest` (servidor de pruebas, `max-players = 1`).

## Objetivo

Crear `src/gametest/java/com/pey/npcplayers/gametest/NpcActionVariantsGameTest.java` con pruebas de juego
(`@GameTest(maxTicks = 3000)`) para las acciones que aún no tienen ninguna. Registra la clase en
`src/gametest/resources/fabric.mod.json` (entrada `fabric-gametest`).

Copia el patrón de `NpcActionsGameTest.java`: `NpcTestSlot.acquire(helper, ...)` antes de hacer aparecer al NPC,
`NpcTestSlot.release(helper)` antes de `helper.succeed()`, suelo de piedra con `ground`, creación con
`NpcManager.create` + `spawn`, `startRun` y comprobación con `helper.succeedWhen(...)` (mejor) o `runAfterDelay`.
Usa nombres de NPC distintos (prefijo `Var`, máx. 16 caracteres). Mira los parámetros reales en
`src/main/java/com/pey/npcplayers/action/builtin/*.java`.

Pruebas a escribir (una por punto):

1. Mover hasta coordenada (`mode=coordinate`): acaba a ≤ 0,5 bloques del destino.
2. Mover corriendo (`gait=sprint`): mientras anda, `npc.isSprinting()` es true en algún tick; llega al destino.
3. Mover agachado (`gait=sneak`): `npc.isShiftKeyDown()` (o `isCrouching()`) true en algún tick; llega.
4. Saltar (`jump=true`): la Y del NPC sube por encima de la inicial en algún tick.
5. Nadar: piscina de agua de 2 de profundidad; el NPC cruza nadando y llega al destino (o al menos avanza ≥ 3 bloques).
6. Mirar a un ángulo (`target=angle`, yaw 90, pitch 30): `getYRot()`≈90 y `getXRot()`≈30 (tolerancia 1º).
7. Mirar a un bloque: el vector de vista apunta al centro del bloque (ángulo < 5º).
8. Mirar a una entidad (`entityType=minecraft:cow`, invoca una vaca con `helper.spawn`, sin IA: `setNoAi(true)`).
9. Mirar a una entidad que no existe: la secuencia queda PAUSED con error `npcplayers.error.run.no_entity`.
10. Atacar una vez (`button=attack`, `frequency=once`) a una vaca delante: la vaca recibe daño (vida < máxima).
11. Atacar cada N ticks (`frequency=interval`, `interval=10`, `durationTicks=60`): la vaca recibe ≥ 2 golpes
    (cuenta la vida o usa un `ArmorStand`/vaca con mucha vida; elige algo estable).
12. Usar sobre bloque (`button=use`): NPC mirando a una palanca (`Blocks.LEVER`) → la palanca queda `POWERED`.
13. Usar objeto (`button=use`) con un objeto que se consume o tiene efecto claro (p. ej. bola de nieve: aparece una
    entidad Snowball o baja la cuenta). Elige algo fiable en survival.
14. Inventario `swap_hands`: un objeto en la mano principal pasa a la secundaria.
15. Inventario `drop` sin `stack`: suelta 1 objeto (aparece una ItemEntity con cuenta 1; el inventario baja 1).
16. Inventario `drop` con `stack=true`: suelta el stack entero.
17. Inventario `equip`: con un casco de hierro en la mano, acaba en `EquipmentSlot.HEAD`.
18. Inventario `equip` con un objeto no equipable: PAUSED con `npcplayers.error.run.not_equippable`.
19. Repetir «siempre» (`RepeatMode.FOREVER` o como se llame en `RepeatMode`): tras varias vueltas sigue RUNNING
    y ha hecho ≥ 3 vueltas (p. ej. un paso Esperar de 5 ticks y mira el contador de vueltas del runner si existe,
    o cuenta mensajes de chat); luego `cancelRun` lo deja STOPPED.

Si una prueba revela un fallo real del mod (no de la prueba), NO lo arregles en `src/main`: deja la prueba
desactivada (`@GameTest(... )` quitado y un comentario `// FALLO DEL MOD: ...`) y apúntalo en
`docs/tareas/pruebas-h-resultado.md`.

## Hecho cuando

- `./gradlew runGameTest` pasa 3 veces seguidas.
- `docs/tareas/pruebas-h-resultado.md` lista cada prueba (pasa / desactivada y por qué).
- No tocas nada fuera de `src/gametest` y `docs/tareas`. No haces commit.
