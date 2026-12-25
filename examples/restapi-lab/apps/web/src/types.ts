export type TaskStatus = 'todo' | 'doing' | 'done';
export type SortDir = 'asc' | 'desc';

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

export interface ListQuery {
  q: string;
  status: string;
  dir: SortDir;
  limit: number;
  offset: number;
}

export interface ListResult {
  data: Task[];
  meta: { total: number; limit: number; offset: number };
}
