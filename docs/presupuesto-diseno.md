# Presupuesto mensual — diseño

Estado: aprobado por el usuario el 2026-12-10; plan en `docs/presupuesto-plan.md`.
Tanda 10. Afecta a los dos clientes (`web/` y `android/`), al modelo de datos de Firestore y a
`firestore.rules` (con despliegue).

## Por qué

El usuario quiere saber, al abrir la app a mitad de mes, **cuánto le queda** para no pasarse.
Hoy solo ve cuánto ha gastado. Un presupuesto mensual con "te quedan X €" y cuánto puede gastar
al día responde a esa pregunta de un vistazo. Además, es la funcionalidad que más luce en una
demo de portfolio de una app de gastos.

## Objetivos

- Un **presupuesto mensual único** por usuario (p. ej. 800 €), el mismo para todos los meses
  hasta que se cambie.
- En la vista **Mensual**, debajo del total (y de la comparación), un bloque con:
  - **"Te quedan 230,00 € de 800,00 €"**, o **"Te has pasado 45,00 € de 800,00 €"** si se ha
    superado;
  - una **barra de progreso** (gastado / presupuesto) que cambia de color: normal (verde) por
    debajo del 80 %, aviso (ámbar) del 80 % al 100 %, pasado (rojo) por encima del 100 %;
  - en el **mes en curso** y solo si aún queda algo, **"≈ 11,50 € al día hasta fin de mes"**.
- Sin presupuesto: en su lugar, un enlace discreto **"Fijar presupuesto mensual"**.
- Tocar el bloque (o el enlace) abre una hoja pequeña para **poner, cambiar o quitar** el
  presupuesto.
- Se sincroniza entre web y Android y funciona sin conexión, como los gastos.
- Mismo comportamiento y mismos textos en web y Android.

## No objetivos

- Presupuesto por categoría (quizá en otra tanda).
- Un presupuesto distinto por mes o un histórico de presupuestos (enfoque B, descartado).
- Mostrarlo en la vista Anual.
- Notificaciones o avisos fuera de la pantalla.
- Incluir el presupuesto en el exportar/importar JSON de la web.

## Anti-objetivos (sería un fallo aunque funcione)

- Que mientras cargan los gastos se vea "Te quedan 800,00 €" (el presupuesto entero) y luego salte
  al valor real. El bloque no aparece hasta tener los gastos del mes **y** el presupuesto.
- Que la barra o el texto digan algo distinto en web y en Android para el mismo mes.
- Que el color sea la única pista: el texto ("Te quedan" / "Te has pasado") lo dice siempre.
- Que el filtro por categoría (tanda 9) cambie el presupuesto: usa siempre el total del mes entero.
- Que el bloque empuje o tape la tarjeta flotante de "Por categoría" de forma rara (saltos de alto).

## Enfoques considerados

- **A. Un documento de ajustes por usuario en Firestore (elegido).** `users/{uid}/settings/budget`.
  Se sincroniza solo y funciona sin conexión. Consecuencia aceptada por el usuario: al ser un único
  número, cambiarlo afecta también a cómo se ven los meses pasados (noviembre se mide contra el
  presupuesto de hoy).
- B. Un presupuesto por mes (`budgets/2026-12`…). Recuerda el histórico, pero obliga a decidir
  qué pasa con los meses sin presupuesto. Más complejo y no pedido. Descartado.
- C. Guardarlo solo en el dispositivo (como el tema). Habría que ponerlo en cada dispositivo y
  podrían no coincidir. Descartado.

## Datos

Documento nuevo: **`users/{uid}/settings/budget`**

| Campo          | Tipo      | Notas                                            |
|----------------|-----------|--------------------------------------------------|
| `monthlyCents` | int       | Presupuesto en céntimos, 1..100 000 000 (como `amountCents`) |
| `updatedAt`    | timestamp | `serverTimestamp()` en cada escritura            |

- Sin presupuesto = el documento no existe. **Quitar el presupuesto = borrar el documento.**
- Poner o cambiar = escribir el documento entero (`set`).

**`firestore.rules`**: un bloque nuevo para ese documento:
- leer: `isOwner()`;
- crear/actualizar: `isOwner() && canWrite()`, solo las claves `monthlyCents` y `updatedAt`,
  `monthlyCents` entero en 1..100 000 000;
- borrar: `isOwner() && canWrite()`.

`canWrite()` (hoy dentro del bloque de gastos) pasa a un sitio común para que lo usen los dos
bloques, con la misma lista de uids. El resto de las reglas no cambia. El despliegue
(`firebase deploy --only firestore:rules`) se hace con OK del usuario y **antes** de publicar
los clientes nuevos.

## Cálculo (igual en los dos clientes, lógica pura con tests)

Entradas: presupuesto `B` (céntimos), gastado del mes `S` (total del mes visible, sin filtro),
el mes visible y "hoy".

- `restante = B − S` (puede ser negativo).
- `porcentaje = S / B` (para la barra; la barra se llena como mucho al 100 %).
- Los umbrales se comparan **con enteros** (p. ej. `5·S < 4·B` para "por debajo del 80 %"), sin
  decimales: así web y Android dan exactamente el mismo resultado.
- Nivel:
  - **normal** si `S < 80 % de B`;
  - **aviso** si `80 % de B ≤ S ≤ B` (justo en el 100 % es "aviso": "Te quedan 0,00 €");
  - **pasado** si `S > B`.
- Por día: solo si el mes visible es **el mes de hoy** y `restante > 0`.
  `díasQueQuedan` = días desde hoy hasta el último día del mes, **contando hoy**
  (el 31 de diciembre queda 1). `porDía = restante / díasQueQuedan`, en céntimos enteros
  **redondeando hacia abajo** (mejor quedarse corto que animar a gastar de más).
- "Hoy" sale del `Clock` en Android (fijo en los tests) y de `new Date()` en la web.

## Textos

- "Te quedan {restante} de {presupuesto}"
- "Te has pasado {exceso} de {presupuesto}"
- "≈ {porDía} al día hasta fin de mes"
- "Fijar presupuesto mensual"
- Hoja: título "Presupuesto mensual", campo "Importe (€)", botones "Guardar" y, si ya hay
  presupuesto, "Quitar presupuesto". Importe no válido: mismo aviso que en la hoja de gastos.
- Errores: "No se pudo guardar el presupuesto" / "No se pudo quitar el presupuesto".
- Importes con el formato habitual (`formatCents`).

## Comportamiento en casos límite

- **Cargando** los gastos del mes o el presupuesto: no se muestra nada (ni bloque ni enlace).
- **Falla la carga del mes**: no se muestra el bloque **ni el enlace** "Fijar…" (el total ya
  avisa del error).
- **Falla la escucha del presupuesto**: solo log, sin aviso; se comporta como "sin presupuesto"
  pero **sin** el enlace "Fijar…" (no se sabe si hay uno).
- **Mes pasado o futuro**: bloque sin la línea "al día".
- **Vista Anual**: ni bloque ni enlace.
- **Cuenta que no está en `canWrite()`**: puede abrir la hoja, pero el servidor rechaza la
  escritura y sale el error.
- **Sin conexión**: guardar y quitar funcionan en local al momento (como los gastos); la hoja no
  espera al servidor.

## Cómo (estructura)

**Android**
- Modelo (`model/`, Kotlin puro, tests primero): la función de cálculo y sus tipos (nivel,
  restante, porcentaje, por día).
- Datos: interfaz `BudgetRepository` (escuchar el presupuesto de un uid como `Flow<Long?>`,
  guardar, quitar) implementada por `FirestoreBudgetRepository`, creada en `AppContainer`, y un
  doble falso para los tests. Mismo estilo que `GastosRepository`.
- `GastosViewModel` recibe el repositorio nuevo. El presupuesto se combina con el estado igual
  que el filtro (fuera de la escucha del periodo; depende del usuario). Funciones para abrir y
  cerrar la hoja, guardar y quitar. Tests de ViewModel con el fake.
- UI: el bloque del presupuesto bajo el total y una hoja inferior propia. Textos en
  `strings.xml`.

**Web**
- `db.js`: escuchar, guardar y quitar el presupuesto. `model.js`: el mismo cálculo.
  `app.js`: escucha del presupuesto durante la sesión (como la del gasto más antiguo).
  `ui.js`, `index.html`, `styles.css`: bloque y hoja. `sw.js`: subir `CACHE_VERSION`.

**Documentación:** las notas de contexto locales (modelo de datos y seguridad), README (funcionalidades y modelo).

## Cómo se comprueba

- Tests JUnit (rojo primero) del cálculo: normal/aviso/pasado y sus bordes (79,9 %, 80 %,
  100 %, 100,01 %), por día en el mes en curso (incluido el último día y el redondeo), sin por día
  en otros meses o si no queda nada.
- Tests de ViewModel: sin presupuesto; con presupuesto; no aparece mientras carga; guardar y
  quitar llaman al repositorio; error del servidor avisa; el filtro no cambia el presupuesto; la
  vista Anual no lo muestra.
- A mano en web y móvil: poner, cambiar y quitar; ver los tres colores; mes pasado sin "al día";
  sincronización entre los dos; sin conexión.

## Decisiones de implementación (revisables)

- Si falla la carga del mes, tampoco se muestra el enlace "Fijar…".
- "Hoy" se calcula cada vez que se pinta el estado. Si la app se queda abierta al pasar la
  medianoche, la línea "al día" se actualiza con el siguiente cambio de datos o al volver a abrir;
  no hay temporizador para ello.
- En Android, el ViewModel distingue "cargando", "sin presupuesto", "con presupuesto" y "falló"
  (el fallo llega como error del Flow); en la web, igual con el estado de `app.js`.

## Lo que decide quien lo programe

- El aspecto exacto del bloque (dentro del bloque del total o al principio de la tarjeta blanca),
  siempre con contraste suficiente (texto ≥ 4,5:1, barra ≥ 3:1) en tema claro y oscuro.
- Los tonos exactos de verde, ámbar y rojo.
- Si la barra anima su relleno al cambiar (siguiendo las animaciones de la tanda 6).
