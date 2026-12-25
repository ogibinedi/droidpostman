import { notFound } from '../domain/errors.js';
import type { Task, TaskInput, TaskPage, TaskPatch, TaskQuery, TaskRepository } from '../domain/task.js';

export class TaskService {
  constructor(private readonly repo: TaskRepository) {}

  list(query: TaskQuery): TaskPage {
    return this.repo.list(query);
  }

  get(id: number): Task {
    return this.repo.get(id) ?? (() => { throw notFound('Task'); })();
  }

  create(input: TaskInput): Task {
    return this.repo.create(input);
  }

  replace(id: number, input: TaskInput): Task {
    return this.repo.update(id, input) ?? (() => { throw notFound('Task'); })();
  }

  patch(id: number, patch: TaskPatch): Task {
    return this.repo.update(id, patch) ?? (() => { throw notFound('Task'); })();
  }

  remove(id: number): void {
    if (!this.repo.remove(id)) throw notFound('Task');
  }

  removeMany(ids: number[]): number {
    return this.repo.removeMany(ids);
  }
}
