# Deshacer al borrar y filtrar por categoría — diseño

Estado: aprobado por el usuario el 2026-12-10; plan en `docs/deshacer-filtro-plan.md`.
Tanda 9. Afecta a los dos clientes: `web/` y `android/`. No cambia el modelo de Firestore ni
`firestore.rules`.

## Por qué

Son las dos mejoras pequeñas que más se notan en el uso diario y en una demo de portfolio:

- Hoy, borrar pide confirmación y, una vez borrado, no hay vuelta atrás. Con **deshacer** se borra
  al momento (más rápido) y un error se arregla con un toque, como en Gmail o Google Fotos.
- Los chips de "Por categoría" solo informan. Con el **filtro**, tocar uno enseña solo esos gastos en
  la lista: responde a "¿en qué se me ha ido la comida este mes?".

## Objetivos

**Deshacer**
- Borrar ya **no pregunta**: ni la × de cada fila (web) ni "Borrar" de la hoja de editar (web y
  Android). Se quita el `confirm()` de la web y el diálogo de confirmación de Android.
- Al borrar aparece un aviso abajo, **"Gasto borrado · DESHACER"**, unos **5 segundos**.
- DESHACER **vuelve a crear el gasto tal cual**: mismo id, concepto, importe, categoría, fecha y
  **fecha de creación original** (así vuelve exactamente a su sitio en la lista).
- Si se borra otro gasto con el aviso aún visible, el aviso pasa a ser del nuevo: solo se deshace
  el **último** borrado.
- Funciona también sin conexión (la caché de Firestore se encarga, como con el resto de escrituras).

**Filtro**
- Tocar un chip de "Por categoría" lo marca y la **lista de movimientos** muestra solo los gastos
  de esa categoría. Tocar el mismo chip otra vez lo quita. Tocar otro chip cambia el filtro.
- Encima de la lista, mientras haya filtro, una línea **"Solo Comida · ✕"**; la ✕ lo quita.
- El total, la comparación, el gráfico anual y la barra de categorías **no cambian**: siguen
  mostrando el periodo entero.
- El filtro **se mantiene al cambiar de periodo** (‹ ›) y al pasar entre Mensual y Anual. Si el
  periodo no tiene gastos de esa categoría, la lista dice "No hay gastos de Comida en este
  periodo" y la línea "Solo Comida · ✕" sigue visible.
- Al cerrar y abrir la app empieza **sin filtro** (no se guarda).
- Mismo comportamiento y mismos textos en web y Android.

## No objetivos

- Deshacer ediciones, deshacer varios borrados seguidos o una papelera.
- Formas nuevas de borrar (deslizar la fila en Android).
- Filtrar por varias categorías a la vez, buscar por texto o filtrar el total/gráfico.
- Guardar el filtro entre sesiones.

## Anti-objetivos (sería un fallo aunque funcione)

- Que DESHACER cree un gasto **duplicado** (con otro id) o lo devuelva a otro sitio de la lista.
- Que un gasto borrado "resucite" solo (por ejemplo al cerrar la app con el aviso visible).
- Que el aviso de deshacer tape el botón + o no se pueda pulsar en el móvil.
- Que con filtro puesto parezca que el periodo no tiene gastos sin decir que hay un filtro.
- Que el filtro cambie los números grandes (total, comparación) o la barra de categorías.

## Enfoques considerados

**Deshacer**
- **A. Borrar al momento y, al deshacer, volver a crearlo igual (elegido).** La app guarda en
  memoria una copia del gasto borrado y lo borra de Firestore enseguida. DESHACER lo vuelve a
  escribir con el mismo id. Sencillo, y los dos clientes se enteran al instante. Las reglas ya lo
  permiten: `createdAt` no se valida, así que se puede restaurar el original.
- B. Esconderlo 5 s y borrarlo al final. Descartado: si se cierra la app en esos segundos el gasto
  no se borra; el otro dispositivo lo seguiría viendo; el total tendría que ocultarlo.

**Filtro:** una sola forma sensata. La categoría elegida vive en memoria (Android: en
`GastosViewModel`, junto a la selección del periodo; web: en el estado de `app.js`). Quedarse con
los gastos de una categoría es una función pura en `model/` (Android) y `model.js` (web), con tests
primero en Android.

## Cómo

**Datos**
- `GastosRepository` (Android) gana una operación para **restaurar** un gasto con su id y su fecha
  de creación (escritura `set` sobre ese id). Se implementa en `FirestoreGastosRepository` y en el
  fake de los tests.
- En la web, `db.js` gana la función equivalente.
- Restaurar es un "create" para las reglas: lo permiten `isOwner() && canWrite() && isValidGasto`.

**Android**
- `GastosViewModel`: `delete` guarda el gasto borrado y emite un aviso con acción; una función
  nueva `undoDelete` lo restaura. Hoy los avisos son ids de texto (`messages: Flow<Int>`); hace
  falta un aviso que lleve también la acción DESHACER (el Snackbar de Material ya la admite).
- `GastoSheet`: se quita el diálogo de confirmación.
- Filtro: la categoría elegida forma parte del estado de pantalla (`GastosUiState`) y la lista de
  `PeriodContent` usa los gastos ya filtrados; los chips de `CategoryBreakdown` pasan a ser
  pulsables, con estado "seleccionado" para accesibilidad.
- Textos nuevos en `strings.xml`.

**Web**
- `app.js`: se quita el `confirm()`, se guarda el último borrado y se muestra el aviso con
  DESHACER. El aviso actual (`#toast`) no admite botones (`pointer-events:none`): hace falta una
  variante con acción, encima del botón +.
- Filtro: estado nuevo en `app.js`; `ui.js` pinta los chips como `<button>` con `aria-pressed` y la
  lista ya filtrada, con la línea "Solo Comida · ✕".
- `sw.js`: subir `CACHE_VERSION` al cambiar ficheros del shell.

**Documentación:** README (funcionalidades).

## Cómo se comprueba

- Tests JUnit (en rojo primero): la función de filtrado, y en `GastosViewModel` que borrar guarda
  el gasto y avisa, que deshacer lo restaura con el mismo id y fecha de creación, que solo se
  deshace el último, que el filtro solo cambia la lista y que se mantiene al cambiar de periodo.
- A mano en web y móvil: borrar y deshacer (también sin conexión y con la hoja de editar), borrar
  dos seguidos, filtrar, cambiar de mes y de vista con filtro, periodo sin gastos de esa categoría.

## Lo que decide quien lo programe

- Duración exacta del aviso (unos 5 s; en Android, la más cercana que permita el Snackbar).
- Texto exacto del aviso de error si falla el restaurar, y cómo se ve el chip marcado.
- Si hace falta animación en la línea "Solo Comida · ✕" (opcional, siguiendo la tanda 6).
