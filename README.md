# NPC Players

Mod de [Fabric](https://fabricmc.net/) para **Minecraft 26.4 y 26.4.1** que crea NPCs tratados por el servidor como jugadores
reales y que siguen secuencias de acciones configurables desde el juego.

Un NPC ocupa un hueco de jugador, aparece en la lista (Tab), carga chunks, cuenta para dormir y suma estadísticas y
logros, igual que cualquier jugador en survival. Las únicas diferencias son que **no recibe daño ni pasa hambre**.

![Gestor de NPCs](docs/img/gestor.png)

## Características

- **Gestor de NPCs** con la tecla **N** (configurable en Opciones › Controles): lista con el estado de cada NPC
  (conectado, en marcha, pausado y paso actual), que se actualiza en vivo.
- **Aparecer y desconectar**: en la posición guardada (coordenadas, rotación y dimensión) o en la del jugador.
  Desconectar quita al NPC del mundo sin borrarlo.
- **Secuencias de acciones**: lista de pasos que se ejecuta una vez, N veces o para siempre, con controles para
  iniciar, pausar, reanudar y cancelar.
- **Acciones**:
  - Moverse: andar, correr, agacharse, saltar y nadar.
  - Mirar: a un ángulo, a un bloque, a una entidad o al jugador más cercano.
  - Atacar y usar: una vez, sin parar o cada N ticks.
  - Romper y colocar bloques.
  - Inventario: cambiar de ranura o de mano, soltar objetos y equipar armadura.
  - Esperar.
  - Chat: enviar un mensaje o ejecutar un comando.
- **Inventario del NPC** abierto desde el gestor como si fuera un cofre.
- **Plantillas**: duplicar, exportar e importar un NPC como texto, sin su inventario.
- **Identificación**: prefijo y color en el nombre, en la lista de jugadores y sobre la cabeza.
- **Permisos**: un operador decide si los jugadores que no son operadores pueden usar el mod.
- **Comandos** `/npc` equivalentes a la interfaz.
- **API** para que otros mods registren acciones nuevas (`ActionRegistry.register`).

| Editor de secuencia | Añadir paso |
| --- | --- |
| ![Secuencia en marcha](docs/img/secuencia-en-marcha.png) | ![Añadir paso](docs/img/anadir-paso.png) |

## Requisitos

Cada versión de Minecraft tiene su propia descarga en [Releases](https://github.com/pey-45/npc-players/releases) y su rama:
`main` para la 26.4 y la 26.4.1 y `26.3` para la 26.3.

- Minecraft 26.4 o 26.4.1
- Fabric Loader 0.20.1 o superior
- [Fabric API](https://modrinth.com/mod/fabric-api)
- Java 25

Hay que instalar el mod **en el servidor y en el cliente**.

## Comandos

Todos empiezan por `/npc`. Los nombres de NPC se autocompletan.

| Comando | Qué hace |
| --- | --- |
| `list` · `info <npc>` | Lista los NPCs o muestra el detalle de uno. |
| `create <nombre>` · `delete <npc>` | Crea o borra un NPC. Al borrarlo se pierde su inventario. |
| `rename <npc> <nombre>` · `duplicate <npc> <nombre>` | Cambia el nombre o hace una copia. |
| `setpos <npc>` | Guarda tu posición actual como la del NPC. |
| `spawn <npc> [here\|saved]` · `despawn <npc>` | Hace aparecer o desconecta al NPC. |
| `start` · `pause` · `resume` · `cancel <npc>` | Controla la secuencia. |
| `repeat <npc> once\|forever\|times <n>` | Elige cuántas veces se repite. |
| `step list\|add\|remove\|move\|clear <npc> …` | Edita los pasos. `add` recibe el paso en JSON, por ejemplo `{"action":"npcplayers:wait","params":{"ticks":20}}`. |
| `export <npc>` · `import <texto>` | Exporta o importa una plantilla. |
| `config [nonops <true\|false>\|prefix <texto>\|color <color>]` | Configuración del servidor (solo operadores). |

## Compilar

```sh
./gradlew build                # compila; el .jar queda en build/libs
./gradlew test                 # pruebas unitarias
./gradlew runGameTest          # pruebas dentro del juego
./gradlew runClientGameTest    # capturas de las pantallas en build/screenshots/client
```

Gradle necesita un JDK 25. Si no es el de `JAVA_HOME`, indícalo con `org.gradle.java.home` en
`~/.gradle/gradle.properties`.

## Estado

Versión **1.0.0**. Funciona todo lo anterior. Falta grabar acciones del jugador como secuencia.

La documentación de diseño está en [`docs/`](docs): requisitos ([`REQUISITOS.md`](docs/REQUISITOS.md)), plan y
arquitectura ([`PLAN.md`](docs/PLAN.md)), pantallas ([`PANTALLAS.md`](docs/PANTALLAS.md)) y cobertura de pruebas
([`COBERTURA.md`](docs/COBERTURA.md)).

## Créditos y licencia

La técnica del jugador falso se inspira en [Carpet](https://github.com/gnembon/fabric-carpet) (MIT). El código de
este mod es propio.

Publicado bajo la [licencia MIT](LICENSE).
