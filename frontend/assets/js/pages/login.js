import { isLoggedIn, login } from '../core/auth.js';
import { openFirstPage } from '../core/guard.js';
import { findBasicErrors, setUpAuthForm } from './auth-form.js';

const LOCKED = 'Tài khoản đã bị khóa. Hãy liên hệ Trưởng họ hoặc Quản trị viên.';
const REASONS = {
  expired: 'Phiên đăng nhập đã hết hạn. Đăng nhập lại để tiếp tục.',
  locked: LOCKED,
};
const DEFAULT_WAIT_SECONDS = 60;
const TOAST_MILLISECONDS = 4000;

const form = document.querySelector('#login-form');
const { button, showAlert, showErrors, setBusy } = setUpAuthForm(form);

if (isLoggedIn()) {
  openFirstPage();
} else {
  showAlert(REASONS[new URLSearchParams(location.search).get('reason')] ?? '');
  welcomeNewAccount();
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
      waitBeforeRetry(error.retryAfterSeconds ?? DEFAULT_WAIT_SECONDS);
      break;
    default:
      showAlert(error.message);
  }
}

/** Khóa nút và đếm ngược. Tính theo giờ kết thúc vì thẻ chạy nền bị trình duyệt làm chậm bộ đếm. */
function waitBeforeRetry(seconds) {
  const end = Date.now() + seconds * 1000;
  showAlert(`Bạn thử quá nhiều lần. Thử lại sau ${seconds} giây.`);
  const tick = () => {
    const left = Math.ceil((end - Date.now()) / 1000);
    setBusy(left > 0 ? `Đăng nhập (${left})` : '');
    if (left > 0) {
      setTimeout(tick, 1000);
    } else {
      showAlert('');
    }
  };
  tick();
}

/** Vừa đăng ký xong: điền sẵn email. Email đi qua sessionStorage, không nằm trên địa chỉ trang. */
function welcomeNewAccount() {
  const email = sessionStorage.getItem('giapha.newEmail');
  if (!email) {
    return;
  }
  sessionStorage.removeItem('giapha.newEmail');
  form.email.value = email;
  form.password.focus();

  const toast = document.querySelector('#toast');
  toast.hidden = false;
  toast.textContent = 'Đăng ký thành công. Mời bạn đăng nhập.';
  setTimeout(() => {
    toast.hidden = true;
  }, TOAST_MILLISECONDS);
}
