import assert from 'node:assert/strict';
import { test } from 'node:test';
import { TaskService } from './application/taskService.js';
import { openDatabase, SqliteTaskRepository } from './infrastructure/sqliteTaskRepository.js';
import { createApp } from './interfaces/app.js';

const make = (apiToken?: string) =>
  createApp(new TaskService(new SqliteTaskRepository(openDatabase(':memory:'))), { apiToken });

const json = (body: unknown, method = 'POST') => ({
  method,
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(body),
});

test('CRUD lifecycle', async () => {
  const app = make();
  const created = await app.request('/api/tasks', json({ title: ' Write tests ', priority: 3 }));
  assert.equal(created.status, 201);
  const { data } = (await created.json()) as { data: { id: number; title: string; status: string } };
  assert.equal(data.title, 'Write tests');
  assert.equal(data.status, 'todo');

  const patched = await app.request(`/api/tasks/${data.id}`, json({ status: 'done' }, 'PATCH'));
  assert.equal(((await patched.json()) as { data: { status: string } }).data.status, 'done');

  const list = await app.request('/api/tasks?status=done&q=tests');
  assert.equal(((await list.json()) as { meta: { total: number } }).meta.total, 1);

  assert.equal((await app.request(`/api/tasks/${data.id}`, { method: 'DELETE' })).status, 204);
  assert.equal((await app.request(`/api/tasks/${data.id}`)).status, 404);
});

test('validation errors return 400 with details', async () => {
  const app = make();
  const res = await app.request('/api/tasks', json({ title: '', status: 'nope' }));
  assert.equal(res.status, 400);
  const body = (await res.json()) as { error: { details: Record<string, string> } };
  assert.ok(body.error.details.title);
  assert.ok(body.error.details.status);
  assert.equal((await app.request('/api/tasks', { method: 'POST', body: '{bad' })).status, 400);
});

test('writes need the bearer token when API_TOKEN is set', async () => {
  const app = make('secret');
  assert.equal((await app.request('/api/tasks')).status, 200);
  assert.equal((await app.request('/api/tasks', json({ title: 'x' }))).status, 401);
  const ok = await app.request('/api/tasks', {
    ...json({ title: 'x' }),
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer secret' },
  });
  assert.equal(ok.status, 201);
});

test('sortOrder ordering and bulk delete', async () => {
  const app = make();
  const a = ((await (await app.request('/api/tasks', json({ title: 'First', sortOrder: 10 }))).json()) as { data: { id: number } }).data;
  const b = ((await (await app.request('/api/tasks', json({ title: 'Second', sortOrder: 2 }))).json()) as { data: { id: number } }).data;
  const c = ((await (await app.request('/api/tasks', json({ title: 'Third', sortOrder: 20 }))).json()) as { data: { id: number } }).data;

  const asc = ((await (await app.request('/api/tasks?dir=asc')).json()) as { data: Array<{ title: string }> }).data;
  assert.deepEqual(asc.map((t) => t.title), ['Second', 'First', 'Third']);

  const desc = ((await (await app.request('/api/tasks?dir=desc')).json()) as { data: Array<{ title: string }> }).data;
  assert.deepEqual(desc.map((t) => t.title), ['Third', 'First', 'Second']);

  const del = await app.request('/api/tasks/bulk-delete', json({ ids: [a.id, b.id, 99999] }));
  assert.equal(del.status, 200);
  assert.equal(((await del.json()) as { data: { deleted: number } }).data.deleted, 2);

  const left = ((await (await app.request('/api/tasks')).json()) as { data: Array<{ id: number }> }).data;
  assert.deepEqual(left.map((t) => t.id), [c.id]);

  assert.equal((await app.request('/api/tasks/bulk-delete', json({ ids: [] }))).status, 400);
});
