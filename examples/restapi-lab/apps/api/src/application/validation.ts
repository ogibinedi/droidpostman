import { validation } from '../domain/errors.js';
import {
  TASK_STATUSES,
  type TaskInput,
  type TaskPatch,
  type TaskQuery,
  type TaskStatus,
} from '../domain/task.js';

const isStatus = (v: unknown): v is TaskStatus => TASK_STATUSES.includes(v as TaskStatus);

function asObject(body: unknown): Record<string, unknown> {
  if (typeof body !== 'object' || body === null || Array.isArray(body)) {
    throw validation({ body: 'Expected a JSON object' });
  }
  return body as Record<string, unknown>;
}

/** Validates the fields that are present. Missing fields are left out. */
function parseFields(body: unknown): TaskPatch {
  const o = asObject(body);
  const errors: Record<string, string> = {};
  const out: TaskPatch = {};

  if (o.title !== undefined) {
    if (typeof o.title !== 'string' || o.title.trim() === '') errors.title = 'Must be a non-empty string';
    else if (o.title.length > 120) errors.title = 'Max 120 characters';
    else out.title = o.title.trim();
  }
  if (o.description !== undefined) {
    if (typeof o.description !== 'string') errors.description = 'Must be a string';
    else if (o.description.length > 2000) errors.description = 'Max 2000 characters';
    else out.description = o.description;
  }
  if (o.status !== undefined) {
    if (!isStatus(o.status)) errors.status = `Must be one of: ${TASK_STATUSES.join(', ')}`;
    else out.status = o.status;
  }
  if (o.priority !== undefined) {
    if (!Number.isInteger(o.priority) || (o.priority as number) < 1 || (o.priority as number) > 3) {
      errors.priority = 'Must be an integer from 1 to 3';
    } else out.priority = o.priority as number;
  }
  if (Object.keys(errors).length) throw validation(errors);
  return out;
}

/** POST / PUT: title is required, the rest default. */
export function parseTaskInput(body: unknown): TaskInput {
  const f = parseFields(body);
  if (f.title === undefined) throw validation({ title: 'Required' });
  return {
    title: f.title,
    description: f.description ?? '',
    status: f.status ?? 'todo',
    priority: f.priority ?? 2,
  };
}

/** PATCH: at least one valid field. */
export function parseTaskPatch(body: unknown): TaskPatch {
  const f = parseFields(body);
  if (Object.keys(f).length === 0) throw validation({ body: 'Provide at least one field to update' });
  return f;
}

export function parseId(raw: string): number {
  const id = Number(raw);
  if (!Number.isInteger(id) || id < 1) throw validation({ id: 'Must be a positive integer' });
  return id;
}

export function parseQuery(params: Record<string, string | undefined>): TaskQuery {
  const errors: Record<string, string> = {};
  const limit = params.limit === undefined ? 20 : Number(params.limit);
  const offset = params.offset === undefined ? 0 : Number(params.offset);
  if (!Number.isInteger(limit) || limit < 1 || limit > 100) errors.limit = 'Integer from 1 to 100';
  if (!Number.isInteger(offset) || offset < 0) errors.offset = 'Integer >= 0';
  if (params.status !== undefined && params.status !== '' && !isStatus(params.status)) {
    errors.status = `Must be one of: ${TASK_STATUSES.join(', ')}`;
  }
  if (Object.keys(errors).length) throw validation(errors);
  const q = params.q?.trim();
  return {
    limit,
    offset,
    ...(q ? { q } : {}),
    ...(params.status ? { status: params.status as TaskStatus } : {}),
  };
}
