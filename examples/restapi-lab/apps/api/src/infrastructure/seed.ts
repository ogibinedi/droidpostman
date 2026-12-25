import type { TaskInput, TaskRepository } from '../domain/task.js';

const SAMPLES: TaskInput[] = [
  { title: 'Test GET list with DroidPostman', description: 'Open /api/tasks and check pagination meta.', status: 'todo', priority: 2 },
  { title: 'Create a task via POST', description: 'JSON body with title, description, status, priority.', status: 'doing', priority: 3 },
  { title: 'Update with PATCH', description: 'Send only the status field.', status: 'todo', priority: 1 },
  { title: 'Delete returns 204', description: 'No body expected.', status: 'done', priority: 1 },
  { title: 'Try an invalid payload', description: 'Empty title should give 400 with details.', status: 'todo', priority: 2 },
];

export function seedIfEmpty(repo: TaskRepository): void {
  if (repo.count() > 0) return;
  for (const s of [...SAMPLES].reverse()) repo.create(s);
}
