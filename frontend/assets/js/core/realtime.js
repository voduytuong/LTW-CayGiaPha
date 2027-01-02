/**
 * Kết nối thông báo tức thời qua Server-Sent Events (FR-72, FR-73, FR-74, NFR-06, NFR-36).
 *
 *   import { startRealtime, onRealtimeEvent, resolveNotificationUrl } from '../core/realtime.js';
 *
 *   startRealtime(); // initMemberLayout() gọi sẵn
 *   const off = onRealtimeEvent('notification', (item) => { ... });
 *
 * Mỗi trình duyệt chỉ mở một kết nối EventSource nhờ Web Locks API và chia sẻ sự kiện tới các tab khác
 * qua BroadcastChannel. Khi mất mạng hoặc máy chủ khởi động lại, tab giữ kết nối tự xin vé mới và nối lại
 * trong vòng 5 giây kèm lastEventId để nhận bù.
 */

import { ACCESS_TOKEN_KEY, api } from './api.js';
import { getUser } from './auth.js';

const CHANNEL_NAME = 'giapha.realtime';
const LOCK_NAME = 'giapha.sse.leader';
const LAST_EVENT_PREFIX = 'giapha.sse.lastEventId.';
const RECONNECT_DELAYS_MS = [1000, 2000, 4000];

const listeners = new Map();
let started = false;
let stopped = false;
let channel = null;
let eventSource = null;
let reconnectTimer = null;
let reconnectAttempt = 0;
let releaseLock = null;
let currentStatus = 'idle';
let onUnreadUpdate = null;

/** Trang đích khi bấm vào thông báo hoặc toast (FR-72). */
export function resolveNotificationUrl(item) {
  const payload = item?.payload || {};
  switch (item?.notificationType) {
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
    default:
      return null;
  }
}

/** Đăng ký lắng nghe sự kiện SSE ('notification', 'unread-count', 'membership-changed', 'pending-count', 'status'). */
export function onRealtimeEvent(eventType, handler) {
  if (!listeners.has(eventType)) {
    listeners.set(eventType, new Set());
  }
  listeners.get(eventType).add(handler);
  return () => {
    listeners.get(eventType)?.delete(handler);
  };
}

/** Cho layout.js đăng ký hàm cập nhật badge chuông mà không tạo vòng lặp import. */
export function bindUnreadCountHandler(handler) {
  onUnreadUpdate = handler;
}

function emitLocal(eventType, payload) {
  const set = listeners.get(eventType);
  if (!set) return;
  for (const handler of set) {
    try {
      handler(payload);
    } catch {
      // Lỗi ở một trang nghe sự kiện không làm ảnh hưởng các hàm khác.
    }
  }
}

function lastEventKey() {
  const user = getUser();
  return user?.id ? LAST_EVENT_PREFIX + user.id : null;
}

function getLastEventId() {
  const key = lastEventKey();
  return key ? localStorage.getItem(key) : null;
}

function saveLastEventId(id) {
  const key = lastEventKey();
  if (key && id) {
    localStorage.setItem(key, id);
  }
}

function updateBellStatus(status) {
  currentStatus = status;
  const bellLink = document.querySelector('.app-header a[href="/notifications.html"]');
  if (!bellLink) return;

  let dot = bellLink.querySelector('.realtime-dot');
  if (!dot) {
    dot = document.createElement('span');
    dot.className = 'realtime-dot';
    dot.setAttribute('aria-hidden', 'true');
    dot.hidden = true;
    bellLink.append(dot);
  }

  const reconnecting = status === 'reconnecting';
  dot.hidden = !reconnecting;
  if (reconnecting) {
    bellLink.setAttribute('title', 'Đang kết nối lại');
    bellLink.setAttribute('aria-label', 'Thông báo – Đang kết nối lại');
  } else {
    bellLink.removeAttribute('title');
    bellLink.removeAttribute('aria-label');
  }
}

function showNotificationToast(item) {
  if (!item?.title) return;
  let container = document.getElementById('appToastContainer');
  if (!container) {
    container = document.createElement('div');
    container.id = 'appToastContainer';
    container.className = 'toast-container';
    container.setAttribute('role', 'status');
    container.setAttribute('aria-live', 'polite');
    document.body.append(container);
  }

  const toast = document.createElement('div');
  toast.className = 'toast toast-success';

  const text = document.createElement('span');
  text.textContent = item.body ? `${item.title} — ${item.body}` : item.title;
  toast.append(text);

  const targetUrl = resolveNotificationUrl(item);
  if (targetUrl) {
    const link = document.createElement('a');
    link.href = targetUrl;
    link.className = 'btn btn-outline';
    link.textContent = 'Xem';
    toast.append(link);
  }
  container.append(toast);

  setTimeout(() => {
    toast.remove();
  }, 5000);
}

function handleIncomingEvent(eventType, payload, { showToast = true } = {}) {
  if (eventType === 'status') {
    updateBellStatus(payload);
    emitLocal('status', payload);
    return;
  }
  if (eventType === 'unread-count') {
    const count = Number(payload?.unreadCount ?? 0);
    onUnreadUpdate?.(count);
    emitLocal('unread-count', { unreadCount: count });
    return;
  }
  if (eventType === 'notification') {
    if (showToast && !document.hidden) {
      showNotificationToast(payload);
    }
    emitLocal('notification', payload);
    return;
  }
  emitLocal(eventType, payload);
}

function broadcast(eventType, payload) {
  try {
    channel?.postMessage({ eventType, payload });
  } catch {
    // Bỏ qua nếu kênh đã đóng.
  }
}

function dispatchFromLeader(eventType, payload) {
  handleIncomingEvent(eventType, payload, { showToast: true });
  broadcast(eventType, payload);
}

function closeStream() {
  if (reconnectTimer) {
    clearTimeout(reconnectTimer);
    reconnectTimer = null;
  }
  if (eventSource) {
    eventSource.close();
    eventSource = null;
  }
}

function scheduleReconnect() {
  if (stopped || !getUser()) {
    return;
  }
  if (reconnectTimer) {
    return;
  }
  dispatchFromLeader('status', 'reconnecting');
  const delay = RECONNECT_DELAYS_MS[Math.min(reconnectAttempt, RECONNECT_DELAYS_MS.length - 1)];
  reconnectAttempt += 1;
  reconnectTimer = setTimeout(() => {
    reconnectTimer = null;
    connectAsLeader();
  }, delay);
}

async function connectAsLeader() {
  if (stopped || !getUser()) {
    closeStream();
    return;
  }
  closeStream();

  let ticketData;
  try {
    ticketData = await api.post('/notifications/stream-tickets');
  } catch {
    scheduleReconnect();
    return;
  }

  if (stopped || !ticketData?.ticket) {
    return;
  }

  const params = new URLSearchParams({ ticket: ticketData.ticket });
  const lastId = getLastEventId();
  if (lastId) {
    params.set('lastEventId', lastId);
  }

  const source = new EventSource(`/api/v1/notifications/stream?${params.toString()}`);
  eventSource = source;

  source.onopen = () => {
    reconnectAttempt = 0;
    dispatchFromLeader('status', 'connected');
  };

  source.addEventListener('notification', (event) => {
    if (event.lastEventId) {
      saveLastEventId(event.lastEventId);
    }
    try {
      const data = JSON.parse(event.data);
      if (data?.id) {
        saveLastEventId(data.id);
      }
      dispatchFromLeader('notification', data);
    } catch {
      // Bỏ qua sự kiện sai định dạng JSON.
    }
  });

  source.addEventListener('unread-count', (event) => {
    try {
      dispatchFromLeader('unread-count', JSON.parse(event.data));
    } catch {
      // Bỏ qua sự kiện sai định dạng JSON.
    }
  });

  source.addEventListener('membership-changed', (event) => {
    try {
      dispatchFromLeader('membership-changed', JSON.parse(event.data));
    } catch {
      // Bỏ qua sự kiện sai định dạng JSON.
    }
  });

  source.addEventListener('pending-count', (event) => {
    try {
      dispatchFromLeader('pending-count', JSON.parse(event.data));
    } catch {
      // Bỏ qua sự kiện sai định dạng JSON.
    }
  });

  source.onerror = () => {
    if (eventSource !== source) {
      return;
    }
    source.close();
    eventSource = null;
    scheduleReconnect();
  };
}

function acquireLeadership() {
  if (typeof navigator === 'undefined' || !navigator.locks?.request) {
    connectAsLeader();
    return;
  }

  navigator.locks
    .request(LOCK_NAME, async () => {
      if (stopped || !getUser()) {
        return;
      }
      connectAsLeader();
      await new Promise((resolve) => {
        releaseLock = resolve;
      });
    })
    .catch(() => {
      if (!stopped && getUser()) {
        connectAsLeader();
      }
    });
}

/** Khởi động luồng thông báo tức thời cho phiên đăng nhập hiện tại (gọi nhiều lần vẫn an toàn). */
export function startRealtime() {
  if (started || !getUser() || typeof EventSource === 'undefined') {
    return;
  }
  started = true;
  stopped = false;

  if (typeof BroadcastChannel !== 'undefined') {
    channel = new BroadcastChannel(CHANNEL_NAME);
    channel.onmessage = (event) => {
      const { eventType, payload } = event.data || {};
      if (!eventType) return;
      // Chỉ hiện toast trên tab đang hoạt động để không bật trùng trên nhiều tab.
      handleIncomingEvent(eventType, payload, { showToast: !document.hidden });
    };
  }

  window.addEventListener('online', () => {
    if (!stopped && eventSource === null && releaseLock !== null) {
      reconnectAttempt = 0;
      connectAsLeader();
    }
  });

  window.addEventListener('storage', (event) => {
    if (event.key === ACCESS_TOKEN_KEY && !event.newValue) {
      stopRealtime();
    }
  });

  window.addEventListener('pagehide', () => {
    stopRealtime();
  });

  acquireLeadership();
}

/** Đóng luồng SSE và giải phóng khóa tab trưởng. */
export function stopRealtime() {
  stopped = true;
  started = false;
  closeStream();
  if (releaseLock) {
    releaseLock();
    releaseLock = null;
  }
  if (channel) {
    channel.close();
    channel = null;
  }
  if (currentStatus !== 'idle') {
    updateBellStatus('idle');
  }
}
