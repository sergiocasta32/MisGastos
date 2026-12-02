// Service worker: cachea el app shell para que la app abra sin conexión.
// Los DATOS no pasan por aquí: Firestore tiene su propia caché offline (IndexedDB)
// y las peticiones a Firebase/Google (firestore, auth, googleapis) nunca se cachean.
//
// Al cambiar cualquier fichero del shell, sube CACHE_VERSION para forzar la actualización.
const CACHE_VERSION = 'misgastos-v1';
const SDK_URL = 'https://www.gstatic.com/firebasejs/13.4.0/'; // misma versión que js/firebase.js

const APP_SHELL = [
  './', // sirve index.html (no se cachea './index.html': algunos servidores lo redirigen a './')
  './manifest.webmanifest',
  './css/styles.css',
  './js/app.js',
  './js/auth.js',
  './js/db.js',
  './js/firebase.js',
  './js/firebase-config.js',
  './js/model.js',
  './js/ui.js',
  './icons/icon-192.png',
  './icons/icon-512.png',
  // El SDK es JS estático versionado (no son peticiones a Firebase): sin él no arranca offline.
  `${SDK_URL}firebase-app.js`,
  `${SDK_URL}firebase-auth.js`,
  `${SDK_URL}firebase-firestore.js`,
];

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(CACHE_VERSION).then((cache) => cache.addAll(APP_SHELL)));
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE_VERSION).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return;
  const url = new URL(request.url);

  if (url.origin === self.location.origin) {
    event.respondWith(networkFirst(request));
  } else if (url.href.startsWith(SDK_URL)) {
    event.respondWith(cacheFirst(request));
  }
  // Cualquier otra petición (Firestore, Auth, fuentes…) sigue su curso normal, sin caché.
});

// Propios: red primero (siempre la última versión si hay conexión), caché si no la hay.
async function networkFirst(request) {
  const cache = await caches.open(CACHE_VERSION);
  try {
    const response = await fetch(request);
    if (response.ok) cache.put(request, response.clone());
    return response;
  } catch {
    const cached = await cache.match(request, { ignoreSearch: true });
    if (cached) return cached;
    if (request.mode === 'navigate') return cache.match('./');
    throw new Error(`Sin conexión y sin caché: ${request.url}`);
  }
}

// SDK versionado: nunca cambia para una misma URL, así que caché primero.
async function cacheFirst(request) {
  const cached = await caches.match(request);
  if (cached) return cached;
  const response = await fetch(request);
  if (response.ok) (await caches.open(CACHE_VERSION)).put(request, response.clone());
  return response;
}
