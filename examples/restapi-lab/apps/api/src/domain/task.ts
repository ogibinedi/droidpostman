export const TASK_STATUSES = ['todo', 'doing', 'done'] as const;
export type TaskStatus = (typeof TASK_STATUSES)[number];

export interface Task {
  id: number;
  title: string;
  description: string;
  status: TaskStatus;
  priority: number;
  createdAt: string;
  updatedAt: string;
}

export interface TaskInput {
  title: string;
  description: string;
  status: TaskStatus;
  priority: number;
}

export type TaskPatch = Partial<TaskInput>;

export interface TaskQuery {
  q?: string;
  status?: TaskStatus;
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
  count(): number;
}
