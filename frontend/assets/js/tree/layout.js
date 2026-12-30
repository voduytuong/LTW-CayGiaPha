/**
 * Tính vị trí thẻ trên cây (FR-32). Vợ chồng được gộp thành một khối rồi đưa cho dagre, nhờ vậy vợ chồng luôn đứng
 * cạnh nhau, con nằm dưới đúng cha mẹ và đường nối của hai gia đình không đè lên nhau.
 */

/** Các loại cạnh hôn nhân của TreeEdge trong genealogy.yaml; loại còn lại là cha mẹ với con. */
export const SPOUSE_TYPES = ['MARRIED', 'DIVORCED', 'WIDOWED'];

const CARD_WIDTH = 180;
const CARD_HEIGHT = 80;
const SPOUSE_GAP = 80; // đủ chỗ cho nhãn "Đã ly hôn"
const BLOCK_GAP = 40;
const ROW_HEIGHT = 220;
const MARGIN = 50;

/** Trả bảng mã người → khối, mỗi khối là danh sách mã theo thứ tự từ trái sang phải. */
function groupSpouses(nodes, spouseEdges, hasParent) {
  const blockOf = new Map(nodes.map((node) => [node.id, [node.id]]));

  for (const { source, target } of spouseEdges) {
    const a = blockOf.get(source);
    const b = blockOf.get(target);

    if (a === b) continue;

    // Khối chuyển đi phải toàn dâu, rể (không có cha mẹ trên cây). Cả hai bên đều có cha mẹ thì để riêng
    const moveB = !b.some((id) => hasParent.has(id));

    if (!moveB && a.some((id) => hasParent.has(id))) continue;

    const [stay, move, partner, spouse] = moveB ? [a, b, source, target] : [b, a, target, source];

    if (move[0] !== spouse) move.reverse();

    // Tái hôn: người đã có vợ hoặc chồng bên phải thì người kế tiếp đứng bên trái, để cả hai cùng ở cạnh
    if (stay.length > 1 && stay[0] === partner) {
      stay.unshift(...[...move].reverse());
    } else {
      stay.push(...move);
    }

    move.forEach((id) => blockOf.set(id, stay));
  }

  return blockOf;
}

export function calculateLayout(data) {
  const dagre = window.dagre;

  if (!dagre) {
    throw new Error('Chưa tải thư viện Dagre');
  }

  const people = new Map(data.nodes.map((node) => [node.id, node]));
  const edges = data.edges.filter((edge) => people.has(edge.source) && people.has(edge.target));
  const spouseEdges = edges.filter((edge) => SPOUSE_TYPES.includes(edge.type));
  const parentEdges = edges.filter((edge) => !SPOUSE_TYPES.includes(edge.type));
  const hasParent = new Set(parentEdges.map((edge) => edge.target));

  const blockOf = groupSpouses(data.nodes, spouseEdges, hasParent);
  const blocks = [...new Set(blockOf.values())];
  const keyOf = (id) => blockOf.get(id)[0];

  const graph = new dagre.graphlib.Graph();

  graph.setGraph({ rankdir: 'TB', nodesep: BLOCK_GAP, ranksep: ROW_HEIGHT - CARD_HEIGHT });
  graph.setDefaultEdgeLabel(() => ({}));

  for (const block of blocks) {
    graph.setNode(block[0], {
      width: block.length * CARD_WIDTH + (block.length - 1) * SPOUSE_GAP,
      height: CARD_HEIGHT,
    });
  }

  for (const { source, target } of parentEdges) {
    if (keyOf(source) !== keyOf(target)) {
      graph.setEdge(keyOf(source), keyOf(target));
    }
  }

  dagre.layout(graph);

  // Hàng theo số đời; nhánh mở từ đời 3 thì đời 3 nằm ở hàng đầu
  const rows = new Map();

  for (const block of blocks) {
    const { generation } = people.get(block[0]);

    rows.set(generation, [...(rows.get(generation) ?? []), block]);
  }

  const firstGeneration = Math.min(...rows.keys());
  const nodes = [];

  for (const [generation, row] of rows) {
    const leftOf = (block) => graph.node(block[0]).x - graph.node(block[0]).width / 2;
    let free = -Infinity;

    row.sort((a, b) => leftOf(a) - leftOf(b));

    for (const block of row) {
      // dagre chỉ giữ khoảng cách trong hàng của nó, nên giữ lại lần nữa theo hàng số đời
      const left = Math.max(leftOf(block), free);

      block.forEach((id, index) => {
        nodes.push({
          ...people.get(id),
          x: MARGIN + left + CARD_WIDTH / 2 + index * (CARD_WIDTH + SPOUSE_GAP),
          y: MARGIN + CARD_HEIGHT / 2 + (generation - firstGeneration) * ROW_HEIGHT,
          width: CARD_WIDTH,
          height: CARD_HEIGHT,
        });
      });

      free = left + graph.node(block[0]).width + BLOCK_GAP;
    }
  }

  return {
    nodes,
    edges,
    width: Math.max(280, ...nodes.map((node) => node.x + CARD_WIDTH / 2 + MARGIN)),
    height: Math.max(180, ...nodes.map((node) => node.y + CARD_HEIGHT / 2 + MARGIN)),
  };
}
