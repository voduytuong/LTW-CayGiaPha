/**
 * Toast và hộp xác nhận dùng chung. Trang phải gắn components.css.
 *
 *   showToast('Đã lưu thay đổi');            // tự ẩn sau 4 giây
 *   showToast('Không lưu được', 'error');    // ở lại đến khi bấm Đóng
 *
 *   // Tên nút là động từ cụ thể, câu hỏi nêu rõ hậu quả
 *   if (await showConfirm('Chi 2 sẽ bị xóa, không lấy lại được.', 'Xóa Chi 2?', 'Xóa chi')) { ... }
 */

// Thông báo dùng chung
export function showToast(message, type = 'success') {
  let container = document.getElementById('appToastContainer');

  if (!container) {
    container = document.createElement('div');
    container.id = 'appToastContainer';
    container.className = 'toast-container';
    container.setAttribute('role', 'status');
    container.setAttribute('aria-live', 'polite');

    document.body.append(container);
  }

  const labels = {
    success: 'Thành công',
    error: 'Lỗi',
    warning: 'Cảnh báo',
  };

  if (!Object.hasOwn(labels, type)) {
    type = 'success';
  }

  const toast = document.createElement('div');
  toast.className = 'toast toast-' + type;
  toast.textContent = labels[type] + ': ' + message;

  container.append(toast);

  if (type === 'error') {
    const closeButton = document.createElement('button');
    closeButton.type = 'button';
    closeButton.className = 'btn btn-outline';
    closeButton.textContent = 'Đóng';

    closeButton.addEventListener('click', () => {
      toast.remove();
    });

    toast.append(closeButton);
  } else {
    setTimeout(() => {
      toast.remove();
    }, 4000);
  }
}

// Hộp thoại xác nhận dùng chung
export function showConfirm(message, title = 'Xác nhận', confirmText = 'Xác nhận') {
  return new Promise((resolve) => {
    const dialog = document.createElement('dialog');
    dialog.className = 'dialog';
    dialog.setAttribute('aria-label', title);

    const heading = document.createElement('h2');
    heading.className = 'dialog-title';
    heading.textContent = title;

    const body = document.createElement('p');
    body.className = 'dialog-body';
    body.textContent = message;

    const footer = document.createElement('form');
    footer.method = 'dialog';
    footer.className = 'dialog-footer';

    const cancel = document.createElement('button');
    cancel.className = 'btn btn-outline';
    cancel.value = 'cancel';
    cancel.textContent = 'Hủy bỏ';

    const confirm = document.createElement('button');
    confirm.className = 'btn btn-primary';
    confirm.value = 'confirm';
    confirm.textContent = confirmText;

    footer.append(cancel, confirm);
    dialog.append(heading, body, footer);
    document.body.append(dialog);

    dialog.addEventListener(
      'close',
      () => {
        const accepted = dialog.returnValue === 'confirm';
        dialog.remove();
        resolve(accepted);
      },
      { once: true },
    );

    dialog.showModal();
    cancel.focus();
  });
}
