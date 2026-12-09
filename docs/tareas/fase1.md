# Fase 1 — Modelo, almacenamiento, plantillas y API de acciones

Lee antes `AGENTS.md` y `docs/PLAN.md` (secciones «Modelo de datos», «API de acciones»). Esta fase NO crea el jugador
falso ni ejecuta acciones: solo datos, validación, JSON y descripciones. Todo en `src/main/java/com/pey/npcplayers/`.

## 1. `model`

- `SavedPosition` (record): `double x, y, z; float yaw, pitch; String dimension` (id como `"minecraft:overworld"`).
- `RepeatMode` (enum): `ONCE, TIMES, FOREVER`.
- `Step` (record): `Identifier action, JsonObject params`. Método `copy()` (copia profunda de `params`).
- `Sequence` (record): `RepeatMode repeat, int times, List<Step> steps`. `static Sequence empty()` (ONCE, 1, lista vacía),
  `copy()`.
- `NpcDefinition` (record): `String name, SavedPosition position, Sequence sequence, UUID owner` (owner puede ser null).
  Métodos `withName`, `withPosition`, `withSequence`.
- `NpcRunState` (enum): `STOPPED, RUNNING, PAUSED`.
- `NpcNames`: `MIN = 3`, `MAX = 16`, `boolean isValidFormat(String)` con `[A-Za-z0-9_]{3,16}`.

## 2. `action` (API pública, R23)

- `ActionContext` (clase final): por ahora solo guarda `ServerPlayer player` con su getter. La fase 3 la ampliará.
- `StepResult` (clase final inmutable): constantes `RUNNING`, `DONE`; `static StepResult failed(String errorKey)`;
  `isRunning()`, `isDone()`, `isFailed()`, `errorKey()`.
- `ParamField` (record) para que el cliente dibuje un formulario genérico:
  `String key, Type type, List<String> options, String showIfKey, String showIfValue` con
  `enum Type { TEXT, INT, DOUBLE, ENUM, BOOL }` y fábricas estáticas `text(key)`, `integer(key)`, `decimal(key)`,
  `choice(key, String... options)`, `bool(key)` y `showIf(String key, String value)` que devuelve una copia con la condición.
  La etiqueta visible es la clave de traducción `npcplayers.param.<accion>.<key>`; las opciones de un ENUM,
  `npcplayers.param.<accion>.<key>.<opción>`.
- `NpcAction` (interfaz):
  ```java
  Identifier id();
  JsonObject defaultParams();
  List<ParamField> fields();
  Component describe(JsonObject params);
  @Nullable String validate(JsonObject params);   // null si es válido; si no, clave de traducción del error
  void start(ActionContext ctx, JsonObject params);
  StepResult tick(ActionContext ctx, JsonObject params);
  default void stop(ActionContext ctx) {}
  ```
- `ActionRegistry` (estático): `register(NpcAction)` (excepción si el id ya existe), `@Nullable get(Identifier)`,
  `List<NpcAction> all()` en orden de registro.
- `action/builtin`: una clase por acción con `id`, `defaultParams`, `fields`, `describe` y `validate` COMPLETOS.
  `start` no hace nada y `tick` devuelve `StepResult.failed("npcplayers.error.not_implemented")` (la fase 3 los implementa).
  `BuiltinActions.registerAll()` las registra en este orden. Ids `npcplayers:<id>`. Parámetros exactos:

| Clase / id | Parámetros (valor por defecto) | Validación | `describe` (clave y argumentos) |
| --- | --- | --- | --- |
| `MoveAction` / `move` | `mode` (`"blocks"`\|`"coordinate"`, def. blocks), `blocks` (double, 5), `direction` (`north`\|`south`\|`east`\|`west`\|`facing`, def. facing), `x`,`y`,`z` (double, 0), `gait` (`walk`\|`sprint`\|`sneak`, def. walk), `jump` (bool, false) | blocks en (0, 256]; opciones válidas; coordenadas finitas | `npcplayers.step.move.blocks` (blocks, dirección traducida, forma traducida) o `npcplayers.step.move.coordinate` (x, y, z, forma) |
| `LookAction` / `look` | `target` (`angle`\|`block`\|`entity`\|`nearest_player`, def. angle), `yaw` (0), `pitch` (0), `x`,`y`,`z` (int, 0), `entityType` (`"minecraft:cow"`) | yaw en [-180,180], pitch en [-90,90], entityType con formato de id | `npcplayers.step.look.<target>` con sus argumentos |
| `ClickAction` / `click` | `button` (`attack`\|`use`, def. use), `frequency` (`once`\|`continuous`\|`interval`, def. once), `interval` (int, 20), `durationTicks` (int, 200) | interval ≥ 1; durationTicks ≥ 1 si frequency ≠ once | `npcplayers.step.click.<frequency>` (botón traducido, interval, durationTicks) |
| `BlockAction` / `block` | `op` (`break`\|`place`, def. break), `x`,`y`,`z` (int, 0) | op válido | `npcplayers.step.block.<op>` (x, y, z) |
| `InventoryAction` / `inventory` | `op` (`select_slot`\|`swap_hands`\|`drop`\|`equip`, def. select_slot), `slot` (int, 1), `stack` (bool, false) | select_slot: slot 1–9; equip: slot 0–35 | `npcplayers.step.inventory.<op>` (slot) |
| `WaitAction` / `wait` | `ticks` (int, 20) | 1–72000 | `npcplayers.step.wait` (segundos con 1 decimal) |
| `ChatAction` / `chat` | `kind` (`message`\|`command`, def. message), `text` (`""`) | text 1–256 caracteres | `npcplayers.step.chat.<kind>` (text) |
| `UnrecordedAction` / `unrecorded` | `label` (`""`) | siempre válido | `npcplayers.step.unrecorded` (label) |

  `fields()` declara cada parámetro con `showIf` donde aplique (por ejemplo `blocks` y `direction` solo si `mode=blocks`;
  `x,y,z` de move solo si `mode=coordinate`). Si falta un parámetro en el JSON, usa el valor por defecto (ayudante
  privado o en una clase `Params` pequeña con `getString/getInt/getDouble/getBool(json, key, def)`).

## 3. Validación — `model/NpcValidator`

`static List<FieldError> validate(NpcDefinition def)` donde `FieldError` es un record `(String field, String key, Object... args)`
(usa `List<Object>` si el varargs en record complica). Campos: `name` (formato → `npcplayers.error.name_format`),
`x`/`y`/`z` (finitos → `npcplayers.error.not_number`), `pitch` (−90..90), `yaw` (−180..180), `dimension` (formato de id),
`times` (≥ 1 si repeat = TIMES → `npcplayers.error.times`), `step.<i>` (acción desconocida → `npcplayers.error.unknown_action`;
si no, el resultado de `validate` de la acción). La unicidad del nombre y los límites del mundo se comprueban en el servidor
en fases posteriores: no los hagas aquí.

## 4. `store`

- `NpcJson`: conversión manual `NpcDefinition` ⇄ `JsonObject` con Gson (`com.google.gson`), sin adaptadores por reflexión.
  Formato: `{"name", "position":{"x","y","z","yaw","pitch","dimension"}, "sequence":{"repeat":"once","times":1,"steps":[{"action":"npcplayers:move","params":{…}}]}, "owner":"uuid"|ausente}`.
  Las acciones desconocidas se conservan tal cual.
- `NpcStore`: mapa nombre → definición, sin distinguir mayúsculas pero conservando el nombre original. `load(Path)`,
  `save(Path)` (escritura atómica: archivo temporal y `Files.move` con REPLACE_EXISTING y ATOMIC_MOVE si se puede),
  `get`, `contains`, `put`, `remove`, `rename(old, new)`, `all()` ordenado por nombre. Fichero inexistente = vacío.
- `ModConfig` (record): `boolean nonOpsAllowed` (true), `String prefix` (`"[NPC]"`), `String color` (`"aqua"`, nombre de
  `ChatFormatting` en minúsculas). `static ModConfig load(Path)` (si no existe o está corrupto: valores por defecto y lo
  registra en el log), `save(Path)`. Validación: prefix máx. 16 caracteres; color debe ser un color de `ChatFormatting`.
- `TemplateCodec`: `PREFIX = "npcplantilla:v1:"`. `String encode(NpcDefinition)` → prefijo + Base64 (URL-safe, sin
  relleno) del JSON sin `owner`. `DecodeResult decode(String text)` con record `DecodeResult(@Nullable NpcDefinition def,
  @Nullable String errorKey)`: recorta espacios; sin prefijo `npcplantilla:` → `npcplayers.error.template.not_template`;
  versión distinta de v1 → `…template.bad_version`; Base64/JSON inválido → `…template.corrupt`.
  `static List<Integer> unavailableSteps(NpcDefinition)` → índices de pasos cuya acción no está en `ActionRegistry`.

## 5. Traducciones

Añade TODAS las claves usadas (`npcplayers.step.*`, `npcplayers.param.*`, `npcplayers.error.*`, nombres de acciones
`npcplayers.action.<id>` y su descripción `npcplayers.action.<id>.desc` según `docs/PANTALLAS.md`, direcciones, formas…)
en `src/main/resources/assets/npcplayers/lang/es_es.json` (español natural, como en `docs/PANTALLAS.md`) y `en_us.json`.
Ejemplos: `"npcplayers.step.move.coordinate": "Andar hasta %s, %s, %s"`, `"npcplayers.step.wait": "%s segundos"`.

## 6. Inicialización

En `NpcPlayersMod.onInitialize()` llama a `BuiltinActions.registerAll()`.

## 7. Pruebas (JUnit 5, `src/test/java/com/pey/npcplayers/`; ya hay `SmokeTest.java` de ejemplo)

- `NpcJsonTest`: ida y vuelta de una definición con pasos de cada acción y con una acción desconocida.
- `TemplateCodecTest`: ida y vuelta; sin owner tras decodificar; los tres errores; `unavailableSteps`.
- `NpcStoreTest`: guardar y cargar en `@TempDir`; nombres sin distinguir mayúsculas; `rename`; fichero inexistente.
- `NpcValidatorTest` y `BuiltinActionsTest`: casos válidos e inválidos de cada acción y de los campos; `describe` devuelve
  un `Component` traducible con la clave esperada (`((TranslatableContents) c.getContents()).getKey()`).
- `ModConfigTest`: valores por defecto, ida y vuelta, fichero corrupto.
  Antes de las pruebas que usan el registro, registra las acciones una sola vez (por ejemplo, un ayudante que comprueba
  si `ActionRegistry.get(...)` ya existe).

## Hecho cuando

`./gradlew build --console=plain` termina en BUILD SUCCESSFUL con todas las pruebas pasando. No hagas commit.
