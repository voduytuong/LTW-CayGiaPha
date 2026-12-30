/**
 * Chặn trang theo đăng nhập, dòng họ và vai trò (FR-08). Gọi ở đầu tệp JS của trang:
 *
 *   import { requireMember } from '../core/guard.js';
 *
 *   const { user, membership } = await requireMember();
 *   // membership: { status, familyId, familyName, branchId, branchName, role, familyHead, rejectReason }
 *
 * Không đủ điều kiện thì chuyển sang trang phù hợp và mã phía sau không chạy. Máy chủ lỗi hoặc mất mạng thì ném
 * ApiError như mọi lời gọi API. Đây chỉ là phần giao diện, quyền thật do máy chủ kiểm tra ở từng API.
 *
 * Quản trị viên qua được mọi hàm nhưng không thuộc dòng họ nào: membership là null (SRS-07).
 */

import { api } from './api.js';
import { getUser, goToLogin, isLoggedIn, returnPath } from './auth.js';

const FORBIDDEN_PAGE = '/403.html';

/** Chỉ cần đăng nhập, ví dụ hồ sơ cá nhân, gia nhập dòng họ. */
export async function requireLogin() {
  const user = getUser();
  if (!user) {
    goToLogin();
    return stop();
  }
  followOtherTabs(user);
  return { user };
}

/** Đã được duyệt vào dòng họ. */
export function requireMember() {
  return requireRole(() => true);
}

/** Trưởng họ hoặc Trưởng chi. Trưởng chi chỉ quản lý chi của mình và các chi con. */
export function requireManager() {
  return requireRole((membership) => membership.role === 'BRANCH_ADMIN');
}

/** Trưởng họ. */
export function requireFamilyAdmin() {
  return requireRole((membership) => membership.familyHead);
}

/** Quản trị viên hệ thống, dùng cho các trang trong admin/. */
export async function requireSystemAdmin() {
  const { user } = await requireLogin();
  return isSystemAdmin(user) ? { user, membership: null } : leaveTo(FORBIDDEN_PAGE);
}

/** Mở trang cần quay lại, không có thì trang chính của người đang đăng nhập. */
export async function openFirstPage() {
  const path = returnPath(new URLSearchParams(location.search)) ?? (await findHomePath());
  if (path) {
    location.replace(path);
  }
}

/** Null khi phiên vừa hết hạn: api.js đang chuyển về trang đăng nhập. */
async function findHomePath() {
  try {
    return await homePath();
  } catch {
    return isLoggedIn() ? '/dashboard.html' : null;
  }
}

/** Trang chính của người đang đăng nhập. */
export async function homePath() {
  if (isSystemAdmin(getUser())) {
    return '/admin/users.html';
  }
  return pageBeforeJoining(await loadMembership()) ?? '/dashboard.html';
}

async function requireRole(isAllowed) {
  const { user } = await requireLogin();
  if (isSystemAdmin(user)) {
    return { user, membership: null };
  }
  const membership = await loadMembership();
  const otherPage = pageBeforeJoining(membership);
  if (otherPage) {
    return leaveTo(otherPage);
  }
  return isAllowed(membership) ? { user, membership } : leaveTo(FORBIDDEN_PAGE);
}

/** Tên vai trò để hiện trên trang. */
export function roleName(membership) {
  if (membership.role !== 'BRANCH_ADMIN') {
    return 'Thành viên';
  }
  return membership.familyHead ? 'Trưởng họ' : 'Trưởng chi';
}

function loadMembership() {
  return api.get('/users/me/membership');
}

/** Trang dành cho người chưa vào dòng họ; null khi đã được duyệt. */
function pageBeforeJoining(membership) {
  switch (membership?.status) {
    case 'APPROVED':
      return null;
    case 'PENDING':
    case 'REJECTED':
      return '/pending.html';
    default:
      return '/join-family.html';
  }
}

function isSystemAdmin(user) {
  return user?.roles.includes('SYSTEM_ADMIN') ?? false;
}

/** Đăng xuất hoặc đổi tài khoản ở thẻ khác thì thẻ này không giữ lại dữ liệu của người cũ. */
function followOtherTabs(user) {
  window.addEventListener('storage', () => {
    if (!isLoggedIn()) {
      goToLogin();
    } else if (getUser()?.id !== user.id) {
      location.reload();
    }
  });
}

function leaveTo(path) {
  location.replace(path);
  return stop();
}

/** Promise không bao giờ xong, để mã của trang dừng lại trong lúc trình duyệt chuyển trang. */
function stop() {
  return new Promise(() => {});
}
