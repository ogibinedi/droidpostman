import { Modal } from 'bootstrap';
import { ApiError } from '../api';
import type { Task, TaskInput, TaskStatus } from '../types';
import { $ } from './dom';

type Submit = (id: number | null, input: TaskInput) => Promise<void>;

export class TaskForm {
  private readonly form = $<HTMLFormElement>('#task-form');
  private readonly modal = new Modal($('#task-modal'));
  private editingId: number | null = null;

  constructor(private readonly onSubmit: Submit) {
    this.form.addEventListener('submit', (e) => {
      e.preventDefault();
      void this.submit();
    });
  }

  open(task?: Task): void {
    this.editingId = task?.id ?? null;
    $('#task-modal-title').textContent = task ? 'Edit task' : 'New task';
    this.field('title').value = task?.title ?? '';
    this.field('description').value = task?.description ?? '';
    this.field('status').value = task?.status ?? 'todo';
    this.field('priority').value = String(task?.priority ?? 2);
    this.field('sortOrder').value = task ? String(task.sortOrder) : '';
    this.showErrors({});
    this.modal.show();
  }

  private field(name: string): HTMLInputElement {
    return this.form.elements.namedItem(name) as HTMLInputElement;
  }

  private showErrors(details: Record<string, string>): void {
    for (const name of ['title', 'description', 'status', 'priority', 'sortOrder']) {
      const input = this.field(name);
      const msg = details[name];
      input.classList.toggle('is-invalid', Boolean(msg));
      const feedback = input.nextElementSibling;
      if (feedback) feedback.textContent = msg ?? '';
    }
  }

  private async submit(): Promise<void> {
    const rawOrder = this.field('sortOrder').value.trim();
    const input: TaskInput = {
      title: this.field('title').value,
      description: this.field('description').value,
      status: this.field('status').value as TaskStatus,
      priority: Number(this.field('priority').value),
      ...(rawOrder !== '' ? { sortOrder: Number(rawOrder) } : {}),
    };
    try {
      await this.onSubmit(this.editingId, input);
      this.modal.hide();
    } catch (e) {
      if (e instanceof ApiError && Object.keys(e.details).length) this.showErrors(e.details);
      else throw e;
    }
  }
}
