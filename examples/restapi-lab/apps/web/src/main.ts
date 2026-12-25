import 'bootstrap/dist/css/bootstrap.min.css';
import { api, ApiError } from './api';
import type { ListQuery, Task, TaskInput } from './types';
import { $, debounce } from './ui/dom';
import { TaskForm } from './ui/taskForm';
import { renderTaskList } from './ui/taskList';
import { toast } from './ui/toast';

const PAGE_SIZE = 10;
const query: ListQuery = { q: '', status: '', limit: PAGE_SIZE, offset: 0 };
let total = 0;

function fail(e: unknown): void {
  toast(e instanceof ApiError ? e.message : 'Something went wrong', 'danger');
}

async function refresh(manual = false): Promise<void> {
  const btn = $<HTMLButtonElement>('#btn-refresh');
  const icon = btn.querySelector('i');
  btn.disabled = true;
  icon?.classList.add('fa-spin');
  try {
    const res = await api.list(query);
    total = res.meta.total;
    renderTaskList(res.data, { edit: (t) => form.open(t), complete, remove });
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

async function remove(task: Task): Promise<void> {
  if (!window.confirm(`Delete "${task.title}"?`)) return;
  try {
    await api.remove(task.id);
    if (query.offset > 0 && query.offset >= total - 1) query.offset = Math.max(0, query.offset - query.limit);
    toast('Task deleted');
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
  Object.assign(query, patch, { offset: 0 });
  void refresh();
}

$('#btn-new').addEventListener('click', () => form.open());
$('#btn-refresh').addEventListener('click', () => void refresh(true));
$('#btn-prev').addEventListener('click', () => {
  query.offset = Math.max(0, query.offset - query.limit);
  void refresh();
});
$('#btn-next').addEventListener('click', () => {
  query.offset += query.limit;
  void refresh();
});
$<HTMLInputElement>('#f-q').addEventListener('input', debounce((e: Event) => setFilter({ q: (e.target as HTMLInputElement).value.trim() }), 300));
$<HTMLSelectElement>('#f-status').addEventListener('change', (e) => setFilter({ status: (e.target as HTMLSelectElement).value }));

void refresh();
