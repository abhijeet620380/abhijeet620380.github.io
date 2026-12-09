/*
  SERVICE WORKER - makes the app open offline.
  UPLOAD PATH: timetable/sw.js
  - timetable.json : not touched here (the page saves its own copy and checks in the background)
  - extras/* : network first (always try the newest), saved copy if offline
  - everything else : saved copy first, refreshed in the background (this makes the app open instantly)
  Change CACHE name (v4 -> v5) whenever you change index.html/icons so phones fetch the new files.
*/
const CACHE = "timetable-shell-v4";
const SHELL = ["./", "./index.html", "./manifest.webmanifest", "./icons/icon-192.png", "./icons/icon-512.png"];

self.addEventListener("install", e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)));
  self.skipWaiting();
});

self.addEventListener("activate", e => {
  // delete old caches
  e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => k !== CACHE).map(k => caches.delete(k)))));
  self.clients.claim();
});

self.addEventListener("fetch", e => {
  const req = e.request;
  if (req.method !== "GET") return;
  const url = new URL(req.url);
  if (url.origin !== location.origin) return;           // ignore other sites

  // timetable.json is NOT handled here: the page keeps its own saved copy and needs
  // a real network answer to know whether it is online (so offline shows a friendly message)
  if (url.pathname.endsWith("timetable.json")) return;

  // network first for extra sections (timetable/extras/*):
  // always try the newest version, keep a copy, use the copy when offline
  if (url.pathname.includes("/extras/")) {
    e.respondWith(
      fetch(req).then(res => {
        if (res.ok) { const copy = res.clone(); caches.open(CACHE).then(c => c.put(req, copy)); }
        return res;
      }).catch(() => caches.match(req, { ignoreSearch: true }))
    );
    return;
  }
  e.respondWith(                                         // cache first, update in background
    caches.match(req, { ignoreSearch: true }).then(hit => {
      const net = fetch(req).then(res => {
        if (res.ok) { const copy = res.clone(); caches.open(CACHE).then(c => c.put(req, copy)); }
        return res;
      }).catch(() => hit);
      return hit || net;
    })
  );
});
