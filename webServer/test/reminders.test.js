import assert from 'node:assert/strict';
import test from 'node:test';
import { cleanReminders, cleanSubscription, nextTime, split } from '../lib/reminders.js';

const MINUTE = 60_000;
const NOW = Date.UTC(2026, 11, 28, 2, 0);
const reminder = (kind, minutes) => ({ id: `${kind}${minutes}`, kind, at: NOW + minutes * MINUTE, title: 'Title', text: 'Text' });
const phone = (endpoint) => ({ endpoint, keys: { p256dh: 'key', auth: 'auth' } });

test('only real push services are accepted', () => {
  assert.ok(cleanSubscription(phone('https://web.push.apple.com/abc')));
  assert.ok(cleanSubscription(phone('https://fcm.googleapis.com/fcm/send/abc')));
  for (const bad of ['http://web.push.apple.com/a', 'https://web.push.apple.com:8080/a', 'https://example.com/web.push.apple.com',
    'https://web.push.apple.com.example.com/', 'https://evilpush.apple.com/', 'https://a@127.0.0.1/', 'not an address']) {
    assert.equal(cleanSubscription(phone(bad)), null, bad);
  }
  assert.equal(cleanSubscription(null), null);
});

test('a wrong list is refused, a right one is sorted', () => {
  assert.equal(cleanReminders('x'), null);
  assert.equal(cleanReminders([{ ...reminder('BUS', 1), kind: 'OTHER' }]), null);
  assert.equal(cleanReminders([{ ...reminder('BUS', 1), at: '5' }]), null);
  assert.equal(cleanReminders(Array(61).fill(reminder('BUS', 1))), null);
  assert.deepEqual(cleanReminders([reminder('BUS', 9), reminder('CLASS', 3)]).map((it) => it.id), ['CLASS3', 'BUS9']);
});

test('class and bus go out early, the others on time', () => {
  const { toSend, later } = split([reminder('BUS', 15), reminder('CLASS', 16), reminder('DEADLINE', 1), reminder('CHECK_IN', 0)], NOW);
  assert.deepEqual(toSend.map((it) => it.id), ['BUS15', 'CHECK_IN0']);
  assert.deepEqual(later.map((it) => it.id), ['CLASS16', 'DEADLINE1']);
  assert.equal(nextTime(later), NOW + MINUTE);
});

test('a reminder that is much too late is dropped', () => {
  const { toSend, later } = split([reminder('BUS', -16), reminder('DEADLINE', -119), reminder('DEADLINE', -121)], NOW);
  assert.deepEqual(toSend.map((it) => it.id), ['DEADLINE-119']);
  assert.deepEqual(later, []);
});
