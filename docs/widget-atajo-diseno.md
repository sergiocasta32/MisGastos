# Widget y atajo "Añadir gasto" — diseño

Estado: aprobado por el usuario el 2026-12-10; plan en `docs/widget-atajo-plan.md`.
Tanda 11. Solo Android (`android/`). No cambia el modelo de Firestore ni `firestore.rules`; la web no
se toca.

## Por qué

El usuario quiere ver **el total del mes** y **añadir un gasto** sin tener que abrir la app y
navegar: desde la pantalla de inicio del móvil. Es lo que más se usa en el día a día (apuntar un
gasto justo al hacerlo) y, de paso, un widget y un atajo lucen en el portfolio como "app Android de
verdad".

## Objetivos

- **Widget** en la pantalla de inicio con:
  - "Mis Gastos · Diciembre" (el mes en curso) y el **total gastado del mes** (`1.115,19 €`);
  - un botón **"+"** que abre la app con la hoja **"Nuevo gasto"** ya abierta;
  - tocar el resto del widget abre la app en su pantalla principal.
- El total del widget es el **real**: también refleja gastos añadidos, editados o borrados **desde
  la web**, sin necesidad de abrir la app (con el retraso de la actualización periódica, abajo).
- **Atajo del icono**: al mantener pulsado el icono de la app aparece **"Añadir gasto"**, que hace lo
  mismo que el "+" del widget.
- Sin sesión iniciada: el widget dice **"Inicia sesión"** en lugar del total; tocarlo (o el "+")
  abre la app en la pantalla de entrada.

## No objetivos

- Presupuesto, comparación, categorías o lista de movimientos en el widget (el usuario pidió solo
  total y "+"; se puede ampliar en otra tanda).
- Añadir el gasto desde el propio widget sin abrir la app (formulario dentro del widget).
- Varios tamaños con contenido distinto, o elegir mes en el widget.
- Widget o atajo en la web.

## Anti-objetivos (sería un fallo aunque funcione)

- Que el widget enseñe el total **de otro mes** con el nombre del mes actual (p. ej. el 1 de enero
  seguir mostrando el total de diciembre como si fuera enero), o un total de **otra cuenta**.
- Que el widget enseñe "0,00 €" cuando en realidad no ha podido leer (sin conexión y sin caché, o
  error): un 0 falso es peor que no decir nada.
- Que el "+" o el atajo abran la hoja dos veces, o la vuelvan a abrir al girar el móvil o al volver
  a la app más tarde.
- Que el widget gaste batería o lecturas de Firebase de forma notable (nada de actualizar cada
  minuto).

## Enfoques considerados

- **A. El widget lee él mismo de Firestore (elegido por el usuario).** Al actualizarse, pide los
  gastos del mes en curso del usuario con sesión y suma. Se actualiza al escribir desde el móvil y
  periódicamente. Refleja los cambios de la web sin abrir la app. Algo más de código y una lectura
  por actualización (dentro del plan gratuito).
- B. La app deja apuntado el total (DataStore) y el widget solo lo pinta. Más simple, pero con
  cambios desde la web o al cambiar de mes el widget enseña un total viejo hasta abrir la app:
  le quita la gracia. Descartado.
- (Cómo se pinta) **Jetpack Glance** `androidx.glance:glance-appwidget` **1.2.0** (última estable;
  1.3 está en alfa): widgets con un estilo parecido a Compose. Alternativa descartada: `RemoteViews`
  con layouts XML a mano (sin dependencia, pero más código y más lejos de lo que ya usa el proyecto).
  Decisión de implementación.

## Cómo

**Abrir la hoja desde fuera (widget "+" y atajo):**
- Los dos lanzan `MainActivity` con una acción propia (p. ej. `com.sergiocv.misgastos.action.ADD_GASTO`).
- `MainActivity` la convierte en una **petición de una sola vez** ("abrir Nuevo gasto") que llega a
  la pantalla de gastos y llama a `GastosViewModel.openNew()` **una vez**. Debe funcionar con la app
  cerrada (arranque) y con la app ya abierta en segundo plano (`onNewIntent`), y no repetirse al
  girar el móvil ni al volver a la app.
- Sin sesión: la petición se descarta (se ve la pantalla de entrada). Decisión de implementación: no
  se guarda para después del login.
- **Si ya hay una hoja abierta** (decisión de implementación: nunca se pierde lo que se está escribiendo):
  - hoja de gasto abierta (nuevo o editando): se deja como está y la petición se descarta;
  - hoja del presupuesto abierta: se cierra y se abre "Nuevo gasto".
- El periodo visible no cambia (mes o año que se estuviera viendo); al guardar, la app ya salta al
  mes del gasto, como hoy.

**Atajo:** atajo **dinámico** que la app registra al abrirse (`ShortcutManagerCompat`), con el mismo
Intent que el "+" del widget; texto corto "Añadir gasto", icono propio sencillo (un "+" con los
colores de la app). Cambio aprobado por el usuario el 2026-12-11 tras la revisión final: el primer
diseño usaba un atajo estático (`res/xml/shortcuts.xml`), pero Android abre esos con
`FLAG_ACTIVITY_CLEAR_TASK`, que cierra la app abierta y perdía la hoja a medio escribir.

**Widget:**
- Un `GlanceAppWidget` + su `GlanceAppWidgetReceiver` registrado en el manifest con su
  `appwidget-provider` (tamaño por defecto ~ 3×1 celdas, redimensionable en horizontal; vista previa
  y descripción para el selector de widgets).
- Al actualizarse: si hay usuario en Firebase Auth, lee los gastos del **mes de hoy** de
  `users/{uid}/gastos` (mismo rango por `date` que la app) **una vez** (lectura puntual, no escucha) y
  suma `amountCents` (validando como `GastoMapper`). Formatea con `formatCents`.
- Estados que pinta: total; "Inicia sesión"; y si la lectura falla, **"—"** (o el último total
  conocido marcado como no actualizado: lo decide quien lo programe, pero nunca un 0 falso).
- **Cuándo se actualiza:**
  - al **guardar, editar, borrar o deshacer** un gasto desde la app (justo después de lanzar la
    escritura: Firestore aplica el cambio en la caché local al momento, así que la lectura ya lo
    incluye, también sin conexión);
  - al **iniciar o cerrar sesión**;
  - **periódicamente** con el mínimo que permite el sistema para widgets (`updatePeriodMillis` de
    30 min): recoge los cambios hechos desde la web y el **cambio de mes** (como mucho ~30 min tarde;
    aceptado);
  - al añadir el widget a la pantalla.
- Cómo pide la app que se actualice el widget: detrás de una interfaz pequeña (p. ej.
  `WidgetUpdater`) creada en `AppContainer`, para que `GastosViewModel` no dependa de Glance ni de
  `Context` y en los tests se use un fake (se comprueba que cada escritura pide actualizar).
- La lógica pura (sumar los gastos de un mes y decidir qué texto enseña el widget a partir de
  "sin sesión / error / total") va en Kotlin puro, con tests primero.

**Aspecto:** fondo con el degradado verde de la app (o el verde `#2F6D5B` liso si Glance no permite
degradado), texto blanco, "+" en un círculo blanco translúcido como los botones de la cabecera.
Igual en tema claro y oscuro (como la cabecera). Esquinas redondeadas del sistema.

```
┌──────────────────────────────┐
│ Mis Gastos · Diciembre       │
│ 1.115,19 €            [ + ]  │
└──────────────────────────────┘
```

**Textos** (en `strings.xml`): "Añadir gasto" (atajo y descripción del "+"), "Mis Gastos · %1$s"
(mes en curso, con el nombre como en la app), "Inicia sesión", "Total del mes y botón para añadir
un gasto" (descripción en el selector de widgets).

## Comportamiento en casos límite

- **Sin conexión**: la lectura puntual usa la caché de Firestore (si la hay) y enseña ese total; un
  gasto añadido sin conexión sale ya en el total (la caché local lo tiene).
- **Cambio de cuenta**: al iniciar o cerrar sesión se actualiza el widget; nunca se ve el total de la
  cuenta anterior.
- **Primera vez sin caché y sin red**: "—", no "0,00 €".
- **Cuenta fuera de `canWrite()`**: el widget enseña su total (0 €, su espacio vacío); el "+" abre la
  hoja y el servidor rechaza al guardar, como hoy.
- **Muchos gastos en el mes**: una consulta del mes (como la app); sin límite especial.

## Cómo se comprueba

- Tests JUnit (rojo primero): la suma del mes y el texto del widget según el estado; que
  `GastosViewModel` pide actualizar el widget al guardar, editar, borrar y deshacer; que la petición
  "abrir Nuevo gasto" abre la hoja una sola vez, no pisa una hoja de gasto abierta y cierra la del
  presupuesto.
- A mano en el móvil: añadir el widget; ver el total; "+" abre la hoja (con la app cerrada y con la
  app en segundo plano); añadir un gasto y ver el widget cambiar; añadir desde la web y ver que
  cambia en ≤ 30 min; cerrar sesión → "Inicia sesión"; atajo del icono; girar el móvil con la hoja
  abierta no la reabre.

## Decisiones de implementación (revisables)

- Glance 1.2.0 en lugar de `RemoteViews` con XML.
- Sin sesión, la petición "abrir Nuevo gasto" se descarta (no se recuerda tras el login).
- Con una hoja de gasto abierta, el "+" no hace nada; con la del presupuesto, la cambia por
  "Nuevo gasto". El periodo visible no cambia.
- Error de lectura en el widget: nunca un 0 falso.
- Aspecto del widget: verde de la app con texto blanco, igual en los dos temas.

## Lo que decide quien lo programe

- El componente exacto que recibe la petición "abrir Nuevo gasto" (estado en `MainActivity`,
  parámetro de `MisGastosApp`/`GastosRoute`, etc.), siempre consumiéndose una sola vez.
- Cómo pinta el widget el error de lectura ("—" o último total conocido marcado), sin 0 falsos.
- El icono del atajo y la imagen de vista previa del widget.
- Si el widget usa `provideGlance` con una lectura dentro o un `CoroutineWorker`; lo importante es
  una lectura puntual por actualización.
