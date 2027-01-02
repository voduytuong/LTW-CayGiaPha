import { api } from '../core/api.js';
import { clearSession, getUser, logout, updateUser } from '../core/auth.js';
import { requireLogin, roleName } from '../core/guard.js';
import { refreshUnreadCount, renderLayout, renderPublicLayout } from '../core/layout.js';
import { showConfirm, showToast } from '../core/ui.js';
import {
  addDateSlashes,
  findBasicErrors,
  isOldEnough,
  openLoginPage,
  parseDate,
  passwordError,
  setUpAuthForm,
} from './auth-form.js';

const DESKTOP = window.matchMedia('(min-width: 768px)');

const status = document.querySelector('#status');
const form = document.querySelector('#profile-form');
const passwordForm = document.querySelector('#password-form');
const passwordCard = document.querySelector('#password');
const profileForm = setUpAuthForm(form);
const changeForm = setUpAuthForm(passwordForm);

let profile;
let saving = false;

start();

async function start() {
  await requireLogin();
  try {
    profile = await api.get('/users/me');
  } catch (error) {
    renderPublicLayout();
    status.textContent = error.message;
    return;
  }
  // Tên, vai trò có thể vừa đổi ở thiết bị khác hoặc do Quản trị viên đổi.
  updateUser({ fullName: profile.fullName, roles: profile.roles });
  renderFrame();
  renderFamily();
  fillForm();
  passwordForm.username.value = profile.email;
  changeForm.button.disabled = false;
  status.hidden = true;
  document.querySelector('#content').hidden = false;

  fitPasswordCard();
  DESKTOP.addEventListener('change', fitPasswordCard);
  openPasswordFromAddress();
  window.addEventListener('hashchange', openPasswordFromAddress);
}

/** Người chưa vào dòng họ nào không có thanh bên (SRS Bảng 4.2). */
function renderFrame() {
  const membership = profile.membership?.status === 'APPROVED' ? profile.membership : null;
  if (membership || isSystemAdmin()) {
    renderLayout({ user: getUser(), membership });
    refreshUnreadCount();
  } else {
    renderPublicLayout();
  }
}

function isSystemAdmin() {
  return profile.roles.includes('SYSTEM_ADMIN');
}

// ---------- Dòng họ của tôi ----------

function renderFamily() {
  const { membership } = profile;
  const rows = [];
  let note = '';
  let link = null;

  if (isSystemAdmin()) {
    note = 'Quản trị viên hệ thống không thuộc dòng họ nào.';
  } else if (membership?.status === 'APPROVED') {
    rows.push(
      ['Dòng họ', membership.familyName],
      ['Chi', membership.familyHead ? 'Cả họ' : (membership.branchName ?? 'Chưa gắn chi')],
      ['Vai trò', roleName(membership)],
    );
    link = ['Xem trên cây gia phả', '/tree.html'];
  } else if (membership?.status === 'PENDING') {
    note = `Yêu cầu gia nhập ${membership.familyName} đang chờ duyệt.`;
    link = ['Xem yêu cầu', '/pending.html'];
  } else {
    note = 'Bạn chưa thuộc dòng họ nào. Nhập mã dòng họ để xin gia nhập, hoặc tạo dòng họ mới.';
    link = ['Gia nhập hoặc tạo dòng họ', '/join-family.html'];
  }
  rows.push(['Vai trò hệ thống', isSystemAdmin() ? 'Quản trị viên' : 'Thành viên']);

  document
    .querySelector('#family-info')
    .replaceChildren(
      ...rows.flatMap(([label, value]) => [textElement('dt', label), textElement('dd', value)]),
    );
  const noteElement = document.querySelector('#family-note');
  noteElement.textContent = note;
  noteElement.hidden = !note;
  const linkElement = document.querySelector('#family-link');
  linkElement.hidden = !link;
  if (link) {
    [linkElement.textContent, linkElement.href] = link;
  }
}

function textElement(tag, text) {
  const element = document.createElement(tag);
  element.textContent = text;
  return element;
}

// ---------- Thông tin cá nhân ----------

function fillForm() {
  form.fullName.value = profile.fullName;
  form.querySelector('#email').value = profile.email;
  form.dateOfBirth.value = profile.dateOfBirth.split('-').reverse().join('/');
  form.phone.value = profile.phone ?? '';
  updateSaveButton();
}

/** Chỉ những trường khác với hồ sơ đang lưu; ngày gõ dở thì giá trị là null. */
function findChanges() {
  const changes = {};
  const fullName = form.fullName.value.trim();
  const phone = form.phone.value.trim();
  const dateOfBirth = parseDate(form.dateOfBirth.value);
  if (fullName !== profile.fullName) {
    changes.fullName = fullName;
  }
  if (phone !== (profile.phone ?? '')) {
    changes.phone = phone || null;
  }
  if (dateOfBirth !== profile.dateOfBirth) {
    changes.dateOfBirth = dateOfBirth;
  }
  return changes;
}

function updateSaveButton() {
  profileForm.button.disabled = saving || Object.keys(findChanges()).length === 0;
}

form.addEventListener('input', updateSaveButton);
form.dateOfBirth.addEventListener('input', addDateSlashes);

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  if (profileForm.button.disabled) {
    return;
  }
  profileForm.showAlert('');
  if (profileForm.showErrors(findProfileErrors())) {
    return;
  }
  saving = true;
  profileForm.setBusy('Đang lưu...');
  try {
    profile = await api.patch('/users/me', findChanges());
    updateUser({ fullName: profile.fullName });
    const accountName = document.querySelector('.account .link-label');
    if (accountName) {
      accountName.textContent = profile.fullName;
    }
    fillForm();
    showToast('Đã lưu thay đổi.');
  } catch (error) {
    if (!profileForm.showErrors(error.details)) {
      profileForm.showAlert(error.message);
    }
  } finally {
    saving = false;
    profileForm.setBusy('');
    updateSaveButton();
  }
});

function findProfileErrors() {
  const errors = findBasicErrors(form);
  const birthDate = parseDate(form.dateOfBirth.value);
  if (!birthDate) {
    errors.dateOfBirth ??= 'Ngày sinh chưa đúng, hãy nhập ngày/tháng/năm, ví dụ 20/08/1995';
  } else if (!isOldEnough(birthDate)) {
    errors.dateOfBirth = 'Ngày sinh phải đủ 16 tuổi trở lên';
  }
  return errors;
}

// ---------- Đổi mật khẩu ----------

passwordForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  if (changeForm.button.disabled) {
    return;
  }
  changeForm.showAlert('');
  if (changeForm.showErrors(findPasswordErrors())) {
    return;
  }
  const accepted = await showConfirm(
    'Bạn và mọi thiết bị khác phải đăng nhập lại bằng mật khẩu mới.',
    'Đổi mật khẩu?',
    'Đổi mật khẩu',
  );
  if (!accepted || changeForm.button.disabled) {
    return;
  }
  changeForm.setBusy('Đang đổi...');
  try {
    await api.put('/users/me/password', {
      currentPassword: passwordForm.currentPassword.value,
      newPassword: passwordForm.newPassword.value,
    });
    clearSession();
    openLoginPage(profile.email, 'Đã đổi mật khẩu. Đăng nhập bằng mật khẩu mới.');
  } catch (error) {
    changeForm.setBusy('');
    if (!changeForm.showErrors(error.details)) {
      changeForm.showAlert(error.message);
    }
  }
});

function findPasswordErrors() {
  const errors = findBasicErrors(passwordForm);
  errors.newPassword ??= passwordError(passwordForm.newPassword.value);
  if (passwordForm.newPasswordAgain.value !== passwordForm.newPassword.value) {
    errors.newPasswordAgain ??= 'Hai lần nhập chưa khớp';
  }
  return errors;
}

/** Máy tính luôn mở khối đổi mật khẩu; điện thoại thu gọn, trừ khi đang nhập dở. */
function fitPasswordCard() {
  const isTyping = [...passwordForm.querySelectorAll('.password-box input')].some(
    (input) => input.value,
  );
  passwordCard.open = DESKTOP.matches || isTyping;
  passwordCard.querySelector('summary').tabIndex = DESKTOP.matches ? -1 : 0;
}

/** Mục Đổi mật khẩu trong menu tài khoản mở /profile.html#password, kể cả khi đang ở trang này. */
function openPasswordFromAddress() {
  if (location.hash === '#password') {
    passwordCard.open = true;
    passwordCard.scrollIntoView();
    passwordForm.currentPassword.focus();
  }
}

document.querySelector('#logout').addEventListener('click', async () => {
  if (
    await showConfirm(
      'Các thiết bị khác vẫn đăng nhập.',
      'Đăng xuất khỏi thiết bị này?',
      'Đăng xuất',
    )
  ) {
    logout();
  }
});
