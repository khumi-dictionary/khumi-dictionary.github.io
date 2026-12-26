// Offline support: the dictionary keeps working without internet once it has been opened.
const CACHE = 'khumi-dictionary-v506';
const FILES = ['./', './index.html', './manifest.webmanifest', './icon-192.png', './icon-512.png', './apple-touch-icon.png', './favicon.png', './names.json', './comics/comics.json'];

self.addEventListener('install', e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(FILES)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', e => {
  e.waitUntil(caches.keys()
    .then(keys => Promise.all(keys.filter(k => k !== CACHE).map(k => caches.delete(k))))
    .then(() => self.clients.claim()));
});

self.addEventListener('fetch', e => {
  const req = e.request;
  if (req.method !== 'GET') return;
  // Pages: try the network first so new words appear, fall back to the saved copy offline.
  if (req.mode === 'navigate') {
    // Try the network so new words appear, but on a slow connection show the saved copy after 2.5 s;
    // the new version is still saved in the background for next time.
    const net = fetch(req.url, {cache: 'no-cache', credentials: 'same-origin'}).then(res => {
      if (res.ok) { const copy = res.clone(); caches.open(CACHE).then(c => c.put('./index.html', copy)); }
      return res;
    });
    e.waitUntil(net.catch(() => {}));
    e.respondWith(caches.match('./index.html').then(hit => hit
      ? Promise.race([net, new Promise(r => setTimeout(() => r(hit), 2500))]).catch(() => hit)
      : net));
    return;
  }
  // Sign-in, the shared word list and translations must always be live: never cache them.
  const u = new URL(req.url);
  const cacheable = u.origin === location.origin || /(^|\.)(gstatic\.com|jsdelivr\.net|fonts\.googleapis\.com)$/.test(u.hostname);
  if (!cacheable) return;
  // Fonts, icons and other files: use the saved copy, fetch and save it the first time.
  e.respondWith(caches.match(req).then(hit => hit || fetch(req).then(res => {
    if (res.ok || res.type === 'opaque') {
      const copy = res.clone();
      caches.open(CACHE).then(c => c.put(req, copy));
    }
    return res;
  })));
});
