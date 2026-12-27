// The part of the reminders that needs the browser: permission, the background worker and the server.
// WebNotifications.kt uses it.
window.kakiReminders = (() => {
  const isApplePhone = /iPhone|iPad|iPod/.test(navigator.userAgent) ||
    (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1); // an iPad says it is a Mac
  const isOnHomeScreen = matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
  const canPush = 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window;

  const worker = canPush ? navigator.serviceWorker.register('sw.js').then(() => navigator.serviceWorker.ready) : null;
  worker?.catch((error) => console.warn('no background worker', error));

  let lastError = ''; // what went wrong with the last list or test, for Settings
  let waiting = null;
  let latest = null;

  async function send(message) {
    const body = JSON.stringify(message);
    const answer = await fetch('/api/reminders', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body,
      keepalive: body.length < 60000, // finish sending, also when the student leaves the app
      signal: AbortSignal.timeout(30000),
    });
    if (answer.ok) return;
    if (answer.status === 410) await (await (await worker).pushManager.getSubscription())?.unsubscribe();
    const { problem } = await answer.json().catch(() => ({}));
    throw new Error(`server ${answer.status} ${problem ?? ''}`);
  }

  /** The secret address of this phone at Apple or Google. Made once, after the student said yes. */
  async function subscription() {
    if (!canPush || Notification.permission !== 'granted') return null;
    const { pushManager } = await worker;
    const old = await pushManager.getSubscription();
    if (old) return old;
    const answer = await fetch('/api/reminders');
    if (!answer.ok) throw new Error('no key');
    return pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: (await answer.json()).publicKey });
  }

  async function saveLatest() {
    waiting = null;
    try {
      const phone = await subscription();
      if (!phone) return;
      await send({ subscription: phone, reminders: JSON.parse(latest) });
      lastError = '';
    } catch (error) {
      console.warn('reminders not saved', error);
      lastError = String(error.message);
    }
  }

  return {
    needsHomeScreen: () => isApplePhone && !isOnHomeScreen,
    isAllowed: () => canPush && Notification.permission === 'granted',
    problem: () => {
      if (isApplePhone && !isOnHomeScreen) return 'home-screen';
      if (!canPush) return 'browser';
      if (Notification.permission === 'denied') return 'blocked';
      if (Notification.permission !== 'granted') return 'off';
      return lastError && 'error ' + lastError;
    },
    // The question must come right after a tap, or an iPhone does not show it
    ask: async () => { if (canPush) await Notification.requestPermission(); },
    // Waits a moment, because the app plans again after every small change
    plan: (reminders) => {
      latest = reminders;
      clearTimeout(waiting);
      waiting = setTimeout(saveLatest, 1500);
    },
    // Leaving the app stops the timer, so save at once
    saveNow: () => {
      if (waiting === null) return;
      clearTimeout(waiting);
      saveLatest();
    },
    // The server does the waiting, because the app sleeps when the phone is locked
    test: (reminders, seconds) => {
      (async () => {
        const phone = await subscription();
        if (!phone) throw new Error('no permission');
        await send({ subscription: phone, reminders: JSON.parse(reminders), isTest: true, seconds });
        lastError = '';
      })().catch((error) => {
        console.warn('test not sent', error);
        lastError = String(error.message);
      });
    },
    removeShown: async (kind) => {
      if (!canPush) return;
      const shown = await (await worker).getNotifications();
      for (const one of shown) if (kind === null || one.data?.kind === kind) one.close();
    },
  };
})();
