# Arreglos F — Dos detalles visuales del gestor

Lee `AGENTS.md`. Trabaja solo en `src/client/**` y `src/gametest/java/.../client/**`.

1. **Ventana estrecha (1862×1387 con escala automática, ~373×278 lógicos):** en el panel de detalle del gestor, la última
   fila de botones (Exportar/Borrar) tapa el borde inferior del panel. Todos los botones deben quedar dentro del panel,
   con al menos 6 px de margen hasta su borde inferior. Si no cabe, reduce separaciones o el alto de los botones (18 px)
   como ya se hace a 320×240.
2. **320×240:** la barra de desplazamiento de la lista de NPCs queda en el hueco entre los dos paneles. Debe quedar dentro
   del panel de la lista, pegada a su borde derecho interior (ajusta `scrollBarX()`/`getRowWidth()` del `NpcListWidget`
   para que las filas dejen sitio a la barra y no la pisen).

Comprueba los dos casos y también 480×253 y 512×274 con las capturas de `NpcScreensClientGameTest`
(`gestor-*`, `gestor-largo-*`, `gestor-pausa-*`). **Mira tú mismo las capturas** y corrige hasta que nada se salga del
panel. La prueba de clics con ratón real debe seguir pasando.

## Hecho cuando
`./gradlew build`, `./gradlew runGameTest` y `./gradlew runClientGameTest` pasan. No hagas commit. Resume los cambios.
