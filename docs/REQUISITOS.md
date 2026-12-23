# Requisitos (copia de trabajo)

El documento original vive fuera del repositorio; esta copia resume lo aprobado a 2026-12-09, con los cambios
pedidos después (actualizada el 2026-12-23).

El NPC se comporta como un jugador normal en survival; las únicas diferencias son que no recibe daño ni pasa hambre.

| ID | Requisito | Detalle |
| --- | --- | --- |
| R1 | Jugador real | Ocupa un hueco de jugador, cuenta para el máximo del servidor y aparece en la lista de jugadores (Tab). |
| R2 | Mismas capacidades que un jugador | Ninguna ventaja aparte de la inmortalidad y no pasar hambre: los mobs lo atacan, se le puede empujar, cuenta para dormir, carga chunks y suma estadísticas y logros. |
| R3 | Inmortal | Aparece en survival, no recibe daño ni pasa hambre. |
| R4 | Aparece en survival | No puede aparecer en creativo. Si después un operador le cambia el modo, el mod no lo impide. |
| R5 | Identificación | Prefijo y color en su nombre, en la lista de jugadores y sobre su cabeza. |
| R6 | Nombre | Desde la interfaz. 3–16 caracteres, letras, números y _. Único entre NPCs y distinto de jugadores conectados. |
| R7 | Posición de aparición | Coordenadas, rotación y dimensión guardadas. Al aparecer se elige entre la guardada y la del jugador que lo invoca. |
| R8 | Secuencias de acciones | Cada NPC tiene las secuencias que se quiera, propias y con nombre (1–32 caracteres, único dentro del NPC); una es la elegida. Cada secuencia es una lista lineal de pasos con parámetros. Solo se ejecuta una a la vez. |
| R9 | Bucle | Una vez, N veces o para siempre. Es de cada secuencia. |
| R10 | Moverse | Andar N bloques, durante N ticks o sin límite, o hasta una coordenada; hacia un punto cardinal, hacia donde mira, o atrás, a la izquierda o a la derecha sin girarse. Correr, agacharse, saltar y nadar. Conserva la inclinación de la vista. Por tiempo o sin límite, chocar no lo detiene; en los demás modos, si no avanza se pausa con el motivo. También agacharse o saltar en el sitio, durante N ticks o sin límite. |
| R11 | Mirar | A un ángulo, un bloque, una entidad o el jugador más cercano, o girar unos grados desde donde mira. |
| R12 | Atacar y usar | Clic izquierdo y derecho: una vez, de forma continua o cada N ticks (durante N ticks o sin límite), o atacar hasta romper el bloque que mira. |
| R13 | Bloques | Colocar y romper bloques, con Atacar y usar (no hay una acción aparte). |
| R14 | Inventario | Cambiar ranura, cambiar de mano, mover objetos entre ranuras (armadura incluida), coger en la mano por id y soltar un objeto o la pila. |
| R15 | Esperar | N ticks (20 = 1 segundo) o sin límite. |
| R16 | Chat | Mensaje o comando (con permisos limitados). |
| R17 | Controles | Iniciar, pausar, reanudar, siguiente paso y cancelar. «Siguiente» sirve en marcha o en pausa, para salir de un paso sin límite o de un bloqueo; es manual. Para iniciar otra secuencia hay que cancelar la que esté en marcha o en pausa. |
| R18 | Gestor de NPCs | Lista con estado (conectado, en marcha, pausado, paso actual) y selector de la secuencia que se ejecuta. |
| R19 | Editor de secuencias | Crear, renombrar, duplicar, borrar y elegir secuencias; añadir, quitar, ordenar y configurar pasos. Se guarda solo. En marcha, esa secuencia solo se puede ver; las demás se pueden editar. |
| R20 | Inventario del NPC | Desde el gestor, solo para ver. Con clic derecho sobre el NPC (quien tenga permiso), con el inventario del jugador debajo y se pueden pasar objetos. |
| R21 | Atajo de teclado | Abre el gestor; se cambia en Opciones › Controles; cada jugador el suyo. |
| R22 | Comandos | Equivalentes a la interfaz. |
| R23 | API | Otros mods pueden crear NPCs y registrar acciones nuevas. |
| R24 | Instalación | Servidor y cliente. |
| R25 | Permisos | Un operador decide en la configuración si los no operadores pueden usar el mod. |
| R26 | Límite | El del servidor (máximo de jugadores); sin límite propio. |
| R27 | Versión | Fabric 26.3; se actualizará después. |
| R28 | Plantillas | Duplicar, exportar e importar como texto, con todas las secuencias. Sin inventario. Las plantillas de una sola secuencia (v1) se siguen pudiendo importar. Acciones desconocidas al importar → pasos no disponibles. |
| R29 | Grabar acciones (última fase, pendiente) | Lo que hace el jugador se guarda como secuencia. Lo no soportado se ignora con aviso y un paso marcador. |
| R30 | Desconectar | Quita al NPC del mundo sin borrarlo. |
| R31 | Borrar | Con confirmación; si está en marcha se cancela y desconecta. Si está conectado suelta los objetos de su inventario donde está; si está desconectado se pierden, y se avisa. |

Descartado: persistencia tras reinicio, skins, ocultar de la lista, condiciones, disparadores, pathfinding, paso a paso,
varita, vista previa de ruta, rescate, objetos indestructibles, inmunidad a mobs o empujones, no contar para dormir,
elegir carga de chunks, excluir estadísticas, limitar acciones por tick, seguir al dueño, tareas completas.
