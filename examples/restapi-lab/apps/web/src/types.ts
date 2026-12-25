export type TaskStatus = 'todo' | 'doing' | 'done';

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

export interface ListQuery {
  q: string;
  status: string;
  limit: number;
  offset: number;
}

export interface ListResult {
  data: Task[];
  meta: { total: number; limit: number; offset: number };
}
