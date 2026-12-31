import { calculateLayout, SPOUSE_TYPES } from './layout.js';
import { initViewport } from './viewport.js';

/** Dâu, rể: không có cha mẹ trên cây, đứng cạnh người có cha mẹ trên cây (SRS Bảng 4.3). */
function findInLaws(edges) {
  const isSpouse = (edge) => SPOUSE_TYPES.includes(edge.type);
  const hasParent = new Set(edges.filter((edge) => !isSpouse(edge)).map((edge) => edge.target));
  const inLaws = new Set();

  for (const { source, target } of edges.filter(isSpouse)) {
    if (hasParent.has(source) && !hasParent.has(target)) inLaws.add(target);
    if (hasParent.has(target) && !hasParent.has(source)) inLaws.add(source);
  }

  return inLaws;
}

export function renderTree(container, data) {
  const layout = calculateLayout(data);
  const inLaws = findInLaws(layout.edges);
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

  // Vẽ đường nối quan hệ
  for (const edge of layout.edges) {
    const a = positions.get(edge.source);
    const b = positions.get(edge.target);

    if (!a || !b) continue;

    const path = document.createElementNS(ns, 'path');
    const spouse = SPOUSE_TYPES.includes(edge.type);

    if (spouse) {
      const left = a.x < b.x ? a : b;
      const right = a.x < b.x ? b : a;

      const startX = left.x + 90;
      const endX = right.x - 90;

      if (Math.abs(a.x - b.x) <= 280 && a.y === b.y) {
        // Vợ chồng đứng cạnh nhau: nối ngang
        path.setAttribute('d', `M ${startX} ${left.y} L ${endX} ${right.y}`);
      } else {
        // Vợ chồng không đứng cạnh nhau: đi phía trên
        const laneY = Math.min(a.y, b.y) - 65;

        path.setAttribute(
          'd',
          `M ${left.x + 55} ${left.y - 40}
                     V ${laneY} H ${right.x}
                     V ${right.y - 40}`,
        );
      }
    } else {
      // Tách đường con nuôi khỏi đường con ruột
      const adopted = ['ADOPTED', 'STEP'].includes(edge.type);
      const middle = (a.y + b.y) / 2;
      const laneY = middle + (adopted ? 25 : -15);
      const startX = a.x + (adopted ? 55 : 0);

      path.setAttribute(
        'd',
        `M ${startX} ${a.y + 40}
                 V ${laneY} H ${b.x}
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
      label.setAttribute('y', a.y - 8);
      label.setAttribute('text-anchor', 'middle');
      label.setAttribute('font-size', '13');
      label.textContent = 'Đã ly hôn';
      svg.append(label);
    }
  }

  canvas.append(svg);

  // Vẽ thẻ thành viên
  for (const node of layout.nodes) {
    const card = document.createElement('div');
    card.className = 'tree-card';

    if (node.gender === 'MALE') {
      card.classList.add('tree-male');
    } else if (node.gender === 'FEMALE') {
      card.classList.add('tree-female');
    } else {
      card.classList.add('tree-neutral');
    }

    if (node.isDeceased === true) {
      card.classList.add('deceased');

      const ribbon = document.createElement('span');
      ribbon.className = 'tree-ribbon';
      ribbon.title = 'Đã mất';
      card.append(ribbon);
    }

    if (inLaws.has(node.id)) {
      card.classList.add('in-law');
    }

    card.style.left = `${node.x - 90}px`;
    card.style.top = `${node.y - 40}px`;

    const heading = document.createElement('div');
    heading.className = 'tree-card-heading';

    const genderIcon = document.createElement('span');
    genderIcon.className = 'tree-gender-icon';

    genderIcon.textContent = node.gender === 'MALE' ? '♂' : node.gender === 'FEMALE' ? '♀' : '○';

    genderIcon.setAttribute('aria-hidden', 'true');

    const name = document.createElement('strong');
    name.textContent = node.fullName;
    name.title = node.fullName;

    heading.append(genderIcon, name);

    const years = document.createElement('span');

    if (node.isDeceased === true) {
      years.textContent = `${node.birthYear ?? '?'} – ${node.deathYear ?? '?'}`;
    } else {
      years.textContent = `Sinh: ${node.birthYear ?? '?'}`;
    }

    card.append(heading, years);

    // Máy chủ không trả tình trạng còn sống khi người xem chỉ được biết tên và năm sinh của trẻ (NFR-26)
    if (typeof node.isDeceased === 'boolean') {
      const generation = document.createElement('span');
      generation.textContent = `Đời ${node.generation}`;
      card.append(generation);
    }

    canvas.append(card);
  }

  container.append(canvas);

  initViewport(container, canvas);

  window.lucide?.createIcons();
}
