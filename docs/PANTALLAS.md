# Pantallas (descripción del diseño aprobado)

Estilo: interfaz de juego oscura. Usar los widgets estándar del juego (`Button`, `EditBox`, `CycleButton`); colores de
estado: en marcha verde, pausado ámbar, conectado (parado) azul, desconectado gris; siempre con texto además del color.
Todos los textos con claves de traducción. Ejemplos de datos: NPCs Granjero, Minero, Pescador, Guardia; prefijo «[NPC]».

1. **Gestor (con NPCs).** Título «NPCs» y resumen «4 NPCs · 3 conectados». Izquierda: lista; cada fila con prefijo+nombre,
   estado («● En marcha», «❚❚ Pausado», «■ Conectado», «○ Desconectado») y subtítulo («Paso 3 de 8 · Romper bloque»,
   «Secuencia parada», «No está en el mundo»). Derecha, detalle del seleccionado: nombre, línea de estado
   («En marcha · paso 3 de 8 · vuelta 14 (repite siempre)»), botón Desconectar (o Aparecer si está desconectado),
   «Posición guardada» y «Secuencia» (n pasos · repetición), sección Ejecución con Iniciar/Pausar/Reanudar/Cancelar
   (habilitados según estado), sección NPC con Editar/Secuencia/Inventario/Duplicar/Exportar/Borrar. Si el NPC está
   pausado por error, mostrar el error. Pie: «+ Nuevo NPC», Importar | Configuración, Cerrar.
2. **Gestor vacío.** «Todavía no hay NPCs», «Crea uno desde cero o importa una plantilla que te hayan pasado.», botones
   Nuevo NPC e Importar plantilla.
3. **Sin permiso.** Diálogo «No puedes gestionar NPCs»: «En este servidor solo los operadores pueden crear y controlar NPCs.
   Un operador puede cambiarlo en la configuración del mod.» Botón Cerrar.
4. **Crear/editar NPC.** Campo Nombre con ayuda «De 3 a 16 caracteres: letras, números y _. Se verá como [NPC] Nombre.»;
   «Posición guardada» con botón «Usar mi posición actual» y campos X, Y, Z, Giro, Inclinación, Dimensión; bloque
   Secuencia («Sin pasos todavía» / «n pasos») con «Editar secuencia →»; nota «El NPC aparece siempre en survival. No
   recibe daño ni pasa hambre.»; Cancelar/Guardar.
5. **Errores de validación** (bajo cada campo, en rojo): «Ya hay un NPC llamado X.», «Hay un jugador conectado con ese
   nombre.», «Solo letras, números y _ (3 a 16).», «Debe estar entre −64 y 320.» (límites reales de la dimensión),
   «Escribe un número, por ejemplo 120.5.», «Esa dimensión ya no está en el servidor.» Guardar deshabilitado.
6. **Dónde aparece.** «Hacer aparecer a X»: opciones «Posición guardada» (coordenadas · dimensión) y «Mi posición actual».
   Variante servidor lleno: «El servidor está lleno (20 de 20 jugadores). El NPC ocupa un hueco, así que no puede
   aparecer hasta que se libere uno.» con Aparecer deshabilitado.
7. **Borrar.** «¿Borrar a X?» «Se borran su configuración y su secuencia de n pasos. No se puede deshacer.» Variante en
   marcha: «Está conectado y con la secuencia en marcha: primero se cancela y se desconecta.» y aviso «Lleva objetos en n
   ranuras del inventario. Si no los sacas antes, se pierden.» con botón «Abrir inventario».
8. **Editor de secuencia.** Título «Secuencia de [NPC] X», selector Repetir: Una vez / N veces (con campo número) / Siempre.
   Filas: número, etiqueta de acción, descripción, botones ✎ ↑ ↓ ✕. Pie: «+ Añadir paso», «● Grabar» | Cancelar, Guardar.
9. **Secuencia en marcha.** Aviso «Mientras está en marcha la secuencia solo se puede ver. Páusala para editar los pasos.»;
   pasos hechos «✓ Hecho», actual «▶ Ejecutando» resaltado; Pausar, Cancelar, Cerrar.
10. **Añadir paso.** «Se añadirá después del paso n». Rejilla de tarjetas con nombre y descripción de cada acción:
    Moverse, Mirar, Atacar y usar, Bloques, Inventario, Esperar, Chat (+ acciones de otros mods). Cancelar.
11. **Parámetros de un paso.** Ejemplos: Moverse (Destino: N bloques | Coordenada; Bloques; Dirección; Forma: Andar |
    Correr | Agachado; casilla «Saltar mientras se mueve»); Atacar y usar (Botón: Atacar | Usar; Frecuencia: Una vez |
    Sin parar | Cada N ticks; Cada (ticks); Durante; nota «20 ticks = 1 segundo. Usa el objeto que tenga en la mano.»).
12. **Inventario del NPC.** Pantalla de cofre del juego: arriba el inventario del NPC (armadura y otra mano incluidas),
    abajo el del jugador.
13. **Exportar.** «Exportar a X», explicación («Incluye el nombre, la posición guardada, la repetición y los pasos. No
    incluye el inventario.»), texto de solo lectura, «✓ Copiado al portapapeles», Cerrar/Copiar.
14. **Importar.** Pegar texto; si es válido «Plantilla válida: n pasos, repetición, posición…» y campo «Nombre del nuevo
    NPC» (propone otro si ya existe); si no, «El texto no es una plantilla de NPC. Debe empezar por «npcplantilla:».»;
    aviso si hay acciones de otros mods no disponibles. Cancelar/Crear NPC.
15. **Configuración.** Permisos («¿Quién no es operador puede usar el mod?» Sí / No, solo operadores), Nombre de los NPCs
    (Prefijo, Color con muestras, vista previa), Atajo (muestra la tecla y explica que se cambia en Opciones › Controles).
    Sin ser operador: todo deshabilitado y «Solo un operador puede cambiar la configuración.»
16. **Grabando (HUD).** Arriba a la izquierda: «● Grabando · X», «00:42 · 8 pasos grabados», «Último: …», «Pulsa N para
    parar y revisar». Aviso a la derecha al ignorar una acción: «No se graba: abrir un cofre» / «Se añade un marcador en
    la secuencia para que veas el hueco. La grabación sigue.»
17. **Revisar grabación.** Como el editor, con aviso de objetos necesarios y el paso marcador «No grabado» en ámbar.
    Botones Descartar grabación | Grabar de nuevo, Guardar en la secuencia.
