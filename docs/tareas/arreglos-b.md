# Arreglos B — Pantallas: clics, pausa, alturas reales y textos

Lee `AGENTS.md`, `docs/PENDIENTES.md` (puntos 2 a 12) y los diseños `docs/diseno/*.dc.html`. Trabaja en `src/client/**`,
los archivos de idioma y la prueba de cliente `src/gametest/java/.../client/screen/NpcScreensClientGameTest.java`.
**No toques** `src/main/java/.../npc`, `.../net` ni `.../run` (otro agente trabaja en ellos a la vez). Comprueba cada firma
en `.ref/mc-client`.

## Arreglos
1. **Añadir paso:** las tarjetas de la columna derecha no responden al clic (las de la izquierda sí). Revisa
   `AddStepScreen.CardRow`/`Card` (detección del clic, `children()`, posición X de cada tarjeta) y arréglalo.
2. **Que el gestor no pause la partida:** todas las pantallas del mod devuelven `isPauseScreen() == false` (ponlo en
   `NpcScreen`), para que la secuencia avance y la lista se actualice mientras está abierto.
3. **Alturas reales.** Con la escala automática, una ventana maximizada en 1440p da unos **512×280** puntos lógicos y en
   1080p unos **480×270**; el mínimo del juego es 320×240. Ninguna pantalla puede solapar sus botones del pie:
   - **Nuevo/Editar NPC:** el formulario necesita ~324 de alto. Compáctalo: el aviso de error pasa a la cabecera (a la
     derecha, en rojo), quita el hueco reservado arriba, reduce separaciones (etiqueta 10 px + campo 20 px + error 10 px),
     bloque Secuencia de 30 px; si aun así no cabe (alto < ~250), oculta la nota de survival. Debe caber en 320×240.
   - **Nuevo NPC:** quita de la cabecera el subtítulo `npcplayers.screen.edit.subtitle.new` (era una anotación del diseño);
     borra esa clave de los dos idiomas.
   - **Parámetros de un paso:** la vista previa tapa Cancelar/Aceptar. Haz el formulario desplazable (lista de filas o
     panel con scroll) o compáctalo para que nada pase por debajo del pie; la vista previa siempre visible encima del pie.
   - **Importar:** el campo «Nombre del nuevo NPC» queda bajo el botón Cancelar. Reparte la altura: el área de texto
     ocupa lo que sobre (mínimo 2 líneas).
   - Revisa las demás pantallas con el mismo criterio.
4. **Plurales:** «1 NPCs», «1 pasos», «su secuencia de 1 pasos», etc. Usa claves `.one`/`.many` (o equivalente) en ambos
   idiomas para todos los textos con número.
5. **Añadir paso** con la secuencia vacía dice «Se añadirá después del paso 0»: con 0 pasos, «Será el primer paso».
6. **Lista del gestor:** el nombre se recorta («[NPC] Gra…») aunque haya sitio: calcula el ancho disponible restando solo el
   ancho real del estado; y al recortar conserva el color del prefijo (recorta por partes, no con `getString()`).
7. **Color del prefijo:** en la interfaz el prefijo siempre sale azul aunque la configuración elija otro color. Usa el color
   configurado (`ClientNpcState.list().config().color()` → `ChatFormatting`) en la lista, el detalle, los títulos y las
   vistas previas, igual que la vista previa de Configuración.
8. **Dimensión:** sale «Overworld» en el detalle y en la vista previa de importación, pero «Superficie» en el editor. Usa
   el mismo nombre traducido en todas partes (una función en `NpcScreenText`).

## Capturas
La prueba de cliente fija tamaños que no reproducen el caso real (la pantalla de editar cabía en la captura «-320» pero no
en el juego). Asegúrate de que cada captura tiene de verdad el tamaño lógico de su nombre (comprueba
`minecraft.getWindow().getGuiScaledWidth()/Height()` y escríbelo en el log), y captura a **320×240, 480×270 y 512×280**
(sufijos `-320`, `-480`, `-512`). Añade capturas de las variantes que tocaste (añadir paso vacío, parámetros de Moverse
con destino «coordenada», importar válido, editar con errores). **Mira todas las capturas tú mismo** y corrige hasta que
nada se solape ni se corte.

## Hecho cuando
`./gradlew build`, `./gradlew runGameTest` y `./gradlew runClientGameTest` pasan y las capturas están bien. No hagas commit.
Resume punto por punto.
