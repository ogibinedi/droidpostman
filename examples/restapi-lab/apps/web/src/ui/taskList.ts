import type { Task, TaskStatus } from '../types';
import { $, esc } from './dom';

const STATUS: Record<TaskStatus, { label: string; cls: string }> = {
  todo: { label: 'To do', cls: 'text-bg-secondary' },
  doing: { label: 'Doing', cls: 'text-bg-warning' },
  done: { label: 'Done', cls: 'text-bg-success' },
};
const PRIORITY = ['', 'Low', 'Normal', 'High'];
const PRIORITY_CLS = ['', 'text-body-secondary', 'text-primary', 'text-danger'];

export interface RowActions {
  edit(task: Task): void;
  complete(task: Task): void;
  remove(task: Task): void;
}

export function renderTaskList(tasks: Task[], actions: RowActions): void {
  const host = $('#list');
  if (tasks.length === 0) {
    host.innerHTML = `<div class="text-center text-body-secondary py-5"><i class="fa-regular fa-folder-open fa-2x mb-2"></i><div>No tasks found</div></div>`;
    return;
  }
  host.innerHTML = `<table class="table table-hover align-middle mb-0">
    <thead class="table-light"><tr>
      <th>#</th><th>Task</th><th>Status</th><th class="d-none d-sm-table-cell">Priority</th><th class="text-end">Actions</th>
    </tr></thead>
    <tbody>${tasks.map(row).join('')}</tbody></table>`;

  const byId = new Map(tasks.map((t) => [String(t.id), t]));
  host.querySelectorAll<HTMLButtonElement>('button[data-act]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const task = byId.get(btn.dataset.id ?? '');
      if (task) actions[btn.dataset.act as keyof RowActions](task);
    });
  });
}

function row(t: Task): string {
  const s = STATUS[t.status];
  const done = t.status === 'done';
  return `<tr>
    <td class="text-body-secondary">${t.id}</td>
    <td><div class="fw-semibold${done ? ' text-decoration-line-through text-body-secondary' : ''}">${esc(t.title)}</div>
      ${t.description ? `<small class="text-body-secondary">${esc(t.description)}</small>` : ''}</td>
    <td><span class="badge ${s.cls}">${s.label}</span></td>
    <td class="d-none d-sm-table-cell ${PRIORITY_CLS[t.priority] ?? ''}"><i class="fa-solid fa-flag me-1"></i>${PRIORITY[t.priority] ?? t.priority}</td>
    <td class="text-end text-nowrap">
      <button class="btn btn-sm btn-outline-success" data-act="complete" data-id="${t.id}" title="Mark done" ${done ? 'disabled' : ''}><i class="fa-solid fa-check"></i></button>
      <button class="btn btn-sm btn-outline-primary" data-act="edit" data-id="${t.id}" title="Edit"><i class="fa-solid fa-pen"></i></button>
      <button class="btn btn-sm btn-outline-danger" data-act="remove" data-id="${t.id}" title="Delete"><i class="fa-solid fa-trash"></i></button>
    </td></tr>`;
}
