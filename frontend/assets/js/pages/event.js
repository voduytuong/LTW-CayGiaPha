import { api } from '../core/api.js';
import { initMemberLayout } from '../core/layout.js';
import { showConfirm, showToast } from '../core/ui.js';
import { formatEventTime, readEventForm, TYPE_NAMES } from './event-common.js';

const { user, membership } = (await initMemberLayout()) ?? {};
const id = new URLSearchParams(location.search).get('id');
const path = `/events/${encodeURIComponent(id)}`;
const $ = (selector) => document.querySelector(selector);
const form = $('#form');
const dialog = $('#dialog');
let current;

function render(event) {
  current = event;
  $('#title').textContent = event.title;
  $('#meta').textContent = [TYPE_NAMES[event.eventType], formatEventTime(event), event.location]
    .filter(Boolean)
    .join(' · ');
  $('#creator').textContent = event.createdByName ? `Người tạo: ${event.createdByName}` : '';
  $('#description').textContent = event.description ?? '';
  // Chỉ để ẩn nút; quyền thật do máy chủ kiểm tra
  const canEdit = event.createdBy === user?.id || !membership || membership.role === 'BRANCH_ADMIN';
  $('#edit').hidden = !canEdit;
  $('#remove').hidden = !canEdit;
  $('#detail').hidden = false;
}

// Đổi giờ UTC sang giá trị cho ô datetime-local theo giờ máy người dùng
function toLocalInput(iso) {
  if (!iso) return '';
  const date = new Date(iso);
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}

$('#edit').addEventListener('click', () => {
  for (const name of ['eventType', 'title', 'location', 'description']) {
    form.elements[name].value = current[name] ?? '';
  }
  form.elements.startAt.value = toLocalInput(current.startAt);
  form.elements.endAt.value = toLocalInput(current.endAt);
  $('#form-error').textContent = '';
  dialog.showModal();
});
$('#close-form').addEventListener('click', () => dialog.close());

form.addEventListener('submit', async (submit) => {
  submit.preventDefault();
  try {
    // Giữ nguyên phạm vi và người được giỗ vì biểu mẫu không có hai ô này
    const { branchId, memorialPersonId } = current;
    render(await api.put(path, { ...readEventForm(form), branchId, memorialPersonId }));
    dialog.close();
    showToast('Đã lưu thay đổi');
  } catch (error) {
    $('#form-error').textContent = Object.values(error.details ?? {})[0] ?? error.message;
  }
});

$('#remove').addEventListener('click', async () => {
  const accepted = await showConfirm(
    'Sự kiện sẽ bị xóa khỏi danh sách.',
    'Xóa sự kiện?',
    'Xóa sự kiện',
  );
  if (!accepted) return;
  try {
    await api.delete(path);
    location.href = 'events.html';
  } catch (error) {
    $('#notice').textContent = error.message;
  }
});

if (id) {
  api.get(path).then(render, (error) => ($('#notice').textContent = error.message));
} else {
  $('#notice').textContent = 'Thiếu mã sự kiện.';
}
