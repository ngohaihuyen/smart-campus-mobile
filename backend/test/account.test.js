const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { once } = require('node:events');
const { randomBytes } = require('node:crypto');
const bcrypt = require('bcryptjs');

process.env.JWT_SECRET = randomBytes(32).toString('hex');
process.env.ALLOWED_EMAIL_DOMAINS = ' EXAMPLE.test, st.usth.edu.vn,example.test';
const { normalizeEmail, parseDomains } = require('../src/utils/account');
const { canBook } = require('../src/utils/mappers');
const pool = require('../src/config/db');
const app = require('../src/app');

test('account email format and schema bounds', () => {
  assert.equal(normalizeEmail('  Ng.An+Lab@ST.USTH.edu.vn '), 'ng.an+lab@st.usth.edu.vn');
  const longest = 'a'.repeat(64) + '@' + ('b'.repeat(62) + '.').repeat(2) + 'c'.repeat(60) + '.vn';
  assert.equal(normalizeEmail(longest), longest);
  for (const raw of [null, 42, '', 'user', '@usth.edu.vn', 'a@@usth.edu.vn', 'a b@example.test',
    'a@localhost', 'a@-usth.edu.vn', 'a@usth-.edu.vn', 'a@usth..edu.vn', 'a@usth.edu.vn.',
    '.a@example.test', 'a.@example.test', 'a..b@example.test', 'a@usth.edu.12', longest + 'n',
    'a@' + 'x'.repeat(64) + '.com', 'a'.repeat(65) + '@example.test']) {
    assert.equal(normalizeEmail(raw), null);
  }
});

test('empty config allows demo accounts, malformed config fails closed', () => {
  assert.deepEqual(parseDomains(' '), []);
  for (const invalid of [',', '@usth.edu.vn', '*.edu.vn', 'example.test,invalid']) {
    assert.throws(() => parseDomains(invalid), /ALLOWED_EMAIL_DOMAINS/);
  }
});

test('room access requires an active facility and a permitted role', () => {
  const room = { operational_status: 'ACTIVE', access_policy: 'TEACHER_ONLY' };
  assert.equal(canBook('TEACHER', room), true);
  assert.equal(canBook('STUDENT', room), false);
  assert.equal(canBook('TEACHER', { ...room, operational_status: 'UNAVAILABLE' }), false);
  assert.equal(canBook('TEACHER', { ...room, access_policy: 'UNKNOWN' }), false);
  const shared = { ...room, access_policy: 'ALL' };
  assert.equal(canBook('STUDENT', shared), true);
  assert.equal(canBook('TEACHER', shared), true);
  assert.equal(canBook('ADMIN', shared), false);
  assert.equal(canBook('UNKNOWN', shared), false);
});

// Exercise Express, bcrypt and JWT using only in-memory test users.
const password = 'local-test';
const password_hash = bcrypt.hashSync(password, 4);
const users = ['STUDENT', 'TEACHER', 'ADMIN', 'UNKNOWN'].map((role, i) => ({
  role, user_id: String(i + 1), full_name: role, email: role.toLowerCase() + '@example.test',
  password_hash, created_at: '2026-01-01 00:00:00'
}));
let server;
before(async (t) => {
  t.mock.method(pool, 'query', async (sql, [key]) => {
    assert.match(sql, /FROM users WHERE (email|user_id) = \?/);
    return [users.filter((u) => (sql.includes('WHERE email') ? u.email : u.user_id) === key)];
  });
  server = app.listen(0, '127.0.0.1');
  await once(server, 'listening');
});
after(async () => {
  server.close();
  await pool.end();
});

async function request(path, status, { method = 'GET', token, body } = {}) {
  const response = await fetch(`http://127.0.0.1:${server.address().port}/api/${path}`, {
    method, body: JSON.stringify(body),
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
  });
  const result = await response.json();
  assert.equal(response.status, status, path);
  assert.equal(result.success, status === 200);
  if (!result.success) assert.equal(result.data, null);
  return result;
}

const login = (email, status = 200, extra = {}) =>
  request('auth/login', status, { method: 'POST', body: { email, password, ...extra } });

test('domain hint matches exact server policy and role cannot be supplied at login', async () => {
  assert.deepEqual((await request('health', 200)).data.allowedEmailDomains, ['example.test', 'st.usth.edu.vn']);
  assert.equal((await login('a@@example.test', 400)).error.code, 'VALIDATION_ERROR');
  await login('a@sub.example.test', 403);
  await login('a@example.test.vn', 403);
  await login('student@example.test', 400, { role: 'ADMIN' });
  await login('unknown@example.test', 403);
  const missing = await login('missing@example.test', 401);
  const wrong = await login('student@example.test', 401, { password: 'incorrect' });
  assert.equal(missing.message, wrong.message);
});

test('admin and booking routes enforce roles before entering their controllers', async () => {
  await request('auth/me', 401);
  for (const user of users.slice(0, 3)) {
    const { accessToken: token } = (await login(' ' + user.email.toUpperCase() + ' ')).data;
    const profile = (await request('auth/me', 200, { token })).data;
    assert.equal(profile.role, user.role);
    assert.equal(profile.email, user.email);
    assert.equal(profile.password_hash, undefined);
    const denied = user.role === 'ADMIN'
      ? ['POST bookings', 'GET bookings/my', 'DELETE bookings/1', 'GET notifications']
      : ['GET admin/users', 'GET admin/bookings', 'PATCH admin/bookings/1/status', 'POST admin/facilities',
         'PATCH admin/facilities/1', 'DELETE admin/facilities/1'];
    for (const route of denied) {
      const [method, path] = route.split(' ');
      assert.equal((await request(path, 403, { method, token })).error.code, 'FORBIDDEN');
    }
  }
});

test('a saved token cannot retain old privileges or bypass a domain change', async (t) => {
  const user = users[2];
  const original = { ...user };
  t.after(() => Object.assign(user, original));
  const token = (await login(user.email)).data.accessToken;
  user.role = 'STUDENT';
  await request('admin/bookings', 401, { token });
  user.role = original.role;
  user.email = 'admin@outside.test';
  await request('auth/me', 401, { token });
});
