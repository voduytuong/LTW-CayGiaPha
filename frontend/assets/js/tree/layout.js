export function calculateLayout(data) {
  const dagre = window.dagre;

  if (!dagre) {
    throw new Error('Chưa tải thư viện Dagre');
  }

  const graph = new dagre.graphlib.Graph();

  graph.setGraph({
    rankdir: 'TB',
    nodesep: 40,
    ranksep: 80,
    marginx: 30,
    marginy: 30,
  });

  graph.setDefaultEdgeLabel(() => ({}));

  for (const node of data.nodes) {
    graph.setNode(node.id, {
      width: 180,
      height: 80,
    });
  }

  for (const edge of data.edges) {
    if (
      edge.type !== 'MARRIED' &&
      edge.type !== 'DIVORCED' &&
      graph.hasNode(edge.source) &&
      graph.hasNode(edge.target)
    ) {
      graph.setEdge(edge.source, edge.target);
    }
  }

  dagre.layout(graph);

  const generations = new Map();

  for (const node of data.nodes) {
    if (!generations.has(node.generation)) {
      generations.set(node.generation, []);
    }

    generations.get(node.generation).push(node);
  }

  const nodes = [];

  for (const [generation, members] of generations) {
    members.sort((a, b) => graph.node(a.id).x - graph.node(b.id).x);

    members.forEach((node, index) => {
      nodes.push({
        ...node,
        x: 120 + index * 220,
        y: 70 + (generation - 1) * 160,
        width: 180,
        height: 80,
      });
    });
  }

  return {
    nodes,
    edges: data.edges,
    width: Math.max(240, ...nodes.map((n) => n.x + 120)),
    height: Math.max(140, ...nodes.map((n) => n.y + 70)),
  };
}
