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
      throw new Error('Không tải được dữ liệu mẫu');
    }

    const data = await response.json();

    renderTree(container, data);

    window.lucide?.createIcons();
  } catch (error) {
    const message = error instanceof Error ? error.message : 'Không tải được cây gia phả';

    container.textContent = message;
    showToast(message, 'error');
  }
}

init();
