import { DatabaseSync, type SQLInputValue } from 'node:sqlite';
import type { Task, TaskInput, TaskPage, TaskPatch, TaskQuery, TaskRepository, TaskStatus } from '../domain/task.js';

interface Row {
  id: number;
  title: string;
  description: string;
  status: string;
  priority: number;
  sort_order: number;
  created_at: string;
  updated_at: string;
}

const toTask = (r: Row): Task => ({
  id: r.id,
  title: r.title,
  description: r.description,
  status: r.status as TaskStatus,
  priority: r.priority,
  sortOrder: r.sort_order,
  createdAt: r.created_at,
  updatedAt: r.updated_at,
});

const COLUMNS: Record<keyof TaskInput, string> = {
  title: 'title',
  description: 'description',
  status: 'status',
  priority: 'priority',
  sortOrder: 'sort_order',
};

export function openDatabase(path: string): DatabaseSync {
  const db = new DatabaseSync(path);
  db.exec(`
    PRAGMA journal_mode = WAL;
    CREATE TABLE IF NOT EXISTS tasks (
      id          INTEGER PRIMARY KEY AUTOINCREMENT,
      title       TEXT    NOT NULL,
      description TEXT    NOT NULL DEFAULT '',
      status      TEXT    NOT NULL DEFAULT 'todo' CHECK (status IN ('todo','doing','done')),
      priority    INTEGER NOT NULL DEFAULT 2 CHECK (priority BETWEEN 1 AND 3),
      sort_order  INTEGER NOT NULL DEFAULT 0,
      created_at  TEXT    NOT NULL,
      updated_at  TEXT    NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_tasks_status ON tasks(status);
  `);
  // Migrate existing databases created before sort_order existed.
  const cols = db.prepare('PRAGMA table_info(tasks)').all() as Array<{ name: string }>;
  if (!cols.some((c) => c.name === 'sort_order')) {
    db.exec(`
      ALTER TABLE tasks ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0;
      UPDATE tasks SET sort_order = id;
    `);
  }
  db.exec('CREATE INDEX IF NOT EXISTS idx_tasks_sort_order ON tasks(sort_order);');
  return db;
}

export class SqliteTaskRepository implements TaskRepository {
  constructor(private readonly db: DatabaseSync) {}

  list(query: TaskQuery): TaskPage {
    const where: string[] = [];
    const params: SQLInputValue[] = [];
    if (query.q) {
      where.push('(title LIKE ? OR description LIKE ?)');
      const like = `%${query.q}%`;
      params.push(like, like);
    }
    if (query.status) {
      where.push('status = ?');
      params.push(query.status);
    }
    const clause = where.length ? `WHERE ${where.join(' AND ')}` : '';
    const direction = query.dir === 'desc' ? 'DESC' : 'ASC';
    const total = (this.db.prepare(`SELECT COUNT(*) AS n FROM tasks ${clause}`).get(...params) as { n: number }).n;
    const rows = this.db
      .prepare(`SELECT * FROM tasks ${clause} ORDER BY sort_order ${direction}, id ${direction} LIMIT ? OFFSET ?`)
      .all(...params, query.limit, query.offset) as unknown as Row[];
    return { items: rows.map(toTask), total };
  }

  get(id: number): Task | null {
    const row = this.db.prepare('SELECT * FROM tasks WHERE id = ?').get(id) as Row | undefined;
    return row ? toTask(row) : null;
  }

  create(input: TaskInput): Task {
    const now = new Date().toISOString();
    const sortOrder =
      input.sortOrder !== undefined
        ? input.sortOrder
        : ((this.db.prepare('SELECT COALESCE(MAX(sort_order), 0) AS m FROM tasks').get() as { m: number }).m + 1);
    const res = this.db
      .prepare(
        'INSERT INTO tasks (title, description, status, priority, sort_order, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)',
      )
      .run(input.title, input.description, input.status, input.priority, sortOrder, now, now);
    return this.get(Number(res.lastInsertRowid))!;
  }

  update(id: number, patch: TaskPatch): Task | null {
    const sets: string[] = [];
    const params: SQLInputValue[] = [];
    for (const key of Object.keys(COLUMNS) as (keyof TaskInput)[]) {
      const value = patch[key];
      if (value !== undefined) {
        sets.push(`${COLUMNS[key]} = ?`);
        params.push(value);
      }
    }
    sets.push('updated_at = ?');
    params.push(new Date().toISOString(), id);
    const res = this.db.prepare(`UPDATE tasks SET ${sets.join(', ')} WHERE id = ?`).run(...params);
    return res.changes ? this.get(id) : null;
  }

  remove(id: number): boolean {
    return this.db.prepare('DELETE FROM tasks WHERE id = ?').run(id).changes > 0;
  }

  removeMany(ids: number[]): number {
    if (ids.length === 0) return 0;
    const placeholders = ids.map(() => '?').join(', ');
    this.db.exec('BEGIN');
    try {
      const res = this.db.prepare(`DELETE FROM tasks WHERE id IN (${placeholders})`).run(...ids);
      this.db.exec('COMMIT');
      return Number(res.changes);
    } catch (e) {
      this.db.exec('ROLLBACK');
      throw e;
    }
  }

  count(): number {
    return (this.db.prepare('SELECT COUNT(*) AS n FROM tasks').get() as { n: number }).n;
  }
}
