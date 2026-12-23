# Plan de mejoras: varias secuencias, pasos sin límite y autoguardado

Fecha: 22-12-2026. Estado: pendiente de implementar.

## Qué se pide

1. Moverse durante N ticks, además de N bloques y coordenadas, sin pararse al chocar.
2. El inventario de un NPC a distancia solo se puede ver. Se quita el mensaje que lo aclara: la limitación se ve.
3. Al caminar, el NPC respeta la inclinación de la vista en vez de ponerse a mirar al frente.
4. En la pantalla de secuencia desaparecen «Guardar» y «Cancelar»: solo «Volver», con guardado automático.
5. Moverse, agacharse, saltar, atacar y usar sin límite de tiempo, y las demás acciones donde tenga sentido.
6. **Lo más importante:** varias secuencias por NPC, sin límite, y elegir cuál se ejecuta.

## Decisiones

| Tema | Decisión |
| --- | --- |
| Paso «Sin límite» | Dura hasta que se pausa, se cancela o se salta al siguiente paso. |
| Saltar paso | Nuevo control «Siguiente paso». Sirve para los pasos sin límite y para los NPCs bloqueados. |
| Propiedad de las secuencias | Cada NPC tiene las suyas; no hay biblioteca compartida. |
| Formulario de NPC | Se quita «Editar secuencia». Las secuencias se gestionan solo desde el Gestor. |
| Moverse N ticks y chocar | Sigue empujando hasta agotar los ticks, sin error. Bloques y coordenadas conservan «El NPC no ha podido avanzar». |

## Bloque 1. Duración, «Sin límite» y «Siguiente paso»

### Acciones

- **Moverse:** nuevo modo `ticks` («Por tiempo»), con las mismas direcciones, formas y salto que `blocks`. El rumbo
  se fija al empezar el paso. No usa la comprobación de atasco.
- **Agacharse y saltar:** casilla «Sin límite», que oculta el campo de ticks.
- **Atacar y usar:** la misma casilla en «Continua» y «Cada N ticks».
- **Esperar:** la misma casilla, para dejar al NPC quieto.
- **Tope de 72 000 ticks:** se quita en agacharse, saltar y esperar. El mínimo sigue siendo 1.
- **Sin cambios:** mirar, inventario y chat son instantáneos; «Hasta romper» ya no tiene límite de tiempo.

Se guarda como parámetro `unlimited` (booleano). Si falta, vale `false`, así que los pasos actuales no cambian. La
descripción del paso dice «sin límite» en vez de la duración.

`ParamField.showIf` solo admite una condición y los ticks de «Atacar y usar» dependen de dos (frecuencia y casilla): hay
que ampliarlo lo mínimo. El formulario debe recolocarse al marcar la casilla.

### Siguiente paso

- Disponible con la secuencia en marcha o pausada, también si se pausó por un error.
- Para la acción actual, suelta las teclas y sigue en marcha desde el paso siguiente.
- En el último paso aplica la repetición: empieza otra vuelta o termina.
- También permite superar un paso «no disponible» (acción de otro mod).
- Botón «Siguiente paso» en el Gestor y en la secuencia en marcha; comando `/npc skip <npc>`.
- Es un control manual: un bloqueo sigue pausando con su motivo y no se salta solo.

Archivos: `MoveAction`, `PoseAction`, `ClickAction`, `WaitAction`, `ParamField`, `FormParams`, `StepParamsScreen`,
`SequenceRunner`, `NpcManager`, `ServerNetHandlers`, `NpcCommand`, `ManagerScreen`, `SequenceEditorScreen`.

## Bloque 2. Inventario remoto de solo lectura

- El servidor ignora en modo remoto cualquier clic, arrastre, Mayús + clic o tecla; no depende de la pantalla.
- Ranuras atenuadas y sin resaltado al pasar el ratón. La información de los objetos se sigue viendo.
- Se quitan «Solo ver y ordenar» y la ayuda equivalente del botón, que pasa a llamarse «Ver inventario».
- De cerca, con clic derecho sobre el NPC, se siguen pasando objetos como ahora.

Archivos: `NpcInventoryMenu`, `NpcInventoryScreen`, `ManagerScreen`.

## Bloque 3. Respetar la inclinación al caminar

- Fallo confirmado: `MoveAction.tick` llama a `look(giro, 0.0F)` en cada tick, así que la inclinación pasa a 0.
- Afecta a coordenadas y a las direcciones norte, sur, este, oeste y «Mirando». Atrás, izquierda y derecha ya la conservan.
- Arreglo: pasar la inclinación actual del NPC (`npc.getXRot()`). El giro hacia el destino no cambia.
- Vale también para el modo `ticks` del bloque 1. Tras moverse, el paso siguiente encuentra la misma inclinación.

Archivos: `MoveAction`.

## Bloque 4. Varias secuencias por NPC

### Datos

- `NpcDefinition` pasa de una secuencia a una lista de secuencias con nombre, más el nombre de la elegida.
- El nombre es obligatorio y único dentro del NPC, sin distinguir mayúsculas. No hay máximo de secuencias.
- Migración: el campo antiguo `sequence` se lee como «Secuencia 1», ya elegida. Se guarda siempre en el formato nuevo.
- Un NPC puede no tener secuencias; entonces «Iniciar» está deshabilitado.
- Al borrar la elegida, pasa a serlo la primera que quede.

### Pantallas

- **Nueva pantalla «Secuencias»** (se abre desde el Gestor): crear, renombrar, duplicar, borrar con confirmación, editar y
  elegir. Cada fila muestra nombre, número de pasos, repetición y si es la elegida o está en marcha.
- **Gestor:** selector de la secuencia que ejecuta «Iniciar».
- **Formulario de NPC:** sin el bloque de secuencia. Al guardar se conservan las que ya tiene.
- **Borrar NPC, duplicar, exportar e importar:** textos y resúmenes adaptados a varias secuencias.

### Ejecución

- Para iniciar otra secuencia, antes hay que cancelar la que está en marcha o pausada.
- La que está en marcha solo se puede ver, y no se puede renombrar ni borrar. Las demás se editan con normalidad.
- El estado que se envía al Gestor incluye el nombre de la secuencia en ejecución. Los pasos y el progreso se calculan
  con esa, no con la elegida.
- Como ahora, lo editado durante una pausa se aplica la próxima vez que se inicia.

### Comandos

- `/npc sequence list|create|rename|delete|select`.
- `/npc start <npc> [secuencia]`: sin nombre, ejecuta la elegida.
- `step` y `repeat` actúan sobre la elegida.

### Plantillas y red

- Las plantillas nuevas (`v2`) incluyen todas las secuencias. Las `v1` se siguen importando.
- Cada secuencia se pide y se guarda por separado, con operaciones propias, para que el autoguardado no pise el nombre, la
  posición u otras secuencias del NPC.
- Los envíos al servidor tienen hoy un máximo de 32 767 bytes: guardar e importar usarán `registerLarge` de Fabric. Las
  cadenas tienen además un tope propio (`NpcNetwork.MAX_STRING`) que hay que revisar para las plantillas grandes.

Archivos: `model/`, `store/NpcJson`, `store/TemplateCodec`, `NpcManager`, `SequenceRunner`, `net/`, `NpcCommand`,
`ClientNet`, `ClientNpcState` y las pantallas citadas.

## Bloque 5. Autoguardado en el editor

- Editando solo quedan «Añadir paso» y «Volver»; Esc equivale a «Volver».
- Se guarda al añadir, editar, mover o quitar un paso y al cambiar la repetición.
- «N veces» no válido: se marca en rojo y se conserva el último valor correcto.
- Los guardados se envían en orden y no se pierde el último al salir enseguida.
- Si el servidor rechaza un cambio, se muestra el error, también si ya se ha vuelto a la lista.
- En marcha: «Pausar», «Siguiente paso», «Cancelar» (detiene la ejecución) y «Volver».
- El formulario de cada paso conserva «Aceptar» y «Cancelar».

Archivos: `SequenceEditorScreen`, `ClientNet`, `ServerNetHandlers`.

## Bloque 6. Pruebas

- **Unitarias:** migración del formato antiguo, plantillas `v1` y `v2`, nombres de secuencia, validación de `unlimited` y
  del modo `ticks`.
- **Dentro del juego:**
  - Andar N ticks contra una pared termina sin error.
  - Al caminar en cada modo se mantiene la inclinación previa, durante el paso y al terminar.
  - Un paso sin límite sigue activo pasada su duración normal y se detiene al pausar, cancelar o saltar.
  - «Siguiente paso» en marcha, tras un atasco, en un paso no disponible y en el último paso.
  - Ninguna interacción a distancia cambia el inventario; de cerca sigue funcionando.
  - Elegir, iniciar y editar secuencias, con otra en marcha.
  - Guardar una secuencia de más de 32 KB.
- **Capturas:** pantallas nuevas y modificadas en 320, 427 y 640, en especial la fila de botones con «Siguiente paso».

## Orden y cierre

Bloques 1 a 5 en ese orden, cada uno con sus pruebas y con el build pasando antes de seguir; el 6 cierra con la
batería completa y las capturas. Textos nuevos en `es_es.json` y `en_us.json`. Sin commits: los hace el orquestador.
