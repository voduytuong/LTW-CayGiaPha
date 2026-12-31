import { api } from '../core/api.js';
import { requireLogin } from '../core/guard.js';
import { renderPublicLayout } from '../core/layout.js';

const status = document.querySelector('#status');

function handle(selector, send) {
  const form = document.querySelector(selector);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const button = form.querySelector('button');
    const errors = [...form.querySelectorAll('.error')];
    status.textContent = '';
    for (const el of errors) el.textContent = '';
    button.disabled = true;
    try {
      await send(form.elements);
    } catch (error) {
      let shown = false;
      for (const el of errors) {
        const message = error.details?.[el.dataset.for];
        if (message) {
          el.textContent = message;
          shown = true;
        }
      }
      // Lỗi không gắn với ô nào thì hiện dưới ô đầu của biểu mẫu.
      if (!shown) errors[0].textContent = error.message;
    } finally {
      button.disabled = false;
    }
  });
}

await requireLogin();
renderPublicLayout(); // chưa có dòng họ nên không có thanh bên, vẫn cần chỗ đăng xuất
document.querySelector('[name=joinCode]').value =
  new URLSearchParams(location.search).get('joinCode') ?? '';

handle('#create', async ({ name, description }) => {
  await api.post('/families', { name: name.value.trim(), description: description.value });
  location.assign('family.html');
});
