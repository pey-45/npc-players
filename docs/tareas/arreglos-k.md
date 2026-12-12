# Tarea K — giro e inclinación, aviso cortado y nombre de la dimensión

Proyecto Fabric 26.3 (nombres Mojang). Java 25: `export JAVA_HOME="C:/Users/pey/.jdks/temurin-25"`.
Fuentes de Minecraft en `.ref/mc-client` y `.ref/mc-common`.

## 1. El giro aparece con un número enorme

El giro de un jugador (`getYRot()`) acumula vueltas: puede valer 1234,5 o −900. El mod lo copia tal cual a la
posición guardada, pero el validador exige yaw entre −180 y 180, y pitch entre −90 y 90.

Normaliza el giro con `Mth.wrapDegrees` y limita la inclinación a −90..90 en todos los sitios que crean una
`SavedPosition` a partir de un jugador o de un comando:

- `src/client/java/com/pey/npcplayers/client/screen/NpcEditScreen.java`: alrededor de las líneas 179 y 223 (botón
  «usar mi posición» y posición por defecto al crear).
- `src/main/java/com/pey/npcplayers/command/NpcCommand.java`: `positionOf(CommandSourceStack)`.
- `src/main/java/com/pey/npcplayers/net/ServerNetHandlers.java`: alrededor de la línea 549.

Redondea a 1 decimal al mostrarlo en el campo. Mira `NpcScreenText.formatNumber`; si ya redondea, no hace falta.

## 2. Pistas en los campos Giro e Inclinación

Los campos Giro e Inclinación del editor de NPC necesitan un texto de ayuda (placeholder, `EditBox.setHint`) con
el rango:

- «-180 a 180» para el giro.
- «-90 a 90» para la inclinación.

Añade las claves de traducción en `src/main/resources/assets/npcplayers/lang/en_us.json` y `es_es.json`, en los dos
idiomas. En inglés: «-180 to 180» y «-90 to 90».

## 3. El aviso del editor se corta

En `NpcEditScreen`, el texto `npcplayers.screen.edit.note` («El NPC aparece siempre en survival…») se dibuja con
`UiDraw.wrapped(..., 2)` solo si cabe, y se corta.

Que se vea entero a los tamaños que prueba `NpcScreensClientGameTest`:

- 320×240, 480×253 y 512×274, más el tamaño automático.
- Si no cabe, se acorta el texto o se recoloca el aviso, pero nunca se deja cortado a media frase.
- Reserva su alto en la maquetación, como el resto de elementos.

Comprueba también el texto en español, que es más largo.

## 4. Nombre de la dimensión

En `es_es.json`, «Superficie» es una mala traducción. Usa «Overworld», igual que en inglés:

- `npcplayers.dimension.overworld` → «Overworld (minecraft:overworld)».
- `npcplayers.dimension.overworld.short` → «Overworld».

Busca otras apariciones de «Superficie» en el proyecto (`grep -rn Superficie src docs`) y cámbialas también.

## Pruebas

- `src/test/java/com/pey/npcplayers/ClientScreenLogicTest.java` o un test JUnit nuevo: comprueba la normalización
  (yaw 1234,5 → valor entre −180 y 180 que equivale al mismo ángulo; pitch fuera de rango → limitado).
  - Si la lógica está en el cliente y no se puede probar con JUnit, pon la función en `NpcScreenText` o en
    `SavedPosition` y pruébala ahí.
- `src/gametest/java/com/pey/npcplayers/gametest/NpcCommandGameTest.java`: en `commandsEditStore`, `npc setpos` con
  un jugador simulado de giro 1234,5 (`mock.setYRot(1234.5F)`) debe guardar un yaw entre −180 y 180, y el comando
  no debe fallar.
- `src/gametest/java/com/pey/npcplayers/client/screen/NpcScreensClientGameTest.java`: si es razonable, comprueba
  que los campos Giro e Inclinación tienen pista y que el aviso cabe entero. Al menos revisa las capturas de
  `build/screenshots/client` tras ejecutarla.

## Hecho cuando

- `./gradlew build` pasa (unitarias y 54 pruebas de juego o más).
- `./gradlew runClientGameTest` pasa.
- Solo tocas los archivos necesarios para esto. No haces commit.
