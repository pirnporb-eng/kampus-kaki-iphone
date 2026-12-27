// The app sends its next reminders here every time something changes.
import { createHash } from 'node:crypto';
import { setTimeout as wait } from 'node:timers/promises';
import { remove, save } from '../lib/database.js';
import { isGone, publicKey, push } from '../lib/push.js';
import { cleanReminders, cleanSubscription, nextTime } from '../lib/reminders.js';

const MAX_LETTERS = 200_000;
const wrong = (text) => Response.json({ problem: text }, { status: 400 });

/** The public key that a browser needs before it can turn on notifications. */
export async function GET() {
  return Response.json({ publicKey: await publicKey() });
}

export async function POST(request) {
  const text = await request.text();
  if (text.length > MAX_LETTERS) return wrong('too long');
  let body;
  try {
    body = JSON.parse(text);
  } catch {
    return wrong('not JSON');
  }
  const subscription = cleanSubscription(body?.subscription);
  const reminders = cleanReminders(body?.reminders);
  if (!subscription || !reminders) return wrong('not a list of reminders');

  // A test goes out after some seconds, so there is time to lock the phone. It does not touch the saved list.
  if (body.isTest === true) {
    await wait(Math.min(Math.max(Number(body.seconds) || 0, 0), 15) * 1000);
    for (const reminder of reminders.slice(0, 5)) {
      const code = await push(subscription, reminder);
      if (code >= 300) return Response.json({ problem: `push service ${code}` }, { status: isGone(code) ? 410 : 502 });
    }
    return Response.json({ sent: true });
  }

  // The address of the phone is secret, so the name of the document is only a fingerprint of it
  const id = createHash('sha256').update(subscription.endpoint).digest('hex');
  if (reminders.length === 0) await remove('webReminders', id);
  else await save('webReminders', id, { subscription, reminders }, nextTime(reminders));
  return Response.json({ saved: reminders.length });
}
