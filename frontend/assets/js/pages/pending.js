import { api } from '../core/api.js';
import { requireLogin } from '../core/guard.js';
import { renderPublicLayout } from '../core/layout.js';
import { showConfirm } from '../core/ui.js';

const $ = (s) => document.querySelector(s);
let requestId;

async function load() {
  $('#status').textContent = '';
  const me = await api.get('/users/me/membership');
  if (me?.status === 'APPROVED') {
    location.replace('index.html');
    return;
  }
  if (me?.status !== 'PENDING' && me?.status !== 'REJECTED') {
    location.replace('join-family.html');
    return;
  }
  requestId = me.requestId;
  const pending = me.status === 'PENDING';
  const target = [me.familyName, me.branchName].filter(Boolean).join(', ');
  $('#title').textContent = pending ? 'Đang chờ duyệt' : 'Yêu cầu bị từ chối';
  $('#detail').textContent = pending
    ? `Yêu cầu gia nhập ${target} đang chờ người quản lý duyệt.`
    : `${target}. Lý do: ${me.rejectReason ?? 'không có'}`;
  $('#cancel').hidden = !pending;
  $('#again').hidden = pending;
}

function showError(error) {
  $('#status').textContent = error.message;
}

$('#reload').addEventListener('click', () => load().catch(showError));
$('#cancel').addEventListener('click', async (e) => {
  if (!(await showConfirm('Hủy yêu cầu gia nhập này?', 'Hủy yêu cầu', 'Hủy yêu cầu'))) return;
  e.target.disabled = true;
  try {
    await api.patch(`/join-requests/${requestId}`, { status: 'CANCELLED' });
    location.replace('join-family.html');
  } catch (error) {
    showError(error);
    e.target.disabled = false;
  }
});

await requireLogin();
renderPublicLayout();
load().catch(showError);
