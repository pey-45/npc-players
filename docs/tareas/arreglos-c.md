# Arreglos C — Clics que no llegan en las pantallas (2.ª ronda)

Lee `AGENTS.md`. Trabaja en `src/client/**`, idiomas y `src/gametest/java/.../client/**`. **No toques**
`src/main/java/.../run` ni `.../action` (otro agente trabaja allí a la vez).

## Síntoma (probado en el juego real, ventana maximizada 2560×1369, escala de interfaz automática → ~512×273 lógicos)
Hay botones que se ven activos pero **no reaccionan ni al ratón encima (no se resaltan) ni al clic**, y no se envía
ningún paquete al servidor (comprobado en `run/logs/debug.log`):
- **Gestor**, con un NPC conectado y en pausa: «Desconectar» (arriba a la derecha), «Reanudar» y «Cancelar» (fila de
  ejecución, columnas 3 y 4). «Iniciar» (columna 1) sí funciona, igual que toda la fila Editar/Secuencia/Inventario y
  Duplicar/Exportar/Borrar.
- **Gestor**, NPC desconectado: «Aparecer» no abre `SpawnDialogScreen`.
- **Añadir paso** (3 columnas de tarjetas): las de la columna derecha (Atacar y usar, Esperar) se resaltan pero el clic no
  abre sus parámetros; las de la izquierda y el centro sí.
- **Editor de secuencia**: el botón «↑ Subir paso» de la fila 3 muestra su tooltip pero el clic no cambia el orden
  (revisa también ✎, ↓ y ✕).

Pista: `ContainerEventHandler.mouseClicked` usa `getChildAt`, que devuelve el **primer** hijo con `isMouseOver` cierto.
Busca hijos (widgets invisibles, listas, cabeceras, textos de error, el botón Aparecer/Desconectar duplicado en el mismo
sitio, filas cuyo ancho no coincide con lo dibujado, la barra de desplazamiento de las listas) que tapen esas zonas o que
reciban el clic y no lo pasen. Comprueba en `.ref/mc-client` cómo `AbstractSelectionList` / `ContainerObjectSelectionList`
reparten el clic a los hijos de una fila y qué zona ocupa su barra de desplazamiento.

## Qué hacer
1. **Reproduce primero** en `NpcScreensClientGameTest` (o una prueba nueva) con entrada de ratón real
   (`context.getInput()`: mover el cursor y pulsar/soltar) a **2560×1369 con guiScale 0 (automática)** y también a
   1920×1009 y 960×720/3, sobre el centro de cada botón afectado, y comprueba el efecto (pantalla que se abre, paquete
   enviado o estado del servidor). Haz que la prueba **recorra todos los botones de todas las pantallas** y falle si alguno
   no reacciona.
2. Arregla la causa (una sola si es común) y deja la prueba pasando.
3. Además:
   - Al crear un NPC nuevo, el gestor debe dejarlo **seleccionado**.
   - El detalle del gestor no muestra el motivo de la pausa («Error: El NPC no ha podido avanzar») hasta reabrir el
     gestor; debe aparecer en cuanto llega el estado.
   - La lista recorta el nombre («[NPC] Granj…», «Minero…») aunque hay sitio: el estado debe ir pegado a la derecha y el
     nombre usar todo el ancho restante.
   - Añadir paso: la descripción de «Mirar» se corta; que quepa (más alto de tarjeta o recorte con «…»).

## Hecho cuando
`./gradlew build`, `./gradlew runGameTest` y `./gradlew runClientGameTest` pasan. No hagas commit. Resume la causa exacta,
el arreglo y los archivos tocados.
