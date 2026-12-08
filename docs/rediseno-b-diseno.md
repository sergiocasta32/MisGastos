# Rediseño visual "B" (web y Android) — diseño

Estado: aprobado por el usuario el 2026-12-08; plan en `docs/rediseno-b-plan.md`.
Tanda 7. Afecta a los dos clientes: `web/` y `android/`. Maquetas de referencia (locales, no
versionadas): (`estilo-web.html` opción B,
`estilo-android.html` opción B1, `categorias.html` opción 2).

## Por qué

El usuario ve la web "muy sosa, no tiene nada" comparada con la app Android. Es un proyecto de
portfolio: la primera impresión cuenta. Se elige una dirección visual con más personalidad (B) y
se aplica a **los dos clientes** para que se reconozcan como la misma app ("gemelas").

## Objetivos

- Web y Android con el mismo lenguaje visual B: cabecera con degradado verde, tarjeta de
  categorías flotando sobre el borde del degradado, movimientos como tarjetas con icono de color,
  botón "+ Añadir" con degradado.
- Que la web deje de parecer plana.
- Pantalla de login con el mismo estilo (fondo degradado y tarjeta blanca).

## No objetivos

- Cambiar comportamiento, datos, ViewModel, modelo o reglas: es solo aspecto.
- Rediseñar la hoja de añadir/editar o el menú (se quedan como están, con sus animaciones).
- Cambiar textos de la UI (salvo que el diseño lo pida explícitamente abajo).
- Nuevas animaciones (las de la tanda 6 se mantienen tal cual), salvo la sustitución de la
  animación de las filas de categoría descrita en "Categorías: animación" (decisión del usuario).

## Anti-objetivos (sería un fallo aunque se vea bonito)

- Perder información que hoy se ve: nombre de categoría, proporción de cada categoría, color de
  tendencia de la comparación (rojo sube / verde baja), nº de movimientos.
- Texto con contraste < 4.5:1 en tema claro u oscuro.
- Romper algo de la tanda 6: selector y ‹ Mes › fijos, contenido del periodo que entra deslizándose,
  filas/píldora/barras animadas.
- Iconos de la barra de estado de Android ilegibles sobre el degradado.
- Un corte visible en el degradado entre la parte fija y la que hace scroll.

## Comportamiento y aspecto

### Estructura (aprobada: "barra fija compacta, el total se va con el scroll")

```
┌──────────────────────────┐ ← FIJO, sobre degradado (incluye la barra de estado en Android):
│ Mis Gastos        ◐  ⋯   │    título, botones, selector Mensual|Anual, ‹ Diciembre 2026 ›
│ [ Mensual | Anual ]      │
│ ‹  Diciembre 2026  ›     │
├──────────────────────────┤ ← desde aquí, contenido del periodo (hace scroll y entra animado)
│ TOTAL · DICIEMBRE        │    continuación del degradado, sin corte visible
│ 1.115,19 €               │
│ 8 movimientos            │
│ (▼ 18 % · noviembre: …)  │    píldora: fondo claro, texto rojo/verde/gris como hoy
│  ┌──────────────────────┐│ ← tarjeta blanca flotante, solapa el borde inferior redondeado
│  │ [gráfico anual]      ││    del degradado. En Anual: gráfico de 12 barras arriba.
│  │ POR CATEGORÍA        ││
│  │ ▓▓▓▓▓▓▓▓▓▓▓▓░░░▒▒    ││    barra única repartida por colores (proporción)
│  │ (🏠 Hogar 780 €) …   ││    chips: icono en círculo de color + nombre + importe
│  └──────────────────────┘│
│ MOVIMIENTOS              │
│ ┌──────────────────────┐ │ ← cada movimiento, una tarjeta blanca con sombra suave
│ │ 🍽 Cena  Comida·6 dic  68,40 € │
│ └──────────────────────┘ │
│              [+ Añadir]  │ ← botón con degradado
└──────────────────────────┘
```

- **Parte fija**: título "Mis Gastos", ◐, ⋯, selector y navegador sobre el degradado. Texto e
  iconos en blanco. Selector: fondo blanco translúcido; la opción activa, píldora blanca con texto
  verde oscuro. En la web la cabecera ya es `sticky`: pasa a llevar el degradado.
- **Bloque del total** (primer elemento del contenido del periodo): sigue el degradado y termina
  con las esquinas inferiores redondeadas. Contiene: rótulo "Total · Diciembre" / "Total · 2026"
  (Android ya lo tiene; la web pasa de "Total gastado" a ese mismo rótulo por coherencia),
  importe grande, nº de movimientos y la píldora de comparación.
- **Degradado continuo**: la parte fija y el bloque del total forman un solo degradado vertical a
  la vista. Al hacer scroll, el bloque del total pasa por debajo de la parte fija.
- **Tarjeta flotante**: blanca (superficie), esquinas redondeadas, sombra; se superpone unos
  34 dp/px al borde inferior del bloque del total. Contiene, en este orden:
  - Vista Anual: el gráfico de 12 barras (el de la tanda 5, mismo comportamiento: pulsar una barra
    abre ese mes).
  - "Por categoría": una **barra única repartida por colores** (cada tramo proporcional al importe
    de la categoría, con su color) y debajo **chips**: icono en círculo del color de la categoría,
    nombre e importe, en el orden de hoy (de mayor a menor). Los chips saltan de línea si no caben.
  - Si no hay gastos en el periodo, la tarjeta no tiene sección de categorías (como hoy, que la
    oculta); en Mensual sin gastos la tarjeta no aparece.
  - Importes de los chips con el formato completo de siempre (`780,00 €`, `formatCents`), no
    redondeados (decisión tras la revisión: un solo formato de dinero en toda la app).
- **Categorías: animación** (decisión del usuario, opción a). Hoy, en Android, cada fila de
  categoría aparece, desaparece y se recoloca con `animateItem` (tanda 6). Al pasar a barra + chips
  dentro de un solo item, eso se sustituye por:
  - los tramos de la barra repartida cambian de ancho suavemente (250 ms) cuando cambian los importes;
  - el bloque de chips cambia de tamaño suavemente (250 ms) cuando aparece o desaparece un chip
    (p. ej. `animateContentSize`).
  - En la web, los tramos de la barra con `transition` de ancho; para que haya transición, la barra
    y los chips se actualizan en vez de recrearse cuando el periodo no cambia (mismo criterio que el
    gráfico anual de la tanda 6). Los chips nuevos pueden aparecer sin animación en la web.
  - Igual que en la tanda 6: nada de esto se anima en la primera carga del periodo ni con
    "reducir movimiento".
- **Movimientos**: rótulo "Movimientos" y cada gasto en una tarjeta blanca con sombra suave,
  icono en cuadrado redondeado del color de la categoría (glifo blanco), concepto en seminegrita,
  "Categoría · fecha" (y "· sin sincronizar" si aplica) y el importe. En la web, el botón × de
  borrar se mantiene dentro de la tarjeta.
- **Botón añadir**: Android, el `ExtendedFloatingActionButton` "+ Añadir" con fondo degradado;
  web, el FAB pasa a botón con texto "+ Añadir" y degradado (como Android).
- **Fondo de la pantalla**: gris verdoso muy claro (`#f2f5f3` aprox.) para que las tarjetas blancas
  destaquen; en oscuro, el fondo oscuro actual.

### Web en pantalla ancha (decisión del usuario, opción a)

El degradado (parte fija y bloque del total) ocupa **todo el ancho de la ventana**; el contenido
(textos, tarjeta flotante, movimientos) sigue centrado en la columna de 560 px. En un monitor se ve
una franja verde de lado a lado con la tarjeta flotante centrada sobre su borde. Esto obliga a que
el fondo degradado no viva dentro de `.wrap` (o a una capa de fondo aparte); cómo, lo decide el
builder. El corte entre parte fija y bloque del total tampoco debe notarse a todo el ancho.

### Comparación (píldora)

Se mantiene la decisión de la tanda 5: fondo claro (superficie) y texto rojo (sube), verde (baja)
o gris (igual/sin gastos), con los contrastes ya medidos. Sobre el degradado se lee bien.

### Login

Fondo con el mismo degradado a pantalla completa y la tarjeta de login blanca centrada encima (logo,
título, texto y botón "Entrar con Google"). En Android igual, con la barra de estado sobre el
degradado.

### Colores

- Degradado claro: `#1f5546` → `#2f6d5b` → `#38806a`. **No usar `#3f8f74`** (blanco encima da
  3,89:1); con `#38806a` el peor caso es 4,70:1.
- Degradado oscuro: el builder elige una versión más oscura del mismo verde manteniendo texto
  blanco ≥ 4.5:1 en todo el degradado.
- Chips: fondo = color de la categoría muy suave; texto = versión oscura del color de la categoría
  con contraste ≥ 4.5:1 sobre ese fondo (en oscuro, al revés: fondo oscuro tintado y texto claro).
- Iconos de movimientos: glifo blanco sobre el color de la categoría (son emojis; el contraste de
  texto no aplica, pero el icono no es la única pista: la categoría también va escrita).

### Barra de estado (Android)

El degradado llega por detrás de la barra de estado (la app ya es edge-to-edge). Los iconos de la
barra de estado pasan a ser **siempre claros** en la pantalla principal y en el login, en los dos
temas (hoy dependen del tema). La barra de navegación inferior no cambia.

### Tema oscuro

Mismo esquema: degradado oscuro, tarjetas en la superficie oscura actual, chips y movimientos con
los colores oscuros. Todo con contraste ≥ 4.5:1.

## Cómo se construye

### Android

- `GastosScreen`: la `TopAppBar` y la parte fija (selector, navegador) pasan a una cabecera propia
  con fondo degradado que se extiende bajo la barra de estado; colores de la `TopAppBar`
  transparentes y contenido en blanco. La estructura de la tanda 6 (parte fija + `AnimatedContent`
  con `PeriodContent`) se mantiene.
- `PeriodContent`: el item del total pasa a ser el bloque con la parte baja del degradado; nuevo
  item de tarjeta flotante (gráfico anual si hay + categorías); movimientos como tarjetas. Se
  mantienen las `key`, `animateItem` y `rowsReady`.
- `TotalCard`: pasa a ser el bloque del total sobre degradado (sin su fondo verde liso).
- Categorías: nuevo composable para barra repartida + chips (sustituye a `CategoryTotalRow`, que
  deja de usarse; se borra si queda sin uso).
- `GastoRow`: aspecto de tarjeta.
- `YearChart`: dentro de la tarjeta flotante; mismo comportamiento.
- `MainActivity`: iconos de la barra de estado siempre claros.
- `LoginScreen`: fondo degradado y tarjeta.
- Colores nuevos en `ui/theme/Color.kt` (degradado claro/oscuro, fondo, colores de chips si hacen
  falta). Sin dependencias nuevas.
- Sin tests JUnit nuevos (no hay lógica nueva): los 100 actuales deben seguir en verde; se prueba a
  mano en el móvil.

### Web

- `index.html`: la cabecera (`header`) y el bloque del total reorganizados según la estructura;
  la tarjeta flotante envuelve `#yearChart` y `#cats`; el FAB con texto. Los ids que usa el JS
  (`total`, `totalSub`, `totalCmp`, `totalCmpWrap`, `yearChart`, `cats`, `movs`, `periodContent`,
  `prev`, `next`, `periodLabel`, etc.) se mantienen.
- `ui.js`: `renderCategories` pinta la barra repartida + chips; el rótulo del total pasa a
  "Total · Diciembre" / "Total · 2026"; el resto igual.
- `styles.css`: nuevos estilos (degradado, tarjeta flotante, chips, tarjetas de movimientos, botón),
  claro y oscuro. Las animaciones de la tanda 6 siguen funcionando.
- `sw.js`: `CACHE_VERSION` a `misgastos-v4`.

## Restricciones

- Sin cambios en datos, `firestore.rules`, repositorios, ViewModel ni `model/`.
- Sin dependencias nuevas.
- Contraste ≥ 4.5:1 para todo texto, claro y oscuro (medido, no a ojo).
- Que quepa en 360 dp de ancho sin scroll horizontal.
- El usuario compila y prueba; los tests unitarios se lanzan con `gradlew testDebugUnitTest`.

## Enfoques considerados

- **Cabecera**: (1, elegido) barra fija compacta y el total se va con el scroll: respeta la tanda 6 y
  deja espacio a la lista; (2) todo hace scroll: el selector se deslizaría con cada cambio de mes;
  (3) toda la cabecera fija: casi media pantalla siempre ocupada.
- **Categorías**: (1) solo chips: pierde nombre y proporción; (2, elegido) barra repartida + chips
  con nombre e importe; (3) filas de hoy en la tarjeta: más claro pero ocupa más alto.
- **Android**: (B1, elegido) la B completa, gemela de la web; (B2) solo el total en degradado.

## Lo que se deja al builder

- Medidas exactas (radios, sombras, espaciados) dentro de lo que muestran las maquetas.
- Degradado oscuro y colores de chips (con el contraste como requisito).
- Cómo conseguir que el degradado de la parte fija y el del bloque del total no muestren corte.
