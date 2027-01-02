/**
 * Trang Thông báo cá nhân (notifications.html) – FR-71.
 * Dùng khung giao diện chung (layout.js, ui.js) và gọi API /notifications qua core/api.js.
 * Chỉ tạo phần tử DOM và gán textContent nhằm bảo đảm an toàn XSS.
 */

import { api } from '../core/api.js';
import { initMemberLayout, updateUnreadCount } from '../core/layout.js';
import { onRealtimeEvent } from '../core/realtime.js';
import { showToast } from '../core/ui.js';

const PAGE_SIZE = 20;

const state = {
  items: [],
  activeFilter: 'ALL',
  page: 0,
  totalPages: 0,
  unreadCount: 0,
  loading: false,
};

const els = {
  pageTitle: document.getElementById('pageTitle'),
  unreadSummary: document.getElementById('unreadSummary'),
  markAllReadBtn: document.getElementById('markAllReadBtn'),
  filterButtons: document.querySelectorAll('.filter-chip'),
  notifLoading: document.getElementById('notifLoading'),
  notifError: document.getElementById('notifError'),
  notifErrorText: document.getElementById('notifErrorText'),
  notifEmpty: document.getElementById('notifEmpty'),
  notifList: document.getElementById('notifList'),
  notifPagination: document.getElementById('notifPagination'),
  retryNotifBtn: document.getElementById('retryNotifBtn'),
  prevPageBtn: document.getElementById('prevPageBtn'),
  nextPageBtn: document.getElementById('nextPageBtn'),
  pageIndicator: document.getElementById('pageIndicator'),
};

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
      return '/join-requests.html';
    case 'JOIN_REQUEST_APPROVED':
      return '/tree.html';
    case 'JOIN_REQUEST_REJECTED':
      return '/pending.html';
    case 'DEATH_REPORT_SUBMITTED':
    case 'DEATH_REPORT_RESOLVED':
      return payload.personId
        ? `/person.html?id=${encodeURIComponent(payload.personId)}`
        : '/persons.html';
    case 'EVENT_REMINDER_24H':
    case 'EVENT_REMINDER_1H':
    case 'ANNIVERSARY_UPCOMING':
      return payload.eventId
        ? `/event.html?id=${encodeURIComponent(payload.eventId)}`
        : '/calendar.html';
    case 'POST_COMMENTED':
    case 'COMMENT_REPLIED':
      return payload.postId
        ? `/feed.html?postId=${encodeURIComponent(payload.postId)}`
        : '/feed.html';
    case 'ANNOUNCEMENT_PUBLISHED':
      return '/announcements.html';
    case 'CONTENT_REPORT_CREATED':
      return '/reports.html';
    // CONTENT_REPORT_RESOLVED, CONTENT_MODERATED: nội dung đã nằm ngay trong thông báo, không có trang để mở
    default:
      return null;
  }
}

function updateUnreadIndicators(count) {
  state.unreadCount = Math.max(0, Number(count) || 0);
  updateUnreadCount(state.unreadCount);
  els.unreadSummary.textContent =
    state.unreadCount > 0
      ? `Bạn có ${state.unreadCount} thông báo chưa đọc.`
      : 'Bạn đã đọc toàn bộ thông báo.';
  els.markAllReadBtn.disabled = state.unreadCount === 0 || state.loading;
}

function setLoading(loading) {
  state.loading = loading;
  els.notifLoading.hidden = !loading;
  if (loading) {
    els.notifError.hidden = true;
    els.notifEmpty.hidden = true;
    els.notifPagination.hidden = true;
    clearElement(els.notifList);
  }
  els.markAllReadBtn.disabled = state.unreadCount === 0 || loading;
}

async function fetchUnreadCount() {
  const result = await api.get('/notifications/unread-count');
  updateUnreadIndicators(result?.unreadCount ?? 0);
}

let latestLoad = 0;

/**
 * Tải trang đang xem. Lần tải cũ về sau lần mới, ví dụ khi đổi bộ lọc nhanh, thì bị bỏ qua.
 * keepList: giữ danh sách trên màn hình trong lúc tải, dùng sau khi đánh dấu đã đọc.
 */
async function loadNotifications({ keepList = false } = {}) {
  const load = ++latestLoad;
  if (!keepList) {
    setLoading(true);
  }
  try {
    const [pageResult, unreadResult] = await Promise.all([
      api.getPage('/notifications', {
        unreadOnly: state.activeFilter === 'UNREAD',
        page: state.page,
        size: PAGE_SIZE,
      }),
      api.get('/notifications/unread-count'),
    ]);
    if (load !== latestLoad) {
      return;
    }

    state.items = Array.isArray(pageResult.items) ? pageResult.items : [];
    state.page = pageResult.page ?? 0;
    state.totalPages = pageResult.totalPages ?? 0;
    if (state.items.length === 0 && state.page > 0) {
      state.page = Math.max(0, state.totalPages - 1);
      await loadNotifications({ keepList });
      return;
    }
    setLoading(false);
    updateUnreadIndicators(unreadResult?.unreadCount ?? 0);
    renderList();
  } catch (error) {
    if (load !== latestLoad) {
      return;
    }
    setLoading(false);
    els.notifErrorText.textContent =
      error?.message || 'Không thể tải danh sách thông báo. Vui lòng thử lại.';
    els.notifError.hidden = false;
  }
}

async function markSingleRead(item, focusIndex) {
  if (item.isRead) {
    return;
  }
  try {
    await api.patch(`/notifications/${encodeURIComponent(item.id)}/read`);
    item.isRead = true;
    if (state.activeFilter === 'UNREAD') {
      // Dòng vừa đọc rời khỏi bộ lọc, tải lại để thông báo của trang sau dồn lên thay chỗ.
      await loadNotifications({ keepList: true });
    } else {
      updateUnreadIndicators(state.unreadCount - 1);
      renderList();
    }
    showToast('Đã đánh dấu thông báo là đã đọc');

    // Trỏ lại bàn phím vào nút Đánh dấu đã đọc kế tiếp; hết nút thì trỏ vào tiêu đề trang
    const remainingBtns = els.notifList.querySelectorAll('.notif-read-btn');
    if (remainingBtns.length > 0) {
      const nextIdx = Math.min(focusIndex, remainingBtns.length - 1);
      remainingBtns[nextIdx].focus();
    } else {
      els.pageTitle.focus();
    }
    if (state.activeFilter !== 'UNREAD') {
      await fetchUnreadCount();
    }
  } catch (error) {
    showToast(error?.message || 'Không thể cập nhật trạng thái thông báo', 'error');
  }
}

async function markAllRead() {
  if (state.unreadCount === 0) {
    return;
  }
  els.markAllReadBtn.disabled = true;
  try {
    await api.patch('/notifications/read-all');
    showToast('Đã đánh dấu tất cả thông báo là đã đọc');
    state.page = 0;
    await loadNotifications();
    els.pageTitle.focus();
  } catch (error) {
    showToast(error?.message || 'Không thể đánh dấu tất cả đã đọc', 'error');
    els.markAllReadBtn.disabled = state.unreadCount === 0;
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
    link.addEventListener('click', async (event) => {
      if (!item.isRead) {
        event.preventDefault();
        try {
          await api.patch(`/notifications/${encodeURIComponent(item.id)}/read`);
          item.isRead = true;
          updateUnreadIndicators(Math.max(0, state.unreadCount - 1));
        } catch {
          // Vẫn mở trang liên quan nếu cập nhật trạng thái đọc gặp lỗi mạng
        }
        window.location.href = destination;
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
    readBtn.className = 'btn btn-outline notif-read-btn';
    readBtn.textContent = 'Đánh dấu đã đọc';
    readBtn.addEventListener('click', () => {
      const allBtns = Array.from(els.notifList.querySelectorAll('.notif-read-btn'));
      const currentIdx = Math.max(0, allBtns.indexOf(readBtn));
      markSingleRead(item, currentIdx);
    });

    actions.appendChild(readBtn);
    li.appendChild(actions);
  }

  return li;
}

function renderList() {
  els.notifError.hidden = true;
  clearElement(els.notifList);

  const isEmpty = state.items.length === 0;
  els.notifEmpty.hidden = !isEmpty;
  els.notifPagination.hidden = isEmpty || state.totalPages <= 1;

  const displayTotalPages = Math.max(1, state.totalPages);
  els.pageIndicator.textContent = `Trang ${state.page + 1} / ${displayTotalPages}`;
  els.prevPageBtn.disabled = state.page <= 0;
  els.nextPageBtn.disabled = state.page + 1 >= displayTotalPages;

  for (const item of state.items) {
    els.notifList.appendChild(createNotificationItem(item));
  }
}

function bindEvents() {
  els.markAllReadBtn.addEventListener('click', markAllRead);
  els.retryNotifBtn.addEventListener('click', () => loadNotifications());

  els.prevPageBtn.addEventListener('click', () => {
    if (state.page > 0) {
      state.page -= 1;
      loadNotifications();
    }
  });

  els.nextPageBtn.addEventListener('click', () => {
    if (state.page + 1 < state.totalPages) {
      state.page += 1;
      loadNotifications();
    }
  });

  els.filterButtons.forEach((btn) => {
    btn.addEventListener('click', () => {
      const nextFilter = btn.dataset.filter || 'ALL';
      if (nextFilter === state.activeFilter) {
        return;
      }
      state.activeFilter = nextFilter;
      state.page = 0;
      els.filterButtons.forEach((b) => {
        const active = b === btn;
        b.classList.toggle('is-active', active);
        b.setAttribute('aria-selected', String(active));
      });
      loadNotifications();
    });
  });
  onRealtimeEvent('notification', () => {
    if (state.page === 0) {
      loadNotifications();
    }
  });

  onRealtimeEvent('unread-count', ({ unreadCount }) => {
    updateUnreadIndicators(unreadCount);
  });
}

async function init() {
  const session = await initMemberLayout();
  if (!session) {
    return;
  }
  bindEvents();
  await loadNotifications();
}

init();
