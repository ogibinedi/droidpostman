import { Hono } from 'hono';
import { cors } from 'hono/cors';
import { logger } from 'hono/logger';
import { bearerAuth } from 'hono/bearer-auth';
import { HTTPException } from 'hono/http-exception';
import type { TaskService } from '../application/taskService.js';
import { parseId, parseIds, parseQuery, parseTaskInput, parseTaskPatch } from '../application/validation.js';
import { AppError, validation } from '../domain/errors.js';

export interface AppOptions {
  /** When set, POST/PUT/PATCH/DELETE require `Authorization: Bearer <token>`. */
  apiToken?: string;
  log?: boolean;
}

async function readJson(req: Request): Promise<unknown> {
  try {
    return await req.json();
  } catch {
    throw validation({ body: 'Body must be valid JSON' });
  }
}

export function createApp(service: TaskService, options: AppOptions = {}): Hono {
  const app = new Hono();
  if (options.log) app.use(logger());
  app.use('/api/*', cors());

  if (options.apiToken) {
    const guard = bearerAuth({
      token: options.apiToken,
      noAuthenticationHeader: { message: { error: { code: 'unauthorized', message: 'Missing bearer token' } } },
      invalidAuthenticationHeader: { message: { error: { code: 'unauthorized', message: 'Malformed Authorization header' } } },
      invalidToken: { message: { error: { code: 'unauthorized', message: 'Invalid bearer token' } } },
    });
    app.use('/api/tasks/*', async (c, next) => (c.req.method === 'GET' ? next() : guard(c, next)));
    app.use('/api/tasks', async (c, next) => (c.req.method === 'GET' ? next() : guard(c, next)));
  }

  app.get('/api/health', (c) =>
    c.json({ data: { status: 'ok', time: new Date().toISOString(), authRequiredForWrites: Boolean(options.apiToken) } }),
  );

  app.get('/api/tasks', (c) => {
    const query = parseQuery(c.req.query());
    const { items, total } = service.list(query);
    return c.json({ data: items, meta: { total, limit: query.limit, offset: query.offset } });
  });

  app.get('/api/tasks/:id', (c) => c.json({ data: service.get(parseId(c.req.param('id'))) }));

  app.post('/api/tasks', async (c) => {
    const task = service.create(parseTaskInput(await readJson(c.req.raw)));
    return c.json({ data: task }, 201, { Location: `/api/tasks/${task.id}` });
  });

  app.put('/api/tasks/:id', async (c) => {
    const id = parseId(c.req.param('id'));
    return c.json({ data: service.replace(id, parseTaskInput(await readJson(c.req.raw))) });
  });

  app.patch('/api/tasks/:id', async (c) => {
    const id = parseId(c.req.param('id'));
    return c.json({ data: service.patch(id, parseTaskPatch(await readJson(c.req.raw))) });
  });

  app.delete('/api/tasks/:id', (c) => {
    service.remove(parseId(c.req.param('id')));
    return c.body(null, 204);
  });

  app.post('/api/tasks/bulk-delete', async (c) => {
    const deleted = service.removeMany(parseIds(await readJson(c.req.raw)));
    return c.json({ data: { deleted } });
  });

  app.notFound((c) => c.json({ error: { code: 'not_found', message: `Route ${c.req.method} ${c.req.path} not found` } }, 404));

  app.onError((err, c) => {
    if (err instanceof HTTPException) return err.getResponse();
    if (err instanceof AppError) {
      return c.json({ error: { code: err.code, message: err.message, details: err.details } }, err.status);
    }
    console.error(err);
    return c.json({ error: { code: 'internal_error', message: 'Unexpected error' } }, 500);
  });

  return app;
}
