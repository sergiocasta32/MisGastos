# MisGastos Android · Diseño de la v1

Fecha: 2026-12-04 · Estado: implementado (2026-12-08)

## Intención

App Android nativa de MisGastos que lee y escribe los **mismos datos** que la web
(`users/{uid}/gastos` en Firestore). Un gasto apuntado en el móvil aparece en la web
al momento, y al revés.

Para qué sirve:

1. **Uso real**: el dueño (y después su familia) apunta gastos desde el móvil.
2. **Portfolio**: demostrar Kotlin + Compose + MVVM + Firebase con código limpio.
3. **Aprendizaje**: el dueño está reforzando fundamentos y arquitectura; el código
   debe ser fácil de leer y explicar, sin "magia" innecesaria.

## Objetivos

- **Paridad funcional con la web** (excepto lo que se indica en "No objetivos").
- Aspecto Material 3 nativo según `docs/maqueta-android.html` (colores, tarjeta de
  total, FAB "Añadir", chips de categoría).
- Funciona sin conexión: se puede añadir, editar y borrar offline y se sincroniza
  al volver la red.

## No objetivos (v1)

- Barra de navegación inferior (Inicio · Resumen · Ajustes) y buscador 🔍 de la
  maqueta. Se descartaron a propósito: duplican lo que ya hace el selector
  Mensual/Anual o son funciones nuevas que la web no tiene. Se podrán añadir después.
- Exportar/importar JSON: **se queda solo en la web** en la v1 (los datos son los
  mismos, así que la copia de seguridad de la web lo cubre todo).
- Publicar en Google Play.
- Versión final firmada (APK para la familia). En la v1 solo se usa la **versión de
  depuración** instalada desde Android Studio en el móvil del dueño, y solo se
  registra la huella SHA-1 de depuración. La versión final (llave `.jks`, su SHA-1 y
  pruebas con R8 activado) será un paso aparte cuando la app esté estable y la
  familia tenga permiso de escritura.
- Categorías editables por el usuario.

## Anti-objetivos (sería un fracaso aunque funcione)

- Que el modelo diverja de la web: otros nombres de campo, euros en `Double`,
  fechas con zona horaria o categorías distintas.
- Que la UI se quede bloqueada esperando al servidor al guardar sin conexión.
- Arquitectura opaca que el dueño no pueda explicar línea a línea.

## Restricciones

- Package / applicationId: `com.sergiocv.misgastos` (ya está en el proyecto).
- Kotlin + Jetpack Compose + Material 3 + MVVM.
- Firebase plan Spark: solo Auth (Google) y Firestore. Sin Cloud Functions, sin Admin SDK.
- `firestore.rules` es la fuente de verdad. Solo los uids de `canWrite()` pueden
  escribir; el resto puede entrar y ve su espacio vacío, y sus escrituras se rechazan.
- `google-services.json` va en `.gitignore` y nunca se commitea.
- Se compila desde Android Studio (no con `gradlew` desde la terminal).
- Código e identificadores en inglés; textos de la UI en español.
- Proyecto de partida: `android/`, creado con la plantilla "No Activity" basada en
  vistas (`appcompat`, `material`), sin Compose ni Firebase y sin ninguna Activity.
  AGP 9.5.3 y `compileSdk`/`targetSdk` 37.

## Enfoques considerados

**Alcance**
- **A · Paridad con la web y aspecto de la maqueta** ← *elegido por el dueño*.
  Es una pantalla principal más una hoja para añadir o editar, así que hay menos
  piezas y se llega antes a una app usable.
- B · La maqueta al pie de la letra (3 pestañas + buscador). Descartado: Inicio y
  Resumen se solapan, y el buscador sería una funcionalidad nueva solo en Android.

**Inyección de dependencias**
- **Manual con un `AppContainer`** ← *elegido por el dueño*. Son unas 20–30 líneas
  visibles que enseñan lo que Hilt automatiza y bastan para 1 ViewModel y 2
  repositorios. Migrar a Hilt más adelante es un buen ejercicio.
- Hilt. Descartado por ahora: más configuración (plugin, KSP, `Application`
  anotada) y "magia" para una app tan pequeña.

## Diseño

### Pantallas

1. **Login**: título "Mis Gastos", texto breve y botón "Entrar con Google".
2. **Principal** (con sesión):

```
┌─────────────────────────┐
│ Mis Gastos        ◐  ⋯  │  ◐ = tema · ⋯ = menú: correo + "Cerrar sesión"
│ [✓ Mensual][ Anual ]    │  selector segmentado M3
│   ‹  Diciembre 2026  ›  │  periodo anterior / siguiente
│ ┌─────────────────────┐ │
│ │ TOTAL · DICIEMBRE   │ │  tarjeta de color primario
│ │ 1.115,19 €          │ │
│ │ 8 movimientos       │ │  "Sin movimientos" si no hay
│ └─────────────────────┘ │
│ POR CATEGORÍA           │  solo si hay gastos; orden de mayor a menor
│ ● Hogar  ▓▓▓▓░  780,00 €│
│ MOVIMIENTOS             │
│ 🏠 Alquiler    780,00 € │  tocar → editar
│    Hogar · 5 dic        │  + " · sin sincronizar" si está pendiente
│              [+ Añadir] │  FAB extendido
└─────────────────────────┘
```

3. **Hoja inferior de añadir/editar** (`ModalBottomSheet`). Título "Nuevo gasto"
   o "Editar gasto". Campos: Importe, Concepto, Fecha (`DatePicker`), chips de
   Categoría y botón "Guardar gasto". En modo edición aparece además
   "Borrar gasto", que pide confirmación con un diálogo «¿Borrar «concepto»?».

### Comportamiento (igual que la web, ver `web/js/app.js` y `web/js/ui.js`)

- Al entrar se ve el **mes actual** en vista Mensual.
- Cambiar Mensual/Anual o pulsar ‹ › cambia el periodo y vuelve a escuchar Firestore
  solo para ese rango (`date >= inicio` y `date < fin`). Al mover el mes se parte
  siempre del día 1.
- Lista ordenada por `date` descendente y, a igualdad de fecha, por `createdAt`
  descendente.
- Desglose por categoría: suma por categoría, ordenada de mayor a menor, con una
  barra de ancho proporcional al porcentaje del total.
- Estados de la lista: "Cargando…" mientras llega el primer snapshot; si está vacía,
  "No hay gastos en este periodo. Pulsa + para añadir el primero."
- **Guardar**: valida el importe (si no es válido, el campo se marca en error y no
  se cierra la hoja). El concepto vacío pasa a "Gasto" y se recorta a 100 caracteres.
  Se lanza la escritura **sin esperar al servidor**, se cierra la hoja y se salta al
  periodo de la fecha del gasto.
- Si el servidor rechaza una escritura (p. ej. un uid fuera de `canWrite()`), sale
  un `Snackbar`: "El servidor rechazó el gasto. No se ha guardado." Para borrar:
  "No se pudo borrar el gasto".
- Valores por defecto de un gasto nuevo: fecha de hoy y categoría `comida`.
- Borrar: **solo desde la hoja de edición** (tocar fila → "Borrar gasto"). La web
  tiene además una "×" en cada fila; en el móvil se omite a propósito para evitar
  borrados por un toque accidental. Es un paso más, pero la acción es la misma.
- Tema claro/oscuro con los colores de la maqueta y un **botón ◐ en la barra
  superior** (junto a ⋯), igual que la web. Mientras no se pulse, sigue el tema del
  sistema. Al pulsarlo alterna claro ↔ oscuro y la elección **se guarda en el
  dispositivo** (DataStore Preferences), de modo que se mantiene al reabrir la app.

### Modelo (debe coincidir con `web/js/model.js` y `firestore.rules`)

- `Category`: `enum` con `id`, nombre, color e icono, igual que la web:
  `comida` Comida `#e0813a` 🍽 · `casa` Hogar `#2f6d5b` 🏠 ·
  `transporte` Transporte `#3a6ea0` 🚗 · `ocio` Ocio `#8b5ca0` 🎉 ·
  `salud` Salud `#c0493d` ➕ · `compras` Compras `#c99a2e` 🛍 ·
  `otros` Otros `#6b7280` •. Un id desconocido se muestra como `otros`.
- `Gasto`: `id`, `concept`, `amountCents: Long`, `category`, `date: LocalDate`,
  `createdAt` (en milisegundos; mientras está pendiente se usa la estimación local)
  y `pending: Boolean` (`hasPendingWrites`).
- En Firestore, `date` se guarda como `String` `YYYY-MM-DD`, y `createdAt`/`updatedAt`
  como `FieldValue.serverTimestamp()` (`createdAt` solo al crear).
- Validación igual que `isValidGasto`: concepto de 1–100 caracteres, céntimos > 0 y
  ≤ 100.000.000, categoría conocida y fecha válida.
- Parseo del importe igual que `parseEurosToCents`: `"12"`, `"12,5"` o `"12.50"`,
  hasta 7 cifras enteras y 2 decimales, siempre en céntimos `Long` y nunca en
  `Double`.
- Formato en la UI: `es-ES` con €, como `1.115,19 €`.

### Arquitectura

```
MainActivity ── setContent { MisGastosTheme { MisGastosApp() } }
     │
     ├─ AuthViewModel ──► AuthRepository ──► FirebaseAuth + Credential Manager
     │     (StateFlow<user?>)  decide Login o Principal
     │
     └─ GastosViewModel ──► GastosRepository ──► FirebaseFirestore
           (StateFlow<GastosUiState>)   expone Flow<List<Gasto>> con callbackFlow
                                        sobre addSnapshotListener del rango

AppContainer (creado en MisGastosApplication): crea FirebaseAuth, FirebaseFirestore
y los repositorios; los ViewModels se construyen con un ViewModelProvider.Factory
(o el inicializador `viewModelFactory { }`) que los saca del contenedor.
```

- La preferencia de tema la guarda un pequeño `ThemeRepository` (DataStore) que
  también crea el `AppContainer`. Expone `Flow<ThemeMode>` (sistema / claro /
  oscuro) y `MainActivity` lo usa para elegir el esquema de colores.
- `GastosUiState` contiene: vista (mes/año), periodo actual, lista ordenada, total,
  desglose por categoría, `loading` y el gasto en edición (si lo hay).
- El cambio de periodo usa `flatMapLatest`: al cambiar el rango se cancela la
  escucha anterior, igual que el `stopListening()` de la web.
- La caché offline de Firestore en Android viene **activada por defecto**; no hace
  falta configurarla.
- Las escrituras no se esperan para refrescar la UI (`addOnFailureListener`, o una
  corrutina lanzada aparte que solo informa del error).
- Lógica pura (parseo, formato, rangos de periodo, validación, ordenación y
  desglose) en funciones sin Android, con **tests unitarios JUnit**.

### Configuración en Firebase (pasos manuales, con OK del dueño)

1. Consola de Firebase → proyecto → añadir app Android con
   `com.sergiocv.misgastos` y la **huella SHA-1 de depuración** del equipo.
2. Descargar `google-services.json` a `android/app/` (ignorado por git).
3. El proveedor Google ya está activado en Authentication (lo usa la web).
4. Documentar en el README cómo obtener el `google-services.json`.

## Forma de trabajo

- **Compilar y ejecutar tests lo hace el dueño desde Android Studio** (nunca
  `gradlew` desde la terminal). El plan va en pasos pequeños; cada uno termina en
  "compila / ejecuta los tests en Android Studio y cuenta el resultado".
- El desarrollador escribe el código y lo explica. De vez en cuando deja una parte
  sencilla para que la escriba el dueño (por ejemplo, un par de tests de la lógica
  pura) y la revisa después, sin frenar el avance.

## Decisiones que se dejan al desarrollador

- Versiones exactas de las dependencias: Compose BoM, Firebase BoM, `credentials`,
  `googleid` y `lifecycle`. Usar las estables actuales. Desde la BoM 34 de Firebase
  los módulos `-ktx` ya no existen; las extensiones Kotlin están en los módulos
  principales.
- Cómo pasar el proyecto de vistas a Compose: plugin de Compose, quitar
  `appcompat`/`material` si sobran y el tema XML mínimo para la Activity.
- `minSdk`: se puede subir de 24 a 26 para usar `java.time` sin desugaring.
- Estructura de paquetes (`data/`, `model/`, `ui/`…) y nombres internos.
- Iconos de la app (el adaptativo por defecto sirve para la v1).
