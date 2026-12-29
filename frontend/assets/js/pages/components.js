// Trang xem thử các thành phần dùng chung
import { showToast } from '../core/ui.js';

document.getElementById('openDialog').addEventListener('click', () => {
  document.getElementById('demoDialog').showModal();
});

for (const button of document.querySelectorAll('[data-toast]')) {
  button.addEventListener('click', () => {
    showToast(button.dataset.message, button.dataset.toast);
  });
}
