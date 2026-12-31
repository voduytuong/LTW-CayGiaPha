import { api } from '../core/api.js';
import { showToast } from '../core/ui.js';

export const genderNames = { MALE: 'Nam', FEMALE: 'Nữ', OTHER: 'Khác' };

export function element(tag, text, className) {
  const node = document.createElement(tag);
  if (text != null) node.textContent = text;
  if (className) node.className = className;
  return node;
}

export function initials(name) {
  const parts = name.trim().split(/\s+/);
  return (parts.length > 1 ? parts[0][0] : '') + parts.at(-1)[0];
}

export async function familyContext(user, membership) {
  const admin = user.roles?.includes('SYSTEM_ADMIN');
  const familyId =
    membership?.familyId || (admin && new URLSearchParams(location.search).get('familyId'));
  if (!familyId) throw new Error('Vui lòng chọn dòng họ trước khi xem thành viên.');
  const path = '/families/' + encodeURIComponent(familyId);
  const branches = await api.get(path + '/branches');
  const byId = new Map(branches.map((b) => [b.id, b]));
  const head = admin || membership?.familyHead;
  const manager = head || membership?.role === 'BRANCH_ADMIN';
  function manages(id) {
    if (head) return true;
    const seen = new Set();
    while (manager && id && !seen.has(id)) {
      if (id === membership?.branchId) return true;
      seen.add(id);
      id = byId.get(id)?.parentBranchId;
    }
    return false;
  }
  const query = admin ? 'familyId=' + encodeURIComponent(familyId) : '';
  document.querySelector('[data-family]').textContent = membership?.familyName || 'Dòng họ';
  return {
    familyId,
    path,
    branches,
    byId,
    head,
    manager,
    manages,
    owns: (p) => Boolean(p.email && p.email === user.email),
    profileLink: (id) => 'person.html?id=' + encodeURIComponent(id) + (query ? '&' + query : ''),
    listLink: 'persons.html' + (query ? '?' + query : ''),
  };
}

export function reportError(error) {
  showToast(error.message || 'Không thể tải dữ liệu. Vui lòng thử lại.', 'error');
}
