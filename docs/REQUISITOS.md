# Requisitos (copia de trabajo)

El documento original vive fuera del repositorio; esta copia resume lo aprobado a 2026-12-09.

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
| R8 | Secuencia de acciones | Lista lineal de pasos con parámetros. |
| R9 | Bucle | Una vez, N veces o para siempre. |
| R10 | Moverse | Andar N bloques o hasta una coordenada, correr, agacharse, saltar y nadar. |
| R11 | Mirar | Girar a un ángulo o mirar a un bloque, una entidad o el jugador más cercano. |
| R12 | Atacar y usar | Clic izquierdo y derecho: una vez, sin parar o cada N ticks. |
| R13 | Bloques | Colocar y romper bloques. |
| R14 | Inventario | Cambiar ranura, cambiar de mano, soltar objeto o stack, equiparse armadura. |
| R15 | Esperar | N ticks o N segundos. |
| R16 | Chat | Mensaje o comando (con permisos limitados). |
| R17 | Controles | Iniciar, pausar, reanudar y cancelar. |
| R18 | Gestor de NPCs | Lista con estado (conectado, en marcha, pausado, paso actual). |
| R19 | Editor de secuencias | Añadir, quitar, ordenar y configurar pasos. |
| R20 | Inventario del NPC | Desde el gestor, como un cofre. No se abre interactuando con el NPC en el mundo. |
| R21 | Atajo de teclado | Abre el gestor; se cambia en Opciones › Controles; cada jugador el suyo. |
| R22 | Comandos | Equivalentes a la interfaz. |
| R23 | API | Otros mods pueden crear NPCs y registrar acciones nuevas. |
| R24 | Instalación | Servidor y cliente. |
| R25 | Permisos | Un operador decide en la configuración si los no operadores pueden usar el mod. |
| R26 | Límite | El del servidor (máximo de jugadores); sin límite propio. |
| R27 | Versión | Fabric 26.3; se actualizará después. |
| R28 | Plantillas | Duplicar, exportar e importar como texto. Sin inventario. Acciones desconocidas al importar → pasos no disponibles. |
| R29 | Grabar acciones (última fase) | Lo que hace el jugador se guarda como secuencia. Lo no soportado se ignora con aviso y un paso marcador. |
| R30 | Desconectar | Quita al NPC del mundo sin borrarlo. |
| R31 | Borrar | Con confirmación; si está en marcha se cancela y desconecta; los objetos de su inventario se pierden (se ofrece abrirlo antes). |

Descartado: persistencia tras reinicio, skins, ocultar de la lista, condiciones, disparadores, pathfinding, paso a paso,
varita, vista previa de ruta, rescate, objetos indestructibles, inmunidad a mobs o empujones, no contar para dormir,
elegir carga de chunks, excluir estadísticas, limitar acciones por tick, seguir al dueño, tareas completas.
