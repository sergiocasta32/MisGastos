# Mis Gastos

App personal de control de gastos mensuales y anuales, con **un único backend Firebase compartido por dos clientes**: una PWA web y una app Android nativa. Un gasto creado en el móvil aparece en la web al instante, y al revés.

**Demo:** https://sergiocasta32.github.io/MisGastos/ (requiere iniciar sesión con Google). Es una app de uso personal: cualquiera puede entrar, pero solo las cuentas autorizadas en las reglas pueden guardar gastos.

| Cliente | Estado |
|---|---|
| Web (PWA) — `web/` | ✅ Disponible |
| Android (Kotlin + Compose) — `android/` | 🚧 Fase 2 |

## Capturas

> Pendientes: pantalla de entrada, vista mensual, vista anual, hoja de nuevo gasto y tema oscuro.

## Funcionalidades

- Inicio de sesión con Google.
- Vista **mensual** y **anual**: total gastado, desglose por categoría y lista de movimientos.
- Añadir, editar y borrar gastos desde una hoja inferior.
- **Sincronización en tiempo real** entre dispositivos.
- **Funciona sin conexión**: los gastos creados offline se guardan en local y se suben al recuperar la red.
- Instalable como app (PWA) en Android y escritorio.
- Tema claro / oscuro.
- Copia de seguridad: exportar e importar los datos en JSON.

## Arquitectura

```
┌──────────────────────┐        ┌──────────────────────┐
│   Web (PWA)          │        │   Android (fase 2)   │
│   HTML + CSS + JS    │        │   Kotlin + Compose   │
│   GitHub Pages       │        │   MVVM + Flow        │
└──────────┬───────────┘        └───────────┬──────────┘
           │  Firebase JS SDK               │  Firebase Android SDK
           ▼                                ▼
┌─────────────────────────────────────────────────────┐
│ Firebase (plan Spark, gratuito)                     │
│  · Authentication — proveedor Google                │
│  · Cloud Firestore — users/{uid}/gastos/{gastoId}   │
│  · Security Rules  — firestore.rules (este repo)    │
└─────────────────────────────────────────────────────┘
```

- **Sin backend propio**: los clientes hablan directamente con Firestore. La seguridad la garantizan las [reglas de Firestore](firestore.rules): cada usuario solo puede acceder a su propio `uid`, solo las cuentas de una lista blanca (`canWrite()`) pueden escribir, y se validan tipos, rangos y categorías en el servidor.
- **Modelo compartido** por los dos clientes:

  | Campo | Tipo | Notas |
  |---|---|---|
  | `concept` | string | 1–100 caracteres |
  | `amountCents` | int | Importe en **céntimos** (nunca euros en coma flotante) |
  | `category` | string | `comida`, `casa`, `transporte`, `ocio`, `salud`, `compras`, `otros` |
  | `date` | string | `YYYY-MM-DD` (fecha local, sin hora) |
  | `createdAt` / `updatedAt` | timestamp | `serverTimestamp()` |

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

## Stack

**Web:** HTML, CSS, JavaScript (ES modules), Firebase JS SDK 13, Service Worker, Web App Manifest.
**Android (fase 2):** Kotlin, Jetpack Compose, Material 3, MVVM, Firebase BoM, Credential Manager.
**Backend:** Firebase Authentication, Cloud Firestore, Security Rules.
**CI/CD:** GitHub Actions → GitHub Pages.

## Ejecutar en local

Hace falta [Node.js](https://nodejs.org) (solo para el servidor estático).

```bash
npx serve web
```

Abre http://localhost:3000. No abras `index.html` con doble clic (`file://`): los ES modules y el login de Google no funcionan así.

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

Guía paso a paso desde la consola web: [docs/SETUP_FIREBASE.md](docs/SETUP_FIREBASE.md).

## Publicación

Cada push a `main` que modifica `web/` publica la carpeta en GitHub Pages mediante [GitHub Actions](.github/workflows/deploy-pages.yml).
