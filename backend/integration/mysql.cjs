// Run explicitly with npm run test:mysql. Never use or reset the configured application database.
const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { randomBytes } = require('node:crypto');
const { once } = require('node:events');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const mysql = require('mysql2/promise');
require('dotenv').config({ quiet: true });

const testPassword = randomBytes(20).toString('hex');
const database = 'smart_campus_test_' + randomBytes(10).toString('hex');
Object.assign(process.env, {
  DB_NAME: database, JWT_SECRET: randomBytes(32).toString('hex'), ALLOWED_EMAIL_DOMAINS: 'example.test',
  OPENING_TIME: '07:00', CLOSING_TIME: '21:00', MAX_BOOKING_MINUTES: '120', JWT_EXPIRES_IN_SECONDS: '3600',
});
const db = require('../src/config/db');
const app = require('../src/app');
const socketPath = process.env.TEST_MYSQL_SOCKET;
if (socketPath) db.pool.config.connectionConfig.socketPath = socketPath;

let setup, created = false, server, student, peer, teacher, admin, secondAdmin;
const day = new Date(Date.now() + 7 * 86400000).toISOString().slice(0, 10);
const time = clock => day + 'T' + clock + ':00+07:00';

async function request(token, path, method = 'GET', body) {
  const response = await fetch(`http://127.0.0.1:${server.address().port}/api/${path}`, {
    method, headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
    body: JSON.stringify(body), signal: AbortSignal.timeout(15000),
  });
  return { code: response.status, ...await response.json() };
}

async function login(name) {
  const result = await request(null, 'auth/login', 'POST', {
    email: name + '@example.test', password: testPassword,
  });
  assert.equal(result.code, 200);
  return result.data.accessToken;
}

before(async () => {
  setup = await mysql.createConnection({
    host: process.env.DB_HOST, port: Number(process.env.DB_PORT || 3306), socketPath,
    user: process.env.DB_USER, password: process.env.DB_PASSWORD, multipleStatements: true,
  });
  await setup.query('CREATE DATABASE ?? CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci', [database]);
  created = true;
  await setup.query('USE ??', [database]);
  const schema = readFileSync(join(__dirname, '../../database/schema.sql'), 'utf8');
  const tables = schema.slice(schema.indexOf('CREATE TABLE users'));
  assert.match(tables, /^CREATE TABLE users/);
  await setup.query(tables);
  await setup.query(`INSERT INTO users (full_name, email, role, password_hash)
      VALUES ('Nguyễn An','student1@example.test','STUDENT',?),
             ('Student Two','student2@example.test','STUDENT',?),
             ('Teacher','teacher@example.test','TEACHER',?),
             ('Admin','admin@example.test','ADMIN',?),
             ('Admin','admin2@example.test','ADMIN',?)`,
    Array(5).fill(require('bcryptjs').hashSync(testPassword, 4)));
  await setup.query(`INSERT INTO facilities (name,type,location,capacity,access_policy)
    VALUES ('A101','STUDY_ROOM','A',20,'ALL'), ('A102','STUDY_ROOM','A',20,'ALL'),
           ('A103','STUDY_ROOM','A',20,'ALL')`);
  server = app.listen(0, '127.0.0.1');
  await once(server, 'listening');
  [student, peer, teacher, admin, secondAdmin] = await Promise.all(
    ['student1','student2','teacher','admin','admin2'].map(login));
});

after(async () => {
  server?.close();
  await db.end();
  try {
    if (created) await setup.query('DROP DATABASE ??', [database]);
  } finally {
    await setup?.end();
  }
});

const book = (token, start, end, room = '1') => request(token, 'bookings', 'POST', {
  facilityId: room, startTime: time(start), endTime: time(end), reason: 'Study',
});
const review = (token, id, approve) => request(token, 'admin/bookings/' + id + '/status', 'PATCH',
  approve ? { status: 'APPROVED' } : { status: 'REJECTED', rejectionReason: 'Maintenance' });
const cancel = (token, id) => request(token, 'bookings/' + id, 'DELETE');
const codes = results => results.map(r => r.code).sort();
const sqlTime = clock => new Date(time(clock)).toISOString().slice(0, 19).replace('T', ' ');
const rows = async (sql, params = []) => (await db.query(sql, params))[0];

test('T17: ten simultaneous requests, one committed booking and nine private conflicts', async () => {
  const results = await Promise.all(Array.from({ length: 10 }, (_, i) =>
    book(i % 2 ? peer : student, '09:00', '10:00')));
  assert.deepEqual(codes(results), [201, ...Array(9).fill(409)]);
  const winner = results.find(r => r.code === 201).data;
  const saved = await rows('SELECT booking_id, user_id, status FROM bookings WHERE facility_id=1 AND start_time=?',
    [sqlTime('09:00')]);
  assert.deepEqual(saved, [{ booking_id: winner.bookingId, user_id: winner.userId, status: 'PENDING' }]);
  const interval = { startTime: winner.startTime, endTime: winner.endTime, status: 'PENDING' };
  for (const r of results.filter(r => r.code === 409)) {
    assert.equal(r.error.code, 'BOOKING_CONFLICT');
    assert.deepEqual(r.error.conflicts, [interval]);
    assert.equal(r.data, null);
  }
  const availability = await request(peer, 'bookings/availability?facilityId=1&date=' + day);
  assert.deepEqual(availability.data.occupiedIntervals, [interval]);
});

test('T15/T16: adjacent times, partial overlap, containment, approved and released slots', async () => {
  const first = await book(student, '12:00', '13:00');
  assert.equal(first.code, 201);
  assert.equal((await review(admin, first.data.bookingId, true)).code, 200);
  for (const [s,e] of [['11:30','12:30'],['12:30','13:30'],['12:15','12:45'],['11:30','13:30'],['12:00','13:00']]) {
    const r = await book(peer, s, e);
    assert.equal(r.code, 409);
    assert.equal(r.error.code, 'BOOKING_CONFLICT');
    assert.equal(r.error.conflicts[0].status, 'APPROVED');
  }
  assert.deepEqual(codes(await Promise.all([
    book(peer, '11:00','12:00'), book(student, '13:00','14:00'),
  ])), [201,201]);
  assert.equal((await cancel(student, first.data.bookingId)).code, 200);
  const next = await book(peer,'12:00','13:00');
  assert.equal(next.code, 201);
  assert.equal((await review(admin, next.data.bookingId, false)).code, 200);
  assert.equal((await book(student,'12:00','13:00')).code, 201);
});

test('T16: concurrent partial overlaps leave one winner, including equivalent UTC times', async () => {
  const results = await Promise.all([book(student, '18:00','19:00'), book(peer,'18:30','19:30')]);
  assert.deepEqual(codes(results), [201,409]);
  const winner = results.find(r => r.code === 201).data;
  const conflict = results.find(r => r.code === 409).error;
  assert.equal(conflict.code, 'BOOKING_CONFLICT');
  assert.equal(conflict.conflicts[0].startTime, winner.startTime);
  const again = await request(peer, 'bookings', 'POST', {
    facilityId: '1', startTime: winner.startTime, endTime: winner.endTime, reason: 'Retry using UTC',
  });
  assert.equal(again.code, 409);
  assert.equal(again.error.code, 'BOOKING_CONFLICT');
});

test('T18: simultaneous reservations for different rooms can both commit', async () => {
  assert.deepEqual(codes(await Promise.all([
    book(student, '08:00','09:00','2'), book(peer, '08:00','09:00','3'),
  ])), [201,201]);
});

test('T23: two admins cannot overwrite each other’s review', async () => {
  const id = (await book(student, '14:00','15:00')).data.bookingId;
  const out = await Promise.all([review(admin,id,true), review(secondAdmin,id,false)]);
  assert.deepEqual(codes(out), [200,409]);
  assert.equal(out.find(r => r.code === 409).error.code, 'BOOKING_ALREADY_PROCESSED');
  const [saved] = await rows('SELECT status, reviewed_by, rejection_reason FROM bookings WHERE booking_id=?', [id]);
  assert.deepEqual(saved, out[0].code === 200
    ? { status: 'APPROVED', reviewed_by: '4', rejection_reason: null }
    : { status: 'REJECTED', reviewed_by: '5', rejection_reason: 'Maintenance' });
});

test('T23: owner cancellation racing approval preserves review metadata', async () => {
  const id = (await book(student, '15:00','16:00')).data.bookingId;
  const [approval, cancellation] = await Promise.all([review(admin,id,true), cancel(student,id)]);
  assert.equal(cancellation.code, 200);
  assert.equal(cancellation.data.status, 'CANCELLED');
  if (approval.code === 200) assert.equal(approval.data.status, 'APPROVED');
  else {
    assert.equal(approval.code, 409);
    assert.equal(approval.error.code, 'BOOKING_ALREADY_PROCESSED');
  }
  const [saved] = await rows('SELECT * FROM bookings WHERE booking_id=?', [id]);
  assert.equal(saved.status, 'CANCELLED');
  assert.ok(saved.cancelled_at);
  assert.equal(saved.reviewed_by, approval.code === 200 ? '4' : null);
  assert.equal(Boolean(saved.reviewed_at), approval.code === 200);
});

test('T24/T25: closing a room serializes with creation and reports any affected booking', async () => {
  // Give this room its own existing reservation even when running only this case.
  const existing = await book(student, '10:00', '11:00', '3');
  assert.equal(existing.code, 201);
  const [closure, attempt] = await Promise.all([
    request(admin,'admin/facilities/3','DELETE'), book(peer,'16:00','17:00','3'),
  ]);
  assert.equal(closure.code, 200);
  assert.ok([201,409].includes(attempt.code));
  if (attempt.code === 409) assert.equal(attempt.error.code, 'FACILITY_UNAVAILABLE');
  const saved = await rows('SELECT booking_id FROM bookings WHERE facility_id=3');
  assert.ok(closure.data.affectedBookings.some(b => b.bookingId === existing.data.bookingId));
  const [slot] = await rows('SELECT COUNT(*) AS n FROM bookings WHERE facility_id=3 AND start_time=?',
    [sqlTime('16:00')]);
  assert.equal(Number(slot.n), attempt.code === 201 ? 1 : 0);
  assert.deepEqual(closure.data.affectedBookings.map(b => b.bookingId).sort(), saved.map(b => b.booking_id).sort());
  assert.equal((await book(student,'17:00','18:00','3')).error.code, 'FACILITY_UNAVAILABLE');
});

test('no two active bookings overlap in MySQL', async () => {
  assert.deepEqual(await rows(`SELECT a.booking_id, b.booking_id FROM bookings a JOIN bookings b
    ON a.facility_id=b.facility_id AND a.booking_id < b.booking_id
    AND a.start_time < b.end_time AND a.end_time > b.start_time
    WHERE a.status IN ('PENDING','APPROVED') AND b.status IN ('PENDING','APPROVED')`), []);
});

test('AD05: admin-only directory includes non-bookers and exposes only public profile fields', async () => {
  for (const token of [null, student, teacher]) {
    assert.equal((await request(token,'admin/users')).code, token ? 403 : 401);
  }
  const page = async query => {
    const r = await request(admin, 'admin/users?' + query);
    assert.equal(r.code, 200);
    return r.data;
  };
  const first = await page('limit=2');
  assert.equal(first.total, 5);
  assert.deepEqual(first.items.map(u => u.userId), ['4','5']);
  const all = [...first.items, ...(await page('limit=2&page=2')).items, ...(await page('limit=2&page=3')).items];
  assert.deepEqual(all.map(u => u.userId).sort(), ['1','2','3','4','5']);
  for (const u of all) {
    assert.deepEqual(Object.keys(u).sort(), ['createdAt','email','fullName','role','userId']);
  }
  assert.equal((await page('role=ADMIN')).total, 2);
  assert.equal((await page('q=nguyen&role=STUDENT')).items[0].userId, '1');
  assert.equal((await page('q=student1%40example.test')).total, 1);
  assert.equal((await page('q=%233')).items[0].userId, '3');
  assert.equal((await page('q=%25')).total, 0);
  assert.equal((await page('role=TEACHER&q=student')).total, 0);
  for (const query of ['role=UNKNOWN','role=ADMIN&role=STUDENT','limit=101','page=0','q=' + 'x'.repeat(255)]) {
    assert.equal((await request(admin, 'admin/users?' + query)).code, 400);
  }
});

test('Facility photos: atomic writes, authenticated reads, replacement and removal', async () => {
  const sharp = require('sharp');
  const photo = async color => (await sharp({ create: { width: 512, height: 320, channels: 3, background: color } })
    .jpeg().toBuffer()).toString('base64');
  const payload = { name: 'Photo room', type: 'LAB', location: 'B', capacity: 10, accessPolicy: 'ALL' };
  const invalid = await request(admin, 'admin/facilities', 'POST', { ...payload, photoBase64: '/9j/bad!' });
  assert.equal(invalid.error.code, 'INVALID_PHOTO');
  assert.equal((await rows('SELECT facility_id FROM facilities WHERE name = ?', [payload.name])).length, 0);

  const created = await request(admin, 'admin/facilities', 'POST', { ...payload, photoBase64: await photo('red') });
  assert.equal(created.code, 201);
  const { facilityId, photoVersion } = created.data;
  assert.ok(photoVersion);
  const path = 'facilities/' + facilityId;
  const edit = (body, token = admin) => request(token, 'admin/' + path, 'PATCH', body);
  const get = (version, size = 'cover') => fetch(
    'http://127.0.0.1:' + server.address().port + '/api/' + path + '/photo?version=' + version + '&size=' + size,
    { headers: { Authorization: 'Bearer ' + student } });
  assert.equal((await request(null, path + '/photo')).code, 401);
  assert.equal((await edit({ photoBase64: null }, student)).code, 403);
  const list = (await request(student, 'facilities?sort=name')).data.items;
  assert.equal(list.find(r => r.facilityId === facilityId).photoVersion, photoVersion);
  assert.ok(!JSON.stringify(list).includes('photoBase64'));
  const cover = await get(photoVersion);
  assert.equal(cover.headers.get('content-type'), 'image/jpeg');
  assert.equal((await sharp(Buffer.from(await cover.arrayBuffer())).metadata()).width, 512);
  const thumb = await get(photoVersion, 'thumbnail');
  assert.equal((await sharp(Buffer.from(await thumb.arrayBuffer())).metadata()).width, 200);
  assert.equal((await edit({ capacity: 12 })).data.facility.photoVersion, photoVersion);
  for (const value of ['/9j/AA==', Buffer.alloc(1048577).toString('base64')]) {
    assert.equal((await edit({ capacity: 20, photoBase64: value })).error.code, 'INVALID_PHOTO');
  }
  const unchanged = (await request(teacher, path)).data;
  assert.equal(unchanged.capacity, 12);
  assert.equal(unchanged.photoVersion, photoVersion);
  const next = (await edit({ photoBase64: await photo('blue') })).data.facility.photoVersion;
  assert.notEqual(next, photoVersion);
  assert.equal((await get(photoVersion)).status, 404);
  const pixels = await sharp(Buffer.from(await (await get(next)).arrayBuffer())).raw().toBuffer();
  assert.ok(pixels[2] > 240 && pixels[0] < 10);
  assert.equal((await edit({ photoBase64: null })).data.facility.photoVersion, null);
  assert.equal((await get(next)).status, 404);
});
