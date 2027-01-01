/** Phần dùng chung của các biểu mẫu tài khoản: báo lỗi, nút Hiện mật khẩu, ô ngày sinh, giữ trang cần quay lại. */

const LOGIN_PAGE = '/login.html';
const MIN_AGE = 16;
const EARLIEST_BIRTH_YEAR = 1900;
const RETURN_PARAMS = ['joinCode', 'next'];
const DEFAULT_WAIT_SECONDS = 60;

/** Gắn các phần chung vào trang, trả các hàm báo lỗi của biểu mẫu. Gọi sau renderPublicLayout(). */
export function setUpAuthForm(form) {
  keepReturnPath();
  form.querySelectorAll('.password-toggle').forEach(setUpPasswordToggle);

  const alert = form.querySelector('.form-alert');
  const button = form.querySelector('.submit-button');
  const buttonText = button.textContent;

  form.addEventListener('input', (event) => showFieldError(event.target, ''));

  const showAlert = (message) => {
    alert.textContent = message;
    alert.hidden = !message;
  };
  const setBusy = (text) => {
    button.disabled = Boolean(text);
    button.textContent = text || buttonText;
  };

  return {
    button,

    /** Lỗi chung nằm trên biểu mẫu, còn đó đến khi gửi lại. */
    showAlert,

    /** errors: { tênTrường: 'nội dung' hoặc mảng chữ và liên kết }. Trả true khi có lỗi. */
    showErrors(errors) {
      const inputs = [...form.elements].filter((input) => input.name);
      inputs.forEach((input) => showFieldError(input, errors[input.name] ?? ''));
      inputs.find((input) => errors[input.name])?.focus();
      return inputs.some((input) => errors[input.name]);
    },

    setBusy,

    /**
     * Gửi quá nhanh (RATE_001): khóa nút và đếm ngược. Tính theo giờ kết thúc vì thẻ chạy nền bị trình duyệt làm
     * chậm bộ đếm.
     */
    waitBeforeRetry(seconds) {
      const wait = seconds ?? DEFAULT_WAIT_SECONDS;
      const end = Date.now() + wait * 1000;
      showAlert(`Bạn thử quá nhiều lần. Thử lại sau ${wait} giây.`);
      const tick = () => {
        const left = Math.ceil((end - Date.now()) / 1000);
        setBusy(left > 0 ? `${buttonText} (${left})` : '');
        if (left > 0) {
          setTimeout(tick, 1000);
        } else {
          showAlert('');
        }
      };
      tick();
    },
  };
}

/** Lỗi bỏ trống và sai dạng email, lời báo giống máy chủ. */
export function findBasicErrors(form) {
  const errors = {};
  for (const input of form.elements) {
    if (input.required && !input.value.trim()) {
      errors[input.name] = input.dataset.missing;
    } else if (input.type === 'email' && input.validity.typeMismatch) {
      errors[input.name] = 'Email không đúng định dạng';
    }
  }
  return errors;
}

/** Địa chỉ trang đăng nhập hoặc đăng ký, giữ mã dòng họ và trang đang xem dở. */
export function withReturnPath(path) {
  const current = new URLSearchParams(location.search);
  const kept = new URLSearchParams();
  for (const name of RETURN_PARAMS) {
    if (current.get(name)) {
      kept.set(name, current.get(name));
    }
  }
  const query = kept.toString();
  return query ? `${path}?${query}` : path;
}

/**
 * Mở trang đăng nhập, điền sẵn email và hiện lời báo ở đó. Hai giá trị đi qua sessionStorage, không nằm trên địa chỉ
 * trang.
 */
export function openLoginPage(email, notice) {
  sessionStorage.setItem('giapha.newEmail', email);
  sessionStorage.setItem('giapha.loginNotice', notice);
  location.replace(withReturnPath(LOGIN_PAGE));
}

/** Lấy email và lời báo do openLoginPage để lại, mỗi lần chỉ dùng được một lần; null khi không có. */
export function takeLoginNotice() {
  const email = sessionStorage.getItem('giapha.newEmail');
  const notice = sessionStorage.getItem('giapha.loginNotice');
  sessionStorage.removeItem('giapha.newEmail');
  sessionStorage.removeItem('giapha.loginNotice');
  return email && { email, notice };
}

/** '20/08/1995' thành '1995-08-20'; null khi không phải ngày có thật. */
export function parseDate(text) {
  const parts = /^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})$|^(\d{2})(\d{2})(\d{4})$/.exec(text.trim());
  if (!parts) {
    return null;
  }
  const [day, month, year] = parts.slice(1).filter(Boolean).map(Number);
  const date = new Date(Date.UTC(year, month - 1, day));
  const isReal = date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
  return isReal && year >= EARLIEST_BIRTH_YEAR ? date.toISOString().slice(0, 10) : null;
}

/** Tự thêm dấu / khi gõ, vì bàn phím số trên điện thoại không có dấu này. Gắn vào sự kiện input. */
export function addDateSlashes(event) {
  const input = event.target;
  if (event.inputType !== 'insertText' || input.selectionEnd !== input.value.length) {
    return;
  }
  const text = input.value.replace(/\/{2,}/g, '/');
  input.value = /^\d{2}$|^\d{1,2}\/\d{2}$/.test(text) ? `${text}/` : text;
}

export function isOldEnough(isoDate, today = new Date()) {
  const [year, month, day] = isoDate.split('-').map(Number);
  return new Date(year + MIN_AGE, month - 1, day) <= today;
}

/** Cùng quy tắc với NewPassword ở máy chủ: BCrypt chỉ nhận tối đa 72 byte (SRS-39). */
export function passwordError(password) {
  const characters = [...password].length;
  if (characters < 8 || characters > 72) {
    return 'Mật khẩu từ 8 đến 72 ký tự';
  }
  return new TextEncoder().encode(password).length > 72
    ? 'Mật khẩu quá dài, hãy bớt ký tự hoặc bớt chữ có dấu'
    : null;
}

function showFieldError(input, content) {
  const error = document.getElementById(`${input.name}-error`);
  if (!error) {
    return;
  }
  error.replaceChildren(...[content].flat());
  error.hidden = !content;
  input.setAttribute('aria-invalid', String(Boolean(content)));
}

function setUpPasswordToggle(toggle) {
  const input = document.getElementById(toggle.getAttribute('aria-controls'));
  const label = input.labels[0].textContent.replace('*', '').trim().toLowerCase();
  const show = (visible) => {
    input.type = visible ? 'text' : 'password';
    toggle.textContent = visible ? 'Ẩn' : 'Hiện';
    toggle.setAttribute('aria-label', `${toggle.textContent} ${label}`);
  };
  show(false);
  toggle.addEventListener('click', () => show(input.type === 'password'));
}

function keepReturnPath() {
  for (const link of document.querySelectorAll('[data-keep-return]')) {
    link.href = withReturnPath(link.getAttribute('href'));
  }
}
