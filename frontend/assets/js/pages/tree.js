import { initMemberLayout } from '../core/layout.js';
import { showToast } from '../core/ui.js';
import { renderTree } from '../tree/render.js';

async function init() {
  const session = await initMemberLayout();

  if (!session) return;

  const container = document.getElementById('treeContainer');

  if (!container) return;

  try {
    const response = await fetch('/assets/js/tree/tree.sample.json');

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`);
    }

    const data = await response.json();

    if (data.nodes.length === 0) {
      container.textContent = 'Chưa có thành viên nào trên cây.';
      return;
    }

    renderTree(container, data);

    window.lucide?.createIcons();
  } catch (error) {
    // Câu lỗi của trình duyệt là tiếng Anh ("Failed to fetch") nên chỉ ghi ra console
    console.error(error);

    const message = 'Không tải được cây gia phả, hãy kiểm tra mạng rồi thử lại';

    container.textContent = message;
    showToast(message, 'error');
  }
}

init();
