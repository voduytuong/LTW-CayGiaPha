import { calculateLayout } from './layout.js';

export function renderTree(container, data) {
  const layout = calculateLayout(data);
  const positions = new Map(layout.nodes.map((node) => [node.id, node]));

  container.replaceChildren();

  const canvas = document.createElement('div');
  canvas.style.position = 'relative';
  canvas.style.width = `${layout.width}px`;
  canvas.style.height = `${layout.height}px`;

  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');

  svg.setAttribute('width', layout.width);
  svg.setAttribute('height', layout.height);
  svg.style.position = 'absolute';
  svg.style.inset = '0';

  for (const edge of layout.edges) {
    const a = positions.get(edge.source);
    const b = positions.get(edge.target);

    if (!a || !b) continue;

    const path = document.createElementNS(ns, 'path');
    const spouse = ['MARRIED', 'DIVORCED'].includes(edge.type);

    if (spouse) {
      const left = Math.min(a.x, b.x) + 90;
      const right = Math.max(a.x, b.x) - 90;

      path.setAttribute(
        'd',
        `M ${left} ${a.y} V ${a.y - 55}
                 H ${right} V ${b.y}`,
      );
    } else {
      const middle = (a.y + b.y) / 2;

      path.setAttribute(
        'd',
        `M ${a.x} ${a.y + 40}
                 V ${middle} H ${b.x}
                 V ${b.y - 40}`,
      );
    }

    path.setAttribute('fill', 'none');
    path.setAttribute('stroke', 'var(--secondary)');
    path.setAttribute('stroke-width', '2');

    if (['ADOPTED', 'STEP', 'DIVORCED'].includes(edge.type)) {
      path.setAttribute('stroke-dasharray', '6 4');
    }

    svg.append(path);

    if (edge.type === 'DIVORCED') {
      const label = document.createElementNS(ns, 'text');
      label.setAttribute('x', (a.x + b.x) / 2);
      label.setAttribute('y', a.y - 60);
      label.setAttribute('text-anchor', 'middle');
      label.setAttribute('font-size', '13');
      label.textContent = 'Ly hôn';
      svg.append(label);
    }
  }

  canvas.append(svg);

  for (const node of layout.nodes) {
    const card = document.createElement('div');

    card.className = 'tree-card';

    if (node.isDeceased) {
      card.classList.add('deceased');
    }

    card.style.left = `${node.x - 90}px`;
    card.style.top = `${node.y - 40}px`;

    const name = document.createElement('strong');
    name.textContent = node.fullName;

    const years = document.createElement('span');
    years.textContent = node.isDeceased
      ? `${node.birthYear ?? '?'} – ${node.deathYear ?? '?'}`
      : `Sinh: ${node.birthYear ?? '?'}`;

    const generation = document.createElement('span');
    generation.textContent = `Đời ${node.generation}`;

    card.append(name, years, generation);
    canvas.append(card);
  }

  container.append(canvas);
}
