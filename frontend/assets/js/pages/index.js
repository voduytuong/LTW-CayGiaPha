/** Trang chủ: khách thấy phần giới thiệu, người đã đăng nhập thấy lối vào dòng họ của mình. */

import { api } from '../core/api.js';
import { getUser } from '../core/auth.js';
import { roleName } from '../core/guard.js';
import { renderPublicLayout } from '../core/layout.js';

const summary = document.getElementById('summary');
const actions = document.getElementById('memberActions');
const user = getUser();

renderPublicLayout();
if (user) {
  showMember();
} else {
  setUpCodeForm();
}

/** Giữ mã trên địa chỉ trang đăng ký; auth-form.js chuyển tiếp mã tới trang gia nhập dòng họ. */
function setUpCodeForm() {
  const toggle = document.getElementById('codeToggle');
  const form = document.getElementById('codeForm');
  const error = document.getElementById('codeError');

  form.noValidate = true;
  toggle.addEventListener('click', () => {
    form.hidden = !form.hidden;
    toggle.setAttribute('aria-expanded', String(!form.hidden));
    if (!form.hidden) {
      form.joinCode.focus();
    }
  });
  form.addEventListener('submit', (event) => {
    event.preventDefault();
    const joinCode = form.joinCode.value.trim();
    error.textContent = joinCode ? '' : 'Bạn chưa nhập mã';
    error.hidden = Boolean(joinCode);
    form.joinCode.setAttribute('aria-invalid', String(!joinCode));
    if (joinCode) {
      location.href = `/register.html?${new URLSearchParams({ joinCode })}`;
    } else {
      form.joinCode.focus();
    }
  });
}

function showMember() {
  document.getElementById('guest').hidden = true;
  document.getElementById('member').hidden = false;
  document.getElementById('greeting').textContent = `Chào ${user.fullName}`;

  if (user.roles.includes('SYSTEM_ADMIN')) {
    summary.textContent = 'Bạn là Quản trị viên hệ thống, không thuộc dòng họ nào.';
    actions.append(actionLink('Vào trang quản trị', '/admin/users.html', 'btn-primary'));
    return;
  }
  loadMembership();
}

async function loadMembership() {
  summary.textContent = 'Đang tải thông tin dòng họ…';
  actions.replaceChildren();
  try {
    showMembership(await api.get('/users/me/membership'));
  } catch (error) {
    summary.textContent = error.message;
    const retry = document.createElement('button');
    retry.type = 'button';
    retry.className = 'btn btn-outline';
    retry.textContent = 'Thử lại';
    retry.addEventListener('click', loadMembership);
    actions.append(retry);
  }
}

function showMembership(membership) {
  switch (membership?.status) {
    case 'APPROVED':
      summary.textContent = `Bạn là ${roleName(membership)} của ${membership.familyName}.`;
      actions.append(
        actionLink('Mở cây gia phả', '/tree.html', 'btn-primary'),
        actionLink('Vào bảng điều khiển', '/dashboard.html', 'btn-outline'),
      );
      break;
    case 'PENDING':
      summary.textContent = `Yêu cầu gia nhập ${membership.familyName} đang chờ duyệt.`;
      actions.append(actionLink('Xem trạng thái yêu cầu', '/pending.html', 'btn-primary'));
      break;
    case 'REJECTED':
      summary.textContent = `Yêu cầu gia nhập ${membership.familyName} bị từ chối.`;
      actions.append(actionLink('Xem lý do', '/pending.html', 'btn-primary'));
      break;
    default:
      summary.textContent = 'Bạn chưa thuộc dòng họ nào. Hãy chọn một cách để bắt đầu.';
      document.getElementById('joinChoices').hidden = false;
  }
}

function actionLink(label, href, style) {
  const link = document.createElement('a');
  link.className = `btn ${style}`;
  link.href = href;
  link.textContent = label;
  return link;
}
