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
  move(index: number, delta: -1 | 1): void;
  toggleSelect(id: number, checked: boolean): void;
  toggleSelectAll(checked: boolean): void;
}

export function renderTaskList(
  tasks: Task[],
  offset: number,
  selected: Set<number>,
  actions: RowActions,
): void {
  const host = $('#list');
  if (tasks.length === 0) {
    host.innerHTML = `<div class="text-center text-body-secondary py-5"><i class="fa-regular fa-folder-open fa-2x mb-2"></i><div>No tasks found</div></div>`;
    return;
  }
  const allSelected = tasks.every((t) => selected.has(t.id));
  host.innerHTML = `<table class="table table-hover align-middle mb-0">
    <thead class="table-light"><tr>
      <th style="width:2.5rem"><input class="form-check-input" type="checkbox" id="chk-all" aria-label="Select all" ${allSelected ? 'checked' : ''} /></th>
      <th style="width:3rem">No</th>
      <th>Task</th>
      <th>Order</th>
      <th>Status</th>
      <th class="d-none d-sm-table-cell">Priority</th>
      <th class="text-end">Actions</th>
    </tr></thead>
    <tbody>${tasks.map((t, i) => row(t, offset + i + 1, i, tasks.length, selected.has(t.id))).join('')}</tbody></table>`;

  const chkAll = host.querySelector<HTMLInputElement>('#chk-all');
  chkAll?.addEventListener('change', () => actions.toggleSelectAll(chkAll.checked));

  host.querySelectorAll<HTMLInputElement>('input[data-sel]').forEach((chk) => {
    chk.addEventListener('change', () => actions.toggleSelect(Number(chk.dataset.sel), chk.checked));
  });

  const byId = new Map(tasks.map((t) => [String(t.id), t]));
  host.querySelectorAll<HTMLButtonElement>('button[data-act]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const act = btn.dataset.act;
      if (act === 'up' || act === 'down') {
        actions.move(Number(btn.dataset.idx), act === 'up' ? -1 : 1);
        return;
      }
      const task = byId.get(btn.dataset.id ?? '');
      if (task) actions[act as 'edit' | 'complete' | 'remove'](task);
    });
  });
}

function row(t: Task, num: number, idx: number, totalRows: number, isChecked: boolean): string {
  const s = STATUS[t.status];
  const done = t.status === 'done';
  return `<tr class="${isChecked ? 'table-primary' : ''}">
    <td><input class="form-check-input" type="checkbox" data-sel="${t.id}" aria-label="Select task" ${isChecked ? 'checked' : ''} /></td>
    <td class="text-body-secondary fw-semibold">${num}</td>
    <td><div class="fw-semibold${done ? ' text-decoration-line-through text-body-secondary' : ''}">${esc(t.title)}</div>
      ${t.description ? `<small class="text-body-secondary">${esc(t.description)}</small>` : ''}</td>
    <td class="text-nowrap">
      <div class="btn-group btn-group-sm" role="group" aria-label="Reorder">
        <button class="btn btn-outline-secondary" data-act="up" data-idx="${idx}" title="Move up" ${idx === 0 ? 'disabled' : ''}><i class="fa-solid fa-arrow-up"></i></button>
        <span class="btn btn-light disabled text-body fw-semibold px-2">${t.sortOrder}</span>
        <button class="btn btn-outline-secondary" data-act="down" data-idx="${idx}" title="Move down" ${idx === totalRows - 1 ? 'disabled' : ''}><i class="fa-solid fa-arrow-down"></i></button>
      </div>
    </td>
    <td><span class="badge ${s.cls}">${s.label}</span></td>
    <td class="d-none d-sm-table-cell ${PRIORITY_CLS[t.priority] ?? ''}"><i class="fa-solid fa-flag me-1"></i>${PRIORITY[t.priority] ?? t.priority}</td>
    <td class="text-end text-nowrap">
      <button class="btn btn-sm btn-outline-success" data-act="complete" data-id="${t.id}" title="Mark done" ${done ? 'disabled' : ''}><i class="fa-solid fa-check"></i></button>
      <button class="btn btn-sm btn-outline-primary" data-act="edit" data-id="${t.id}" title="Edit"><i class="fa-solid fa-pen"></i></button>
      <button class="btn btn-sm btn-outline-danger" data-act="remove" data-id="${t.id}" title="Delete"><i class="fa-solid fa-trash"></i></button>
    </td></tr>`;
}
