# Configurar Firebase (pasos manuales, ~10 min)

Todo se hace en https://console.firebase.google.com con tu cuenta de Google. Plan Spark (gratis), no hace falta tarjeta.

## 1. Crear el proyecto
1. **Crear un proyecto** → nombre: `MisGastos` (el ID que te proponga vale).
2. Google Analytics: desactívalo, no hace falta.

## 2. Registrar la app web
1. En la página del proyecto, pulsa el icono **Web** (`</>`).
2. Apodo: `MisGastos Web`. No marques Firebase Hosting (usamos GitHub Pages).
3. Copia el objeto `firebaseConfig` que te muestra (apiKey, authDomain, projectId, storageBucket, messagingSenderId, appId).
   Lo pegarás en `web/js/firebase-config.js`. No es secreto, se sube al repo.

## 3. Activar el login con Google
1. Menú **Authentication** → **Comenzar**.
2. Pestaña **Método de inicio de sesión** → **Google** → **Habilitar**.
3. Elige tu correo como correo de asistencia → **Guardar**.
4. Pestaña **Configuración** → **Dominios autorizados**: `localhost` ya viene. Cuando publiques en GitHub Pages añade `TU_USUARIO.github.io`.

## 4. Crear la base de datos Firestore
1. Menú **Firestore Database** → **Crear base de datos**.
2. Ubicación: una de Europa (por ejemplo `europe-southwest1`, Madrid). **No se puede cambiar después.**
3. Modo: **producción** (todo cerrado por defecto).

## 5. Publicar las reglas de seguridad
1. Firestore → pestaña **Reglas**.
2. Borra lo que haya y pega el contenido de `firestore.rules` de este repo.
3. **Publicar**.
   Cada vez que cambies `firestore.rules` en el repo, vuelve a pegarlo aquí.

## 6. (Fase 2) Registrar la app Android
Cuando toque la app nativa:
1. Configuración del proyecto → **Añadir app** → Android.
2. Package name: el que decidas para el proyecto.
3. **SHA-1** de depuración (obligatorio para el login con Google). En el terminal, dentro de `android/`:
   `./gradlew signingReport` → copia el SHA1 de la variante `debug`.
4. Descarga `google-services.json` y ponlo en `android/app/` (está en `.gitignore`).

## Comprobación rápida
- Lanza la web en local, entra con Google y crea un gasto.
- En la consola, Firestore → **Datos**, debe aparecer `users/<tu uid>/gastos/<id>`.
