# Gráfico anual y comparación con el periodo anterior — diseño

Estado: aprobado por el usuario el 2026-12-08; plan en `docs/grafico-comparar-plan.md`.
Tanda 5 del plan "portfolio primero". Afecta a los dos clientes: `web/` y `android/`.

## Por qué

MisGastos es un proyecto de portfolio. Hoy la pantalla principal dice cuánto has gastado,
pero no si es mucho o poco ni cómo se reparte el año. Dos piezas pequeñas lo resuelven y
lucen en una demo:

1. **Comparación**: una línea bajo el total con la variación frente al periodo anterior.
2. **Gráfico anual**: en la vista Anual, 12 barras con el total de cada mes.

## Objetivos

- Ver de un vistazo si este mes (o año) vas por encima o por debajo del anterior.
- Ver en la vista Anual qué meses pesan más y saltar a uno de ellos.
- Mismo comportamiento y mismos textos en web y Android.

## No objetivos

- Comparar "hasta el mismo día" del periodo anterior (se comparan periodos completos).
- Comparar por categoría.
- Comparar con el mismo mes del año pasado (opción B, descartada).
- Gráfico en la vista Mensual.
- Librerías de gráficos.

## Anti-objetivos (sería un fallo aunque funcione)

- Que la comparación, al cargar o fallar, retrase o estropee el total, el desglose o la lista.
- Que se vean datos de un periodo que no es el visible (ni un instante, al cambiar de periodo).
- Que el ▼ verde quede ilegible sobre la tarjeta verde de Android.

## Comportamiento

### Comparación (vistas Mensual y Anual)

Periodo anterior = el inmediatamente anterior: diciembre ↔ noviembre, 2026 ↔ 2025
(en Android `period.shift(-1)`; en la web, el rango de `shiftPeriod(-1)`).
Se comparan los totales completos de los dos periodos, aunque el actual no haya acabado.

Nombre del periodo anterior: mes en minúscula ("noviembre") o año ("2025").

| Caso | Texto | Tendencia |
|------|-------|-----------|
| Periodo visible aún cargando o su consulta falló | no se muestra la línea | — |
| Anterior aún cargando o su consulta falló | no se muestra la línea | — |
| Actual 0 y anterior 0 | no se muestra la línea | — |
| Anterior 0, actual > 0 | `Sin gastos en noviembre` | neutra |
| Iguales (mismos céntimos) | `= que noviembre` | neutra |
| Actual > anterior | `▲ 12 % · noviembre: 381,00 €` | sube (rojo) |
| Actual < anterior | `▼ 18 % · noviembre: 381,00 €` | baja (verde) |

- Porcentaje = `|actual − anterior| / anterior × 100`, redondeado al entero más cercano
  (mitades hacia arriba). Si los importes son distintos pero redondea a 0, se muestra `1 %`.
  Sin tope: `▲ 1500 %` es válido. Actual 0 con anterior > 0 → `▼ 100 %`.
- Importe con el formato de siempre (`formatCents` / `formatCents` de la web).
- Separador `·` con espacios, igual que en la fila de movimientos.
- Si falla la consulta del periodo anterior: solo se registra en el log; **no** se muestra
  aviso (si hay un problema real, la consulta principal ya avisa).

Ubicación:
- **Web**: dentro de `.total-card`, debajo de `#totalSub`. La tarjeta es blanca/superficie,
  así que el texto va en rojo (sube) o verde (baja) directamente; neutra en `--muted`.
- **Android**: dentro de `TotalCard`, debajo del nº de movimientos. La tarjeta es de color
  primario (verde), así que la línea va en una "píldora" con fondo claro (superficie) y el
  texto en rojo/verde dentro; neutra en el color de texto secundario. Contraste ≥ 4.5:1
  en tema claro y oscuro.
- Rojo = el de la categoría Salud (`#c0493d`) o uno equivalente con buen contraste;
  verde = el primario del tema. El tono exacto en tema oscuro lo elige el builder con el
  contraste como requisito.

### Gráfico anual (solo vista Anual)

- Entre la tarjeta del total y "Por categoría". En la vista Mensual no aparece.
- 12 barras verticales (enero → diciembre), una por mes, color primario/acento de la app.
- Bajo cada barra, la inicial del mes: `E F M A M J J A S O N D`.
- Altura proporcional al mes de mayor gasto del año (ese llega al 100 %).
  Meses a 0 se ven como una raya fina (altura mínima de 2–3 px/dp), no desaparecen.
  Año entero a 0: todas las barras como raya.
- Pulsar una barra → vista Mensual de ese mes de ese año (igual que pulsar "Mensual"
  estando en ese mes).
- Accesibilidad: cada barra es un elemento pulsable que se anuncia como
  `Marzo: 120,00 €` (nombre completo del mes + importe).
- Mientras carga el año, las barras se ven como rayas (los totales son 0).

## Cómo se construye (aprobado: escucha doble, opción 1)

Se descartaron: una sola consulta que cubra los dos periodos (mezcla dos periodos en un
flujo, toca `Period`, más fácil equivocarse) y una lectura única sin escucha (sin conexión
puede fallar y no se actualiza al editar un gasto del periodo anterior).

**Opción elegida**: una segunda escucha en tiempo real del periodo anterior, independiente
de la principal. El repositorio no cambia.

### Android

- `model/` (Kotlin puro, tests primero en `app/src/test/.../model/`):
  - `monthlyTotals(gastos: List<Gasto>): List<Long>` → 12 totales en céntimos, índice 0 = enero.
  - Comparación: una función pura que recibe total actual, total anterior y el periodo
    anterior y devuelve `null` (no mostrar) o un valor con el texto y la tendencia
    (sube / baja / neutra). Nombres y forma exactos los decide el plan.
  - Los textos van en `model/`, como `countLabel` y `Period.label` (decisión de la tanda 3:
    el dominio se queda en Kotlin para testearlo en la JVM).
- `GastosViewModel`:
  - Por cada (uid, periodo) escucha `watch(uid, period)` como ahora **y**
    `watch(uid, period.shift(-1))`, mapeado a su total. Este segundo flujo empieza en
    `null` (cargando) y si falla emite `null` y registra en el log, sin mensaje.
  - Se combinan con `combine`. El estado principal no espera al anterior: el total y la
    lista salen en cuanto llega el periodo visible.
  - `GastosUiState` gana la comparación (nullable) y los totales mensuales (solo en Anual;
    `null` o vacío en Mensual).
  - Nueva acción para el gráfico: abrir un mes concreto (pasa a Mensual con ese mes como
    referencia).
- UI: `TotalCard` recibe la comparación; nuevo composable para el gráfico (cajas `Box`,
  sin librerías ni `Canvas` obligatorio).
- Tests de ViewModel (con los fakes a mano existentes):
  - Se escucha el periodo anterior correcto (mes y año).
  - Sin resultado del anterior → sin comparación, pero total y lista ya visibles.
  - Con los dos → comparación correcta.
  - Fallo del anterior → sin comparación, sin mensaje, el principal intacto.
  - Anterior ya recibido pero visible aún cargando, o visible fallido → sin comparación
    (si no, saldría `▼ 100 %` junto a un total de 0 que no es real). El fallo del visible
    hoy se ve igual que "sin gastos" (`loading = false`), así que hace falta distinguirlo.
  - Abrir un mes desde el gráfico → modo Mensual y ese mes.
  - `FakeGastosRepository` debe poder dar resultados distintos por periodo; los 15 tests
    actuales siguen pasando (se pueden adaptar de forma mecánica).

### Web

- `model.js`: las mismas dos funciones (totales mensuales y comparación) con los mismos
  textos y reglas que Android.
- `app.js`: `state` gana la escucha del periodo anterior (su `unsubscribe` y sus gastos o
  `null` mientras carga). `listenToPeriod()` arranca y para las dos escuchas juntas.
  Pulsar una barra pone `view = 'month'`, `cur` = día 1 de ese mes y vuelve a escuchar.
- `ui.js` / `index.html` / `styles.css`: línea de comparación en la tarjeta del total y
  gráfico de barras con `div`/`button` y CSS, como las barras de categoría.
- `sw.js`: subir `CACHE_VERSION` (cambian ficheros del app shell).
- La web no tiene tests automáticos: se prueba a mano en local (`npx serve web`).

### Documentación

- README: mencionar el gráfico anual y la comparación en las funcionalidades.
- Notas de contexto locales: nada de modelo de datos cambia; solo si hace falta una línea.

## Restricciones

- Sin cambios en el modelo de datos, en `firestore.rules` ni en el repositorio de Android.
- Sin dependencias nuevas en ninguno de los dos clientes.
- Importes siempre en céntimos; formato `es-ES` solo al pintar.
- Offline: las dos escuchas usan la caché de Firestore como ahora.
- Compilar y probar en Android Studio (nunca gradlew); el usuario prueba, después commit.

## Lo que se deja al builder

- Nombres exactos de las funciones y tipos nuevos.
- Tono exacto de rojo/verde en tema oscuro (con contraste ≥ 4.5:1).
- Altura del gráfico y separación entre barras (que quepa en un móvil de 360 dp sin scroll
  horizontal).
- Si los totales mensuales viven en `GastoSummary` o aparte.
