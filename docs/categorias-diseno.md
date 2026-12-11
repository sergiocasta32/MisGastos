# Categorías personalizadas — diseño

Estado: aprobado por el usuario el 2026-12-11; plan en `docs/categorias-plan.md`.
Tanda 12. Afecta a los dos clientes (`web/` y `android/`), al modelo de datos de Firestore y a
`firestore.rules` (con despliegue). La tanda 12b (seleccionar varios gastos y moverlos de
categoría) va aparte, después de esta.

## Por qué

Hoy hay 7 categorías fijas escritas en el código de los dos clientes (`model/Category.kt` y
`web/js/model.js`) y en las reglas. El usuario no echa en falta ninguna ahora mismo, pero quiere
que, **si un día necesita una categoría nueva** (p. ej. "Mascotas"), pueda crearla él desde la
app, sin tocar código, y luego pasar a ella gastos que ya tiene.

## Objetivos

- Las **7 categorías de siempre se quedan fijas**: mismos ids, nombres, colores e iconos; no se
  pueden cambiar ni borrar.
- El usuario puede **crear categorías propias** con **nombre, icono y color**, y **cambiarlas o
  borrarlas**. Se sincronizan entre web y Android y funcionan sin conexión, como los gastos.
- Se crean y gestionan desde **dos sitios**:
  1. Una **pantalla/hoja "Categorías"** en el menú (el ⋯ de la web y el menú de arriba en
     Android): lista de las fijas (solo lectura) y de las propias (con ✏️), y "➕ Nueva
     categoría". Sirve para crear una sin apuntar ningún gasto.
  2. **"➕ Nueva"** al final del selector de categoría en la hoja del gasto (nuevo y editar).
     Al guardarla, queda elegida para ese gasto.
  3. **El botón "+ Añadir" se despliega** (cambio pedido por el usuario el 2026-12-11, tras
     probar la versión Android): al pulsarlo, el "+" gira a "×", el fondo se oscurece un poco y
     suben, escalonados, dos botones: **"Gasto"** (más grande, se usa más) y **"Categoría"**
     (más pequeño), que abre directamente "Nueva categoría". Tocar fuera o "×" los recoge. El
     atajo del icono y el "+" del widget siguen abriendo el gasto directamente. Con "reducir
     movimiento", sin animación.
- Las propias aparecen en todos los sitios donde hoy salen las categorías: selector de la hoja,
  barra repartida y chips de "Por categoría", filtro de la lista, icono de cada gasto.
- **Orden**: las 6 fijas (Comida … Compras), luego las propias por orden de creación, y
  **"Otros" siempre la última**.
- **Borrar** una propia no toca sus gastos: siguen guardando su id y se ven como **"Otros"**
  (igual que hoy cualquier id desconocido). Al borrar sale el aviso con **Deshacer**, como al
  borrar un gasto (tanda 9); deshacer vuelve a crear la categoría con el mismo id y los gastos
  vuelven a verse en ella.
- Mismos textos y mismo comportamiento en web y Android.

## No objetivos

- Editar, ocultar o borrar las 7 fijas (enfoque B de la conversación, descartado).
- Mover varios gastos de golpe (tanda 12b). En esta tanda se cambia la categoría gasto a gasto
  desde su hoja, como ya se puede hacer hoy.
- Reordenar las categorías a mano.
- Subcategorías.
- Presupuesto por categoría (tanda 13, se apoyará en esto).
- Elegir un emoji libre o un color libre (rueda de color).

## Anti-objetivos (sería un fallo aunque funcione)

- Que un gasto de una categoría propia se vea un instante como "Otros" mientras cargan las
  categorías y luego salte a la suya.
- Que web y Android muestren una categoría con distinto nombre, icono o color.
- Que se pierda o se reescriba algún gasto al crear, cambiar o borrar una categoría.
- Que cambiar el nombre de una categoría obligue a tocar sus gastos (el gasto guarda el id, no el
  nombre).
- Que una copia de seguridad (exportar JSON) restaurada deje los gastos de categorías propias
  como "Otros" para siempre.

## Enfoques considerados

- **A. Una colección con un documento por categoría (elegido por el usuario).**
  `users/{uid}/categories/{catId}`. Funciona igual que los gastos (escucha en tiempo real, caché
  sin conexión). Crear una en el móvil y cambiar otra en la web a la vez no se pisan.
- B. Un único documento `settings/categories` con la lista dentro (como el presupuesto). Una sola
  lectura, pero dos cambios a la vez desde dos dispositivos se pisan (el último gana sobre toda la
  lista) y validar una lista en las reglas es enrevesado. Descartado.

Sobre qué se puede tocar:
- **A. Fijas intocables + propias editables (elegido).** Cubre "si un día necesito una nueva" sin
  riesgo para lo que ya existe.
- B. Todo editable (renombrar u ocultar también las fijas). Más trabajo y cambia cómo se
  interpretan los gastos ya guardados. Descartado.

## Datos

Colección nueva: **`users/{uid}/categories/{catId}`**

| Campo       | Tipo      | Notas                                                         |
|-------------|-----------|---------------------------------------------------------------|
| `name`      | string    | 1–30 caracteres, sin espacios al principio ni al final         |
| `icon`      | string    | Uno de la lista de iconos (abajo); las reglas solo comprueban 1–8 caracteres |
| `color`     | string    | `#rrggbb` en minúsculas, uno de la paleta (abajo)              |
| `createdAt` | timestamp | `serverTimestamp()` al crear (da el orden)                     |
| `updatedAt` | timestamp | `serverTimestamp()` en cada escritura                          |

- **`catId`** es el id automático de Firestore (20 caracteres `[A-Za-z0-9]`), generado en el
  cliente al crear. Nunca coincide con un id fijo (todos son palabras en minúscula más cortas).
- El gasto no cambia: su campo `category` guarda el id, fijo (`comida`…) o propio (`catId`).
- Cambiar una categoría = `set` del documento entero conservando `createdAt`.
  Borrar = borrar el documento.

**`firestore.rules`**
- Bloque nuevo `match /categories/{catId}`: leer `isOwner()`; borrar `isOwner() && canWrite()`;
  crear/actualizar `isOwner() && canWrite()` y válida: `catId` cumple `^[A-Za-z0-9]{20}$`; solo las
  claves de la tabla; `name` string 1–30; `icon` string 1–8; `color` cumple `^#[0-9a-f]{6}$`; `createdAt` y
  `updatedAt`, si vienen, son `timestamp`.
- En `isValidGasto`, `category` pasa a aceptar **un id fijo o un id con forma de `catId`**
  (`^[A-Za-z0-9]{20}$`). **No se comprueba que la categoría exista** (decisión de implementación, ver
  abajo).
- El despliegue (`firebase deploy --only firestore:rules`) se hace con OK del usuario y **antes**
  de publicar los clientes nuevos.

## Iconos y colores

- **Iconos** (16, todos de un solo carácter para que se vean igual en web y Android):
  🐶 🎁 📚 🛫 💡 👶 🎓 💼 🎾 🎮 ☕ 📱 🧾 🎵 💈 🌱
- **Colores**: una paleta de 8, distintos entre sí y de los 7 fijos, que se lean bien sobre la
  tarjeta en tema claro y oscuro. Los mismos valores en los dos clientes.
- Una categoría propia cuyo icono o color no esté en la lista (p. ej. escrita por una versión
  futura) se pinta igual con lo que traiga; si el color no es válido, se usa el gris de "Otros".

## Comportamiento

**Hoja de categoría** (la misma desde el menú y desde "➕ Nueva"):
- Título "Nueva categoría" o "Editar categoría".
- Campo "Nombre", rejilla de iconos, fila de colores, botón "Guardar"; al editar, también
  "Borrar categoría".
- Al crear, icono y color vienen ya elegidos (el primero libre de la paleta) para que baste con
  escribir el nombre.
- Validación en el cliente: nombre no vacío tras recortar espacios, máximo 30 caracteres y **no
  repetido** (sin distinguir mayúsculas ni acentos) con una fija ni con otra propia. Error junto
  al campo.
- Máximo **20 categorías propias**: al llegar a 20, "➕ Nueva" se desactiva con el texto "Máximo
  20 categorías".

**Desde la hoja del gasto**: "➕ Nueva" abre la hoja de categoría encima; al guardar, se cierra y
la nueva queda elegida en el gasto (que sigue abierto, sin guardar). Al cancelar, se vuelve al
gasto sin cambios.

**Borrar**: sin pregunta previa; aviso "Categoría borrada" con **Deshacer** (mismos tiempos que el
de los gastos: Android Short 4 s, web 5 s). Si el filtro de la lista estaba puesto en esa
categoría, se quita.

**Gastos de una categoría que ya no existe**: se ven, se suman y se filtran como "Otros". Al
abrir uno para editarlo, el selector sale en "Otros" y al guardar se escribe `otros`.

**Carga**: el contenido del periodo (total, categorías, lista) no se pinta hasta tener la primera
respuesta de las categorías **y** de los gastos (con la caché local suele ser inmediato). Si falla
la escucha de categorías: log y se sigue sin propias (sus gastos como "Otros"), sin aviso.

**Cuenta que no está en `canWrite()`**: puede abrir las hojas, pero el servidor rechaza la
escritura y sale el error.

**Sin conexión**: crear, cambiar y borrar funcionan en local al momento, como los gastos; la hoja
no espera al servidor. Un gasto creado sin conexión con una categoría también nueva se sube bien
porque las reglas no comprueban que la categoría exista.

**Exportar / importar (solo web)**: el JSON exportado pasa a ser
`{ "categories": [...], "gastos": [...] }` (cada categoría con `id`, `name`, `icon`, `color` y
`createdMs`, sus milisegundos de creación, en orden). Importar acepta este formato y el antiguo
(una lista de gastos). Al importar categorías (lógica pura con tests):
- **Mismo id que una que ya existe**: se queda la que ya hay (no se sobrescribe ni cambia de
  sitio).
- **Id nuevo pero mismo nombre** que una que ya existe: no se crea; sus gastos importados pasan
  al id de la que ya existe.
- **Id nuevo y nombre nuevo**: se crea con su mismo id y con `createdAt` sacado de `createdMs`
  (así conserva el orden); sin `createdMs`, `serverTimestamp()`.
- **Límite de 20**: las que no quepan no se crean y sus gastos importados pasan a `otros`.
- Una categoría del JSON con datos no válidos se descarta (sus gastos, a `otros`).
- Un gasto importado con un id de categoría con forma válida y no descartado se guarda tal cual;
  uno con un id no válido pasa a `otros`, como hoy.

Por eso `createdAt` de una categoría puede escribirse como marca de tiempo del cliente (solo al
importar); las reglas comprueban que sea `timestamp`, no que sea la hora del servidor.

**Publicación**: un cliente antiguo convierte en `otros` el gasto de una categoría propia al
editarlo (Android) o no puede guardarlo (web). Como es una app de un solo usuario, basta con este
orden: desplegar reglas → publicar la web (con `CACHE_VERSION` nueva) e instalar la app Android
nueva → solo entonces crear la primera categoría propia. Sin mecanismo de versión mínima.

## Textos

- Menú: "Categorías".
- Hoja: "Nueva categoría", "Editar categoría", "Nombre", "Icono", "Color", "Guardar",
  "Cancelar", "Borrar categoría".
- En la lista de la pantalla: "Fijas" y "Tuyas"; sin propias: "Aún no tienes categorías propias".
- Selector del gasto: "➕ Nueva".
- Errores de validación: "Escribe un nombre", "Ya existe una categoría con ese nombre".
- Límite: "Máximo 20 categorías".
- Aviso: "Categoría borrada" · "Deshacer".
- Errores del servidor: "No se pudo guardar la categoría", "No se pudo borrar la categoría".

## Cómo (estructura)

**Android** (cambio de estructura aprobado por el usuario el 2026-12-11):
- `model/`: `Category` deja de ser un `enum` y pasa a ser una clase de datos (`id`, `label`,
  `colorArgb`, `icon`, y si es fija o propia). Las 7 fijas quedan como una lista constante con el
  mismo orden. Una función pura arma la lista completa (6 fijas + propias por `createdAt` +
  "Otros") y otra resuelve un id con esa lista (desconocido → "Otros"). Validación del nombre
  (vacío, largo, repetido) y el límite de 20, puras y con tests.
- **`Gasto` guarda el id de la categoría (String), no la categoría resuelta**: la resolución se
  hace al calcular el resumen y al pintar, con la lista vigente. Así un gasto cargado antes que
  las categorías no se queda en "Otros", y renombrar no exige volver a leer nada.
  `GastoMapper` deja de llamar a `Category.fromId`.
- Datos: interfaz `CategoriesRepository` (escuchar las propias de un uid como `Flow`, guardar,
  borrar, restaurar con el mismo id y `createdAt`) implementada por
  `FirestoreCategoriesRepository`, creada en `AppContainer`; mapper documento ⇄ categoría; doble
  falso en `Fakes.kt`. Mismo estilo que `GastosRepository` y `BudgetRepository`.
- ViewModel: la lista de categorías forma parte del estado y se combina con el periodo, el filtro
  y el presupuesto. Es probable que convenga un ViewModel propio para la pantalla "Categorías"
  (`ui/categories/`), dado que `GastosViewModel` ya tiene ~500 líneas; la hoja de categoría
  abierta desde la hoja del gasto sí necesita avisar a `GastosViewModel` de qué categoría elegir.
- UI: pantalla o hoja "Categorías" desde el menú, hoja de categoría, chip "➕ Nueva" en
  `GastoSheet`, y `CategoryBreakdown`, `GastoRow`, filtro y resumen leyendo la lista dinámica.
  Textos en `strings.xml`.
- El widget no usa categorías: no cambia.

**Web**
- `model.js`: `CATEGORIES` pasa a ser las fijas; funciones puras para armar la lista completa,
  resolver un id, validar el nombre y normalizar el import nuevo.
- `db.js`: escuchar, guardar, borrar y restaurar categorías; export/import con el formato nuevo.
- `app.js`: escucha de categorías durante la sesión (como la del presupuesto); el estado de la
  pantalla espera a su primera respuesta.
- `ui.js`, `index.html`, `styles.css`: entrada "Categorías" en el menú, hoja de categoría,
  opción "➕ Nueva" en el selector `fCat`, barra y chips con la lista dinámica.
- `sw.js`: subir `CACHE_VERSION` a **v8** (App Check, cuando se haga, pasará a v9).

**Documentación**: las notas de contexto locales (modelo de datos: colección nueva, categorías ya no "fijas en
código en la v1"; seguridad), README (funcionalidades y modelo).

## Cómo se comprueba

- Tests JUnit (rojo primero): armar la lista (orden, "Otros" al final), resolver ids (fijo,
  propio, borrado → "Otros"), validación del nombre (vacío, 31 caracteres, repetido con
  mayúsculas/acentos distintos, repetido con una fija), límite de 20, mapper de categorías,
  resumen por categoría con propias y con ids borrados.
- Tests de ViewModel: las propias aparecen en el estado; no se pinta el periodo hasta tener
  categorías; crear, cambiar, borrar y deshacer llaman al repositorio; borrar quita el filtro si
  apuntaba a ella; "➕ Nueva" desde el gasto deja la nueva elegida; error del servidor avisa.
- A mano en web y móvil: crear desde el menú y desde un gasto; renombrar y ver el cambio en el
  otro cliente; borrar y deshacer; gasto de categoría borrada como "Otros"; sin conexión;
  exportar e importar con categorías propias.

## Decisiones de implementación (revisables)

- Las reglas **no comprueban que la categoría de un gasto exista** (solo la forma del id).
  Comprobarlo costaría una lectura extra en cada escritura y haría fallar un gasto creado sin
  conexión con una categoría recién creada, y además impediría guardar gastos antiguos de
  categorías borradas. Lo que muestra cada gasto lo deciden los clientes (desconocido → "Otros").
- El id de una categoría propia es el automático de Firestore, no el nombre: así se puede
  renombrar sin tocar gastos.
- Borrar no reescribe los gastos a `otros`; así Deshacer los recupera todos sin más.
- Lista cerrada de 16 iconos y paleta de 8 colores; límite de 20 propias; nombre de 1–30
  caracteres y sin repetir.
- Borrar con Deshacer en vez de preguntar, igual que los gastos.
- El exportar/importar de la web incluye las categorías propias (cambia el formato del JSON;
  el antiguo se sigue aceptando), con las reglas de choque de arriba: gana lo que ya existe, los
  nombres repetidos se juntan y no se pasa de 20.
- Sin protección para clientes antiguos: se publican los dos antes de crear la primera propia.
- El contenido del periodo espera a las categorías para no mostrar "Otros" un instante.

## Lo que decide quien lo programe

- Si "Categorías" en Android es una pantalla nueva o una hoja inferior grande, y en la web una
  hoja como la del menú, siempre coherentes con el resto de la app.
- Los 8 tonos exactos de la paleta (con contraste suficiente en claro y oscuro) y, si hace falta,
  cambiar algún icono de la lista por otro de un solo carácter que se vea bien en los dos.
- Cómo se ve "➕ Nueva" en el selector (chip en Android, opción final del `<select>` en la web u
  otro control si el `<select>` se queda corto).
- Cómo se reparte la lógica entre `GastosViewModel` y un ViewModel nuevo de categorías.
