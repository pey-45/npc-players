# Pendientes tras la prueba en el juego (9-dic-2026)

Prueba manual en el cliente de desarrollo (`./gradlew runClient`), mundo de un jugador en creativo, idioma español,
ventana maximizada en un monitor de 1440p (escala de interfaz automática: unos 512×280 puntos lógicos).

**Funciona:** abrir el gestor con N; crear un NPC; añadir el paso Moverse; Iniciar (aparece y arranca); pausa por error
(«El NPC no ha podido avanzar» al chocar con un árbol); inventario como cofre («Inventario de Granjero»); Exportar y
«✓ Copiado al portapapeles»; Importar con vista previa válida y nombre propuesto («Granjero_2»); Configuración (el color
nuevo se aplica al nombre); Borrar.

## Errores

1. **Desconectar y Cancelar no hacen nada** en un mundo de un jugador. El NPC sigue en el mundo y en pausa, también tras
   cerrar y abrir el gestor. El registro no muestra errores. Las pruebas de servidor (`runGameTest`) sí pasan con
   `despawn`, así que conviene probarlo en el servidor integrado: revisar `ServerNetHandlers` (`DespawnNpcC2S`,
   `ControlC2S` con `cancel`), `NpcManager.despawn` (usa `server.schedule(new TickTask(...))`) y `cancelRun` desde PAUSED.
2. **Añadir paso: las tarjetas de la columna derecha no responden al clic** (Mirar, Bloques, Esperar). Las de la
   izquierda sí. Revisar la detección del clic en `AddStepScreen.CardRow`.
3. **La partida se congela mientras el gestor está abierto.** Las pantallas pausan el mundo de un jugador, como el menú
   de Esc, así que la secuencia no avanza y el estado no se actualiza hasta cerrar el gestor. Hacer que las pantallas del
   mod no pausen el juego (`isPauseScreen()` → `false`).

## Pantallas que no caben a la altura real

Las capturas `-320` de `runClientGameTest` no reproducen este caso: comprobar qué escala y tamaño lógico fija la prueba y
añadir uno de ~512×280.

4. **Nuevo/Editar NPC:**
   - El bloque Secuencia y la nota de survival se montan sobre Cancelar/Guardar.
   - Un clic en «Guardar» abre «Editar secuencia», porque los botones se solapan.
   - El formulario necesita unos 324 puntos de alto; hay que compactarlo (el aviso de error a la cabecera, menos huecos)
     o hacerlo desplazable.
5. **Nuevo NPC:** la cabecera muestra una anotación del diseño, «Al editar uno existente, la pantalla es la misma con sus
   datos» (clave `npcplayers.screen.edit.subtitle.new`). Hay que quitarla.
6. **Parámetros de un paso:** la vista previa tapa los botones Cancelar/Aceptar, de los que solo se ve el borde.
7. **Importar:** el campo «Nombre del nuevo NPC» queda debajo del botón Cancelar.

## Detalles de texto y estilo

8. Plurales: «1 NPCs», «1 pasos», «su secuencia de 1 pasos».
9. «Se añadirá después del paso 0» cuando la secuencia está vacía.
10. En la lista, el nombre se recorta («[NPC] Gra…») aunque haya sitio, y el recorte quita el color al prefijo.
11. El prefijo en la interfaz siempre sale azul, aunque la configuración elija otro color; el nombre sí cambia.
12. La dimensión sale como «Overworld» en el detalle y en la vista previa de importación; en el editor sale «Superficie».
