// Trang này không gọi API nên vẫn mở được khi backend dừng.
import { renderPublicLayout } from '../core/layout.js';

renderPublicLayout();

const now = new Date();
const time = document.getElementById('time');
time.dateTime = now.toISOString();
time.textContent = now.toLocaleString('vi-VN', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

// Nginx giữ nguyên địa chỉ của trang bị lỗi nên tải lại là mở lại đúng trang đó
document.getElementById('reload').addEventListener('click', () => location.reload());
