# NPC Players — guía para agentes

Mod de Fabric para Minecraft 26.4.1 que crea NPCs tratados como jugadores reales, con secuencias de acciones configurables.

- Plan y arquitectura: `docs/PLAN.md`. Requisitos: `docs/REQUISITOS.md`. Pantallas: `docs/PANTALLAS.md`.
- Compilar: `./gradlew build --console=plain` (usa el JDK 25 indicado en `~/.gradle/gradle.properties` con `org.gradle.java.home`; si la shell no lo encuentra, exporta
  `JAVA_HOME=C:/Users/pey/.jdks/temurin-25`). Pruebas unitarias: `./gradlew test`. Pruebas dentro del juego: `./gradlew runGameTest --console=plain`; capturas de las pantallas: `./gradlew runClientGameTest --console=plain` (salen en `build/screenshots/client`, tamaños lógicos 320, 427 y 640) (clases en `src/gametest/java`, registradas en `src/gametest/resources/fabric.mod.json`, entrada `fabric-gametest`).
- Ramas: `main` es la 26.4 (vale también para la 26.4.1); `26.3` mantiene esa versión. Los arreglos comunes se hacen en `main` y se pasan con `git cherry-pick`.
- `.ref/` contiene las fuentes de la 26.3; las de la 26.4.1 se generan con `./gradlew genSources`.
- Minecraft 26.4.1 NO está ofuscado: se usan los nombres oficiales de Mojang (`ServerPlayer`, `Level`, `BlockPos`,
  `Component`, `Identifier`…). NO uses nombres de yarn (`ServerPlayerEntity`, `World`, `Text`, `PlayerEntity`…).
  Tu conocimiento de la API puede estar desfasado: ANTES de usar una clase o método, búscalo en las fuentes locales:
  - Minecraft (común/servidor): `.ref/mc-common/` · Minecraft (solo cliente): `.ref/mc-client/`
  - Fabric API 0.169.0+26.3: `.ref/fabric-api/<módulo>/src/` (por ejemplo `fabric-networking-api-v1`)
  - Carpet 26.3 (referencia del jugador falso, licencia MIT): `.ref/fabric-carpet/src/main/java/carpet/`
    (`patches/EntityPlayerMPFake.java`, `patches/FakeClientConnection.java`, `patches/NetHandlerPlayServerFake.java`,
    `helpers/EntityPlayerActionPack.java`). Úsalo para entender la técnica; escribe código propio.
- Paquete raíz `com.pey.npcplayers`; código común en `src/main`, código de cliente en `src/client`.
- Identificadores y código en inglés; comentarios breves en español; textos de interfaz con claves de traducción
  `npcplayers.*` en `src/main/resources/assets/npcplayers/lang/es_es.json` y `en_us.json` (español primero).
- Simple: sin inyección de dependencias ni capas innecesarias, sin dependencias nuevas salvo que la tarea lo pida.
  No añadas enums, helpers o abstracciones que la tarea no necesite.
- No toques `.ref/`, `gradle/`, `gradlew*` ni los documentos de `docs/` salvo que se pida.
- No hagas commits ni cambies de rama: el orquestador revisa y hace el commit.
- Al terminar: el build debe pasar. Resume qué archivos creaste o cambiaste y cualquier decisión o duda.
