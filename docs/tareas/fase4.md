# Fase 4 — Comandos completos, permisos y configuración

Lee `AGENTS.md`, `docs/PLAN.md` («Permisos y comandos») y el código existente (sobre todo `command/NpcCommand`,
`npc/NpcManager`, `store`). La grabación (R29) está aplazada: no la implementes.

## 1. Permisos (R25) — `npc/Permissions` (o dentro de `NpcManager` si queda más simple)

- `boolean canUse(ServerPlayer)`: operador (busca en `.ref/mc-common` cómo se comprueba el nivel de permiso de un jugador
  en 26.3, p. ej. `server.getPlayerList().isOp(...)` o el nivel de la fuente de comandos ≥ 2) o `config.nonOpsAllowed()`.
- `boolean isOp(ServerPlayer)`.
- Un NPC nunca puede usar el mod (si un comando lo ejecuta un NPC, deniega).
- Desde la consola del servidor todo está permitido.

## 2. Comandos (R22) — reescribe `command/NpcCommand`

Raíz `/npc`. Todos requieren `canUse` salvo `config`, que requiere operador. Mensajes con `Component.translatable` (claves
nuevas en `es_es.json` y `en_us.json`), en rojo los errores y en verde los éxitos. Autocompletado de nombres filtrado por
estado, como el mod anterior: `spawn` sugiere desconectados; `despawn`, `start` sugieren conectados; `pause` los RUNNING;
`resume` los PAUSED; `cancel` RUNNING o PAUSED; el resto todos.

| Comando | Comportamiento |
| --- | --- |
| `list` | Lista de NPCs con estado (`○ Desconectado`, `■ Conectado`, `● En marcha · paso i de n`, `❚❚ Pausado · error`) |
| `info <npc>` | Posición guardada, repetición, pasos numerados con `describe` (paso no disponible marcado) |
| `create <npc>` | Crea en la posición y dimensión del que lo ejecuta (consola: error), propietario = quien lo crea |
| `delete <npc>` | Desconecta si hace falta y borra |
| `spawn <npc> [here\|saved]` | Por defecto `saved`; `here` = posición del que lo ejecuta |
| `despawn <npc>` | Desconecta sin borrar (R30) |
| `start\|pause\|resume\|cancel <npc>` | Controles (R17). `start` con el NPC desconectado lo hace aparecer antes en su posición guardada |
| `setpos <npc>` | Guarda la posición actual del que lo ejecuta como posición del NPC |
| `rename <npc> <nuevo>` | Valida formato y unicidad; no permitido con el NPC conectado |
| `repeat <npc> once\|forever\|times <n>` | |
| `step list\|add\|remove\|move\|clear …` | `add <npc> <json>`, `remove <npc> <índice>`, `move <npc> <de> <a>` (índices desde 1). `add` valida con la acción |
| `export <npc>` | Muestra la plantilla con evento de clic `COPY_TO_CLIPBOARD` y texto «Haz clic para copiar» |
| `import <texto> [nombre]` | Crea un NPC desde una plantilla; si el nombre existe y no se indica otro, error |
| `duplicate <npc> <nuevo>` | Copia definición (sin inventario) con otro nombre |
| `config` | Muestra la configuración |
| `config nonops <true\|false>` · `config prefix <texto>` · `config color <color>` | Solo operadores; actualiza el equipo |

Todas las modificaciones validan con `NpcValidator` y las reglas del servidor (nombre único sin distinguir mayúsculas,
sin jugador real conectado con ese nombre, dimensión existente, Y dentro de los límites de la dimensión
`level.getMinY()`…`level.getMaxY()`) y guardan el `NpcStore`. Una edición de pasos con el NPC RUNNING → error «páusalo
primero». Mueve las comprobaciones del servidor a un único método reutilizable en `NpcManager`
(`List<FieldError> validateOnServer(@Nullable String originalName, NpcDefinition def)`), porque la fase 5 lo usará desde la red.

## 3. Pruebas

- JUnit si añades lógica pura.
- Gametest `NpcCommandGameTest`: ejecutar comandos con `server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "...")`
  para `create`/`rename`/`repeat`/`step add`/`duplicate`/`export`+`import` y comprobar el estado del `NpcStore`;
  `config nonops false` y `Permissions.canUse` con un NPC (debe ser false).

## Hecho cuando

`./gradlew build` y `./gradlew runGameTest` pasan (todas las pruebas). No hagas commit.
