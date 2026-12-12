# Pendientes

Última prueba en el juego: 12-dic-2026, cliente de desarrollo, mundo de un jugador, en español, con la ventana maximizada
(~512×274 lógicos) y estrecha (~373×278).

Están resueltos todos los fallos de la prueba del 9-dic (commits f554835, c59c0cc y 3a0311a):
- Desconectar y Cancelar.
- La partida congelada con el gestor abierto.
- Las pantallas que no cabían.
- Las tarjetas de «Añadir paso».
- Plurales, color del prefijo, dimensión y nombres recortados.
- `SequenceRunner.java` y `NpcInput.java` no estaban en git por `.gitignore`.

**Funciona en el juego:**
- **Gestor:** abrir con N, crear, editar (con «Usar mi posición actual»), duplicar, borrar, exportar, importar, configuración e inventario.
- **NPC en el mundo:** Aparecer (posición guardada o la del jugador), Desconectar, Iniciar, Pausar, Reanudar y Cancelar. La lista y el detalle se actualizan en vivo, con el motivo de la pausa.
- **Secuencia:** añadir pasos de cualquier tipo; ✎, ↑, ↓ y ✕; guardar o descartar los cambios.

## Detalles menores
Resueltos (arreglos-f): en la ventana estrecha los botones del detalle quedan dentro del panel, y a 320×240 la barra de la
lista queda dentro de su panel.

## Pruebas inestables
Resuelto: las pruebas que conectan NPCs se turnaban con ticks fijos (`helper.getTick()`, que cuenta desde el inicio de
cada prueba), así que a veces dos coincidían en el único hueco de jugador. Ahora usan `NpcTestSlot`, un turno común con
latido: si una prueba falla, la siguiente desconecta a los NPCs que quedaron y sigue. Comprobado con 20 ejecuciones
seguidas sin fallos y con un fallo provocado que no arrastra a las demás.

## Nota para probar a mano
En este equipo, la app de escritorio de Claude tiene una ventana invisible, siempre encima, en la esquina superior derecha
de la pantalla (unos 535×727 px). Los clics de computer use que caen ahí no llegan al juego. Para las pruebas, coloca la
ventana del juego a la izquierda (por ejemplo, 1490×1110 en la posición 0,0).

## Fallos encontrados en la ronda de cobertura (12-12-2026) — RESUELTOS el 13-12-2026

Detalle en `docs/COBERTURA.md`.

1. R2: los NPCs no suman estadísticas de movimiento — resuelto: `NpcPlayer.tick` llama a `checkMovementStatistics`.
2. R28: importar una plantilla con acciones desconocidas se rechaza en vez de dejar pasos «no disponibles»
   — resuelto: `NpcValidator` ya no rechaza acciones no registradas (`npc step add` sí).
