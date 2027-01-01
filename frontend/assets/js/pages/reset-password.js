import { api } from '../core/api.js';
import { clearSession, getUser } from '../core/auth.js';
import { renderPublicLayout } from '../core/layout.js';
import { findBasicErrors, openLoginPage, passwordError, setUpAuthForm } from './auth-form.js';

const CODE_LENGTH = 8;

renderPublicLayout();

const guide = document.querySelector('.reset-guide');
const form = document.querySelector('#reset-form');
const { button, showAlert, showErrors, setBusy, waitBeforeRetry } = setUpAuthForm(form);

if (!window.matchMedia('(min-width: 768px)').matches) {
  guide.open = false;
}
button.disabled = false;

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  if (button.disabled) {
    return;
  }
  showAlert('');
  if (showErrors(findErrors())) {
    return;
  }
  setBusy('Đang đặt lại...');
  const email = form.email.value.trim();
  try {
    await api.post('/auth/password-resets', {
      email,
      code: readCode(),
      newPassword: form.newPassword.value,
    });
    // Mọi phiên của tài khoản này đã bị thu hồi. Đang đăng nhập bằng tài khoản khác thì giữ nguyên.
    if (getUser()?.email === email.toLowerCase()) {
      clearSession();
    }
    openLoginPage(email, 'Đã đặt lại mật khẩu. Đăng nhập bằng mật khẩu mới.');
  } catch (error) {
    setBusy('');
    showResetError(error);
  }
});

/** Người cấp đọc mã theo từng nhóm nên người nhập hay gõ thêm khoảng trắng. */
function readCode() {
  return form.code.value.replace(/\s/g, '').toUpperCase();
}

function findErrors() {
  const errors = findBasicErrors(form);
  if (readCode().length !== CODE_LENGTH) {
    errors.code ??= 'Mã gồm 8 ký tự';
  }
  errors.newPassword ??= passwordError(form.newPassword.value);
  if (form.newPasswordAgain.value !== form.newPassword.value) {
    errors.newPasswordAgain ??= 'Hai lần nhập chưa khớp';
  }
  return errors;
}

function showResetError(error) {
  if (error.code === 'RATE_001') {
    waitBeforeRetry(error.retryAfterSeconds);
  } else if (!showErrors(error.details)) {
    showAlert(
      error.code === 'VALID_001'
        ? `${error.message}. Nhập sai 5 lần thì phải xin mã mới.`
        : error.message,
    );
  }
}
