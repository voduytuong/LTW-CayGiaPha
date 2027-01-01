import { api } from '../../core/api.js';
import { updateUser } from '../../core/auth.js';
import { requireSystemAdmin, roleName } from '../../core/guard.js';
import { refreshUnreadCount, renderLayout } from '../../core/layout.js';
import { showConfirm, showToast } from '../../core/ui.js';

const PAGE_SIZE = 20;
const FAMILIES_PER_REQUEST = 100;
const MEMBER = 'MEMBER';
const BRANCH_ADMIN = 'BRANCH_ADMIN';
const SYSTEM_ADMIN = 'SYSTEM_ADMIN';
/** Khóa vì hồ sơ trên cây: mở khóa thì phải sửa hồ sơ trước (SRS-08). */
const LOCKED_BY_PROFILE = /đã mất|được thay/i;
const TIME = new Intl.DateTimeFormat('vi-VN', {
  timeZone: 'Asia/Ho_Chi_Minh',
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

const $ = (selector) => document.querySelector(selector);
const filters = $('#filters');
const rows = $('#rows');
const summary = $('#summary');
const lockDialog = $('#lock-dialog');
const assignDialog = $('#assign-dialog');
const codeDialog = $('#code-dialog');

let me;
let families = [];
/** Tài khoản của dòng đang mở menu hoặc hộp thoại. */
let selected = null;

start();

async function start() {
  const session = await requireSystemAdmin();
  me = session.user;
  renderLayout(session);
  refreshUnreadCount();
  setUpFilters();
  setUpDialogs();
  await Promise.all([loadUsers(0), loadFamilies()]);
}

/**
 * Vừa bị thu quyền ở nơi khác. Đọc lại vai trò trước khi rời trang, nếu không các trang khác vẫn coi người này là Quản
 * trị viên cho tới khi đăng nhập lại.
 */
async function leaveIfForbidden(error) {
  if (error.code !== 'PERM_001') {
    return;
  }
  try {
    const { roles } = await api.get('/users/me');
    updateUser({ roles });
  } catch {
    // Không đọc được thì vẫn rời trang, lần đăng nhập sau vai trò sẽ đúng.
  }
  location.replace('/403.html');
}

// ---------- Danh sách ----------

let requestNumber = 0;
let nextPage = 0;
let shown = 0;

/** append: nối thêm vào danh sách đang hiện, dùng cho nút Xem thêm trên điện thoại. */
async function loadUsers(page, append = false) {
  const current = ++requestNumber;
  summary.textContent = 'Đang tải…';
  $('#retry').hidden = true;
  $('#more').disabled = true;
  rows.setAttribute('aria-busy', 'true');
  try {
    const params = Object.fromEntries(new FormData(filters));
    const result = await api.getPage('/admin/users', {
      ...params,
      q: params.q.trim(),
      page,
      size: PAGE_SIZE,
    });
    if (current !== requestNumber) {
      return; // Người dùng đã đổi điều kiện lọc trong lúc chờ.
    }
    showUsers(result, append);
  } catch (error) {
    leaveIfForbidden(error);
    if (current === requestNumber) {
      summary.textContent = error.message;
      $('#retry').hidden = false;
      $('#retry').onclick = () => loadUsers(page, append);
    }
  } finally {
    if (current === requestNumber) {
      rows.removeAttribute('aria-busy');
      $('#more').disabled = false;
    }
  }
}

function showUsers({ items, page, totalPages, totalElements }, append) {
  const newRows = items.map(createRow);
  const first = append ? 1 : page * PAGE_SIZE + 1;
  if (append) {
    rows.append(...newRows);
  } else {
    rows.replaceChildren(...newRows);
  }
  shown = append ? shown + items.length : items.length;
  nextPage = page + 1;
  const isEmpty = totalElements === 0;
  $('.table-wrapper').hidden = isEmpty;
  $('#empty').hidden = !isEmpty;
  summary.textContent = isEmpty
    ? ''
    : `Hiện ${first} đến ${first + shown - 1} trong ${totalElements} tài khoản`;
  $('#more').hidden = nextPage >= totalPages;
  showPager(page, totalPages);
}

/** Trang đầu, trang cuối và các trang quanh trang đang xem. */
function showPager(page, totalPages) {
  const buttons = [];
  if (totalPages > 1) {
    buttons.push(pageButton('‹', page - 1, 'Trang trước', page === 0));
    let previous = -1;
    for (let i = 0; i < totalPages; i++) {
      if (i !== 0 && i !== totalPages - 1 && Math.abs(i - page) > 1) {
        continue;
      }
      if (i > previous + 1) {
        buttons.push(createElement('span', '…'));
      }
      const button = pageButton(String(i + 1), i, `Trang ${i + 1}`);
      if (i === page) {
        button.className = 'btn btn-primary';
        button.setAttribute('aria-current', 'page');
      }
      buttons.push(button);
      previous = i;
    }
    buttons.push(pageButton('›', page + 1, 'Trang sau', page === totalPages - 1));
  }
  $('#pager').replaceChildren(...buttons);
}

function pageButton(text, page, label, disabled = false) {
  const button = createElement('button', text, 'btn btn-outline');
  button.type = 'button';
  button.disabled = disabled;
  button.setAttribute('aria-label', label);
  button.addEventListener('click', () => loadUsers(page));
  return button;
}

function createRow(user) {
  const row = document.createElement('tr');
  row.dataset.id = user.id;
  const isAdmin = user.roles.includes(SYSTEM_ADMIN);
  const isLocked = user.status === 'LOCKED';

  const action = createElement('button', '⋯', 'btn btn-outline row-action');
  action.type = 'button';
  action.setAttribute('aria-label', `Thao tác với ${user.fullName}`);
  action.setAttribute('aria-haspopup', 'menu');
  action.addEventListener('click', () => openMenu(user, action));

  const [family, position] = describeFamily(user);
  const status = createElement('span', isLocked ? 'Đã khóa' : 'Hoạt động', 'status-badge');
  status.classList.toggle('is-locked', isLocked);
  if (isLocked) {
    status.title = `Lý do: ${user.lockReason}`;
  }

  row.append(
    createCell(
      'col-name',
      createElement('strong', user.fullName),
      createElement('small', user.email),
    ),
    createCell(
      isAdmin ? 'col-role is-admin' : 'col-role',
      isAdmin ? 'Quản trị viên' : 'Thành viên',
    ),
    createCell('col-family', family, ...(position ? [createElement('small', position)] : [])),
    createCell('col-status', status),
    createCell('col-login', user.lastLoginAt ? formatTime(user.lastLoginAt) : 'Chưa đăng nhập'),
    createCell('col-actions', action),
  );
  return row;
}

/** [tên dòng họ, vai trò và chi]. */
function describeFamily({ membership, roles }) {
  if (roles.includes(SYSTEM_ADMIN)) {
    return ['—', ''];
  }
  if (membership?.status === 'PENDING') {
    return [membership.familyName, 'Đang chờ duyệt'];
  }
  if (membership?.status !== 'APPROVED') {
    return ['Chưa có dòng họ', ''];
  }
  return [
    membership.familyName,
    [roleName(membership), membership.branchName].filter(Boolean).join(', '),
  ];
}

function createCell(className, ...content) {
  const cell = document.createElement('td');
  cell.className = className;
  cell.append(...content);
  return cell;
}

function createElement(tag, text, className = '') {
  const element = document.createElement(tag);
  element.textContent = text;
  element.className = className;
  return element;
}

/** '07/01/2027 08:00', luôn theo giờ Việt Nam. */
function formatTime(isoTime) {
  const part = Object.fromEntries(
    TIME.formatToParts(new Date(isoTime)).map(({ type, value }) => [type, value]),
  );
  return `${part.day}/${part.month}/${part.year} ${part.hour}:${part.minute}`;
}

/** Vẽ lại một dòng sau khi đổi; dòng không có trên trang đang xem thì bỏ qua. */
function updateRow(user) {
  rows.querySelector(`[data-id="${user.id}"]`)?.replaceWith(createRow(user));
}

// ---------- Bộ lọc ----------

function setUpFilters() {
  let timer;
  const reload = () => {
    clearTimeout(timer);
    loadUsers(0);
  };
  filters.addEventListener('submit', (event) => {
    event.preventDefault();
    reload();
  });
  filters.q.addEventListener('input', () => {
    clearTimeout(timer);
    timer = setTimeout(reload, 300);
  });
  filters.addEventListener('change', (event) => {
    if (event.target !== filters.q) {
      reload();
    }
  });
  // Đợi trình duyệt trả các ô về mặc định rồi mới tải lại.
  filters.addEventListener('reset', () => setTimeout(reload));
  $('#more').addEventListener('click', () => loadUsers(nextPage, true));

  const toggle = $('#toggle-filters');
  toggle.addEventListener('click', () => {
    const isOpen = $('#more-filters').classList.toggle('is-open');
    toggle.setAttribute('aria-expanded', String(isOpen));
  });
}

async function loadFamilies() {
  try {
    let page = 0;
    let totalPages;
    do {
      const result = await api.getPage('/families', {
        page,
        size: FAMILIES_PER_REQUEST,
        sort: 'name,asc',
      });
      families.push(...result.items);
      totalPages = result.totalPages;
      page++;
    } while (page < totalPages);
  } catch (error) {
    leaveIfForbidden(error);
    showToast('Không tải được danh sách dòng họ. Hãy tải lại trang.', 'error');
  }
  filters.familyId.append(...families.map(({ name, id }) => new Option(name, id)));
}

// ---------- Menu của từng dòng ----------

const menu = $('#row-menu');
let menuButton = null;

function openMenu(user, button) {
  const wasOpen = menuButton === button;
  closeMenu();
  if (wasOpen) {
    return;
  }
  selected = user;
  menuButton = button;
  menu.replaceChildren(
    ...actionsFor(user).map(([label, run]) => {
      const item = createElement('button', label);
      item.type = 'button';
      item.setAttribute('role', 'menuitem');
      item.addEventListener('click', () => {
        closeMenu();
        run(user);
      });
      return item;
    }),
  );
  menu.hidden = false;
  button.setAttribute('aria-expanded', 'true');

  const place = button.getBoundingClientRect();
  const fitsBelow = place.bottom + menu.offsetHeight + 8 <= window.innerHeight;
  menu.style.top = `${fitsBelow ? place.bottom + 4 : Math.max(8, place.top - menu.offsetHeight - 4)}px`;
  menu.style.left = `${Math.max(8, place.right - menu.offsetWidth)}px`;
  menu.firstElementChild.focus();
}

function closeMenu() {
  menuButton?.setAttribute('aria-expanded', 'false');
  menuButton = null;
  menu.hidden = true;
}

/** Dòng của chính mình không có Khóa và Thu quyền, vì máy chủ luôn từ chối. */
function actionsFor(user) {
  const isMe = user.id === me.id;
  const isAdmin = user.roles.includes(SYSTEM_ADMIN);
  const isLocked = user.status === 'LOCKED';
  const actions = [];
  if (isLocked) {
    actions.push(['Mở khóa', unlock]);
  } else if (!isMe) {
    actions.push(['Khóa tài khoản', openLockDialog]);
  }
  if (!isAdmin) {
    actions.push(['Cấp quyền Quản trị viên', grantAdmin], ['Gán dòng họ', openAssignDialog]);
  } else if (!isMe) {
    actions.push(['Thu quyền Quản trị viên', revokeAdmin]);
  }
  if (!isLocked) {
    actions.push(['Cấp mã đặt lại mật khẩu', issueCode]);
  }
  return actions;
}

document.addEventListener('click', (event) => {
  if (!menu.contains(event.target) && event.target !== menuButton) {
    closeMenu();
  }
});
window.addEventListener('scroll', closeMenu, { capture: true, passive: true });
window.addEventListener('resize', closeMenu);
menu.addEventListener('keydown', (event) => {
  const items = [...menu.children];
  const step = { ArrowDown: 1, ArrowUp: -1 }[event.key];
  if (step) {
    event.preventDefault();
    items.at((items.indexOf(document.activeElement) + step) % items.length).focus();
  } else if (event.key === 'Escape' || event.key === 'Tab') {
    const button = menuButton;
    closeMenu();
    button?.focus();
  }
});

// ---------- Thao tác có hỏi lại ----------

/** Gửi yêu cầu, vẽ lại dòng và báo kết quả; lỗi hiện bằng toast. */
async function change(send, doneText) {
  try {
    updateRow(await send());
    showToast(doneText);
  } catch (error) {
    leaveIfForbidden(error);
    showToast(error.message, 'error');
  }
}

async function unlock(user) {
  const reminder = LOCKED_BY_PROFILE.test(user.lockReason)
    ? ' Nếu khóa nhầm, hãy sửa hồ sơ trên cây trước; mở khóa không tự gắn lại hồ sơ.'
    : '';
  const message = `Lý do khóa: ${user.lockReason.replace(/\.$/, '')}.${reminder} Sau khi mở, ${user.fullName} đăng nhập lại được.`;
  if (await showConfirm(message, 'Mở khóa tài khoản?', 'Mở khóa')) {
    await change(() => api.delete(`/admin/users/${user.id}/lock`), `Đã mở khóa ${user.fullName}.`);
  }
}

async function grantAdmin(user) {
  const message = `${user.fullName} sẽ xem được dữ liệu của mọi dòng họ, khóa tài khoản và đổi cấu hình hệ thống. Người này cần đăng nhập lại để thấy các trang quản trị.`;
  if (await showConfirm(message, 'Cấp quyền Quản trị viên?', 'Cấp quyền')) {
    await change(
      () => api.put(`/admin/users/${user.id}/roles/SYSTEM_ADMIN`),
      `Đã cấp quyền Quản trị viên cho ${user.fullName}.`,
    );
  }
}

async function revokeAdmin(user) {
  const message = `${user.fullName} mất quyền quản trị ngay lập tức, tài khoản vẫn dùng được.`;
  if (await showConfirm(message, 'Thu quyền Quản trị viên?', 'Thu quyền')) {
    await change(
      () => api.delete(`/admin/users/${user.id}/roles/SYSTEM_ADMIN`),
      `Đã thu quyền Quản trị viên của ${user.fullName}.`,
    );
  }
}

// ---------- Hộp thoại ----------

function setUpDialogs() {
  for (const button of document.querySelectorAll('.dialog [data-close]')) {
    button.addEventListener('click', () => button.closest('dialog').close());
  }
  lockDialog.querySelector('form').addEventListener('submit', submitLock);
  assignDialog.querySelector('form').addEventListener('submit', submitAssignment);
  const { familyId, role, branchId } = assignDialog.querySelector('form').elements;
  familyId.addEventListener('change', () => {
    loadBranches();
    explainAssignment();
  });
  role.addEventListener('change', explainAssignment);
  branchId.addEventListener('change', explainAssignment);
  $('#copy-code').addEventListener('click', copyCode);
  // Mã chỉ hiện một lần: đóng hộp thoại thì không để lại trong trang.
  codeDialog.addEventListener('close', () => $('#reset-code').replaceChildren());
}

/**
 * Gửi biểu mẫu trong hộp thoại, trả true khi thành công. Lỗi hiện dưới đúng ô hoặc ngay trong hộp thoại, vì toast nằm
 * dưới lớp phủ của hộp thoại.
 */
async function submit(dialog, send) {
  const button = dialog.querySelector('[type=submit]');
  showFormErrors(dialog, {});
  button.disabled = true;
  try {
    await send();
    dialog.close();
    return true;
  } catch (error) {
    leaveIfForbidden(error);
    if (!showFormErrors(dialog, error.details)) {
      showAlert(dialog, error.message);
    }
    return false;
  } finally {
    button.disabled = false;
  }
}

function showAlert(dialog, message) {
  const alert = dialog.querySelector('.dialog-alert');
  alert.textContent = message;
  alert.hidden = !message;
}

function showFormErrors(dialog, errors) {
  let found = false;
  showAlert(dialog, '');
  for (const slot of dialog.querySelectorAll('.form-error')) {
    const message = errors[slot.dataset.for] ?? '';
    slot.textContent = message;
    dialog
      .querySelector(`[name=${slot.dataset.for}]`)
      .setAttribute('aria-invalid', Boolean(message));
    found ||= Boolean(message);
  }
  return found;
}

function openLockDialog(user) {
  showFormErrors(lockDialog, {});
  lockDialog.querySelector('form').reset();
  $('#lock-text').textContent =
    `${user.fullName} sẽ bị đăng xuất khỏi mọi thiết bị và không đăng nhập được.`;
  lockDialog.showModal();
  lockDialog.querySelector('textarea').focus();
}

async function submitLock(event) {
  event.preventDefault();
  const user = selected;
  const reason = event.target.reason.value.trim();
  if (!reason) {
    showFormErrors(lockDialog, { reason: 'Cần nhập lý do khóa' });
    return;
  }
  const done = await submit(lockDialog, async () => {
    updateRow(await api.put(`/admin/users/${user.id}/lock`, { reason }));
  });
  if (done) {
    showToast(`Đã khóa ${user.fullName}.`);
  }
}

function openAssignDialog(user) {
  const form = assignDialog.querySelector('form');
  const { membership } = user;
  showFormErrors(assignDialog, {});
  form.reset();
  $('#assign-text').textContent = `Tài khoản: ${user.fullName} (${user.email})`;
  form.familyId.replaceChildren(
    new Option('Chọn dòng họ', ''),
    ...families.map(({ name, id }) => new Option(name, id)),
  );
  if (['APPROVED', 'PENDING'].includes(membership?.status)) {
    form.familyId.value = membership.familyId;
    form.role.value = membership.role;
  }
  loadBranches(membership?.branchId);
  explainAssignment();
  assignDialog.showModal();
}

/** Chưa có danh sách chi thì ô Chi trống không có nghĩa là bổ nhiệm Trưởng họ, nên chưa cho bấm Gán. */
let branchesReady = false;

/** Danh sách chi của dòng họ đang chọn. */
async function loadBranches(chosen = null) {
  const { familyId, branchId } = assignDialog.querySelector('form').elements;
  const family = familyId.value;
  branchId.replaceChildren(new Option('Không chọn chi', ''));
  branchesReady = false;
  if (!family) {
    return;
  }
  try {
    const branches = await api.get(`/families/${family}/branches`);
    if (familyId.value === family) {
      branchId.append(...branches.map(({ name, id }) => new Option(name, id)));
      branchId.value = branches.some(({ id }) => id === chosen) ? chosen : '';
      branchesReady = true;
      explainAssignment();
    }
  } catch (error) {
    showFormErrors(assignDialog, { branchId: error.message });
  }
}

/** Ai là Trưởng họ sẽ được thay; lưu lại để vẽ lại dòng của người đó sau khi gán. */
let currentHead = null;
let explainNumber = 0;

/** Nói rõ hậu quả trước khi bấm Gán: bổ nhiệm Trưởng họ (SRS-17), rời dòng họ cũ. */
async function explainAssignment() {
  const current = ++explainNumber;
  const form = assignDialog.querySelector('form');
  const button = form.querySelector('[type=submit]');
  const notice = $('#assign-notice');
  const user = selected;
  const family = families.find(({ id }) => id === form.familyId.value);
  const becomesHead = family && form.role.value === BRANCH_ADMIN && !form.branchId.value;
  const messages = [];
  currentHead = null;

  if (becomesHead) {
    button.disabled = true; // Chưa biết đang thay ai thì chưa cho bấm.
    try {
      const { items } = await api.getPage('/admin/users', {
        familyId: family.id,
        familyHead: true,
        size: 1,
      });
      if (current !== explainNumber) {
        return;
      }
      currentHead = items.find(({ id }) => id !== user.id) ?? null;
      messages.push(
        `Không chọn chi nghĩa là Trưởng họ: ${user.fullName} sẽ là Trưởng họ của ${family.name}.`,
        currentHead
          ? `Trưởng họ hiện tại ${currentHead.fullName} sẽ chuyển về Thành viên.`
          : items.length
            ? 'Người này đang là Trưởng họ.'
            : 'Dòng họ này chưa có Trưởng họ.',
      );
    } catch (error) {
      if (current !== explainNumber) {
        return;
      }
      messages.push(`Không kiểm tra được Trưởng họ hiện tại: ${error.message}`);
      button.disabled = true;
      showNotice(notice, messages);
      return;
    }
  }

  const { membership } = user;
  if (family && membership?.status === 'APPROVED') {
    if (membership.familyId !== family.id) {
      messages.push(
        `${user.fullName} sẽ rời ${membership.familyName}${membership.familyHead ? ', dòng họ đó sẽ không còn Trưởng họ' : ''}.`,
      );
    } else if (membership.familyHead && !becomesHead) {
      messages.push(`${user.fullName} thôi làm Trưởng họ, ${family.name} sẽ không còn Trưởng họ.`);
    }
  } else if (family && membership?.status === 'PENDING' && membership.familyId !== family.id) {
    messages.push(`Yêu cầu đang chờ vào ${membership.familyName} sẽ bị hủy.`);
  }
  button.disabled = Boolean(family) && !branchesReady;
  showNotice(notice, messages);
}

function showNotice(notice, messages) {
  notice.textContent = messages.join(' ');
  notice.hidden = messages.length === 0;
}

async function submitAssignment(event) {
  event.preventDefault();
  const user = selected;
  const replaced = currentHead;
  const { familyId, role, branchId } = event.target.elements;
  if (!familyId.value) {
    showFormErrors(assignDialog, { familyId: 'Bạn chưa chọn dòng họ' });
    return;
  }
  const done = await submit(assignDialog, async () => {
    updateRow(
      await api.put(`/admin/users/${user.id}/membership`, {
        familyId: familyId.value,
        role: role.value === BRANCH_ADMIN ? BRANCH_ADMIN : MEMBER,
        branchId: branchId.value || null,
      }),
    );
  });
  if (!done) {
    return;
  }
  showToast(`Đã gán dòng họ cho ${user.fullName}.`);
  if (replaced && rows.querySelector(`[data-id="${replaced.id}"]`)) {
    updateRow(await api.get(`/admin/users/${replaced.id}`));
  }
}

async function issueCode(user) {
  try {
    const { code, expiresAt } = await api.post(`/users/${user.id}/password-reset-codes`);
    $('#reset-code').textContent = `${code.slice(0, 4)} ${code.slice(4)}`;
    $('#code-text').textContent =
      `Mã của ${user.fullName}, hết hạn lúc ${formatTime(expiresAt).slice(-5)}, dùng một lần. Mã chỉ hiện lần này; xác nhận đúng người rồi mới đọc mã.`;
    codeDialog.showModal();
  } catch (error) {
    leaveIfForbidden(error);
    showToast(error.message, 'error');
  }
}

async function copyCode({ target }) {
  try {
    await navigator.clipboard.writeText($('#reset-code').textContent.replace(' ', ''));
  } catch {
    // Mở bằng địa chỉ IP trong mạng nhà thì trình duyệt không cho chép tự động.
    showToast('Trình duyệt chưa cho chép tự động. Hãy bôi đen mã rồi chép.', 'warning');
    return;
  }
  target.textContent = 'Đã chép';
  setTimeout(() => {
    target.textContent = 'Chép mã';
  }, 2000);
}
