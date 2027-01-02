import { isLoggedIn, login } from '../core/auth.js';
import { openFirstPage } from '../core/guard.js';
import { renderPublicLayout } from '../core/layout.js';
import { showToast } from '../core/ui.js';
import { findBasicErrors, setUpAuthForm, takeLoginNotice } from './auth-form.js';

const LOCKED = 'Tài khoản đã bị khóa. Hãy liên hệ Trưởng họ hoặc Quản trị viên.';
const REASONS = {
  expired: 'Phiên đăng nhập đã hết hạn. Đăng nhập lại để tiếp tục.',
  locked: LOCKED,
};

renderPublicLayout();

const form = document.querySelector('#login-form');
const { button, showAlert, showErrors, setBusy, waitBeforeRetry } = setUpAuthForm(form);

if (isLoggedIn()) {
  openFirstPage();
} else {
  showAlert(REASONS[new URLSearchParams(location.search).get('reason')] ?? '');
  welcome();
  // Nút bị khóa sẵn trong HTML: bấm trước khi tệp này tải xong thì trình duyệt tự gửi biểu mẫu tới Nginx.
  button.disabled = false;
}

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  if (button.disabled) {
    return; // Đang gửi hoặc đang phải chờ; phím Enter vẫn gửi được biểu mẫu khi nút bị khóa.
  }
  showAlert('');
  if (showErrors(findBasicErrors(form))) {
    return;
  }
  setBusy('Đang đăng nhập...');
  try {
    await login(form.email.value, form.password.value);
    await openFirstPage();
  } catch (error) {
    setBusy('');
    showLoginError(error);
  }
});

function showLoginError(error) {
  switch (error.code) {
    case 'VALID_001':
      if (!showErrors(error.details ?? {})) {
        showAlert(error.message);
      }
      break;
    case 'AUTH_003':
      showAlert(LOCKED);
      break;
    case 'RATE_001':
      waitBeforeRetry(error.retryAfterSeconds);
      break;
    default:
      showAlert(error.message);
  }
}

/** Vừa đăng ký, đổi hoặc đặt lại mật khẩu xong: điền sẵn email và báo kết quả. */
function welcome() {
  const arrival = takeLoginNotice();
  if (!arrival) {
    return;
  }
  form.email.value = arrival.email;
  form.password.focus();
  showToast(arrival.notice);
}
