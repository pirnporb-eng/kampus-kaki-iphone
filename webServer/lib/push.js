// Sends notifications to phones and browsers with web push.
import { generateVAPIDKeys, sendNotification } from 'web-push';
import { create, load } from './database.js';

/** The tests put a pretend one here. */
export const internet = { send: sendNotification };

let keys;

/** The two keys that prove a notification comes from this website. The server makes them once and keeps them. */
async function pushKeys() {
  if (keys) return keys;
  let saved = await load('webSettings', 'pushKeys');
  if (!saved) {
    await create('webSettings', 'pushKeys', generateVAPIDKeys());
    saved = await load('webSettings', 'pushKeys'); // another run may have been faster, so read what is there
  }
  keys = saved.value;
  return keys;
}

export const publicKey = async () => (await pushKeys()).publicKey;

/** Returns 201 or another number of the push service. 404 and 410 mean that this phone no longer wants notifications. */
export async function push(subscription, reminder) {
  const website = `https://${process.env.VERCEL_PROJECT_PRODUCTION_URL ?? 'localhost'}`;
  const text = JSON.stringify({ id: reminder.id, kind: reminder.kind, title: reminder.title, text: reminder.text });
  try {
    const answer = await internet.send(subscription, text, {
      vapidDetails: { subject: website, ...(await pushKeys()) },
      TTL: 60 * 60, // an old reminder is of no use after an hour without internet
      urgency: 'high',
      timeout: 10_000,
    });
    return answer?.statusCode ?? 201;
  } catch (error) {
    console.error('push failed', new URL(subscription.endpoint).hostname, error.statusCode ?? '', error.message, error.body ?? '');
    return error.statusCode ?? 500;
  }
}

export const isGone = (code) => code === 404 || code === 410;
