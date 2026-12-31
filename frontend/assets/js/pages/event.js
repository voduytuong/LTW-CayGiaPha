import { api } from '../core/api.js';
import { initMemberLayout } from '../core/layout.js';
import { showConfirm, showToast } from '../core/ui.js';
import { canEdit, describeEvent, initEventForm, loadBranches } from './event-common.js';

const session = await initMemberLayout();
const branches = await loadBranches(session.membership);
const id = new URLSearchParams(location.search).get('id');
const path = `/events/${encodeURIComponent(id)}`;
const $ = (selector) => document.querySelector(selector);
let current;

function render(event) {
  current = event;
  $('#title').textContent = event.title;
  $('#meta').textContent = describeEvent(event, branches);
  $('#creator').textContent = event.createdByName ? `Người tạo: ${event.createdByName}` : '';
  $('#description').textContent = event.description ?? '';
  const editable = canEdit(event, session, branches);
  $('#edit').hidden = !editable;
  $('#remove').hidden = !editable;
  $('#detail').hidden = false;
}

const openForm = initEventForm($('#dialog'), {
  membership: session.membership,
  branches,
  save: async (data) => {
    render(await api.put(path, data));
    showToast('Đã lưu thay đổi');
  },
});

$('#edit').addEventListener('click', () => openForm(current));

$('#remove').addEventListener('click', async () => {
  const accepted = await showConfirm(
    'Sự kiện sẽ bị xóa khỏi danh sách.',
    'Xóa sự kiện?',
    'Xóa sự kiện',
  );
  if (!accepted) return;
  $('#remove').disabled = true;
  try {
    await api.delete(path);
    location.href = 'events.html';
  } catch (error) {
    $('#remove').disabled = false;
    $('#notice').textContent = error.message;
  }
});

if (id) {
  api.get(path).then(render, (error) => ($('#notice').textContent = error.message));
} else {
  $('#notice').textContent = 'Thiếu mã sự kiện.';
}
