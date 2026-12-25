import 'bootstrap/dist/css/bootstrap.min.css';
import { api, ApiError } from './api';
import type { ListQuery, SortDir, Task, TaskInput } from './types';
import { confirmDialog } from './ui/confirm';
import { $, debounce } from './ui/dom';
import { TaskForm } from './ui/taskForm';
import { renderTaskList } from './ui/taskList';
import { toast } from './ui/toast';

const PAGE_SIZE = 10;
const query: ListQuery = { q: '', status: '', dir: 'asc', limit: PAGE_SIZE, offset: 0 };
const selected = new Set<number>();
let currentTasks: Task[] = [];
let total = 0;

function fail(e: unknown): void {
  toast(e instanceof ApiError ? e.message : 'Something went wrong', 'danger');
}

function updateBulkBar(): void {
  const bar = $('#bulk-bar');
  const count = selected.size;
  $('#bulk-count').textContent = String(count);
  bar.classList.toggle('d-none', count === 0);
  bar.classList.toggle('d-flex', count > 0);
}

function rerender(): void {
  renderTaskList(currentTasks, query.offset, selected, {
    edit: (t) => form.open(t),
    complete,
    remove,
    move,
    toggleSelect(id, checked) {
      if (checked) selected.add(id);
      else selected.delete(id);
      updateBulkBar();
      rerender();
    },
    toggleSelectAll(checked) {
      for (const t of currentTasks) {
        if (checked) selected.add(t.id);
        else selected.delete(t.id);
      }
      updateBulkBar();
      rerender();
    },
  });
}

async function refresh(manual = false): Promise<void> {
  const btn = $<HTMLButtonElement>('#btn-refresh');
  const icon = btn.querySelector('i');
  btn.disabled = true;
  icon?.classList.add('fa-spin');
  try {
    const res = await api.list(query);
    total = res.meta.total;
    currentTasks = res.data;
    const visibleIds = new Set(currentTasks.map((t) => t.id));
    for (const id of [...selected]) {
      if (!visibleIds.has(id)) selected.delete(id);
    }
    updateBulkBar();
    rerender();
    const from = total === 0 ? 0 : query.offset + 1;
    $('#summary').textContent = `${from}–${query.offset + res.data.length} of ${total}`;
    $<HTMLButtonElement>('#btn-prev').disabled = query.offset === 0;
    $<HTMLButtonElement>('#btn-next').disabled = query.offset + query.limit >= total;
    if (manual) toast(`Refreshed, ${total} task${total === 1 ? '' : 's'}`);
  } catch (e) {
    fail(e);
  } finally {
    btn.disabled = false;
    icon?.classList.remove('fa-spin');
  }
}

async function save(id: number | null, input: TaskInput): Promise<void> {
  if (id === null) await api.create(input);
  else await api.replace(id, input);
  toast(id === null ? 'Task created' : 'Task updated');
  await refresh();
}

async function complete(task: Task): Promise<void> {
  try {
    await api.patch(task.id, { status: 'done' });
    toast(`"${task.title}" marked done`);
    await refresh();
  } catch (e) {
    fail(e);
  }
}

async function move(index: number, delta: -1 | 1): Promise<void> {
  const a = currentTasks[index];
  const b = currentTasks[index + delta];
  if (!a || !b) return;
  try {
    let orderA = b.sortOrder;
    let orderB = a.sortOrder;
    if (orderA === orderB) {
      const step = query.dir === 'asc' ? delta : -delta;
      orderA = a.sortOrder + step;
      orderB = a.sortOrder;
    }
    await Promise.all([
      api.patch(a.id, { sortOrder: orderA }),
      api.patch(b.id, { sortOrder: orderB }),
    ]);
    await refresh();
  } catch (e) {
    fail(e);
  }
}

async function remove(task: Task): Promise<void> {
  const ok = await confirmDialog('Delete task', `Delete "${task.title}"? This action cannot be undone.`);
  if (!ok) return;
  try {
    await api.remove(task.id);
    selected.delete(task.id);
    if (query.offset > 0 && query.offset >= total - 1) query.offset = Math.max(0, query.offset - query.limit);
    toast('Task deleted');
    await refresh();
  } catch (e) {
    fail(e);
  }
}

async function removeSelected(): Promise<void> {
  const ids = [...selected];
  if (ids.length === 0) return;
  const ok = await confirmDialog(
    'Delete selected tasks',
    `Delete ${ids.length} selected task${ids.length === 1 ? '' : 's'}? This action cannot be undone.`,
    `Delete (${ids.length})`,
  );
  if (!ok) return;
  try {
    const res = await api.removeMany(ids);
    selected.clear();
    if (query.offset > 0 && query.offset >= total - res.data.deleted) {
      query.offset = Math.max(0, query.offset - query.limit);
    }
    toast(`Deleted ${res.data.deleted} task${res.data.deleted === 1 ? '' : 's'}`);
    await refresh();
  } catch (e) {
    fail(e);
  }
}

const form = new TaskForm(async (id, input) => {
  try {
    await save(id, input);
  } catch (e) {
    if (e instanceof ApiError && Object.keys(e.details).length) throw e;
    fail(e);
  }
});

function setFilter(patch: Partial<ListQuery>): void {
  selected.clear();
  Object.assign(query, patch, { offset: 0 });
  void refresh();
}

$('#btn-new').addEventListener('click', () => form.open());
$('#btn-refresh').addEventListener('click', () => void refresh(true));
$('#btn-bulk-clear').addEventListener('click', () => {
  selected.clear();
  updateBulkBar();
  rerender();
});
$('#btn-bulk-delete').addEventListener('click', () => void removeSelected());
$('#btn-prev').addEventListener('click', () => {
  query.offset = Math.max(0, query.offset - query.limit);
  void refresh();
});
$('#btn-next').addEventListener('click', () => {
  query.offset += query.limit;
  void refresh();
});
$<HTMLInputElement>('#f-q').addEventListener(
  'input',
  debounce((e: Event) => setFilter({ q: (e.target as HTMLInputElement).value.trim() }), 300),
);
$<HTMLSelectElement>('#f-status').addEventListener('change', (e) =>
  setFilter({ status: (e.target as HTMLSelectElement).value }),
);
$<HTMLSelectElement>('#f-dir').addEventListener('change', (e) =>
  setFilter({ dir: (e.target as HTMLSelectElement).value as SortDir }),
);

void refresh();
