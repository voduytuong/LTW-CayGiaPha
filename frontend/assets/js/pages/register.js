import { api } from '../core/api.js';
import { isLoggedIn } from '../core/auth.js';
import { openFirstPage } from '../core/guard.js';
import { renderPublicLayout } from '../core/layout.js';
import {
  findBasicErrors,
  isOldEnough,
  parseDate,
  passwordError,
  setUpAuthForm,
  withReturnPath,
} from './auth-form.js';

renderPublicLayout();

const form = document.querySelector('#register-form');
const terms = document.querySelector('#terms');
const { button, showAlert, showErrors, setBusy } = setUpAuthForm(form);

// Đang đăng nhập mà đăng ký tiếp thì sau đó sẽ vào nhầm tài khoản cũ.
if (isLoggedIn()) {
  openFirstPage();
}

const updateButton = () => {
  button.disabled = !terms.checked;
};
terms.addEventListener('change', updateButton);
updateButton();

form.dateOfBirth.addEventListener('input', addDateSlashes);

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  if (button.disabled) {
    return;
  }
  showAlert('');
  if (showErrors(findErrors())) {
    return;
  }
  setBusy('Đang đăng ký...');
  terms.disabled = true; // Bấm vào ô này sẽ mở lại nút, gửi được hai lần.
  try {
    const user = await api.post('/users', {
      fullName: form.fullName.value,
      email: form.email.value,
      password: form.password.value,
      dateOfBirth: parseDate(form.dateOfBirth.value),
      phone: form.phone.value,
    });
    sessionStorage.setItem('giapha.newEmail', user.email);
    location.replace(withReturnPath('/login.html'));
  } catch (error) {
    setBusy('');
    terms.disabled = false;
    showRegisterError(error);
  }
});

function findErrors() {
  const errors = findBasicErrors(form);
  const birthDate = parseDate(form.dateOfBirth.value);

  errors.password ??= passwordError(form.password.value);
  if (form.passwordAgain.value !== form.password.value) {
    errors.passwordAgain ??= 'Hai lần nhập chưa khớp';
  }
  if (!birthDate) {
    errors.dateOfBirth ??= 'Ngày sinh chưa đúng, hãy nhập ngày/tháng/năm, ví dụ 20/08/1995';
  } else if (!isOldEnough(birthDate)) {
    errors.dateOfBirth = 'Bạn cần từ 16 tuổi trở lên để đăng ký';
  }
  return errors;
}

/** Máy chủ đã trả lời thì xóa mật khẩu, giữ các ô khác; mất mạng thì giữ hết để bấm gửi lại. */
function showRegisterError(error) {
  if (error.status > 0) {
    form.password.value = '';
    form.passwordAgain.value = '';
  }
  const errors = error.code === 'CONFLICT_001' ? { email: emailTaken() } : (error.details ?? {});
  if (!showErrors(errors)) {
    showAlert(error.message);
  }
}

function emailTaken() {
  return [
    'Email đã được sử dụng. ',
    link('Đăng nhập', withReturnPath('/login.html')),
    ' hoặc ',
    link('đặt lại mật khẩu', '/reset-password.html'),
    '.',
  ];
}

function link(text, href) {
  const element = document.createElement('a');
  element.textContent = text;
  element.href = href;
  return element;
}

/** Tự thêm dấu / khi gõ, vì bàn phím số trên điện thoại không có dấu này. */
function addDateSlashes(event) {
  const input = event.target;
  if (event.inputType !== 'insertText' || input.selectionEnd !== input.value.length) {
    return;
  }
  const text = input.value.replace(/\/{2,}/g, '/');
  input.value = /^\d{2}$|^\d{1,2}\/\d{2}$/.test(text) ? `${text}/` : text;
}
