self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET' || new URL(e.request.url).origin !== location.origin) return;
  e.respondWith(fetch(e.request));
});

const safeHttp = u => /^https?:\/\//i.test(String(u || '')) ? String(u) : '/';

self.addEventListener('push', event => {
  let payload = {};
  try { payload = event.data ? event.data.json() : {}; } catch (_) {
    payload = { notification: { title: 'Mock4U Update', body: event.data ? event.data.text() : '' } };
  }
  const n = payload.notification || {};
  const d = payload.data || {};
  const title = n.title || d.title || 'Mock4U';
  const body = n.body || d.body || d.message || 'New update available on Mock4U';
  const link = safeHttp(d.link || (payload.fcmOptions && payload.fcmOptions.link) || '/');
  event.waitUntil(
    self.registration.showNotification(title, {
      body,
      icon: n.icon || '/icon-192.png',
      badge: '/icon-192.png',
      data: { link },
    })
  );
});

self.addEventListener('notificationclick', event => {
  event.notification.close();
  const target = safeHttp(event.notification.data && event.notification.data.link);
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(list => {
      for (const client of list) {
        if (client.url.startsWith(self.location.origin) && 'focus' in client) {
          if (target !== '/' && 'navigate' in client) client.navigate(target).catch(() => {});
          return client.focus();
        }
      }
      if (self.clients.openWindow) return self.clients.openWindow(target);
    })
  );
});
