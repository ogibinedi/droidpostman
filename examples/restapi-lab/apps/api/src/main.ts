import { serve } from '@hono/node-server';
import { TaskService } from './application/taskService.js';
import { seedIfEmpty } from './infrastructure/seed.js';
import { openDatabase, SqliteTaskRepository } from './infrastructure/sqliteTaskRepository.js';
import { createApp } from './interfaces/app.js';

const port = Number(process.env.PORT ?? 3000);
const dbPath = process.env.DB_PATH ?? 'data.db';
const apiToken = process.env.API_TOKEN || undefined;

const repo = new SqliteTaskRepository(openDatabase(dbPath));
seedIfEmpty(repo);

const app = createApp(new TaskService(repo), { apiToken, log: true });
serve({ fetch: app.fetch, port, hostname: '0.0.0.0' }, (info) => {
  console.log(`API on http://localhost:${info.port}  db=${dbPath}  writeAuth=${apiToken ? 'on' : 'off'}`);
});
