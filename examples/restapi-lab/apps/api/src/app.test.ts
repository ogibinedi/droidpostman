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
