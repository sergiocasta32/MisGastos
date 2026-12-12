# Mis Gastos

App personal de control de gastos mensuales y anuales, con **un único backend Firebase compartido por dos clientes**: una PWA web y una app Android nativa. Un gasto creado en el móvil aparece en la web al instante, y al revés.

**Demo:** https://sergiocasta32.github.io/MisGastos/ (requiere iniciar sesión con Google). Es una app de uso personal: cualquiera puede entrar, pero solo las cuentas autorizadas en las reglas pueden guardar gastos.

| Cliente | Estado |
|---|---|
| Web (PWA) — `web/` | ✅ Disponible |
| Android (Kotlin + Compose) — `android/` | ✅ Disponible (se compila desde el código) |

## Capturas

> Pendientes: pantalla de entrada, vista mensual, vista anual, hoja de nuevo gasto y tema oscuro.

## Funcionalidades

- Inicio de sesión con Google.
- Vista **mensual** y **anual**: total gastado, desglose por categoría y lista de movimientos.
- Comparación con el periodo anterior (▲/▼ y porcentaje) y, en la vista anual, gráfico de líneas por meses que permite superponer otros años para compararlos.
- Añadir, editar y borrar gastos desde una hoja inferior. Borrar no pregunta: se ofrece **Deshacer** unos segundos, y el gasto vuelve exactamente a su sitio.
- **Filtrar los movimientos por categoría** tocando su chip en "Por categoría" (el total y el desglose siguen mostrando el periodo entero).
- **Categorías propias** además de las 7 fijas: nombre, icono y color, creadas desde el botón **+ Añadir** (se despliega en *Gasto* y *Categoría*), desde "Categorías" en el menú o con **➕ Nueva** mientras apuntas un gasto. Se pueden cambiar y borrar (con Deshacer); los gastos de una categoría borrada se ven en "Otros".
- **Seleccionar varios gastos** (mantener pulsado en Android, botón *Seleccionar* en la web) para **moverlos a otra categoría** o **borrarlos** de una vez, con Deshacer: cada gasto vuelve a su categoría o a su sitio.
- **Presupuesto mensual**: en la vista mensual, "Te quedan X de Y" con una barra verde, ámbar (desde el 80 %) o roja (pasado) y, en el mes en curso, cuánto puedes gastar al día hasta fin de mes.
- **Sincronización en tiempo real** entre dispositivos.
- **Funciona sin conexión**: los gastos creados offline se guardan en local y se suben al recuperar la red.
- Tema claro / oscuro.
- Solo Android: **widget** en la pantalla de inicio con el total del mes y un botón **+**, y atajo **"Añadir gasto"** al mantener pulsado el icono.
- Solo web: instalable como app (PWA) en Android y escritorio, y copia de seguridad exportando e importando los datos (gastos y categorías) en JSON.

## Arquitectura

```
┌──────────────────────┐        ┌──────────────────────┐
│   Web (PWA)          │        │   Android            │
│   HTML + CSS + JS    │        │   Kotlin + Compose   │
│   GitHub Pages       │        │   MVVM + Flow        │
└──────────┬───────────┘        └───────────┬──────────┘
           │  Firebase JS SDK               │  Firebase Android SDK
           ▼                                ▼
┌─────────────────────────────────────────────────────┐
│ Firebase (plan Spark, gratuito)                     │
│  · Authentication — proveedor Google                │
│  · Cloud Firestore — users/{uid}/gastos/{gastoId}   │
│                      users/{uid}/settings/budget    │
│  · Security Rules  — firestore.rules (este repo)    │
└─────────────────────────────────────────────────────┘
```

- **Sin backend propio**: los clientes hablan directamente con Firestore. La seguridad la garantizan las [reglas de Firestore](firestore.rules): cada usuario solo puede acceder a su propio `uid`, solo las cuentas de una lista blanca (`canWrite()`) pueden escribir, y se validan tipos, rangos y categorías en el servidor.
- **Modelo compartido** por los dos clientes:

  | Campo | Tipo | Notas |
  |---|---|---|
  | `concept` | string | 1–100 caracteres |
  | `amountCents` | int | Importe en **céntimos** (nunca euros en coma flotante) |
  | `category` | string | Una de las 7 fijas (`comida`, `casa`, `transporte`, `ocio`, `salud`, `compras`, `otros`) o el id de una categoría propia |
  | `date` | string | `YYYY-MM-DD` (fecha local, sin hora) |
  | `createdAt` / `updatedAt` | timestamp | `serverTimestamp()` |

  Y un único documento `settings/budget` por usuario con el presupuesto mensual: `monthlyCents` (int, céntimos) y `updatedAt`. Sin documento no hay presupuesto; quitarlo es borrarlo.

  Las categorías propias viven en `categories/{id}` (id automático de Firestore): `name` (1–30 caracteres), `icon`, `color` (`#rrggbb`), `createdAt` (da el orden) y `updatedAt`. El gasto guarda solo el id y cada cliente lo resuelve al pintar: renombrar una categoría no toca sus gastos, y un id que ya no existe se ve como "Otros".

- **Consultas por periodo** con un rango sobre `date` (`>= '2026-12-01'` y `< '2027-01-01'`): al ser strings ISO, ordenan igual que las fechas.

### Cliente web

Sin frameworks, sin npm y sin bundler: **ES modules nativos** y el SDK modular de Firebase desde el CDN oficial (versión fijada).

```
web/
├── index.html
├── css/styles.css
├── js/
│   ├── firebase-config.js  # config pública del proyecto
│   ├── firebase.js         # único punto de entrada al SDK (versión fijada)
│   ├── model.js            # categorías, céntimos, fechas y validación
│   ├── auth.js             # login con Google
│   ├── db.js               # acceso a Firestore (repositorio)
│   ├── ui.js               # vista: pinta el estado, sin Firebase
│   └── app.js              # estado y orquestación
├── sw.js                   # service worker: cachea el app shell
├── manifest.webmanifest
└── icons/
```

- `onSnapshot` del periodo visible para tiempo real; al cambiar de mes o año se cancela el listener anterior.
- Caché persistente de Firestore (`persistentLocalCache`) para trabajar offline.
- El service worker solo cachea el app shell y el SDK; las peticiones a Firebase nunca pasan por su caché.
- Rutas relativas en todo, para funcionar bajo `/<repo>/` en GitHub Pages.

### Cliente Android

Kotlin + Jetpack Compose con **MVVM**: la UI solo pinta un estado, el ViewModel lo prepara y los repositorios hablan con Firebase.

```
android/app/src/main/java/com/sergiocv/misgastos/
├── MisGastosApplication.kt   # crea el AppContainer una sola vez
├── AppContainer.kt           # inyección de dependencias manual (sin Hilt)
├── MainActivity.kt
├── model/                    # Kotlin puro, sin Android ni Firebase: céntimos,
│                             #   categorías, fechas, periodos, resumen, validación
├── data/
│   ├── GastosRepository.kt   # interfaz: gastos del periodo como Flow + escrituras
│   ├── FirestoreGastosRepository.kt  # su implementación con Firestore (snapshots)
│   ├── UserSession.kt        # interfaz: uid de la sesión
│   ├── AuthRepository.kt     # login con Google (Credential Manager → Firebase Auth)
│   ├── GastoMapper.kt        # documento de Firestore ⇄ Gasto
│   └── ThemeRepository.kt    # tema elegido, guardado en el móvil con DataStore
└── ui/
    ├── auth/                 # pantalla de entrada + AuthViewModel
    ├── gastos/               # vista mensual/anual, hoja de gasto + GastosViewModel
    └── theme/                # colores y tema Material 3
```

- Los repositorios exponen `Flow` (con `callbackFlow` sobre `addSnapshotListener`); el ViewModel los combina en un `StateFlow` de estado de pantalla que Compose observa.
- La caché offline de Firestore viene activada por defecto en Android: se puede añadir, editar y borrar sin conexión y se sincroniza al volver la red.
- Mismo modelo, mismas categorías y mismos colores que la web.
- `GastosViewModel` depende de interfaces (`GastosRepository`, `UserSession`), no de Firebase: se testea en la JVM con dobles falsos escritos a mano y `kotlinx-coroutines-test`, sin librerías de mocks.
- Tests unitarios (JUnit) del modelo, del mapper y del ViewModel en `app/src/test/`.

## Stack

**Web:** HTML, CSS, JavaScript (ES modules), Firebase JS SDK 13, Service Worker, Web App Manifest.
**Android:** Kotlin, Jetpack Compose, Material 3, MVVM, coroutines + Flow, DataStore, Firebase BoM, Credential Manager. `minSdk` 26.
**Backend:** Firebase Authentication, Cloud Firestore, Security Rules.
**CI/CD:** GitHub Actions → GitHub Pages.

## Ejecutar en local

### Web

Hace falta [Node.js](https://nodejs.org) (solo para el servidor estático).

```bash
npx serve web
```

Abre http://localhost:3000. No abras `index.html` con doble clic (`file://`): los ES modules y el login de Google no funcionan así.

### Android

1. Abre la carpeta **`android/`** (no la raíz del repo) en Android Studio.
2. Coloca tu `google-services.json` en **`android/app/`**. No está en el repo: está en `.gitignore`, porque cada uno usa el de su propio proyecto de Firebase (ver abajo cómo conseguirlo). Sin él, el proyecto no compila.
3. Ejecuta la configuración `app` en un emulador o móvil con Google Play Services.

Si el login con Google falla con `UNREGISTERED_ON_API_CONSOLE`, falta registrar la **huella SHA-1** de tu clave de firma en Firebase (paso 9 de la sección siguiente).

## Usar tu propio Firebase

La config de `web/js/firebase-config.js` **no es secreta** (identifica el proyecto; la seguridad la dan las reglas), pero apunta a mi proyecto. Para usar el tuyo:

1. Instala la CLI e inicia sesión: `npm install -g firebase-tools` y `firebase login`.
2. Crea un proyecto: `firebase projects:create <tu-id> --display-name "MisGastos"`.
3. Registra la app web y copia su config en `web/js/firebase-config.js`:
   ```bash
   firebase apps:create web "MisGastos Web" -P <tu-id>
   firebase apps:sdkconfig web <appId> -P <tu-id>
   ```
4. Crea Firestore (la ubicación no se puede cambiar después):
   `firebase firestore:databases:create "(default)" --location europe-southwest1 -P <tu-id>`
   Si da un error 403, habilita la *Cloud Firestore API* en Google Cloud Console y reintenta.
5. En la consola de Firebase → **Authentication** → **Método de inicio de sesión** → habilita **Google**.
6. Arranca la web, entra con tu cuenta y copia tu **UID** de **Authentication → Usuarios**. Ponlo en `canWrite()` de `firestore.rules` (o haz que devuelva `true` para permitir escribir a cualquier usuario, cada uno en su espacio).
7. Cambia el proyecto en `.firebaserc` y despliega las reglas: `firebase deploy --only firestore:rules`.
8. Si publicas la web, añade tu dominio en **Authentication → Configuración → Dominios autorizados**.
9. Para Android, en la consola de Firebase → **Configuración del proyecto** → **Tus apps** → **Añadir app** → Android:
   - Nombre del paquete: `com.sergiocv.misgastos` (el `applicationId` de `android/app/build.gradle.kts`).
   - Huella **SHA-1** de la clave con la que firmas. Para la clave de depuración que crea Android Studio:
     ```bash
     keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
     ```
     (en Windows: `%USERPROFILE%\.android\debug.keystore`). También sale en Android Studio con la tarea de Gradle `signingReport`. La SHA-1 de la clave de depuración cambia en cada ordenador, y un APK de release lleva otra: registra cada una que uses.
   - Descarga `google-services.json` y guárdalo en `android/app/`. Si añades una SHA-1 después, vuelve a descargarlo.

Guía paso a paso desde la consola web: [docs/SETUP_FIREBASE.md](docs/SETUP_FIREBASE.md).

## Publicación

Cada push a `main` que modifica `web/` publica la carpeta en GitHub Pages mediante [GitHub Actions](.github/workflows/deploy-pages.yml).
