// Checks what the app sends, and decides which reminders must go out now. Nothing here uses the internet.

const MINUTE = 60_000;
const KINDS = ['DEADLINE', 'CLASS', 'BUS', 'CHECK_IN', 'OVERDUE', 'WEEKLY', 'OPEN_APP'];
const MAX_REMINDERS = 60;

// Only the push services of Apple, Google, Mozilla and Microsoft, so nobody can use this server to call other addresses
const PUSH_SERVICES = [/\.push\.apple\.com$/, /^fcm\.googleapis\.com$/, /\.push\.services\.mozilla\.com$/, /\.notify\.windows\.com$/];

const isText = (value, max) => typeof value === 'string' && value.length > 0 && value.length <= max;

/** Returns only the parts we need, or null when it is not a real subscription. */
export function cleanSubscription(value) {
  if (!isText(value?.endpoint, 1000) || !isText(value.keys?.p256dh, 200) || !isText(value.keys?.auth, 100)) return null;
  if (!URL.canParse(value.endpoint)) return null;
  const address = new URL(value.endpoint);
  if (address.protocol !== 'https:' || address.port !== '') return null;
  if (!PUSH_SERVICES.some((service) => service.test(address.hostname))) return null;
  return { endpoint: value.endpoint, keys: { p256dh: value.keys.p256dh, auth: value.keys.auth } };
}

/** Returns the reminders from the soonest to the latest, or null when something is wrong with them. */
export function cleanReminders(value) {
  if (!Array.isArray(value) || value.length > MAX_REMINDERS) return null;
  const isRight = (item) => isText(item?.id, 200) && KINDS.includes(item.kind) && Number.isSafeInteger(item.at) &&
    isText(item.title, 300) && isText(item.text, 2000);
  if (!value.every(isRight)) return null;
  return value.map(({ id, kind, at, title, text }) => ({ id, kind, at, title, text })).sort((a, b) => a.at - b.at);
}

/**
 * The server wakes up every 15 minutes. A class or bus reminder is no use when it is late,
 * so it goes out in the round before its time. The other kinds may be a little late.
 */
export const sendAt = (reminder) =>
  reminder.kind === 'CLASS' || reminder.kind === 'BUS' ? reminder.at - 15 * MINUTE : reminder.at;

/** When the server must look at this list again. */
export const nextTime = (reminders) => Math.min(...reminders.map(sendAt));

/** Splits the list into what goes out now and what stays. Very late reminders are dropped. */
export function split(reminders, now) {
  const due = reminders.filter((reminder) => sendAt(reminder) <= now);
  const maxLate = (reminder) => (reminder.kind === 'CLASS' || reminder.kind === 'BUS' ? 15 : 120) * MINUTE;
  return {
    toSend: due.filter((reminder) => now - reminder.at <= maxLate(reminder)),
    later: reminders.filter((reminder) => sendAt(reminder) > now),
  };
}
