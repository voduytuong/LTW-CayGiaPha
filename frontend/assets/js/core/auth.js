/**
 * Phiên đăng nhập ở trình duyệt: lưu token, tự làm mới, đăng xuất (FR-02 đến FR-04).
 *
 *   import { getUser, logout } from '../core/auth.js';
 *
 *   getUser();        // { id, email, fullName, roles } hoặc null khi chưa đăng nhập
 *   await logout();   // luôn về trang đăng nhập, kể cả khi mất mạng
 *
 * Trang không cần tự làm mới token: api.js gọi refreshSession() khi access token hết hạn rồi gửi lại yêu cầu.
 * Muốn chặn trang theo đăng nhập, dòng họ, vai trò thì dùng guard.js.
 */

// api.js cũng gọi lại tệp này. Hai bên chỉ dùng nhau bên trong hàm nên thứ tự nạp không quan trọng.
import { ACCESS_TOKEN_KEY, api } from './api.js';

const REFRESH_TOKEN_KEY = 'giapha.refreshToken';
const USER_KEY = 'giapha.user';
const LOGIN_PAGE = '/login.html';
const PAGES_BEFORE_LOGIN = [LOGIN_PAGE, '/register.html', '/reset-password.html'];
const JOIN_PAGE = '/join-family.html';
const PAGES_BEFORE_JOINING = [JOIN_PAGE, '/pending.html'];

export async function login(email, password) {
  const { user, ...tokens } = await api.post('/auth/login', { email, password });
  localStorage.setItem(USER_KEY, JSON.stringify(user));
  saveTokens(tokens);
  return user;
}

/** Thu hồi phiên của thiết bị này. Máy chủ lỗi hay mất mạng thì vẫn xóa token và về trang đăng nhập. */
export async function logout() {
  try {
    await api.delete('/auth/sessions/current');
  } catch {
    // Không báo lỗi: với người dùng thì họ đã đăng xuất, refresh token còn lại tự hết hạn.
  }
  clearSession();
  location.replace(LOGIN_PAGE);
}

export function isLoggedIn() {
  return getUser() !== null;
}

/** Chỉ để hiển thị và chọn trang. Quyền thật do máy chủ kiểm tra ở từng API. */
export function getUser() {
  try {
    return localStorage.getItem(ACCESS_TOKEN_KEY) && JSON.parse(localStorage.getItem(USER_KEY));
  } catch {
    return null;
  }
}

/** Ghi lại tên, vai trò mới nhất vừa đọc từ máy chủ, để thanh trên và menu hiện đúng. */
export function updateUser(changes) {
  const user = getUser();
  if (user) {
    localStorage.setItem(USER_KEY, JSON.stringify({ ...user, ...changes }));
  }
}

let refreshing = null;

/**
 * Đổi refresh token lấy cặp token mới. Refresh token chỉ dùng được một lần, nên cả trình duyệt chỉ được gọi một
 * lần: các lời gọi trong cùng thẻ dùng chung một Promise, các thẻ khác nhau xếp hàng bằng Web Locks.
 *
 * @param staleToken access token vừa bị từ chối, null khi yêu cầu không kèm token
 */
export function refreshSession(staleToken) {
  refreshing ??= withLock(() => refreshOnce(staleToken)).finally(() => {
    refreshing = null;
  });
  return refreshing;
}

async function refreshOnce(staleToken) {
  const currentToken = localStorage.getItem(ACCESS_TOKEN_KEY);
  if (currentToken !== null && currentToken !== staleToken) {
    return; // Thẻ khác làm mới xong trong lúc thẻ này chờ.
  }
  const refreshToken = localStorage.getItem(REFRESH_TOKEN_KEY);
  try {
    const tokens = await api.post('/auth/refresh', { refreshToken: refreshToken ?? '' });
    // Thẻ khác vừa đăng xuất hoặc đổi tài khoản trong lúc chờ thì không ghi đè.
    if (localStorage.getItem(REFRESH_TOKEN_KEY) === refreshToken) {
      saveTokens(tokens);
    }
  } catch (error) {
    if (error.code !== 'AUTH_002' && error.code !== 'VALID_001') {
      throw error; // Mất mạng, máy chủ lỗi hoặc quá nhiều lần: phiên vẫn còn, lần sau thử lại.
    }
    const newerToken = localStorage.getItem(REFRESH_TOKEN_KEY);
    if (newerToken !== null && newerToken !== refreshToken) {
      return; // Không có Web Locks: thẻ khác vừa dùng token này trước.
    }
    endSession(staleToken === null ? null : 'expired');
    throw error;
  }
}

/** Web Locks chỉ có khi mở trang bằng HTTPS hoặc localhost; mở bằng địa chỉ IP trong mạng nhà thì không có. */
function withLock(task) {
  return navigator.locks ? navigator.locks.request('giapha.refresh', task) : task();
}

/** Xóa phiên rồi về trang đăng nhập. reason: 'expired', 'locked' hoặc null. */
export function endSession(reason) {
  clearSession();
  goToLogin(reason);
}

/** Người dùng không còn thuộc dòng họ nào (PERM_002). */
export function goToJoinFamily() {
  if (!PAGES_BEFORE_JOINING.includes(location.pathname)) {
    location.replace(JOIN_PAGE);
  }
}

/** Mở trang đăng nhập và nhớ trang đang xem để quay lại. */
export function goToLogin(reason = null) {
  const query = new URLSearchParams();
  if (reason) {
    query.set('reason', reason);
  }
  if (!PAGES_BEFORE_LOGIN.includes(location.pathname)) {
    query.set('next', location.pathname + location.search + location.hash);
  }
  const text = query.toString();
  location.replace(text ? `${LOGIN_PAGE}?${text}` : LOGIN_PAGE);
}

/**
 * Trang cần mở sau khi đăng nhập, đọc từ tham số next hoặc joinCode của địa chỉ; null khi không có.
 * Chỉ nhận trang trong website này, để đường dẫn giả mạo không đưa người dùng sang trang khác.
 */
export function returnPath(query) {
  if (query.get('joinCode')) {
    return `${JOIN_PAGE}?${new URLSearchParams({ joinCode: query.get('joinCode') })}`;
  }
  const next = query.get('next');
  if (!next?.startsWith('/')) {
    return null;
  }
  let url;
  try {
    url = new URL(next, location.origin);
  } catch {
    return null;
  }
  // '/.//xau.example' cùng địa chỉ nhưng pathname là '//xau.example', trình duyệt hiểu là máy chủ khác.
  const isOurPage = url.origin === location.origin && !url.pathname.startsWith('//');
  return isOurPage && !PAGES_BEFORE_LOGIN.includes(url.pathname)
    ? url.pathname + url.search + url.hash
    : null;
}

function saveTokens({ accessToken, refreshToken }) {
  localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
  localStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
}

/** Chỉ xóa phiên ở trình duyệt, dùng khi máy chủ đã thu hồi phiên, ví dụ sau khi đổi mật khẩu. */
export function clearSession() {
  [ACCESS_TOKEN_KEY, REFRESH_TOKEN_KEY, USER_KEY].forEach((key) => localStorage.removeItem(key));
}
