/**
 * Trang Thông báo cá nhân (notifications.html) – FR-71.
 * Giai đoạn đầu tuần 2: dùng dữ liệu mẫu khớp schema NotificationResponse và notification-types.md.
 * Khi core/api.js và API /notifications hoàn thiện, chỉ thay nguồn dữ liệu trong module này.
 * Chỉ tạo phần tử DOM và gán textContent nhằm bảo đảm an toàn XSS.
 */

const SAMPLE_NOTIFICATIONS = [
  {
    id: 'n1000001-0000-4000-8000-000000000001',
    notificationType: 'COMMENT_REPLIED',
    title: 'Trần Thị Bình đã trả lời bình luận của bạn',
    body: 'Cảm ơn bác, cuối tuần cả nhà cháu sẽ về dự họp họ đầy đủ.',
    payload: { postId: 'a1000001-0000-4000-8000-000000000001' },
    isRead: false,
    createdAt: '2026-12-26T08:15:00Z',
  },
  {
    id: 'n1000001-0000-4000-8000-000000000002',
    notificationType: 'ANNIVERSARY_UPCOMING',
    title: 'Sắp đến ngày giỗ cụ Nguyễn Văn Tổ (còn 7 ngày)',
    body: 'Sự kiện giỗ đã được tạo tự động trong lịch dòng họ.',
    payload: { eventId: 'e1000001-0000-4000-8000-000000000001' },
    isRead: false,
    createdAt: '2026-12-26T06:00:00Z',
  },
  {
    id: 'n1000001-0000-4000-8000-000000000003',
    notificationType: 'ANNOUNCEMENT_PUBLISHED',
    title: 'Thông báo mới từ dòng họ: Họp họ Xuân 2027',
    body: 'Trưởng họ vừa ghim thông báo lịch họp mặt đầu xuân.',
    payload: { announcementId: 'an100001-0000-4000-8000-000000000001' },
    isRead: false,
    createdAt: '2026-12-25T15:30:00Z',
  },
  {
    id: 'n1000001-0000-4000-8000-000000000004',
    notificationType: 'JOIN_REQUEST_APPROVED',
    title: 'Yêu cầu gia nhập dòng họ của bạn đã được duyệt',
    body: 'Bạn hiện là thành viên chính thức của Dòng họ Nguyễn.',
    payload: { familyId: 'f1000001-0000-4000-8000-000000000001' },
    isRead: true,
    createdAt: '2026-12-20T09:00:00Z',
  },
];

const state = {
  items: SAMPLE_NOTIFICATIONS.map((n) => ({ ...n })),
  activeFilter: 'ALL',
};

const els = {
  sidebar: document.getElementById('appSidebar'),
  mobileMenuBtn: document.getElementById('mobileMenuBtn'),
  pageTitle: document.getElementById('pageTitle'),
  navUnreadBadge: document.getElementById('navUnreadBadge'),
  unreadSummary: document.getElementById('unreadSummary'),
  markAllReadBtn: document.getElementById('markAllReadBtn'),
  filterButtons: document.querySelectorAll('.filter-chip'),
  notifLoading: document.getElementById('notifLoading'),
  notifError: document.getElementById('notifError'),
  notifEmpty: document.getElementById('notifEmpty'),
  notifList: document.getElementById('notifList'),
  notifPagination: document.getElementById('notifPagination'),
  retryNotifBtn: document.getElementById('retryNotifBtn'),
  pageIndicator: document.getElementById('pageIndicator'),
  toastRegion: document.getElementById('toastRegion'),
};

function showToast(message) {
  const toast = document.createElement('div');
  toast.className = 'toast';
  toast.textContent = message;
  els.toastRegion.appendChild(toast);
  window.setTimeout(() => {
    toast.remove();
  }, 4000);
}

function clearElement(node) {
  while (node.firstChild) {
    node.removeChild(node.firstChild);
  }
}

function formatDateTime(isoString) {
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  return date.toLocaleString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function resolveNotificationUrl(item) {
  const payload = item.payload || {};
  switch (item.notificationType) {
    case 'JOIN_REQUEST_CREATED':
      return 'join-requests.html';
    case 'JOIN_REQUEST_APPROVED':
      return 'tree.html';
    case 'JOIN_REQUEST_REJECTED':
      return 'pending.html';
    case 'DEATH_REPORT_SUBMITTED':
    case 'DEATH_REPORT_RESOLVED':
      return payload.personId
        ? `person.html?id=${encodeURIComponent(payload.personId)}`
        : 'persons.html';
    case 'EVENT_REMINDER_24H':
    case 'EVENT_REMINDER_1H':
    case 'ANNIVERSARY_UPCOMING':
      return payload.eventId
        ? `event.html?id=${encodeURIComponent(payload.eventId)}`
        : 'calendar.html';
    case 'POST_COMMENTED':
    case 'COMMENT_REPLIED':
      return payload.postId
        ? `feed.html?postId=${encodeURIComponent(payload.postId)}`
        : 'feed.html';
    case 'ANNOUNCEMENT_PUBLISHED':
      return 'announcements.html';
    case 'CONTENT_REPORT_CREATED':
      return 'reports.html';
    case 'CONTENT_REPORT_RESOLVED':
    case 'CONTENT_MODERATED':
      return 'notifications.html';
    default:
      return null;
  }
}

function updateUnreadIndicators() {
  const unreadCount = state.items.filter((item) => !item.isRead).length;
  els.navUnreadBadge.textContent = String(unreadCount);
  els.navUnreadBadge.dataset.count = String(unreadCount);
  els.navUnreadBadge.hidden = unreadCount === 0;
  els.unreadSummary.textContent =
    unreadCount > 0 ? `Bạn có ${unreadCount} thông báo chưa đọc.` : 'Bạn đã đọc toàn bộ thông báo.';
  els.markAllReadBtn.disabled = unreadCount === 0;
}

function getFilteredItems() {
  return state.items.filter((item) => {
    if (state.activeFilter === 'UNREAD' && item.isRead) {
      return false;
    }
    return true;
  });
}

function markSingleRead(id, focusIndex) {
  const target = state.items.find((item) => item.id === id);
  if (!target || target.isRead) {
    return;
  }
  target.isRead = true;
  render();
  showToast('Đã đánh dấu thông báo là đã đọc');

  // Trỏ lại bàn phím vào nút Đánh dấu đã đọc kế tiếp; hết nút thì trỏ vào tiêu đề trang
  const remainingBtns = els.notifList.querySelectorAll('.notif-read-btn');
  if (remainingBtns.length > 0) {
    const nextIdx = Math.min(focusIndex, remainingBtns.length - 1);
    remainingBtns[nextIdx].focus();
  } else {
    els.pageTitle.focus();
  }
}

function markAllRead() {
  let changed = false;
  for (const item of state.items) {
    if (!item.isRead) {
      item.isRead = true;
      changed = true;
    }
  }
  if (changed) {
    render();
    showToast('Đã đánh dấu tất cả thông báo là đã đọc');
    els.pageTitle.focus();
  }
}

function createNotificationItem(item) {
  const li = document.createElement('li');
  li.className = item.isRead ? 'notif-item' : 'notif-item is-unread';

  const main = document.createElement('div');
  main.className = 'notif-main';

  const top = document.createElement('div');
  top.className = 'notif-top';

  const badge = document.createElement('span');
  badge.className = item.isRead
    ? 'notif-status notif-status-read'
    : 'notif-status notif-status-unread';
  badge.textContent = item.isRead ? 'Đã đọc' : 'Chưa đọc';

  const title = document.createElement('h2');
  title.className = 'notif-title';
  title.textContent = item.title;

  top.append(badge, title);
  main.appendChild(top);

  if (item.body) {
    const body = document.createElement('p');
    body.className = 'notif-body';
    body.textContent = item.body;
    main.appendChild(body);
  }

  const meta = document.createElement('div');
  meta.className = 'notif-meta';

  const time = document.createElement('span');
  time.textContent = formatDateTime(item.createdAt);
  meta.appendChild(time);

  const destination = resolveNotificationUrl(item);
  if (destination) {
    const link = document.createElement('a');
    link.className = 'notif-link';
    link.href = destination;
    link.textContent = 'Mở trang liên quan';
    link.addEventListener('click', () => {
      if (!item.isRead) {
        item.isRead = true;
        updateUnreadIndicators();
      }
    });
    meta.appendChild(link);
  }

  main.appendChild(meta);
  li.appendChild(main);

  if (!item.isRead) {
    const actions = document.createElement('div');
    actions.className = 'notif-actions';
    const readBtn = document.createElement('button');
    readBtn.type = 'button';
    readBtn.className = 'btn btn-secondary btn-sm notif-read-btn';
    readBtn.textContent = 'Đánh dấu đã đọc';
    readBtn.addEventListener('click', () => {
      const allBtns = Array.from(els.notifList.querySelectorAll('.notif-read-btn'));
      const currentIdx = Math.max(0, allBtns.indexOf(readBtn));
      markSingleRead(item.id, currentIdx);
    });
    actions.appendChild(readBtn);
    li.appendChild(actions);
  }

  return li;
}

function render() {
  els.notifLoading.hidden = true;
  els.notifError.hidden = true;
  updateUnreadIndicators();
  clearElement(els.notifList);

  const items = getFilteredItems();
  els.notifEmpty.hidden = items.length > 0;
  els.notifPagination.hidden = items.length === 0;
  els.pageIndicator.textContent = 'Trang 1 / 1';

  for (const item of items) {
    els.notifList.appendChild(createNotificationItem(item));
  }
}

function bindEvents() {
  els.mobileMenuBtn.addEventListener('click', () => {
    const opened = els.sidebar.classList.toggle('is-open');
    els.mobileMenuBtn.setAttribute('aria-expanded', String(opened));
  });

  els.markAllReadBtn.addEventListener('click', markAllRead);
  els.retryNotifBtn.addEventListener('click', render);

  els.filterButtons.forEach((btn) => {
    btn.addEventListener('click', () => {
      state.activeFilter = btn.dataset.filter || 'ALL';
      els.filterButtons.forEach((b) => {
        const active = b === btn;
        b.classList.toggle('is-active', active);
        b.setAttribute('aria-selected', String(active));
      });
      render();
    });
  });
}

bindEvents();
render();
