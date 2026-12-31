/** Phóng to, thu nhỏ, kéo cây (FR-33). Mỗi lần vẽ lại cây thì gọi lại, phần gắn cho cây cũ được gỡ. */

const MIN_SCALE = 0.2;
const MAX_SCALE = 3;
const READABLE_SCALE = 0.5; // nhỏ hơn mức này thì chữ trên thẻ khó đọc
const NAME_ONLY_SCALE = 0.4; // nhỏ hơn mức này thì thẻ chỉ còn tên (SRS Bảng 4.3)
const DRAG_DISTANCE = 4; // nhích ít hơn thì vẫn là bấm vào thẻ, không phải kéo

let controller;

export function initViewport(container, canvas) {
  controller?.abort();
  controller = new AbortController();

  const { signal } = controller;

  let scale = 1;
  let x = 0;
  let y = 0;
  let fitted = false;
  let lastWidth = container.clientWidth;

  const pointers = new Map();

  const width = canvas.offsetWidth;
  const height = canvas.offsetHeight;

  canvas.style.transformOrigin = '0 0';

  function update() {
    canvas.style.transform = `translate(${x}px, ${y}px) scale(${scale})`;
    canvas.classList.toggle('is-name-only', scale < NAME_ONLY_SCALE);

    document.getElementById('treeZoomLevel').textContent = `${Math.round(scale * 100)}%`;
  }

  function fitScale() {
    return Math.min(
      (container.clientWidth - 32) / width,
      (container.clientHeight - 32) / height,
      1,
    );
  }

  function zoom(nextScale, cx, cy) {
    // Cây rộng thì mức "Vừa màn hình" có thể nhỏ hơn 20%
    const next = Math.max(Math.min(MIN_SCALE, fitScale()), Math.min(MAX_SCALE, nextScale));
    const ratio = next / scale;

    x = cx - (cx - x) * ratio;
    y = cy - (cy - y) * ratio;

    scale = next;
    fitted = false;
    update();
  }

  function zoomCenter(factor) {
    zoom(scale * factor, container.clientWidth / 2, container.clientHeight / 2);
  }

  function fit() {
    scale = fitScale();
    fitted = true;

    x = (container.clientWidth - width * scale) / 2;
    y = (container.clientHeight - height * scale) / 2;

    update();
  }

  function reset() {
    const root = canvas.querySelector('.tree-card');

    scale = 1;
    fitted = false;
    lastWidth = container.clientWidth;

    x = root ? container.clientWidth / 2 - root.offsetLeft - root.offsetWidth / 2 : 0;

    y = root ? 32 - root.offsetTop : 0;

    update();
  }

  container.addEventListener(
    'wheel',
    (event) => {
      event.preventDefault();

      const rect = container.getBoundingClientRect();

      // Theo độ dài lần cuộn: bàn di chuột gửi nhiều nấc nhỏ, vuốt ngang có deltaY = 0
      zoom(
        scale * Math.exp(-event.deltaY * 0.001),
        event.clientX - rect.left,
        event.clientY - rect.top,
      );
    },
    { passive: false, signal },
  );

  container.addEventListener(
    'pointerdown',
    (event) => {
      if (event.pointerType === 'mouse' && event.button !== 0) return;

      pointers.set(event.pointerId, {
        x: event.clientX,
        y: event.clientY,
      });

      container.classList.add('is-dragging');
    },
    { signal },
  );

  container.addEventListener(
    'pointermove',
    (event) => {
      const previous = pointers.get(event.pointerId);

      if (!previous) return;

      // Thả chuột ở ngoài khung trước khi kịp kéo
      if (event.buttons === 0) {
        endPointer(event);
        return;
      }

      if (!container.hasPointerCapture(event.pointerId)) {
        const distance = Math.hypot(event.clientX - previous.x, event.clientY - previous.y);

        if (pointers.size === 1 && distance < DRAG_DISTANCE) return;

        // Chỉ giữ con trỏ khi thật sự kéo, giữ ngay từ đầu thì thẻ không nhận được click
        container.setPointerCapture(event.pointerId);
      }

      const before = [...pointers.values()];

      pointers.set(event.pointerId, {
        x: event.clientX,
        y: event.clientY,
      });

      if (pointers.size === 1) {
        x += event.clientX - previous.x;
        y += event.clientY - previous.y;
        fitted = false;

        update();
      } else if (pointers.size === 2) {
        const after = [...pointers.values()];

        const oldDistance = Math.hypot(before[0].x - before[1].x, before[0].y - before[1].y);

        const newDistance = Math.hypot(after[0].x - after[1].x, after[0].y - after[1].y);

        if (oldDistance === 0) return;

        const rect = container.getBoundingClientRect();

        const oldX = (before[0].x + before[1].x) / 2 - rect.left;
        const oldY = (before[0].y + before[1].y) / 2 - rect.top;

        const newX = (after[0].x + after[1].x) / 2 - rect.left;
        const newY = (after[0].y + after[1].y) / 2 - rect.top;

        zoom(scale * (newDistance / oldDistance), oldX, oldY);

        x += newX - oldX;
        y += newY - oldY;

        update();
      }
    },
    { signal },
  );

  function endPointer(event) {
    // Chạm vào thẻ rồi kéo thì thẻ nhường con trỏ cho khung, không phải nhấc tay
    if (event.type === 'lostpointercapture' && event.target !== container) return;

    pointers.delete(event.pointerId);

    if (pointers.size === 0) {
      container.classList.remove('is-dragging');
    }
  }

  container.addEventListener('pointerup', endPointer, { signal });
  container.addEventListener('pointercancel', endPointer, { signal });
  container.addEventListener('lostpointercapture', endPointer, { signal });

  document.getElementById('treeZoomIn').addEventListener(
    'click',
    () => {
      zoomCenter(1.2);
    },
    { signal },
  );

  document.getElementById('treeZoomOut').addEventListener(
    'click',
    () => {
      zoomCenter(1 / 1.2);
    },
    { signal },
  );

  document.getElementById('treeFit').addEventListener('click', fit, { signal });
  document.getElementById('treeReset').addEventListener('click', reset, { signal });

  for (const button of document.querySelectorAll('.tree-toolbar button')) {
    button.disabled = false;
  }

  // Xoay điện thoại, đổi cỡ cửa sổ: đang vừa màn hình thì tính lại, không thì giữ phần đang xem ở giữa
  const observer = new ResizeObserver(() => {
    x += (container.clientWidth - lastWidth) / 2;
    lastWidth = container.clientWidth;

    if (fitted) fit();
    else update();
  });

  observer.observe(container);
  signal.addEventListener('abort', () => observer.disconnect());

  if (fitScale() < READABLE_SCALE) reset();
  else fit();
}
