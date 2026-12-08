# Animaciones — diseño

Estado: aprobado por el usuario el 2026-12-08; plan en `docs/animaciones-plan.md`.
Tanda 6 del plan "portfolio primero". Afecta a los dos clientes: `web/` y `android/`.

## Por qué

MisGastos es un proyecto de portfolio. Hoy, al cambiar de mes, todo "salta de golpe": el total,
el gráfico, las categorías y la lista cambian en el mismo fotograma, y antes pasan un instante por
un estado vacío (`0,00 €`, "Cargando…") porque la app nunca enseña datos de otro periodo
(regla de la tanda 5). Lo mismo, en pequeño, al añadir o borrar un gasto, al abrir la hoja en la
web o cuando llega la comparación con el periodo anterior.

Objetivo: que cada cambio se entienda (de dónde viene, adónde va) sin frenar a quien usa la app.

## Objetivos

- **A. Cambio de periodo**: el contenido del periodo entra desde el lado de la flecha pulsada.
- **1. Hoja inferior en la web**: sube desde abajo y el fondo se oscurece con fundido (Android
  ya lo hace de serie con `ModalBottomSheet`).
- **2. Lista de movimientos**: un gasto nuevo aparece suave; en Android, además, el que se borra
  se va suave y el resto se recoloca sin saltos.
- **3. Píldora / línea de comparación**: aparece con fundido y crecimiento de altura, no de golpe.
- **4. Gráfico anual**: las barras crecen desde abajo al aparecer el gráfico y cambian de altura
  suavemente cuando cambia un total.

## No objetivos

- Total que "cuenta" hasta la cifra nueva (opción B, descartada: con el paso intermedio por 0
  bajaría a 0 y volvería a subir).
- Esqueletos de carga (con la caché de Firestore la carga dura milisegundos).
- Animar la entrada desde la pantalla de login.
- Gestos (deslizar con el dedo para cambiar de mes).
- En la web, animar la salida de una fila borrada (ver "Lista" más abajo).

## Anti-objetivos (sería un fallo aunque funcione)

- Que una animación retrase poder usar la app: ninguna bloquea pulsaciones ni dura más de 300 ms.
- Que se vea, aunque sea durante la transición, un periodo con los datos de otro.
- Que el estado vacío intermedio se anime (total o barras bajando a 0 y volviendo a subir).
- Que con "reducir movimiento" activado haya desplazamientos o crecimientos.
- Que la lista entera se anime al cambiar de mes o al cargar (solo los gastos nuevos de verdad).

## Comportamiento

Duraciones: entradas 250 ms, salidas 150 ms, curvas por defecto de cada plataforma
(`FastOutSlowIn` / `ease-out`). Desplazamientos cortos: 32 dp/px, no la pantalla entera.

### A. Cambio de periodo

- Qué se mueve: el **contenido del periodo**: tarjeta del total (con la comparación), gráfico
  anual, "Por categoría" y "Movimientos". **No** se mueven la barra superior, el selector
  Mensual/Anual ni el navegador ‹ Mes ›: se quedan fijos.
- Dirección:
  - Periodo posterior (›, o guardar un gasto de un mes posterior): el nuevo entra desde la
    derecha (32 dp/px) con fundido.
  - Periodo anterior (‹, o guardar un gasto de un mes anterior): igual, desde la izquierda.
  - Cambio de vista (Mensual ↔ Anual, o pulsar una barra del gráfico): solo fundido.
- **Solo hay animación de entrada; el contenido viejo desaparece en el acto**, en los dos
  clientes (decisión tras la revisión). Motivo: la etiqueta ‹ Mes › está fija y cambia al
  momento; si el viejo se desvaneciera, durante ese instante se leería "Enero" encima de los
  datos de diciembre (anti-objetivo 2). Además, en la web el contenido se repinta en el mismo
  instante y no queda nada viejo que pueda salir sin duplicar el DOM. En Android:
  `AnimatedContent` con `ExitTransition.None`.
- Solo hay transición cuando cambia el periodo. Si los datos cambian dentro del mismo periodo
  (llega la caché, llega el servidor, se añade un gasto), no hay deslizamiento.
- El paso por "Cargando…" ocurre dentro del contenido que está entrando y queda tapado por el
  fundido.
- La lista del periodo nuevo empieza arriba del todo (decisión: cada periodo es una página nueva).

### 1. Hoja inferior (solo web)

- Aplica a las dos hojas: añadir/editar (`#sheetBg`) y menú (`#menuBg`).
- Abrir: el fondo pasa de transparente a oscuro (fundido) y la hoja sube desde abajo.
- Cerrar: lo contrario, más rápido (150 ms); la hoja no desaparece del DOM hasta que acaba.
- Android no cambia.

### 2. Lista de movimientos

- **Android**: filas de movimientos y de "Por categoría" con animación de aparición,
  desaparición y recolocación (`Modifier.animateItem()` en los `items` de la `LazyColumn`, que
  ya tienen `key`).
- **Web**: solo la aparición. Una fila es "nueva" si su id no estaba en el pintado anterior
  **del mismo periodo ya cargado**. Al cambiar de periodo o en la primera carga no hay filas
  nuevas. La fila nueva entra con fundido y un pequeño desplazamiento hacia abajo (8 px).
  La salida de una fila borrada no se anima en la web: la lista se repinta con `innerHTML`, y
  mantener la fila borrada en pantalla mientras se va añadiría una complejidad que no compensa.
- En los dos clientes, las animaciones de la lista solo se activan con el periodo ya cargado
  (`loading = false`): la primera carga nunca anima filas.
- Caso aceptado (decisión tras la revisión): si la caché de Firestore da primero un resultado
  incompleto y luego el servidor añade filas, esas filas se animan como nuevas. Evitarlo
  obligaría a exponer `metadata.fromCache` desde `db.js` y el repositorio, y esta tanda no toca
  la capa de datos. Para quien mira la pantalla, esas filas sí son nuevas.

### 3. Comparación

- Cuando la comparación pasa de no existir a existir, aparece con fundido y crece en altura
  (la tarjeta del total crece suave, sin empujar de golpe lo de abajo). Al desaparecer, lo
  contrario. Si solo cambia el texto (otro porcentaje), cambia sin animación.
- Esto incluye el caso más frecuente: tras cambiar de periodo, el contenido nuevo entra sin
  comparación (el periodo anterior aún no ha llegado) y la píldora aparece un instante después.
  Es justo el salto que este punto quiere suavizar; no es "animar el estado vacío"
  (anti-objetivo 3, que se refiere a valores que bajan a 0 y vuelven a subir).
- Android: `AnimatedVisibility` dentro de `TotalCard` (conservando el último valor durante la
  salida). Web: la línea `.cmp` con transición de opacidad y altura.

### 4. Gráfico anual

- Al aparecer el gráfico (entrar en Anual o cambiar de año), las barras crecen desde la raya
  mínima hasta su altura (250 ms).
- Si cambia un total con el gráfico ya visible (se añade un gasto), la barra cambia de altura
  suavemente.
- Mientras el año carga, las barras son rayas; cuando llegan los datos, crecen. No hay un
  "encoger a 0" previo porque el gráfico del año nuevo es un gráfico nuevo (entra con A).
- Web: el gráfico se crea una vez por periodo y en los repintados siguientes solo se actualizan
  alturas y etiquetas (si no, no hay transición posible).

### Reducir movimiento

- Web: con `prefers-reduced-motion: reduce`, sin desplazamientos ni crecimientos; como mucho
  fundidos cortos.
- Android: con "Quitar animaciones" activado en Accesibilidad, ninguna animación de esta tanda
  debe verse. **No comprobado**: si Compose ya lo respeta por sí solo (escala de duración de
  animaciones del sistema); el builder lo verifica en el móvil y, si no lo respeta, lo resuelve.

## Cómo se construye

### Android (aprobado por el usuario: sacar el selector y el navegador de la lista)

- `GastosScreen`: el selector Mensual/Anual y el `PeriodNavigator` salen de la `LazyColumn` y
  quedan fijos arriba (dentro del contenido del `Scaffold`, encima). El resto va dentro de un
  `AnimatedContent` cuyo contenido es una `LazyColumn` por periodo, con
  `contentKey = { it.period }` para que solo el cambio de periodo dispare la transición, y
  salida `ExitTransition.None`.
  La dirección se decide comparando el periodo inicial y el destino (modo distinto → fundido;
  `start` posterior → desde la derecha; anterior → desde la izquierda).
- `TotalCard`: `AnimatedVisibility` para la píldora.
- `YearChart`: altura de cada barra animada (`animateDpAsState` o `Animatable` que empieza en la
  raya mínima al componerse por primera vez).
- `GastosViewModel`, `GastosUiState` y `model/` no cambian. Esta tanda es solo de UI: no hay
  tests JUnit nuevos; se prueba a mano en el móvil.

### Web

- `index.html`: un contenedor nuevo (p. ej. `#periodContent`) que envuelve la tarjeta del total,
  el gráfico, las categorías y la lista. La cabecera fija queda fuera, como ahora.
- `app.js`: al cambiar de periodo indica a la UI la dirección (siguiente, anterior o cambio de
  vista).
- `ui.js`: aplica la clase de entrada al contenedor (reiniciando la animación), marca las filas
  nuevas, actualiza el gráfico sin recrearlo y gestiona abrir/cerrar las hojas con animación.
- `styles.css`: `@keyframes` y transiciones, y el bloque `@media (prefers-reduced-motion: reduce)`.
- `sw.js`: subir `CACHE_VERSION` a `misgastos-v3`.
- Sin dependencias ni librerías de animación. Se prueba a mano en local (`npx serve web`).

## Restricciones

- Sin cambios en datos, `firestore.rules`, repositorios ni ViewModel.
- Sin dependencias nuevas en ninguno de los dos clientes (Compose Animation ya viene con el BoM).
- Compilar la app y probar en el móvil y en el navegador lo hace el usuario; los tests unitarios
  existentes (93) se lanzan con `gradlew testDebugUnitTest` y deben seguir
  en verde.

## Enfoques considerados

- **A. Deslizar el contenido del periodo** (elegido): comunica el cambio y su dirección, tapa el
  parpadeo del estado vacío y es una pieza por cliente. Coste: reestructurar `GastosScreen`
  (aprobado).
- **B. Animar los valores** (total contando, barras cambiando): descartado como pieza principal;
  con el estado vacío intermedio, los valores bajarían a 0 y volverían a subir. Solo se toma su
  parte segura: el crecimiento de las barras del gráfico (punto 4).
- **C. A + B completo**: más vistoso pero más largo y recargado.

## Lo que se deja al builder

- Curvas exactas.
- Cómo reiniciar la animación CSS del contenedor (quitar/poner clase con reflow, o
  `element.animate()`).
- Cómo verificar "Quitar animaciones" en Android y, si hace falta, cómo respetarlo.
- Si la píldora en la web usa la técnica `grid-template-rows: 0fr → 1fr` u otra para animar la
  altura.
