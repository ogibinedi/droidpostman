export const TASK_STATUSES = ['todo', 'doing', 'done'] as const;
export type TaskStatus = (typeof TASK_STATUSES)[number];

export const SORT_DIRS = ['asc', 'desc'] as const;
export type SortDir = (typeof SORT_DIRS)[number];

export interface Task {
  id: number;
  title: string;
  description: string;
  status: TaskStatus;
  priority: number;
  sortOrder: number;
  createdAt: string;
  updatedAt: string;
}

export interface TaskInput {
  title: string;
  description: string;
  status: TaskStatus;
  priority: number;
  sortOrder?: number;
}

export type TaskPatch = Partial<TaskInput>;

export interface TaskQuery {
  q?: string;
  status?: TaskStatus;
  dir: SortDir;
  limit: number;
  offset: number;
}

export interface TaskPage {
  items: Task[];
  total: number;
}

export interface TaskRepository {
  list(query: TaskQuery): TaskPage;
  get(id: number): Task | null;
  create(input: TaskInput): Task;
  update(id: number, patch: TaskPatch): Task | null;
  remove(id: number): boolean;
  removeMany(ids: number[]): number;
  count(): number;
}
