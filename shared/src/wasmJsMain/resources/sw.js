// Runs in the background, also when the app is closed. It shows the reminders that the server sends.

self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()));

self.addEventListener('push', (event) => {
  const reminder = event.data.json();
  event.waitUntil(self.registration.showNotification(reminder.title, {
    body: reminder.text,
    icon: 'icon-180.png',
    tag: reminder.id,
    renotify: true, // the same test twice must also ring twice
    data: { kind: reminder.kind },
  }));
});

// A tap opens the app, or brings it to the front
self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  event.waitUntil((async () => {
    const windows = await self.clients.matchAll({ type: 'window' });
    if (windows.length > 0) await windows[0].focus();
    else await self.clients.openWindow('./');
  })());
});
