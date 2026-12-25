import { Toast } from 'bootstrap';
import { $, esc } from './dom';

export function toast(message: string, kind: 'success' | 'danger' = 'success'): void {
  const icon = kind === 'success' ? 'fa-circle-check' : 'fa-circle-exclamation';
  const el = document.createElement('div');
  el.className = `toast align-items-center text-bg-${kind} border-0`;
  el.innerHTML = `<div class="d-flex"><div class="toast-body"><i class="fa-solid ${icon} me-2"></i>${esc(message)}</div>
    <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button></div>`;
  $('#toasts').append(el);
  el.addEventListener('hidden.bs.toast', () => el.remove());
  new Toast(el, { delay: 3500 }).show();
}
