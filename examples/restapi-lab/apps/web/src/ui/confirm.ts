import { Modal } from 'bootstrap';
import { $ } from './dom';

let instance: Modal | null = null;

export function confirmDialog(title: string, message: string, confirmLabel = 'Delete'): Promise<boolean> {
  const el = $('#confirm-modal');
  instance ??= new Modal(el);
  const modal = instance;
  const okBtn = $<HTMLButtonElement>('#confirm-ok');
  $('#confirm-title').innerHTML = `<i class="fa-solid fa-triangle-exclamation text-danger me-2"></i>`;
  $('#confirm-title').append(document.createTextNode(title));
  $('#confirm-message').textContent = message;
  okBtn.textContent = confirmLabel;

  return new Promise((resolve) => {
    let decided = false;
    const onOk = () => {
      decided = true;
      modal.hide();
      resolve(true);
    };
    const onHidden = () => {
      okBtn.removeEventListener('click', onOk);
      if (!decided) resolve(false);
    };
    okBtn.addEventListener('click', onOk, { once: true });
    el.addEventListener('hidden.bs.modal', onHidden, { once: true });
    modal.show();
  });
}
