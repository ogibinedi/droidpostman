import type { ListQuery, ListResult, Task, TaskInput } from './types';

const BASE: string = import.meta.env.VITE_API_URL ?? '';
const TOKEN: string | undefined = import.meta.env.VITE_API_TOKEN;

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly details: Record<string, string> = {},
  ) {
    super(message);
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body) headers.set('Content-Type', 'application/json');
  if (TOKEN) headers.set('Authorization', `Bearer ${TOKEN}`);

  let res: Response;
  try {
    res = await fetch(BASE + path, { ...init, headers });
  } catch {
    throw new ApiError('Cannot reach the API. Is it running on port 3000?', 0);
  }
  if (res.status === 204) return undefined as T;
  const body = await res.json().catch(() => ({}));
  if (!res.ok) {
    const err = body?.error ?? {};
    throw new ApiError(err.message ?? `HTTP ${res.status}`, res.status, err.details);
  }
  return body as T;
}

const json = (method: string, body: unknown): RequestInit => ({ method, body: JSON.stringify(body) });

export const api = {
  list(q: ListQuery): Promise<ListResult> {
    const params = new URLSearchParams({
      limit: String(q.limit),
      offset: String(q.offset),
      dir: q.dir,
    });
    if (q.q) params.set('q', q.q);
    if (q.status) params.set('status', q.status);
    return request(`/api/tasks?${params}`);
  },
  create: (input: TaskInput) => request<{ data: Task }>('/api/tasks', json('POST', input)),
  replace: (id: number, input: TaskInput) => request<{ data: Task }>(`/api/tasks/${id}`, json('PUT', input)),
  patch: (id: number, patch: Partial<TaskInput>) => request<{ data: Task }>(`/api/tasks/${id}`, json('PATCH', patch)),
  remove: (id: number) => request<void>(`/api/tasks/${id}`, { method: 'DELETE' }),
  removeMany: (ids: number[]) => request<{ data: { deleted: number } }>('/api/tasks/bulk-delete', json('POST', { ids })),
};
