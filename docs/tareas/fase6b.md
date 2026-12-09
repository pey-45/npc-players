# Fase 6b — Corregir las pantallas para que se vean como el diseño

Lee `AGENTS.md`, `docs/PANTALLAS.md` y los diseños HTML de `docs/diseno/*.dc.html` (lienzo de 960×540 px; el estilo está en
el `<style>` de cada archivo: colores, paneles, etiquetas de sección). La grabación sigue aplazada: nada de «Grabar».
Comprueba cada firma en `.ref/mc-client` y `.ref/fabric-api`.

## Problemas encontrados en el juego (ventana ~1050×760, interfaz en inglés)

1. **Ningún texto dibujado a mano se ve.** Todos los `graphics.text/centeredText/...` usan colores `0xRRGGBB`; en 26.3 el color
   es ARGB y alfa 0 = invisible. Afecta a títulos, etiquetas de campos, filas de la lista, detalle, filas de pasos, vistas
   previas, avisos y errores. (Las descripciones de «Añadir paso» sí se ven porque son widgets.)
2. **Gestor:** la fila de la lista es un rectángulo negro con borde blanco y sin texto; el detalle derecho está vacío; los
   botones tienen anchos fijos y se cortan («quence», «nventor», «ancel seque»); la fila Duplicar/Exportar/Borrar queda
   tapada por el pie; no hay título «NPCs» ni resumen; no hay etiquetas de sección («Ejecución», «NPC»).
3. **Editar NPC:** faltan todas las etiquetas (Nombre, X, Y, Z, Giro, Inclinación, Dimensión), la ayuda del nombre, el bloque
   Secuencia y la nota de survival; el botón de dimensión corta el texto («Overworld (minecraft:o»).
4. **Editor de secuencia:** el selector de repetición («Once») está pegado y solapado con «+ Add step» en la cabecera; la fila
   del paso no muestra número, acción ni descripción (solo los botones ✎ ↑ ↓ ✕); falta el título.
5. **Añadir paso:** solo caben 6 tarjetas; **Chat no aparece** (no hay desplazamiento); falta «Se añadirá después del paso n»;
   las tarjetas son botón + texto suelto, no tarjetas.
6. **Parámetros de un paso:** sin título ni etiquetas; los `CycleButton` solo muestran el valor («N blocks», «Facing»); los
   campos de forma y salto se salen por abajo y se solapan con Cancelar/Aceptar; «Block I am looking at» aparece aunque el
   destino sea «N bloques» (solo debe aparecer con campos x/y/z visibles); el salto debería ser una casilla.
7. **Configuración:** los controles están pegados al borde derecho y cortados; faltan etiquetas, secciones, muestras de color,
   vista previa y la sección Atajo.
8. **Importar:** sin título, sin explicación ni etiqueta «Nombre del nuevo NPC»; «Check» en un sitio extraño.
9. **Navegación:** al pulsar Esc tres veces desde Parámetros se volvió al juego en lugar de al gestor; revisa que cada pantalla
   vuelva a su padre (Parámetros → Añadir paso → Secuencia → Gestor) y solo el Gestor cierre.

## Qué hacer

### A. Base común (`client/screen/ui/`)
- `UiColors`: constantes ARGB (`0xFF…`) tomadas del diseño: fondo `#1d2026`, panel `#2b2e35`, borde `#111214`, fila
  `#33363e`, fila seleccionada `#3a4a63` con borde `#7ab8ff`, texto `#eceef1`, secundario `#a9adb5`, etiqueta de sección
  `#a9adb5`, prefijo `#7fd4ff`, estados (en marcha `#7be36a`, pausado `#f3bb55`, conectado `#8cc8ff`, desconectado `#a9adb5`),
  error `#ff6b5b`. Sustituye **todos** los literales de color de las pantallas por estas constantes (y revisa que no quede
  ninguno de 6 dígitos con `grep`).
- `UiDraw`: `panel(g, x, y, w, h)` (relleno + borde de 1 px + bisel como `.panel`), `sectionLabel(g, font, text, x, y)`
  (mayúsculas, gris), `fieldLabel`, `wrapped(g, font, text, x, y, w, color)` (con `font.split`), `ellipsize(font, text, w)`.
- `UiLayout`: zona de contenido centrada `min(width - 16, 620)` × `height - cabecera - pie`; cabecera de 28 px (título a la
  izquierda, resumen a la derecha), pie de 24 px pegado abajo; utilidad para repartir N botones en un ancho con huecos de 4 px.
  **Ningún widget con ancho fijo que pueda salirse**: todo se calcula a partir del ancho disponible. Si el alto no basta, el
  contenido va en una lista o panel desplazable, nunca encima del pie.
- Botones con texto que no cabe: usa etiquetas cortas (añade claves `.short` si hace falta) o `ellipsize`, nunca texto cortado
  por los bordes.

### B. Pantallas (sigue cada `docs/diseno/<Pantalla>.dc.html`)
1. **Gestor (`Main`, `GestorVacio`, `NpcError`):** cabecera «NPCs» + «4 NPCs · 3 conectados». Lista a la izquierda (~38 % del
   ancho) con filas de 2 líneas dibujadas por la propia entrada: prefijo en su color + nombre, estado a la derecha con su
   símbolo y color, subtítulo gris; fila seleccionada con el fondo/borde del diseño; sin rectángulo negro. Detalle a la derecha
   dentro de un panel: nombre grande, línea de estado, Aparecer/Desconectar arriba a la derecha, «Posición guardada» y
   «Secuencia» como pares etiqueta/valor, error en rojo si lo hay, sección «Ejecución» (4 botones repartidos en el ancho, 2×2
   si no caben) y sección «NPC» (6 botones en 2 filas de 3). Pie: izquierda «+ Nuevo NPC», «Importar»; derecha
   «Configuración», «Cerrar». Variante vacía centrada.
2. **Editar/crear (`NpcNuevo`, `NpcError`):** etiquetas encima de cada campo, ayuda del nombre con la vista previa
   «[NPC] Nombre», sección Posición guardada (X Y Z en una fila, Giro Inclinación Dimensión en otra; la dimensión muestra
   solo el nombre corto y el id va en tooltip), sección Secuencia con «Sin pasos todavía» / «n pasos» y «Editar secuencia →»,
   nota de survival, errores en rojo bajo cada campo; Guardar desactivado si hay errores locales (formato del nombre,
   números no válidos).
3. **Secuencia (`Secuencia`, `SecuenciaEnMarcha`):** título «Secuencia de [NPC] X»; fila «Repetir» con etiqueta + selector y
   el campo de veces a su lado solo con «N veces»; lista desplazable con filas número · acción (color) · descripción y
   ✎ ↑ ↓ ✕ dentro de la fila a la derecha; pie «+ Añadir paso» | Cancelar, Guardar. En marcha: aviso, «✓ Hecho» /
   «▶ Ejecutando» resaltado, Pausar/Cancelar/Cerrar.
4. **Añadir paso (`AnadirPaso`):** subtítulo «Se añadirá después del paso n»; tarjetas (panel con nombre y descripción,
   clicables, resaltado al pasar el ratón) en rejilla de 2–3 columnas según el ancho, dentro de una lista desplazable para
   que siempre se vean todas (incluido Chat).
5. **Parámetros (`EditarPaso`):** título «Acción · paso n»; cada campo con su etiqueta a la izquierda o encima; los ENUM
   como botones segmentados o `CycleButton` con el nombre del campo («Destino: N bloques»); BOOL como `Checkbox`; los campos
   ocultos por `showIf` no ocupan sitio y la pantalla se reorganiza al cambiar un ENUM; «Mi posición» / «Bloque que miro»
   solo si hay x/y/z visibles; nota (p. ej. «20 ticks = 1 segundo…») y vista previa con `describe` en un panel; formulario
   desplazable si no cabe; pie Cancelar/Aceptar.
6. **Configuración (`Configuracion`):** secciones Permisos (pregunta + Sí / No, solo operadores), Nombre de los NPCs
   (Prefijo, Color con muestras de color clicables, vista previa), Atajo (tecla actual de `KeyMapping` y texto «Se cambia en
   Opciones › Controles»); sin ser operador todo desactivado y el aviso. Todo dentro de la pantalla.
7. **Importar / Exportar / Duplicar / Aparecer / Borrar / Sin permiso:** como sus diseños, centrados en un panel de diálogo
   (ancho `min(width-16, 360)`), con título, textos explicativos, etiquetas y estados (válido/no válido, «✓ Copiado al
   portapapeles», servidor lleno, avisos de borrado con «Abrir inventario»).

### C. Capturas automáticas (para que el orquestador revise sin abrir el juego)
Activa las pruebas de cliente de Fabric (`enableClientGameTests = true` en `fabricApi.configureTests`, API en
`.ref/fabric-api/fabric-client-gametest-api-v1/src/`). Crea `NpcScreensClientGameTest` (entrada `fabric-client-gametest` en
`src/gametest/resources/fabric.mod.json`) que cree un mundo, rellene `ClientNpcState` con datos de ejemplo (Granjero en
marcha paso 3 de 8, Minero pausado con error, Pescador conectado, Guardia desconectado; config con prefijo [NPC] aqua), abra
cada pantalla y variante y haga una captura con nombre (`gestor`, `gestor-vacio`, `sin-permiso`, `editar`, `editar-errores`,
`aparecer`, `aparecer-lleno`, `borrar`, `secuencia`, `secuencia-en-marcha`, `anadir-paso`, `parametros-mover`,
`parametros-clic`, `exportar`, `importar`, `importar-valido`, `configuracion`, `configuracion-no-op`), al menos a dos tamaños
de ventana (p. ej. 854×480 y 1280×720). Indica en el resumen la carpeta donde quedan las capturas y la tarea de Gradle que las
genera (`runClientGameTest` o la que cree Loom). **Mira tú mismo las capturas** y corrige hasta que coincidan con el diseño:
nada cortado, nada solapado, todo el texto visible.

## Hecho cuando
`./gradlew build`, `./gradlew runGameTest` y la tarea de pruebas de cliente pasan; las capturas existen y se ven como el
diseño. No hagas commit. Resume pantalla por pantalla qué cambiaste y lo que no hayas podido igualar.
