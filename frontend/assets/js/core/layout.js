import { logout, getUser } from './auth.js';
import { requireMember } from './guard.js';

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

// Tạo liên kết có biểu tượng
function createLink(label, href, icon, className) {
  const link = document.createElement('a');
  link.href = href;
  link.className = className;

  const symbol = document.createElement('i');
  symbol.setAttribute('data-lucide', icon);
  symbol.setAttribute('aria-hidden', 'true');

  link.append(symbol, document.createTextNode(label));

  return link;
}

// Khởi tạo giao diện dùng chung
export function renderLayout({ user, membership } = {}) {
  const main = document.querySelector('main');

  if (!main || document.querySelector('.app-header')) {
    return;
  }

  // Header
  const header = document.createElement('header');
  header.className = 'app-header';

  const logo = createLink('Cây gia phả', '/dashboard.html', 'network', 'app-logo');

  const actions = document.createElement('div');
  actions.className = 'header-actions';

  const toggle = document.createElement('button');
  toggle.type = 'button';
  toggle.className = 'header-action menu-toggle';
  toggle.textContent = '☰ Menu';
  toggle.setAttribute('aria-expanded', 'false');
  toggle.setAttribute('aria-controls', 'appSidebar');

  const notificationLink = createLink('Thông báo', '/notifications.html', 'bell', 'header-action');

  const badge = document.createElement('span');
  badge.className = 'notification-badge';
  badge.textContent = String(0);
  badge.hidden = true;

  notificationLink.append(badge);
  actions.append(
    createLink('Tìm kiếm', '/persons.html', 'search', 'header-action'),

    notificationLink,

    createLink(user?.fullName || 'Tài khoản', '/profile.html', 'user-circle', 'header-action'),
  );

  const logoutButton = document.createElement('button');
  logoutButton.type = 'button';
  logoutButton.className = 'header-action';
  logoutButton.textContent = 'Đăng xuất';
  logoutButton.addEventListener('click', logout);

  actions.append(logoutButton);
  header.append(toggle, logo, actions);

  // Sidebar
  const sidebar = document.createElement('aside');
  sidebar.className = 'app-sidebar';
  sidebar.id = 'appSidebar';

  const title = document.createElement('p');
  title.className = 'sidebar-title';
  title.textContent = membership?.familyName || 'Dòng họ';

  const nav = document.createElement('nav');
  nav.className = 'sidebar-nav';
  nav.setAttribute('aria-label', 'Menu dòng họ');

  const items = [...menuItems];

  // Chỉ trưởng họ hoặc trưởng chi thấy menu quản lý
  if (membership?.familyHead || membership?.role === 'BRANCH_ADMIN') {
    items.push(['Quản lý', '/family.html', 'settings']);
  }

  for (const [label, href, icon] of items) {
    const link = createLink(label, href, icon, 'sidebar-link');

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

  // Footer
  const footer = document.createElement('footer');
  footer.className = 'app-footer';

  footer.innerHTML = `
        <p>Website cây gia phả tương tác</p>
        <a href="/terms.html">Điều khoản</a>
        |
        <a href="/privacy.html">Chính sách bảo mật</a>
    `;

  layout.after(footer);

  // Đóng mở menu trên điện thoại
  toggle.addEventListener('click', () => {
    const opened = sidebar.classList.toggle('is-open');
    toggle.setAttribute('aria-expanded', String(opened));
  });
  // Thanh điều hướng trên điện thoại
  const mobileNav = document.createElement('nav');
  mobileNav.className = 'mobile-nav';
  mobileNav.setAttribute('aria-label', 'Điều hướng điện thoại');

  for (const index of [0, 1, 2, 8]) {
    const [label, href, icon] = menuItems[index];

    const link = createLink(index === 2 ? 'Xưng hô' : label, href, icon, 'sidebar-link');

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

  mobileNav.append(more);
  footer.after(mobileNav);
  // Hiển thị biểu tượng Lucide
  window.lucide?.createIcons();
}
// Hiển thị biểu tượng Lucide
window.lucide?.createIcons();

// Cập nhật số thông báo chưa đọc
export function updateUnreadCount(count) {
  const badge = document.querySelector('.notification-badge');

  if (!badge) return;

  const total = Math.max(0, Number(count) || 0);

  badge.textContent = total > 99 ? '99+' : String(total);
  badge.hidden = total === 0;
}
export function renderPublicLayout() {
  const main = document.querySelector('main');

  if (!main || document.querySelector('.app-header')) return;

  const header = document.createElement('header');
  header.className = 'app-header';

  header.append(
    createLink('Cây gia phả', '/index.html', 'network', 'app-logo'),
    createLink('Đăng nhập', '/login.html', 'user-circle', 'header-action'),
  );

  const footer = document.createElement('footer');
  footer.className = 'app-footer';

  footer.innerHTML = `
        <p>Website cây gia phả tương tác</p>
        <a href="/terms.html">Điều khoản</a> |
        <a href="/privacy.html">Chính sách bảo mật</a>
    `;

  main.before(header);
  main.after(footer);

  window.lucide?.createIcons();
}
export async function initMemberLayout() {
  const session = await requireMember();

  if (!session) return null;

  renderLayout({
    user: getUser(),
    membership: session.membership,
  });

  return session;
}
