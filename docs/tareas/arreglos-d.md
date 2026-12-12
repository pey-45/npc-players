# Arreglos D — El paso Chat se ejecuta dos veces (2.ª ronda)

Lee `AGENTS.md`. Trabaja solo en código de servidor (`src/main/java/.../run`, `.../action`, `.../npc`) y pruebas
(`src/gametest/java/.../gametest`, `src/test`). **No toques** `src/client/**` ni los idiomas (otro agente trabaja allí).

## Síntoma
Secuencia «Inventario: seleccionar ranura 1 → Chat: decir “Hola desde el NPC” → Moverse 5 bloques», repetir una vez.
Al pulsar Iniciar, el registro muestra el mensaje **dos veces en el mismo tick**:
```
[Server thread/INFO] <[NPC] Minero> Hola desde el NPC
[Server thread/INFO] <[NPC] Minero> Hola desde el NPC
```

## Qué hacer
1. Encuentra la causa en `SequenceRunner` y la acción de chat (¿se llama `start` y `tick` en el mismo tick, se ejecuta al
   arrancar y otra vez al avanzar, hay dos runners para el mismo NPC al hacer aparecer + iniciar...?). Revisa si las demás
   acciones instantáneas (inventario, comando) tienen el mismo problema.
2. Arréglalo y añade una prueba de juego que cuente los mensajes (o ejecuciones) de un paso Chat y de un paso Comando:
   exactamente uno por vuelta, también cuando Iniciar hace aparecer al NPC.

## Hecho cuando
`./gradlew build` y `./gradlew runGameTest` pasan. No hagas commit. Resume la causa, el arreglo y los archivos.
