import { api, ApiError } from '../core/api.js';
import { initMemberLayout } from '../core/layout.js';
import { showToast } from '../core/ui.js';
import { renderTree } from '../tree/render.js';

const DEPTH = 3;

async function init() {
  const { membership } = await initMemberLayout();
  const container = document.getElementById('treeContainer');

  // Quản trị viên không thuộc dòng họ nào nên chọn dòng họ bằng địa chỉ trang (SRS-07)
  const familyId = membership?.familyId ?? new URLSearchParams(location.search).get('familyId');

  if (!familyId) {
    container.textContent = 'Vui lòng chọn dòng họ trước khi xem cây.';
    return;
  }

  try {
    const data = await api.get(`/families/${encodeURIComponent(familyId)}/tree`, { depth: DEPTH });

    if (data.nodes.length === 0) {
      container.textContent = 'Chưa có thành viên nào trên cây.';
      return;
    }

    renderTree(container, data);
  } catch (error) {
    // Lỗi của mã vẽ cây có câu tiếng Anh nên chỉ ghi ra console
    console.error(error);

    const message =
      error instanceof ApiError ? error.message : 'Không vẽ được cây gia phả, hãy tải lại trang';

    container.textContent = message;
    showToast(message, 'error');
  }
}

init();
