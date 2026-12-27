// Needs the Firestore emulator: FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 TEST_PROJECT=demo-kaki npm test
import assert from 'node:assert/strict';
import test, { before } from 'node:test';
import { GET, POST } from '../api/reminders.js';
import { internet } from '../lib/push.js';
import { sendDueReminders } from '../lib/send.js';

const MINUTE = 60_000;
const options = { skip: !process.env.FIRESTORE_EMULATOR_HOST && 'no emulator' };

before(async () => {
  if (options.skip) return;
  const { FIRESTORE_EMULATOR_HOST: host, TEST_PROJECT: project } = process.env;
  await fetch(`http://${host}/emulator/v1/projects/${project}/databases/(default)/documents`, { method: 'DELETE' });
});

let sent = [];
let answer = 201;
internet.send = async (subscription, text) => {
  if (answer !== 201) throw Object.assign(new Error('refused'), { statusCode: answer });
  sent.push(`${subscription.endpoint.split('/').pop()}: ${JSON.parse(text).title}`);
};

const reminder = (title, at) => ({ id: title, kind: 'DEADLINE', at, title, text: 'Text' });
const post = (body) => POST(new Request('https://localhost/api/reminders', { method: 'POST', body: JSON.stringify(body) }));
const phone = (name) => ({ endpoint: `https://web.push.apple.com/${name}`, keys: { p256dh: 'key', auth: 'auth' } });

test('the key is made once', options, async () => {
  const read = async () => (await (await GET()).json()).publicKey;
  assert.equal(await read(), await read());
});

test('a reminder goes out once, and the rest stays', options, async () => {
  const now = Date.now();
  const list = [reminder('first', now + MINUTE), reminder('second', now + 60 * MINUTE)];
  assert.equal((await post({ subscription: phone('one'), reminders: list })).status, 200);

  assert.equal(await sendDueReminders(now), 0);
  const twoRuns = await Promise.all([sendDueReminders(now + 2 * MINUTE), sendDueReminders(now + 2 * MINUTE)]);
  assert.equal(twoRuns[0] + twoRuns[1], 1);
  assert.equal(await sendDueReminders(now + 61 * MINUTE), 1);
  assert.equal(await sendDueReminders(now + 61 * MINUTE), 0);
  assert.deepEqual(sent, ['one: first', 'one: second']);
});

test('an empty list and a phone that is gone are forgotten', options, async () => {
  const now = Date.now();
  sent = [];
  await post({ subscription: phone('two'), reminders: [reminder('a', now)] });
  await post({ subscription: phone('two'), reminders: [] });
  await post({ subscription: phone('three'), reminders: [reminder('b', now), reminder('c', now + MINUTE)] });
  answer = 410;
  assert.equal(await sendDueReminders(now), 0);
  answer = 201;
  assert.equal(await sendDueReminders(now + MINUTE), 0);
  assert.deepEqual(sent, []);
});

test('a test goes out at once, and wrong questions are refused', options, async () => {
  sent = [];
  await post({ subscription: phone('four'), reminders: [reminder('hello', Date.now())], isTest: true });
  assert.deepEqual(sent, ['four: hello']);
  assert.equal(await sendDueReminders(Date.now() + MINUTE), 0);
  answer = 403;
  const refused = await post({ subscription: phone('four'), reminders: [reminder('hello', Date.now())], isTest: true });
  answer = 201;
  assert.equal(refused.status, 502);
  assert.deepEqual(await refused.json(), { problem: 'push service 403' });
  assert.equal((await post({ subscription: { ...phone('x'), endpoint: 'https://127.0.0.1/' }, reminders: [] })).status, 400);
  assert.equal((await POST(new Request('https://localhost/', { method: 'POST', body: 'x' }))).status, 400);
});
