# Pantallas

Descripción de las pantallas tal como están en el juego (actualizada el 2026-12-23). La grabación (18 y 19) está pendiente.

Estilo: el de los menús del juego, con el mundo desenfocado detrás. Widgets estándar (`Button`, `EditBox`,
`CycleButton`, `Checkbox`); colores de estado: en marcha verde, pausado ámbar, conectado (parado) azul, desconectado gris;
siempre con texto o símbolo además del color. Todos los textos con claves de traducción. Ninguna pausa la partida.
Ejemplos de datos: NPCs Granjero, Minero, Pescador, Guardia; prefijo «[NPC]».

1. **Gestor (con NPCs).** Título «NPCs · 4 NPCs, 3 conectados». Izquierda: lista; cada fila con prefijo+nombre, símbolo de
   estado (●, ❚❚, ■, ○) y subtítulo («Paso 3 de 8 · Moverse», «Secuencia pausada», «Secuencia parada», «No está en el
   mundo»). Derecha, detalle del seleccionado:
   - Nombre y botón Desconectar (o Aparecer).
   - Estado («● En marcha · paso 3 de 8»), «Vuelta 14 · repite siempre» y barra de progreso por pasos.
   - Selector «Secuencia: X», que elige cuál se ejecuta («Sin secuencias» si no hay). Bloqueado en marcha o en pausa.
   - Iniciar/Pausar/Reanudar (un solo botón según el estado), Siguiente y Cancelar.
   - «Posición» y los botones Editar, Secuencias, Ver inventario, Duplicar, Exportar y Borrar.

   Si se pausó por un error, el motivo sale en rojo bajo el título. Pie: «+ Nuevo NPC», Importar | Configuración, Cerrar.
2. **Gestor vacío.** «Todavía no hay NPCs», «Crea uno desde cero o importa una plantilla que te hayan pasado.», botones
   Nuevo NPC e Importar plantilla. Pie: Configuración, Cerrar.
3. **Sin permiso.** Diálogo «No puedes gestionar NPCs»: «En este servidor solo los operadores pueden crear y controlar NPCs.
   Un operador puede cambiarlo en la configuración del mod.» Botón Cerrar.
4. **Crear/editar NPC.** Campo Nombre con «Se verá como [NPC] Nombre» debajo; X, Y, Z, Giro, Inclinación, Dimensión y «Usar mi
   posición actual». Guardar/Cancelar. Las secuencias no se tocan aquí.
5. **Errores de validación.** «Corrige los campos marcados.» bajo el título, borde rojo en cada campo y mensaje corto
   («Letras, números y _», «Y: De −64 a 320» con los límites reales de la dimensión, «No es un número», «No existe»).
   Guardar deshabilitado.
6. **Dónde aparece.** «Hacer aparecer a X», «¿Dónde quieres que aparezca?»: botones «En su posición guardada» y «En mi
   posición actual», cada uno con sus coordenadas y dimensión debajo; Cancelar. Variante servidor lleno: «El servidor está
   lleno (20 de 20 jugadores). El NPC ocupa un hueco, así que no puede aparecer hasta que se libere uno.»
7. **Borrar NPC.** «¿Borrar a X?» «Se borran su configuración y sus n secuencias. No se puede deshacer.» En marcha: «Está
   conectado y con la secuencia en marcha: primero se cancela y se desconecta.» Con objetos: «Lleva objetos en n ranuras: al
   borrarlo los soltará donde está.» o, desconectado, «…y está desconectado: se perderán.» Borrar/Cancelar.
8. **Secuencias.** Título «Secuencias de [NPC] X». Cada fila: nombre y «Elegida · 8 pasos · siempre · ▶ En marcha». Un clic
   la elige y el doble clic la edita. Iconos en la fila elegida o al pasar el ratón: ▶ iniciar esa sin cambiar la elegida,
   ✎ editar, Aa renombrar, duplicar y ✕ borrar. Con una secuencia activa no se puede iniciar otra, ni renombrar o borrar la
   activa. Pie: «+ Nueva secuencia», Volver.
9. **Nombre de secuencia.** Para crear (propone «Secuencia n») y renombrar; el error sale junto al campo.
   **Borrar secuencia:** «¿Borrar la secuencia?» «Se borra «X» con sus n pasos. No se puede deshacer.»
10. **Editor de secuencia.** Título «Secuencia 1 · [NPC] X», selector Repetir: Una vez / N veces (con campo número) /
    Siempre, y número de pasos. Filas: número, acción, descripción y botones ✎ ↑ ↓ ✕; también se ordenan arrastrando. Pie:
    «+ Añadir paso», Volver.
    - Cada cambio se guarda al momento y Esc equivale a Volver.
    - Si el servidor rechaza un cambio se ve «Sin guardar: motivo».
    - Un «N veces» no válido se marca en rojo («Mínimo 1») y se conserva el último correcto.
11. **Secuencia en marcha.** Aviso «Mientras está en marcha la secuencia solo se puede ver. Páusala para editar los pasos.»;
    pasos hechos «✓ Hecho», actual «▶ Ejecutando» resaltado. Pie: Pausar, Siguiente, Cancelar, Volver. En pausa se puede
    editar; los cambios se aplican al iniciarla de nuevo, no al reanudar.
12. **Añadir paso.** «Se añadirá después del paso n». Rejilla de botones con las acciones (Moverse, Mirar, Agacharse y saltar,
    Atacar y usar, Inventario, Esperar, Chat y las de otros mods) y la descripción de la señalada debajo. Cancelar.
13. **Parámetros de un paso.** Arriba, el resumen del paso tal como saldrá en la lista. Aceptar/Cancelar.
    - **Moverse.** Modo: N bloques | Por tiempo | Coordenada; Forma: Andar | Correr | Agachado; casilla «Saltar mientras se
      mueve»; Bloques, o «Durante (ticks)»/«Sin límite», o X, Y, Z; Dirección: Norte | Sur | Este | Oeste | Mirando | Atrás |
      Izquierda | Derecha.
    - **Mirar.** Objetivo: Ángulo | Bloque | Entidad | Jugador más cercano | Girar.
    - **Agacharse y saltar.** Acción: Agacharse | Saltar; «Durante (ticks)»/«Sin límite».
    - **Atacar y usar.** Botón: Atacar | Usar; Frecuencia: Una vez | Continua | Cada N ticks | Hasta romper (solo Atacar);
      «Durante (ticks)»/«Sin límite» en Continua y Cada N ticks; «Cada (ticks)».
    - **Inventario.** Operación: Seleccionar ranura | Cambiar de mano | Soltar | Mover | Coger en la mano.
    - **Esperar.** «Durante (ticks)»/«Sin límite».
    - **Chat.** Tipo: Mensaje | Comando; Texto.

    «Sin límite» es una casilla: al marcarla desaparece el campo de ticks sin mover los demás.
14. **Inventario del NPC.** Aspecto del inventario de jugador: armadura, otra mano, 3 filas, barra y el NPC dibujado («Fuera de
    vista» si no está cargado).
    - **Desde el Gestor («Ver inventario»):** solo para ver, con los objetos atenuados y sin resaltar ranuras. Botón Volver;
      Volver y Esc regresan al Gestor.
    - **Con clic derecho sobre el NPC:** debajo, el inventario del jugador, y se pueden pasar objetos. Sin botón Volver; Esc
      sale al juego.
15. **Exportar.** «Exportar a X», «Incluye el nombre, la posición guardada y las secuencias con sus pasos y repetición. No
    incluye el inventario.», texto de solo lectura, «✓ Copiado al portapapeles», Copiar/Cerrar.
    **Duplicar:** «Duplicar X», campo «Nombre del nuevo NPC», Duplicar/Cancelar.
16. **Importar.** Pegar texto y Comprobar; si es válido «Plantilla válida: n secuencias, n pasos, posición…» y campo «Nombre
    del nuevo NPC» (propone otro si ya existe); si no, «El texto no es una plantilla de NPC. Debe empezar por
    «npcplantilla:».»; aviso si hay acciones de otros mods no disponibles. Crear NPC/Cancelar.
17. **Configuración.** Permisos («Usar el mod: Todos los jugadores / Solo operadores»), Nombre de los NPCs (Prefijo, vista
    previa «Se verá:» y muestras de color), Atajo de teclado («Abrir el gestor: N», que lleva a los controles del juego).
    Guardar/Cancelar. Sin ser operador: todo deshabilitado y «Solo un operador puede cambiar la configuración.»
18. **Grabando (HUD) — pendiente.** Arriba a la izquierda: «● Grabando · X», «00:42 · 8 pasos grabados», «Último: …», «Pulsa N
    para parar y revisar». Aviso a la derecha al ignorar una acción: «No se graba: abrir un cofre» / «Se añade un marcador en
    la secuencia para que veas el hueco. La grabación sigue.» Se empezaría con «● Grabar» en el editor.
19. **Revisar grabación — pendiente.** Como el editor, con aviso de objetos necesarios y el paso marcador «No grabado» en
    ámbar. Botones Descartar grabación | Grabar de nuevo, Guardar en la secuencia.
