# Seleccionar varios gastos: mover y borrar — diseño

Estado: aprobado por el usuario el 2026-12-12; plan en `docs/seleccion-plan.md`.
Tanda 12b. Afecta a los dos clientes (`web/` y `android/`). **No cambia** el modelo de datos ni
`firestore.rules`: solo se escribe el campo `category` (ya permitido) o se borran gastos.

## Por qué

Con las categorías propias (tanda 12), el usuario quiere crear una categoría nueva (p. ej.
"Mascotas") y **pasar a ella varios gastos que ya tiene**, sin abrirlos uno a uno. De paso, poder
**borrar varios** a la vez.

## Objetivos

- **Modo selección** en la lista de movimientos del periodo visible:
  - Android: **mantener pulsado** un gasto entra en el modo y lo deja marcado.
  - Web: botón **"Seleccionar"** junto al título "Movimientos" (solo si la lista tiene gastos).
  - Dentro del modo, **tocar** un gasto lo marca o desmarca (no abre la hoja de edición).
- **Barra de selección** siempre visible mientras dura el modo:
  `✕ · N seleccionados · [Todo] [Mover a…] [🗑]`.
  - **✕** sale del modo.
  - **Todo** marca todos los gastos que se ven en la lista (respetando el filtro por categoría);
    si ya están todos marcados, los desmarca (y se sale del modo).
  - **Mover a…** abre una hoja con la lista de categorías (fijas + propias, en su orden). Al elegir
    una, todos los marcados pasan a ella **en una sola escritura** y se sale del modo.
  - **🗑 Borrar**: borra todos los marcados en una sola escritura, **sin preguntar**, y se sale del
    modo.
- **Deshacer** tras mover y tras borrar, como al borrar un gasto (tanda 9):
  - "N gastos movidos a {categoría} · Deshacer" → cada gasto vuelve a **su** categoría anterior
    (pueden venir de varias).
  - "N gastos borrados · Deshacer" → se recrean todos con su id y su fecha de creación.
  - Con N = 1: "1 gasto movido a {categoría}" / "Gasto borrado".
  - Mismos tiempos que el aviso actual (Android `SnackbarDuration.Short`, web 5 s). Un aviso nuevo
    sustituye al anterior (solo se deshace lo último).
- **Se sale del modo** con ✕, con Atrás (Android) o Esc (web), al quedarse sin ninguno marcado, y
  **al cambiar de mes, año o vista**.
- Mientras dura el modo, el botón **"+"** (y su órbita) se oculta.
- Mismo comportamiento y mismos textos en web y Android.

## No objetivos

- Seleccionar gastos de varios periodos a la vez (decidido: cambiar de periodo sale del modo).
- Crear una categoría nueva desde "Mover a…" (se crea antes con el "+").
- Cambiar otros campos en bloque (fecha, importe, concepto).
- Confirmación antes de borrar (se usa Deshacer, como con un gasto).

## Anti-objetivos (sería un fallo aunque funcione)

- Que queden gastos marcados que el usuario no está viendo (por el filtro o por otro periodo) y se
  muevan o borren sin querer.
- Que Deshacer un movimiento mande todos los gastos a una misma categoría en vez de a la suya.
- Que un movimiento o un borrado se aplique a medias (unos sí y otros no) por hacerse gasto a gasto.
- Que tocar un gasto en modo selección abra su hoja de edición.

## Enfoques considerados

- **A. La selección la lleva el ViewModel (elegido por el usuario).** `GastosViewModel` guarda los
  ids marcados y las acciones; las reglas (marcar, Todo, quitar los que dejan de verse, salir al
  cambiar de periodo) son funciones puras en un fichero aparte con tests. Sobrevive al giro.
- B. La selección la lleva la pantalla (`remember` de Compose). Menos piezas en el ViewModel, pero
  las reglas quedarían en la interfaz sin tests y habría que sincronizarlas a mano con el periodo y
  el filtro. Descartado.

## Reglas de la selección (lógica pura, igual en los dos clientes)

Estado: conjunto de ids marcados (vacío = fuera del modo).
- **Marcar/desmarcar** un id.
- **Todo**: si todos los visibles están marcados → vacío; si no → todos los visibles.
- **Podar**: cada vez que cambia la lista visible (llegan datos, cambia el filtro, otro
  dispositivo borra un gasto), se quitan los ids que ya no están en ella. Si queda vacío, se sale.
- **Cambio de periodo o de vista** → vacío.
- **Cambio de usuario** → vacío.

## Datos (escrituras en bloque)

Con `WriteBatch` (como `importGastos` de la web), en trozos de 500 operaciones como máximo:
- **Mover / deshacer mover**: `category` + `updatedAt` (`serverTimestamp()`) de cada gasto, con la
  categoría que le toque a cada uno (un mapa id → categoría). Mover es "todos a X"; deshacer es
  "cada uno a la suya".
- **Borrar**: borrar cada documento.
- **Deshacer borrar**: recrear cada gasto con su id, sus campos y su `createdAt` original (como
  `restore` de un gasto).
- Igual que las demás escrituras: la caché local aplica el cambio al momento y la UI **no espera**
  al servidor; si el servidor lo rechaza, aviso de error. Un batch es atómico: o se aplica entero o
  nada.
- **Más de 500 marcados** (posible en la vista Anual con "Todo"): se escriben varios batches de 500.
  Cada uno es atómico, pero el conjunto no. Se acepta: es raro, el riesgo real es solo que el
  servidor rechace la escritura (cuenta sin permiso), y en ese caso se rechazan todos igual; si
  alguno falla, sale el aviso de error, y Deshacer sigue cubriendo todos los gastos (escribe el
  valor anterior de cada uno, se hubiera aplicado o no).

En Android, `GastosRepository` gana tres funciones (`setCategories`, `deleteAll`, `restoreAll`)
con su doble falso; en la web, `db.js` gana las equivalentes.

## Textos

- "Seleccionar" (web), "{N} seleccionados" / "1 seleccionado", "Todo", "Mover a…", "Borrar".
- Hoja: "Mover {N} gastos a…" / "Mover 1 gasto a…", y la lista de categorías.
- Avisos: "{N} gastos movidos a {categoría}" / "1 gasto movido a {categoría}",
  "{N} gastos borrados" / "Gasto borrado", "Deshacer".
- Errores: "No se pudieron mover los gastos", "No se pudieron borrar los gastos",
  "No se pudieron recuperar los gastos".
- TalkBack: mantener pulsado anuncia "Seleccionar"; cada fila en modo selección se lee como
  "seleccionado" o "no seleccionado".

## Comportamiento en casos límite

- **Sin conexión**: mover y borrar funcionan en local al momento; deshacer también.
- **Cuenta que no está en `canWrite()`**: el servidor rechaza el batch y sale el error.
- **El periodo aún cargando** o la lista vacía: no se puede entrar en el modo.
- **Un gasto marcado lo borra otro dispositivo**: se desmarca solo (podar).
- **Mover a la categoría que ya tienen**: se escribe igual (sin caso especial); el aviso y Deshacer
  funcionan normal.
- **El widget** se actualiza tras borrar y tras deshacer un borrado (cambia el total); mover no
  cambia el total.

## Cómo (estructura)

**Android**
- `ui/gastos/Selection.kt` (o `model/`): funciones puras de las reglas, con tests.
- `GastosUiState` gana el conjunto de marcados y si está abierta la hoja "Mover a…".
- `GastosViewModel`: entrar/marcar, Todo, salir, abrir/cerrar "Mover a…", mover, borrar y
  deshacer (con sus avisos en `GastosMessage`). Sale del modo al cambiar de periodo, vista o
  usuario y poda al cambiar la lista visible.
- Repositorio: `setCategories`, `deleteAll`, `restoreAll` + fake.
- UI: `GastoRow` con pulsación larga y aspecto de marcado; barra de selección; hoja "Mover a…";
  el "+" oculto en el modo; Atrás sale del modo.

**Web**
- `model.js`: las mismas funciones puras (comprobadas con Node).
- `db.js`: `setCategories`, `deleteGastos`, `restoreGastos` con `writeBatch`.
- `app.js`: estado de la selección, salir al cambiar de periodo/vista/usuario, podar en `render`,
  acciones y avisos con Deshacer (reutilizando `#undoToast`).
- `ui.js`, `index.html`, `styles.css`: botón "Seleccionar", casillas en las filas, barra y hoja.
  `sw.js`: `CACHE_VERSION` a **v9** (App Check pasará a v10).

**Documentación**: README (funcionalidades).

## Cómo se comprueba

- Tests JUnit (rojo primero) de las reglas: marcar/desmarcar, Todo (y Todo con todos marcados),
  podar al filtrar, vacío al cambiar de periodo.
- Tests de ViewModel: entrar con pulsación larga, tocar en modo selección no abre la hoja, mover
  llama a `setCategories` con todos a X y sale del modo, deshacer mover devuelve cada uno a la suya,
  borrar llama a `deleteAll`, deshacer borrar llama a `restoreAll`, cambiar de periodo sale del
  modo, el filtro poda, error del servidor avisa.
- A mano en web y móvil: todo lo anterior, sin conexión, TalkBack/teclado.

## Decisiones de implementación (revisables)

- "Todo" con todos ya marcados los desmarca (y sale del modo).
- Mover a la categoría que ya tienen no es un caso especial.
- Deshacer un borrado múltiple recrea los gastos con su `createdAt` original, como el de uno.
- El widget solo se actualiza tras borrar o deshacer un borrado.
- La barra de selección, en Android, sustituye a la fila del título de la cabecera (el selector
  Mensual/Anual y ‹ › siguen visibles; usarlos sale del modo). Mientras dura el modo no se ven el
  botón de tema ◐ ni el menú ⋯ (como en Gmail o Fotos: al salir vuelven). En la web, ocupa el sitio
  de la cabecera de la lista ("Movimientos") y se queda fija arriba al hacer scroll.
- Con más de 500 marcados, varios batches no atómicos entre sí (ver "Datos").
- Al abrir "Nuevo gasto" desde el atajo o el widget, se sale del modo selección.

## Lo que decide quien lo programe

- El aspecto del gasto marcado (p. ej., el icono se convierte en ✓ y el fondo se tiñe), siempre
  que no dependa solo del color.
- El aspecto exacto de la barra y de la hoja "Mover a…", coherente con el resto de la app.
- Si las funciones puras van en `model/` o en `ui/gastos/`.
