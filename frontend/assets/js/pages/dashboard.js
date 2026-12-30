import { roleName } from '../core/guard.js';
import { initMemberLayout } from '../core/layout.js';

const status = document.getElementById('status');

init();

async function init() {
  let membership;
  try {
    ({ membership } = await initMemberLayout());
  } catch (error) {
    status.textContent = error.message;
    return;
  }

  if (!membership) {
    status.textContent = 'Quản trị viên không thuộc dòng họ nào. Hãy dùng các trang quản trị.';
    return;
  }

  status.hidden = true;
  document.getElementById('content').hidden = false;
  document.getElementById('familyName').textContent = membership.familyName;
  document.getElementById('role').textContent = roleName(membership);
  document.getElementById('branchName').textContent = membership.familyHead
    ? 'Cả họ'
    : (membership.branchName ?? 'Chưa gắn chi');
  document.getElementById('manageLink').hidden = membership.role !== 'BRANCH_ADMIN';
}
