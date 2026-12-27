import { findDue, remove, removeIfSame, saveIfSame } from './database.js';
import { isGone, push } from './push.js';
import { nextTime, split } from './reminders.js';

const AT_ONCE = 20;
const MAX_PHONES = 1000;

/** Sends everything that is due and returns how many notifications went out. */
export async function sendDueReminders(now) {
  const phones = await findDue('webReminders', now, MAX_PHONES);
  let sent = 0;
  for (let start = 0; start < phones.length; start += AT_ONCE) {
    const counts = await Promise.all(phones.slice(start, start + AT_ONCE).map((phone) =>
      sendTo(phone, now).catch((error) => {
        console.error('one phone failed', error.message); // the other phones must still get theirs
        return 0;
      })));
    sent += counts.reduce((sum, count) => sum + count, 0);
  }
  return sent;
}

async function sendTo({ id, value, version }, now) {
  const { subscription, reminders } = value;
  const { toSend, later } = split(reminders, now);

  // Save first and send after, so two runs at the same moment cannot send a reminder twice
  const isMine = later.length > 0
    ? await saveIfSame('webReminders', id, version, { subscription, reminders: later }, nextTime(later))
    : await removeIfSame('webReminders', id, version);
  if (!isMine) return 0;

  for (const reminder of toSend) {
    if (isGone(await push(subscription, reminder))) {
      await remove('webReminders', id);
      return 0;
    }
  }
  return toSend.length;
}
