// Guarda la app para que abra sin señal; los horarios (/api) nunca se guardan aquí.
const VERSION = "altoke-v1";
const ARCHIVOS = [
  "/app/",
  "/app/app.css",
  "/app/app.js",
  "/app/manifest.webmanifest",
  "/app/icono-192.png",
  "/fuentes/barlow_sc_bold.ttf",
  "/fuentes/barlow_sc_semibold.ttf",
];

self.addEventListener("install", (e) => {
  e.waitUntil(caches.open(VERSION).then((c) => c.addAll(ARCHIVOS)).then(() => self.skipWaiting()));
});

self.addEventListener("activate", (e) => {
  e.waitUntil(
    caches.keys()
      .then((ks) => Promise.all(ks.filter((k) => k !== VERSION).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

// Red primero (para recibir cambios al tiro); la copia guardada solo si no hay red.
self.addEventListener("fetch", (e) => {
  const url = new URL(e.request.url);
  if (e.request.method !== "GET" || url.origin !== location.origin || url.pathname.startsWith("/api/")) return;
  e.respondWith(
    fetch(e.request)
      .then((r) => {
        if (r.ok && ARCHIVOS.includes(url.pathname)) {
          const copia = r.clone();
          caches.open(VERSION).then((c) => c.put(e.request, copia));
        }
        return r;
      })
      .catch(() => caches.match(e.request, { ignoreSearch: true })),
  );
});
