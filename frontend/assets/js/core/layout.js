/**
 * Khung dùng chung: thanh trên, thanh bên, thanh đáy trên điện thoại; trang công khai có thanh trên và chân trang.
 *
 * Trang gắn trong <head>, theo thứ tự: tokens.css, base.css, components.css, layout.css, rồi
 *   <script src="/assets/vendor/lucide/lucide.min.js"></script>
 *
 *   import { initMemberLayout } from '../core/layout.js';
 *
 *   const { user, membership } = await initMemberLayout();   // trang trong dòng họ, tự kiểm đăng nhập
 *   renderPublicLayout();                                    // trang công khai, kể cả khi đã đăng nhập
 *   refreshUnreadCount();                                    // hỏi lại số trên chuông; initMemberLayout đã gọi sẵn
 *   updateUnreadCount(3);                                    // tự đặt số trên chuông, 0 thì ẩn
 *
 * Trang cần có sẵn thẻ <main>. Nội dung rộng tối đa 1200 px; trang cần hết chiều rộng, ví dụ cây gia phả, thì ghi
 * <main class="full-width">.
 */

import { api } from './api.js';
import { logout, getUser } from './auth.js';
import { requireMember } from './guard.js';
import { bindUnreadCountHandler, startRealtime } from './realtime.js';

// Danh sách chức năng
const menuItems = [
  ['Tổng quan', '/dashboard.html', 'house'],
  ['Cây gia phả', '/tree.html', 'network'],
  ['Tra cứu xưng hô', '/relationship.html', 'search'],
  ['Thành viên', '/persons.html', 'users'],
  ['Danh bạ', '/directory.html', 'book-user'],
  ['Di sản', '/heritage.html', 'landmark'],
  ['Sự kiện', '/events.html', 'calendar'],
  ['Lịch giỗ', '/calendar.html', 'calendar-days'],
  ['Bảng tin', '/feed.html', 'newspaper'],
  ['Thống kê', '/statistics.html', 'chart-column'],
];

// Menu của Quản trị viên, thay cho menu dòng họ vì họ không thuộc dòng họ nào. Cột cuối là tên ngắn trên điện thoại
const adminMenuItems = [
  ['Người dùng', '/admin/users.html', 'users', 'Người dùng'],
  ['Kiểm duyệt', '/admin/moderation.html', 'shield-check', 'Kiểm duyệt'],
  ['Nhật ký kiểm toán', '/admin/audit-logs.html', 'scroll-text', 'Nhật ký'],
  ['Sao lưu, khôi phục', '/admin/backups.html', 'database-backup', 'Sao lưu'],
  ['Cấu hình', '/admin/configs.html', 'settings', 'Cấu hình'],
];

// Menu của trang công khai (SRS Bảng 2.1). Đã đăng nhập thì trang chủ không còn phần giới thiệu để nhảy tới
const guestMenuItems = [
  ['Trang chủ', '/index.html'],
  ['Tính năng', '/index.html#features'],
  ['Hướng dẫn', '/index.html#guide'],
];
const userMenuItems = [
  ['Trang chủ', '/index.html'],
  ['Cây gia phả', '/tree.html'],
];

// Nơi nhận góp ý, báo lỗi của người dùng. Ai cũng đọc được nội dung gửi ở đây
const CONTACT_URL = 'https://github.com/voduytuong/LTW-CayGiaPha/issues';

// Tạo liên kết chỉ có chữ
function createTextLink(label, href, className = '') {
  const link = document.createElement('a');
  link.href = href;
  link.className = className;
  link.textContent = label;

  if (location.pathname === href || (location.pathname === '/' && href === '/index.html')) {
    link.setAttribute('aria-current', 'page');
  }

  return link;
}

// Đăng nhập, Đăng ký giữ lại trang đang xem dở và mã dòng họ (auth-form.js)
function createAuthLink(label, href, className) {
  const link = createTextLink(label, href, className);
  link.dataset.keepReturn = '';

  return link;
}

// Nút ba gạch, chỉ hiện trên điện thoại
function createMenuToggle(menuId) {
  const toggle = document.createElement('button');
  toggle.type = 'button';
  toggle.className = 'header-action menu-toggle';
  toggle.textContent = '☰';
  toggle.setAttribute('aria-label', 'Menu');
  toggle.setAttribute('aria-expanded', 'false');
  toggle.setAttribute('aria-controls', menuId);

  return toggle;
}

// Tạo liên kết có biểu tượng
function createLink(label, href, icon, className) {
  const link = document.createElement('a');
  link.href = href;
  link.className = className;

  const symbol = document.createElement('i');
  symbol.setAttribute('data-lucide', icon);
  symbol.setAttribute('aria-hidden', 'true');

  const text = document.createElement('span');
  text.className = 'link-label';
  text.textContent = label;

  link.append(symbol, text);

  return link;
}

// Nút tài khoản, bấm vào hiện Hồ sơ, Đổi mật khẩu, Đăng xuất
function createAccountMenu(user) {
  const account = document.createElement('div');
  account.className = 'account';

  const button = document.createElement('button');
  button.type = 'button';
  button.className = 'header-action';
  button.setAttribute('aria-expanded', 'false');
  button.setAttribute('aria-controls', 'accountMenu');

  const symbol = document.createElement('i');
  symbol.setAttribute('data-lucide', 'user-circle');
  symbol.setAttribute('aria-hidden', 'true');

  const name = document.createElement('span');
  name.className = 'link-label';
  name.textContent = user?.fullName || 'Tài khoản';
  button.append(symbol, name);

  const menu = document.createElement('div');
  menu.className = 'account-menu';
  menu.id = 'accountMenu';
  menu.hidden = true;

  const logoutButton = document.createElement('button');
  logoutButton.type = 'button';
  logoutButton.className = 'sidebar-link';

  const logoutSymbol = document.createElement('i');
  logoutSymbol.setAttribute('data-lucide', 'log-out');
  logoutSymbol.setAttribute('aria-hidden', 'true');
  logoutButton.append(logoutSymbol, document.createTextNode('Đăng xuất'));
  logoutButton.addEventListener('click', logout);

  menu.append(
    createLink('Hồ sơ', '/profile.html', 'user', 'sidebar-link'),
    createLink('Đổi mật khẩu', '/profile.html#password', 'key-round', 'sidebar-link'),
    logoutButton,
  );
  account.append(button, menu);

  const setOpen = (open) => {
    menu.hidden = !open;
    button.setAttribute('aria-expanded', String(open));
  };

  button.addEventListener('click', () => setOpen(menu.hidden));
  document.addEventListener('click', (event) => {
    if (!account.contains(event.target)) {
      setOpen(false);
    }
  });
  account.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && !menu.hidden) {
      setOpen(false);
      button.focus();
    }
  });

  return account;
}

// Khởi tạo giao diện dùng chung
export function renderLayout({ user, membership } = {}) {
  const main = document.querySelector('main');

  if (!main || document.querySelector('.app-header')) {
    return;
  }

  const isAdmin = user?.roles?.includes('SYSTEM_ADMIN') ?? false;

  // Header
  const header = document.createElement('header');
  header.className = 'app-header';

  const homePath = isAdmin ? adminMenuItems[0][1] : '/dashboard.html';
  const logo = createLink('Cây gia phả', homePath, 'network', 'app-logo');

  const actions = document.createElement('div');
  actions.className = 'header-actions';

  const toggle = createMenuToggle('appSidebar');

  const notificationLink = createLink('Thông báo', '/notifications.html', 'bell', 'header-action');

  const badge = document.createElement('span');
  badge.className = 'notification-badge';
  badge.textContent = String(0);
  badge.hidden = true;

  notificationLink.append(badge);
  actions.append(
    createLink('Tìm kiếm', '/persons.html', 'search', 'header-action header-search'),
    notificationLink,
    createAccountMenu(user),
  );
  header.append(toggle, logo, actions);

  // Sidebar
  const sidebar = document.createElement('aside');
  sidebar.className = 'app-sidebar';
  sidebar.id = 'appSidebar';

  const title = document.createElement('p');
  title.className = 'sidebar-title';
  title.textContent = isAdmin ? 'Quản trị hệ thống' : membership?.familyName || 'Dòng họ';

  const nav = document.createElement('nav');
  nav.className = 'sidebar-nav';
  nav.setAttribute('aria-label', isAdmin ? 'Menu quản trị' : 'Menu dòng họ');

  const items = isAdmin ? [...adminMenuItems] : [...menuItems];

  // Chỉ trưởng họ hoặc trưởng chi thấy menu quản lý
  if (membership?.familyHead || membership?.role === 'BRANCH_ADMIN') {
    items.push(['Quản lý', '/family.html', 'settings']);
  }

  for (const [label, href, icon] of items) {
    const link = createLink(label, href, icon, 'sidebar-link');
    link.title = label; // Máy tính bảng chỉ hiện biểu tượng

    if (location.pathname === href) {
      link.classList.add('active');
      link.setAttribute('aria-current', 'page');
    }

    nav.append(link);
  }

  sidebar.append(title, nav);

  // Khung nội dung
  const layout = document.createElement('div');
  layout.className = 'app-layout';

  const content = document.createElement('div');
  content.className = 'app-content';

  main.before(header, layout);
  content.append(main);
  layout.append(sidebar, content);

  // Đóng mở menu trên điện thoại
  toggle.addEventListener('click', () => {
    const opened = sidebar.classList.toggle('is-open');
    toggle.setAttribute('aria-expanded', String(opened));
  });
  // Thanh điều hướng trên điện thoại
  const mobileNav = document.createElement('nav');
  mobileNav.className = 'mobile-nav';
  mobileNav.setAttribute('aria-label', 'Điều hướng điện thoại');

  const mobileItems = isAdmin
    ? adminMenuItems.map(([, href, icon, shortLabel]) => [shortLabel, href, icon])
    : [0, 1, 2, 8].map((index) => menuItems[index]);

  for (const [label, href, icon] of mobileItems) {
    const shortLabel = label === 'Tra cứu xưng hô' ? 'Xưng hô' : label;
    const link = createLink(shortLabel, href, icon, 'sidebar-link');

    if (location.pathname === href) {
      link.classList.add('active');
      link.setAttribute('aria-current', 'page');
    }

    mobileNav.append(link);
  }

  const more = document.createElement('button');
  more.type = 'button';
  more.className = 'btn';
  more.textContent = '☰ Thêm';

  more.addEventListener('click', () => {
    toggle.click();
    if (sidebar.classList.contains('is-open')) {
      sidebar.scrollIntoView();
    }
  });

  // Menu quản trị đã đủ năm mục trên thanh đáy
  if (!isAdmin) mobileNav.append(more);
  layout.after(mobileNav);
  document.body.classList.add('has-mobile-nav');

  // Hiển thị biểu tượng Lucide
  window.lucide?.createIcons();
}

// Cập nhật số thông báo chưa đọc
export function updateUnreadCount(count) {
  const badge = document.querySelector('.notification-badge');

  if (!badge) return;

  const total = Math.max(0, Number(count) || 0);

  badge.textContent = total > 99 ? '99+' : String(total);
  badge.hidden = total === 0;
}

// Lấy số thông báo chưa đọc cho chuông (FR-71). Không cần chờ hàm này
export async function refreshUnreadCount() {
  bindUnreadCountHandler(updateUnreadCount);
  startRealtime();
  try {
    const { unreadCount } = await api.get('/notifications/unread-count');
    updateUnreadCount(unreadCount);
  } catch {
    // Lỗi đếm thông báo không làm hỏng trang
  }
}

// Thanh trên và chân trang của trang công khai. Không gọi API nên trang lỗi 500 vẫn dùng được khi máy chủ dừng
export function renderPublicLayout() {
  const main = document.querySelector('main');

  if (!main || document.querySelector('.app-header')) return;

  const user = getUser();

  const header = document.createElement('header');
  header.className = 'app-header app-header-public';

  const nav = document.createElement('nav');
  nav.className = 'public-nav';
  nav.id = 'publicNav';
  nav.setAttribute('aria-label', 'Trang công khai');
  nav.append(
    ...(user ? userMenuItems : guestMenuItems).map(([label, href]) =>
      createTextLink(label, href, 'header-action'),
    ),
  );

  const actions = document.createElement('div');
  actions.className = 'header-actions';

  if (user) {
    header.classList.add('is-logged-in');
    actions.append(
      createLink('Thông báo', '/notifications.html', 'bell', 'header-action'),
      createAccountMenu(user),
    );
  } else {
    // Điện thoại không đủ chỗ cho hai nút nên Đăng ký nằm trong menu
    nav.append(createAuthLink('Đăng ký', '/register.html', 'header-action phone-only'));
    actions.append(
      createAuthLink('Đăng nhập', '/login.html', 'header-action'),
      createAuthLink('Đăng ký', '/register.html', 'header-action header-register'),
    );
  }

  const toggle = createMenuToggle(nav.id);
  toggle.addEventListener('click', () => {
    const opened = nav.classList.toggle('is-open');
    toggle.setAttribute('aria-expanded', String(opened));
  });
  nav.addEventListener('click', () => {
    nav.classList.remove('is-open');
    toggle.setAttribute('aria-expanded', 'false');
  });

  header.append(
    toggle,
    createLink('Cây gia phả', '/index.html', 'network', 'app-logo'),
    nav,
    actions,
  );

  const footer = document.createElement('footer');
  footer.className = 'app-footer';

  const contact = createTextLink('Liên hệ', CONTACT_URL);
  contact.target = '_blank';
  contact.rel = 'noopener';

  const copyright = document.createElement('span');
  copyright.textContent = '© 2026 Nhóm 2';
  if (!user) {
    footer.append(
      createTextLink('Giới thiệu', '/index.html'),
      createTextLink('Hướng dẫn', '/index.html#guide'),
    );
  }
  footer.append(
    createTextLink('Điều khoản sử dụng', '/terms.html'),
    createTextLink('Chính sách bảo mật', '/privacy.html'),
    contact,
    copyright,
  );

  main.before(header);
  main.after(footer);
  document.body.classList.add('public-layout');

  window.lucide?.createIcons();
}

// Kiểm đăng nhập, dòng họ rồi dựng khung
export async function initMemberLayout() {
  const session = await requireMember();

  if (!session) return null;

  renderLayout({
    user: getUser(),
    membership: session.membership,
  });
  refreshUnreadCount();

  return session;
}
