// The part of the reminders that needs the browser: permission, the background worker and the server.
// WebNotifications.kt uses it.
window.kakiReminders = (() => {
  const isApplePhone = /iPhone|iPad|iPod/.test(navigator.userAgent) ||
    (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1); // an iPad says it is a Mac
  const isOnHomeScreen = matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
  const canPush = 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window;

  const worker = canPush ? navigator.serviceWorker.register('sw.js').then(() => navigator.serviceWorker.ready) : null;
  worker?.catch((error) => console.warn('no background worker', error));

  let lastSaveWorked = true;
  let waiting = null;
  let latest = null;

  async function send(body) {
    const answer = await fetch('/api/reminders', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(20000),
    });
    if (answer.ok) return;
    if (answer.status === 410) await (await (await worker).pushManager.getSubscription())?.unsubscribe();
    throw new Error('the server answered ' + answer.status);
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
      lastSaveWorked = true;
    } catch (error) {
      console.warn('reminders not saved', error);
      lastSaveWorked = false;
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
      return lastSaveWorked ? '' : 'not-saved';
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
    test: (reminders) => {
      (async () => {
        const phone = await subscription();
        if (phone) await send({ subscription: phone, reminders: JSON.parse(reminders), isTest: true });
      })().catch((error) => console.warn('test not sent', error));
    },
    removeShown: async (kind) => {
      if (!canPush) return;
      const shown = await (await worker).getNotifications();
      for (const one of shown) if (kind === null || one.data?.kind === kind) one.close();
    },
  };
})();
