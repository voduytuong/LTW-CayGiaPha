// Trang xem thử khung dùng chung, dữ liệu giả nên không cần đăng nhập
import { renderLayout, updateUnreadCount } from '../core/layout.js';
import { showConfirm, showToast } from '../core/ui.js';

renderLayout({
  user: { fullName: 'Nguyễn Văn A' },
  membership: { familyName: 'Dòng họ Nguyễn', role: 'BRANCH_ADMIN', familyHead: true },
});
updateUnreadCount(3);

document.getElementById('testToast').addEventListener('click', () => {
  showToast('Lưu thông tin thành công!');
});

document.getElementById('testConfirm').addEventListener('click', async () => {
  const accepted = await showConfirm(
    'Chi 2 sẽ bị xóa khỏi dòng họ, không lấy lại được.',
    'Xóa Chi 2?',
    'Xóa chi',
  );

  if (accepted) {
    showToast('Đã xác nhận!');
  } else {
    showToast('Đã hủy thao tác!', 'warning');
  }
});
