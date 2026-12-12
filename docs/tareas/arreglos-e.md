# Arreglos E — Nombres recortados en el gestor estrecho (3.ª ronda)

Lee `AGENTS.md`. Trabaja solo en `src/client/**` y `src/gametest/java/.../client/**`.

## Síntoma (juego real, ventana de 1862×1387 px con escala automática; el gestor entra en modo compacto)
- En la lista, las filas de NPCs desconectados muestran «[NPC] ..◦ Desconectado»: el nombre queda reducido a «..» y el
  estado se pega encima. En los conectados, «[NPC] Gr… ■ Conectado».
- En el detalle, el título sale como «[NPC] Gr…» aunque hay sitio, porque reserva el ancho del botón
  Aparecer/Desconectar.
- La línea «POSICIÓN GUARDA…» / «22.58, 71, 5.58 · …» también se recorta.

## Qué hacer
1. En las filas de la lista, cuando no quepan nombre y estado en una línea, muestra solo el **punto/icono del estado** (sin
   el texto «Desconectado»/«Conectado»/«En marcha»; la segunda línea ya lo dice) para que el nombre use el ancho. Nunca
   dejes el nombre en menos de 3 caracteres visibles.
2. En el detalle compacto, pon el título en su propia línea a todo el ancho (botón Aparecer/Desconectar debajo o a la
   derecha de la línea de estado) o reduce el botón; el nombre completo de hasta 16 caracteres debe verse.
3. Posición y secuencia: en compacto, apílalas (una debajo de otra) en lugar de dos columnas.
4. Añade capturas del gestor a 1862×1387 (escala automática) en `NpcScreensClientGameTest`, con un NPC de nombre de 16
   caracteres, y **míralas**. Comprueba también 320×240, 480×253 y 512×274: nada solapado ni recortado a «..».

## Hecho cuando
`./gradlew build`, `./gradlew runGameTest` y `./gradlew runClientGameTest` pasan. No hagas commit. Resume los cambios.
