// Reads and writes Firestore over its web address. Only the server can open these documents.
import { createSign } from 'node:crypto';

let key;
let token = { text: '', endsAt: 0 };

function readKey() {
  // The key file from Firebase. It is saved in Vercel's settings, never in the code.
  key ??= JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT ?? 'null');
  if (!key) throw new Error('FIREBASE_SERVICE_ACCOUNT is missing');
  return key;
}

/** Swaps the key for a pass that works for one hour. */
async function accessToken() {
  if (process.env.FIRESTORE_EMULATOR_HOST) return 'owner'; // the pretend Firebase for tests
  const now = Math.floor(Date.now() / 1000);
  if (token.endsAt > now + 60) return token.text;

  const { client_email: email, private_key: privateKey } = readKey();
  const encode = (value) => Buffer.from(JSON.stringify(value)).toString('base64url');
  const question = `${encode({ alg: 'RS256', typ: 'JWT' })}.${encode({
    iss: email,
    scope: 'https://www.googleapis.com/auth/datastore',
    aud: 'https://oauth2.googleapis.com/token',
    iat: now,
    exp: now + 3600,
  })}`;
  const signature = createSign('RSA-SHA256').update(question).sign(privateKey, 'base64url');
  const answer = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    body: new URLSearchParams({
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
      assertion: `${question}.${signature}`,
    }),
  });
  if (!answer.ok) throw new Error(`Google did not accept the key (${answer.status})`);
  const { access_token: text, expires_in: seconds } = await answer.json();
  token = { text, endsAt: now + seconds };
  return text;
}

function projectPath() {
  const project = process.env.FIRESTORE_EMULATOR_HOST ? process.env.TEST_PROJECT : readKey().project_id;
  return `projects/${project}/databases/(default)/documents`;
}

async function ask(method, path, body) {
  const emulator = process.env.FIRESTORE_EMULATOR_HOST;
  const start = emulator ? `http://${emulator}` : 'https://firestore.googleapis.com';
  return fetch(`${start}/v1/${projectPath()}${path}`, {
    method,
    headers: { authorization: `Bearer ${await accessToken()}`, 'content-type': 'application/json' },
    body: body && JSON.stringify(body),
  });
}

// Every document has one text (JSON), and "nextAt", the time in milliseconds that the search looks at
const toFields = (value, nextAt) => ({
  fields: { json: { stringValue: JSON.stringify(value) }, nextAt: { integerValue: String(nextAt) } },
});
const fromDocument = (document) => ({
  id: document.name.split('/').pop(),
  value: JSON.parse(document.fields.json.stringValue),
  version: document.updateTime,
});

async function check(answer, ...alsoFine) {
  if (answer.ok || alsoFine.includes(answer.status)) return answer;
  throw new Error(`Firestore answered ${answer.status}`);
}

export async function load(folder, id) {
  const answer = await check(await ask('GET', `/${folder}/${id}`), 404);
  return answer.ok ? fromDocument(await answer.json()) : null;
}

/** False when the document is already there. */
export async function create(folder, id, value) {
  return (await check(await ask('POST', `/${folder}?documentId=${id}`, toFields(value, 0)), 409)).ok;
}

export async function save(folder, id, value, nextAt) {
  await check(await ask('PATCH', `/${folder}/${id}`, toFields(value, nextAt)));
}

export async function remove(folder, id) {
  await check(await ask('DELETE', `/${folder}/${id}`));
}

/** Saves only when nobody changed the document after this [version]. Otherwise the answer is false. */
export const saveIfSame = (folder, id, version, value, nextAt) =>
  writeIfSame(version, { update: { name: `${projectPath()}/${folder}/${id}`, ...toFields(value, nextAt) } });

export const removeIfSame = (folder, id, version) =>
  writeIfSame(version, { delete: `${projectPath()}/${folder}/${id}` });

async function writeIfSame(version, write) {
  const answer = await ask('POST', ':commit', { writes: [{ ...write, currentDocument: { updateTime: version } }] });
  if (answer.ok) return true;
  const reason = (await answer.json()).error?.status;
  if (['FAILED_PRECONDITION', 'ABORTED', 'NOT_FOUND'].includes(reason)) return false;
  throw new Error(`Firestore answered ${answer.status}`);
}

/** The documents with a "nextAt" up to [until], the oldest first. */
export async function findDue(folder, until, limit) {
  const answer = await check(await ask('POST', ':runQuery', {
    structuredQuery: {
      from: [{ collectionId: folder }],
      where: { fieldFilter: { field: { fieldPath: 'nextAt' }, op: 'LESS_THAN_OR_EQUAL', value: { integerValue: String(until) } } },
      orderBy: [{ field: { fieldPath: 'nextAt' } }],
      limit,
    },
  }));
  return (await answer.json()).filter((row) => row.document).map((row) => fromDocument(row.document));
}
