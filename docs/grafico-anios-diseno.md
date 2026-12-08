# Gráfico anual de líneas con comparación de años — diseño

Estado: aprobado por el usuario el 2026-12-08; plan en `docs/grafico-anios-plan.md`.
Tanda 8. Afecta a los dos clientes: `web/` y `android/`. Maquetas de referencia (locales, no
versionadas): `grafico-anual.html` (opción 2,
"línea con área") y `grafico-anios.html` (A y B: comparación de años con chips).

## Por qué

El gráfico anual de barras (tanda 5) dice cuánto se gastó cada mes de un año, pero no si es mucho o
poco frente a otros años. El usuario elige una **línea con área** (se ve la tendencia y queda muy
"de app de finanzas") y quiere poder **superponer otros años** para compararlos. Es un proyecto de
portfolio: esto luce en una demo y responde a una pregunta real ("¿este diciembre gasté más que el
anterior?").

## Objetivos

- En la vista Anual, el gráfico de 12 barras pasa a ser una **línea con área** (web y Android).
- Encima del gráfico, **chips con los años** que se pueden superponer. Tocar un chip enciende o apaga
  la línea de ese año.
- Comparar como mucho **3 años a la vez** (el visible + 2).
- Mismo comportamiento y mismos textos en web y Android.

## No objetivos

- Comparar meses sueltos o categorías entre años.
- Cambiar la comparación del total ("▼ 18 % · 2025"), que se queda como está.
- Gráfico de líneas en la vista Mensual.
- Guardar en Firestore totales precalculados (enfoque C, descartado).
- Recordar qué años estaban encendidos entre sesiones o al cambiar de año.
- App Check (se apunta como tanda aparte de seguridad).

## Anti-objetivos (sería un fallo aunque funcione)

- Que cargar o fallar un año comparado retrase o estropee el total, la tarjeta o la lista.
- Que aparezca un chip de un año sin gastos (salvo el año visible y el año actual: ver "Los chips").
- Que el año en curso parezca "desplomarse" a 0 en los meses que aún no han llegado.
- Que se vean a la vez líneas de un año que no corresponde (p. ej. tras cambiar de año, las del
  año anterior al cambio).
- Que las líneas solo se distingan por el color.
- Leer más datos de los necesarios (nunca "todos los gastos").

## Comportamiento

### El gráfico

- Sustituye a las 12 barras dentro de la tarjeta flotante, en el mismo sitio (encima de "Por
  categoría"). Solo en la vista Anual.
- Eje horizontal: 12 meses, con la inicial debajo (`E F M A M J J A S O N D`), como ahora.
- **Año visible**: línea verde (color primario) de 2–2,5 dp/px, con el **área sombreada** debajo
  (degradado del mismo verde que se desvanece hacia abajo) y un punto en cada mes.
- **Años comparados**: línea más fina (≈1,8), sin área ni puntos, cada una con **color y trazo
  distintos**:
  - 1.ª comparada: ocre, **discontinua**;
  - 2.ª comparada: azul, **de puntos**.
  Colores exactos los elige el builder con contraste ≥ 3:1 contra la tarjeta en claro y oscuro
  (contraste de elementos gráficos, WCAG 1.4.11). Como referencia de la maqueta: ocre `#a87d1c`,
  azul `#3a6ea0` en claro.
- **Meses que aún no han llegado** (decisión tras la revisión): en el año en curso (el de hoy,
  según el reloj), los meses posteriores al mes actual **no tienen dato**: la línea y el área se
  cortan en el mes actual (incluido, aunque esté a medias) y no se dibuja punto en los futuros. Así
  el año en curso no parece desplomarse a 0. Afecta a cualquier línea de ese año, sea la visible o
  una comparada. Un mes pasado sin gastos sí es un 0 real y queda en la base.
  - En el modelo, los totales por mes pasan a distinguir "0 €" de "sin dato" (p. ej. nulo).
  - La escala solo cuenta meses con dato.
  - Accesibilidad: en un mes futuro solo se anuncian los años que tienen dato en ese mes; si
    ninguno lo tiene, `Abril: sin datos`.
- **Escala**: el punto más alto de todas las líneas visibles llega arriba; un mes a 0 queda en la
  base. Si todas las líneas visibles son 0, se ven planas en la base.
- Mientras el año visible carga, su línea está plana en la base (como hoy las barras son rayas).
  Una línea comparada no aparece hasta que sus datos han llegado.
- **Pulsar un mes**: tocar en cualquier parte de la columna de ese mes (todo el alto del gráfico)
  abre la vista Mensual de ese mes **del año visible** (mismo comportamiento que las barras hoy).
- **Accesibilidad**: cada columna de mes es un elemento pulsable que se anuncia con todas las cifras
  visibles, empezando por el año visible: `Marzo: 2026, 780,00 €; 2025, 900,00 €`. (Con una sola
  línea: `Marzo: 2026, 780,00 €`.)

### Los chips de años

- Fila de chips encima del gráfico, dentro de la tarjeta flotante.
- **Qué años salen**: todos los años desde el del **gasto más antiguo** del usuario hasta el **año
  actual** (el de hoy), más el año visible si quedara fuera de ese rango. Orden: del más reciente al
  más antiguo. Si solo hay un año posible, la fila de chips no se muestra (no hay nada que comparar).
  Un año intermedio sin gastos puede aparecer (solo se conoce el más antiguo); se acepta.
  También puede aparecer vacío el **año actual** si no tiene ningún gasto (p. ej. gastos solo de
  2024–2025): se acepta en vez de añadir una segunda consulta del gasto más reciente (decisión tras
  la revisión; con uso real el año en curso tiene gastos). Si el usuario no tiene ningún gasto, la
  consulta vuelve vacía: solo queda el año visible y la fila de chips no se muestra.
- **El chip del año visible** está siempre encendido y no se puede apagar (es el de la línea con
  área y el que abre los meses). Se muestra con su color y sin acción de apagar.
- **Encender/apagar**: tocar un chip apagado lo enciende; tocar uno encendido (que no sea el visible)
  lo apaga. Si ya hay 3 líneas y se enciende otra, se **apaga la comparada que lleva más tiempo
  encendida** y se enciende la nueva.
- **Colores de las comparadas**: la ocre/discontinua es la que se encendió antes; la azul/de puntos,
  la última. Al apagarse una, la que queda pasa a ser la ocre.
- Cada chip encendido muestra una muestra del trazo y color de su línea (leyenda integrada).
- Accesibilidad: los chips son conmutadores (encendido/apagado) para el lector de pantalla.

### Estado por defecto y al cambiar de año

- Al entrar en Anual o cambiar de año con ‹ ›: se enciende el año visible y, si el **anterior**
  está en la lista de años disponibles, también el anterior. No se recuerda la selección previa.
- Si mientras tanto llega la lista de años (el gasto más antiguo) y el anterior aparece en ella,
  se enciende entonces (por defecto), salvo que el usuario ya haya tocado algún chip en ese año.

### Animaciones (continuidad con la tanda 6)

- Al aparecer el gráfico (entrar en Anual, cambiar de año), las líneas suben desde la base hasta su
  forma (250 ms), igual que hoy crecen las barras.
- Al encender o apagar un año, su línea aparece o desaparece con un fundido (250 / 150 ms).
- Si cambia un total (se añade un gasto), la línea se ajusta suavemente.
- Nada de esto con "reducir movimiento".

### Errores y carga

- Si falla la escucha de un año comparado: solo log, sin aviso; su línea no aparece y su chip queda
  apagado.
- Si falla la consulta del gasto más antiguo: solo log; los chips se calculan solo con el año
  visible y el actual.

## Cómo se construye (aprobado: enfoque A)

**Enfoque elegido (A)**: una escucha en tiempo real por cada año encendido (reutilizando la escucha
de un periodo anual que ya existe) y una escucha de una sola lectura del gasto más antiguo para
saber qué años ofrecer. Se descartaron: (B) una sola escucha de todos los gastos (lee todo aunque se
mire un año; escala mal con la familia) y (C) totales por mes guardados en Firestore (cambia modelo
y reglas; sin Cloud Functions es fácil que se descuadren).

### Android

- `model/`: lógica pura y testeada (tests primero):
  - lista de años disponibles a partir del año del gasto más antiguo, el año actual y el visible;
  - años encendidos por defecto (visible + anterior si está disponible);
  - encender/apagar un año con el límite de 3 y la regla de "se apaga la más antigua";
  - texto de accesibilidad de un mes con varias líneas.
- `data/`: `GastosRepository` gana una escucha del **gasto más antiguo** (consulta ordenada por
  `date` ascendente, límite 1, en tiempo real). `FirestoreGastosRepository` la implementa; el fake
  de los tests también.
- `GastosViewModel`: en la vista Anual, además de lo de hoy, mantiene los años encendidos y una
  escucha por cada año comparado (como la del periodo anterior de la tanda 5: independientes, sin
  retrasar el estado principal, fallos solo al log). Nueva acción para tocar un chip. Al cambiar de
  periodo, vuelve al estado por defecto. El estado de pantalla gana lo necesario para pintar chips y
  líneas (nombres y forma los decide el plan).
- UI: `YearChart` pasa a dibujar con `Canvas` (línea, área, puntos, trazos discontinuos/de puntos);
  columnas pulsables con su descripción; fila de chips. Sin librerías.
- Tests de ViewModel con los fakes: años por defecto, tocar chip, límite de 3, cambio de año resetea,
  fallo de un año comparado sin aviso, el principal no espera.

### Web

- `model.js`: las mismas funciones puras (comprobadas con un script de Node como en tandas
  anteriores).
- `db.js`: escucha del gasto más antiguo (`orderBy('date')`, `limit(1)`); `firebase.js` exporta lo
  que haga falta del SDK.
- `app.js`: estado de años encendidos, una escucha por año comparado, la del gasto más antiguo, y su
  parada al cambiar de periodo o de sesión.
- `ui.js` + `styles.css`: el gráfico en **SVG** (línea, área con degradado, puntos, trazos), columnas
  pulsables (`button`) por mes con `aria-label`, chips con `aria-pressed`.
- `sw.js`: subir `CACHE_VERSION` a `misgastos-v5`.

### Documentación

- README: el gráfico anual de líneas con comparación de años en "Funcionalidades".

## Restricciones

- Sin cambios en el modelo de datos ni en `firestore.rules` (la consulta por `date` ordenada usa el
  índice automático de un solo campo).
- Sin dependencias nuevas.
- Lecturas: solo los años encendidos (máx. 3) más una lectura para el gasto más antiguo.
- Contraste: texto ≥ 4,5:1; líneas y puntos ≥ 3:1 contra la tarjeta, claro y oscuro.
- Que quepa en 360 dp/px sin scroll horizontal (chips que no quepan saltan de línea o hacen scroll
  horizontal propio dentro de la tarjeta; lo decide el builder sin romper la página).
- El usuario compila y prueba; los tests unitarios se lanzan con `gradlew testDebugUnitTest`.

## Lo que se deja al builder

- Nombres de funciones y tipos, y la forma del estado de pantalla.
- Colores exactos de las líneas comparadas en claro y oscuro (con el contraste de arriba).
- Grosor exacto de líneas, tamaño de puntos, curva recta o suavizada (la maqueta usa tramos rectos).
- Cómo se ven los chips cuando no caben en una línea.
