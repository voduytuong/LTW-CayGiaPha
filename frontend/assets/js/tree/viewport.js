export function initViewport(container, canvas) {
  let scale = 1;
  let x = 0;
  let y = 0;

  const pointers = new Map();

  const width = canvas.offsetWidth;
  const height = canvas.offsetHeight;

  canvas.style.transformOrigin = '0 0';

  function update() {
    canvas.style.transform = `translate(${x}px, ${y}px) scale(${scale})`;

    document.getElementById('treeZoomLevel').textContent = `${Math.round(scale * 100)}%`;
  }

  function zoom(nextScale, cx, cy) {
    const next = Math.max(0.2, Math.min(3, nextScale));
    const ratio = next / scale;

    x = cx - (cx - x) * ratio;
    y = cy - (cy - y) * ratio;

    scale = next;
    update();
  }

  function zoomCenter(factor) {
    zoom(scale * factor, container.clientWidth / 2, container.clientHeight / 2);
  }

  function fit() {
    scale = Math.max(
      0.2,
      Math.min((container.clientWidth - 32) / width, (container.clientHeight - 32) / height, 1),
    );

    x = (container.clientWidth - width * scale) / 2;
    y = (container.clientHeight - height * scale) / 2;

    update();
  }

  function reset() {
    const root = canvas.querySelector('.tree-card');

    scale = 1;

    x = root ? container.clientWidth / 2 - root.offsetLeft - root.offsetWidth / 2 : 0;

    y = root ? 32 - root.offsetTop : 0;

    update();
  }

  container.addEventListener(
    'wheel',
    (event) => {
      event.preventDefault();

      const rect = container.getBoundingClientRect();

      zoom(
        scale * (event.deltaY < 0 ? 1.1 : 0.9),
        event.clientX - rect.left,
        event.clientY - rect.top,
      );
    },
    { passive: false },
  );

  container.addEventListener('pointerdown', (event) => {
    if (event.pointerType === 'mouse' && event.button !== 0) return;

    container.setPointerCapture(event.pointerId);

    pointers.set(event.pointerId, {
      x: event.clientX,
      y: event.clientY,
    });

    container.classList.add('is-dragging');
  });

  container.addEventListener('pointermove', (event) => {
    const previous = pointers.get(event.pointerId);

    if (!previous) return;

    const before = [...pointers.values()];

    pointers.set(event.pointerId, {
      x: event.clientX,
      y: event.clientY,
    });

    if (pointers.size === 1) {
      x += event.clientX - previous.x;
      y += event.clientY - previous.y;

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
  });

  function endPointer(event) {
    pointers.delete(event.pointerId);

    if (pointers.size === 0) {
      container.classList.remove('is-dragging');
    }
  }

  container.addEventListener('pointerup', endPointer);
  container.addEventListener('pointercancel', endPointer);
  container.addEventListener('lostpointercapture', endPointer);

  document.getElementById('treeZoomIn').addEventListener('click', () => {
    zoomCenter(1.2);
  });

  document.getElementById('treeZoomOut').addEventListener('click', () => {
    zoomCenter(1 / 1.2);
  });

  document.getElementById('treeFit').addEventListener('click', fit);
  document.getElementById('treeReset').addEventListener('click', reset);

  fit();
}
