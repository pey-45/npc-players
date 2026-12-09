# Fase 6 — Pantallas del cliente y atajo de teclado

Lee `AGENTS.md`, `docs/PLAN.md` («Cliente»), `docs/PANTALLAS.md` (diseño aprobado y textos exactos en español) y el
código de red del cliente de la fase 5 (`src/client/java/.../client/net`). La grabación (R29) está aplazada: ni botón
«Grabar», ni HUD, ni pantallas de grabación.

API de pantallas de 26.3: compruébala en `.ref/mc-client/net/minecraft/client/gui/` (`Screen`, widgets `Button`,
`EditBox`, `CycleButton`, `ObjectSelectionList`/`ContainerObjectSelectionList`, `StringWidget`, `MultiLineTextWidget`,
el objeto de dibujo que reciba `render`/`extractRenderState`) y las pantallas vanilla como ejemplo
(`SelectWorldScreen`, `EditServerScreen`, `ControlsScreen`). Atajo: `.ref/fabric-api/fabric-key-mapping-api-v1/src/`
(o el módulo de key bindings que exista en esa versión). Todo en `src/client`.

## 1. Atajo y apertura

- `KeyMapping` `key.npcplayers.open_manager`, tecla N por defecto, categoría propia `key.category.npcplayers` (traducida).
- Al pulsarlo (en `ClientTickEvents.END_CLIENT_TICK`, sin pantalla abierta) → `ClientNet.openManager()`.
- `ManagerOpenS2C`: `canUse` falso → `NoPermissionScreen`; si no, `ManagerScreen`. Al cerrar `ManagerScreen` (y sus hijas,
  al volver al juego) → `ClientNet.closeManager()`.

## 2. Pantallas (paquete `client.screen`)

Sigue `docs/PANTALLAS.md` en distribución y textos; todo texto mediante claves `npcplayers.*` en `es_es.json` y `en_us.json`.
Cada pantalla se refresca registrando el oyente de `ClientNpcState` en `init` y quitándolo en `removed`. Las acciones
envían su C2S, guardan el `requestId` y, al llegar el `ResultS2C` con ese id, cierran/vuelven si `ok` o muestran los
errores (bajo el campo correspondiente cuando `field` coincide; si no, en una línea de error general en rojo).

1. `ManagerScreen` — lista a la izquierda (nombre, icono/texto de estado, paso actual), detalle a la derecha del NPC
   seleccionado (estado, posición guardada, repetición, ranuras ocupadas, error si lo hay). Controles
   Iniciar/Pausar/Reanudar/Cancelar activos según el estado; Editar/Secuencia/Inventario/Duplicar/Exportar/Borrar;
   Aparecer/Desconectar según conectado. Pie: Nuevo NPC, Importar, Configuración, Cerrar. Variante vacía con texto y
   botón «Crear el primero». Inventario desactivado si está desconectado (con tooltip).
2. `NoPermissionScreen` — mensaje y botón Cerrar.
3. `NpcEditScreen` (nuevo y editar) — nombre, X/Y/Z, giro, inclinación, dimensión (`CycleButton` con las dimensiones
   conocidas por el cliente, o `EditBox`), «Usar mi posición actual», botón «Secuencia…», Guardar/Cancelar. Errores bajo
   cada campo. Al guardar → `SaveNpcC2S`.
4. `SpawnDialogScreen` — elegir posición guardada / mi posición; aviso si `players >= maxPlayers`.
5. `ConfirmDeleteScreen` — aviso de que se pierde el inventario y, si está en marcha, de que se cancelará; botón
   «Abrir inventario» si está conectado; Borrar (rojo) / Cancelar.
6. `SequenceEditorScreen` — lista de pasos (número, `describe` del paso — reconstrúyelo en el cliente con
   `ActionRegistry` y el JSON de params; las acciones están en código común — y marca de «no disponible»); por fila
   editar/subir/bajar/quitar; selector Repetir (Una vez / N veces con campo / Siempre); Añadir paso; Guardar/Cancelar.
   Trabaja sobre una copia local de la definición y guarda con `SaveNpcC2S`. Si el NPC está RUNNING: solo lectura con el
   paso actual resaltado y aviso «Pausa la secuencia para editarla».
7. `AddStepScreen` — rejilla con las acciones de `ActionRegistry` (nombre y descripción traducidos); al elegir, abre
   `StepParamsScreen` con los parámetros por defecto.
8. `StepParamsScreen` — formulario genérico a partir de `fields()` de la acción (`ParamField`: TEXT/INT/DOUBLE →
   `EditBox`, ENUM → `CycleButton`, BOOL → `CycleButton` sí/no; respeta `showIf`), vista previa con `describe`, validación
   local con `validate` antes de aceptar. Para acciones con x/y/z, botón «Mi posición» (o «Bloque que miro» si apuntas a un
   bloque) que rellena los campos.
9. `ExportScreen` (texto de la plantilla en un `MultiLineEditBox` de solo lectura o `EditBox` largo, botón Copiar →
   `minecraft.keyboardHandler.setClipboard`) e `ImportScreen` (pegar, botón Comprobar → `ImportPreviewC2S`, muestra
   resultado, pasos no disponibles y campo de nombre nuevo, Importar → `ImportC2S`).
10. `ConfigScreen` — permiso de no operadores, prefijo, color (`CycleButton` con los 16 colores de `ChatFormatting`) y vista
    previa del nombre con prefijo y color; solo lectura si no es operador. Guardar → `SaveConfigC2S`.

Duplicar: pequeño diálogo con el nombre nuevo (`DuplicateC2S`). Inventario → `OpenInventoryC2S` (el servidor abre el cofre).

## 3. Calidad

- Diseño que quepa en 640×360 de GUI escalada (usa `width`/`height` y posiciones relativas, listas con desplazamiento).
- `Esc` vuelve a la pantalla padre (pasa el padre en el constructor) salvo en `ManagerScreen`, que cierra.
- Sin lógica de negocio en las pantallas: validación definitiva en el servidor.

## 4. Pruebas

Las pantallas no tienen prueba automática. Añade JUnit para la lógica pura que extraigas (p. ej. formateo del estado de la
lista, construcción del JSON de params desde los valores del formulario). `./gradlew build` y `./gradlew runGameTest` deben
seguir pasando. Además arranca el cliente una vez con `./gradlew runClient --console=plain` en segundo plano solo si puedes
comprobar que llega a la pantalla de título sin errores en el log (busca excepciones de tu mod) y ciérralo; si no puedes,
dilo en el resumen.

## Hecho cuando

Compila, las pruebas pasan y el resumen enumera cada pantalla con lo que hace. No hagas commit.
