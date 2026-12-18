/* Corazón Fuerte — service worker
   Permite que Chrome para Android ofrezca «Instalar app» de verdad
   (display standalone) y que la app abra aunque falle la conexión.
   Solo cachea los ficheros propios de la app: nunca intercepta las
   llamadas a Google (Drive, Gemini), que siempre van directas a la red. */
var CACHE = "corazon-fuerte-pwa-v2.11";
var CORE = [
  "./index.html",
  "./manifest.webmanifest",
  "./icon-192.png",
  "./icon-512.png",
  "./icon-maskable-512.png",
  "./logo-round.png",
  "./logo.webp",
  "./privacidad.html",
  "./condiciones.html"
];

self.addEventListener("install", function (event) {
  event.waitUntil(
    caches.open(CACHE).then(function (cache) {
      return Promise.all(CORE.map(function (url) {
        return cache.add(url).catch(function () { return null; });
      }));
    }).then(function () { return self.skipWaiting(); })
  );
});

self.addEventListener("activate", function (event) {
  event.waitUntil(
    caches.keys().then(function (keys) {
      return Promise.all(keys.map(function (k) {
        return k === CACHE ? null : caches.delete(k);
      }));
    }).then(function () { return self.clients.claim(); })
  );
});

self.addEventListener("fetch", function (event) {
  var req = event.request;
  if (req.method !== "GET") return;
  var url;
  try { url = new URL(req.url); } catch (e) { return; }
  if (url.origin !== self.location.origin) return;

  if (req.mode === "navigate") {
    event.respondWith(
      fetch(req).then(function (res) {
        var copy = res.clone();
        caches.open(CACHE).then(function (c) { c.put("./index.html", copy); });
        return res;
      }).catch(function () {
        return caches.match("./index.html", { ignoreSearch: true });
      })
    );
    return;
  }

  event.respondWith(
    caches.match(req).then(function (hit) {
      var network = fetch(req).then(function (res) {
        if (res && res.status === 200) {
          var copy = res.clone();
          caches.open(CACHE).then(function (c) { c.put(req, copy); });
        }
        return res;
      }).catch(function () { return hit; });
      return hit || network;
    })
  );
});

/* ---------- Push (v1.11): avisos de pastillas y de revisión aunque la app esté cerrada ---------- */
self.addEventListener("push", function (event) {
  var data = { title: "Corazón Fuerte", body: "", tag: "corazon-fuerte" };
  try {
    if (event.data) {
      var j = event.data.json();
      if (j.title) data.title = j.title;
      if (j.body) data.body = j.body;
      if (j.tag) data.tag = j.tag;
    }
  } catch (e) { /* sin datos: aviso genérico */ }
  if (!data.body) data.body = "Tienes un aviso de Corazón Fuerte.";
  /* v1.80 (AVISO): el tag viaja también en notification.data, para que al
     pulsar el aviso se sepa de qué pastilla es. El tag de pastilla es
     "pastilla-<pi>:<nombre>:<HH:MM>-<fecha>". */
  event.waitUntil(
    self.registration.showNotification(data.title, { body: data.body, tag: data.tag, data: { tag: data.tag }, icon: "./icon-192.png", badge: "./icon-192.png" })
  );
});

/* v1.80 (AVISO): al pulsar el aviso de una pastilla se abre «Tu día» con
   la medicación de esa comida desplegada (antes se abría el Pastillero).
   La hora de la toma sale del tag: <12:00 desayuno, <18:00 comida, si no
   cena. Sin tag de pastilla (revisión, prueba), se abre «Tu día» con la
   medicación visible. */
function urlAvisoDesdeTag(tag){
  var med = "todas";
  if (tag && tag.indexOf("pastilla-") === 0) {
    var m = tag.match(/(\d{2}):(\d{2})-\d{4}-\d{2}-\d{2}$/);
    if (m) {
      var min = parseInt(m[1], 10) * 60 + parseInt(m[2], 10);
      med = min < 720 ? "medicacion-desayuno" : (min < 1080 ? "medicacion-comida" : "medicacion-cena");
    }
  }
  return "./index.html?med=" + med + "#hoy";
}
self.addEventListener("notificationclick", function (event) {
  event.notification.close();
  var url = urlAvisoDesdeTag((event.notification.data && event.notification.data.tag) || event.notification.tag);
  event.waitUntil(
    clients.matchAll({ type: "window", includeUncontrolled: true }).then(function (list) {
      for (var i = 0; i < list.length; i++) {
        if (list[i].url.indexOf("index.html") >= 0 || list[i].url.replace(/\/$/, "").indexOf(self.location.origin) === 0) {
          list[i].focus();
          list[i].navigate(url);
          return list[i];
        }
      }
      return clients.openWindow(url);
    })
  );
});
