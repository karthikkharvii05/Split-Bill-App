/**
 * Dynamic Debt Network Graph Visualizer
 */
function renderDebtGraph(containerId, settlementsData) {
    const container = document.getElementById(containerId);
    if (!container) return;

    const nodesMap = new Map();
    const edges = [];

    // Build unique Nodes and directed Edges from settlement payload
    settlementsData.forEach((item, index) => {
        if (!nodesMap.has(item.fromUserId)) {
            nodesMap.set(item.fromUserId, { id: item.fromUserId, label: item.fromUserName, shape: 'circle', color: '#ff7675' });
        }
        if (!nodesMap.has(item.toUserId)) {
            nodesMap.set(item.toUserId, { id: item.toUserId, label: item.toUserName, shape: 'circle', color: '#55efc4' });
        }

        edges.push({
            from: item.fromUserId,
            to: item.toUserId,
            label: '$' + item.amount.toFixed(2),
            arrows: 'to',
            font: { align: 'horizontal', background: '#ffffff' },
            color: { color: '#0984e3' },
            width: 2
        });
    });

    const data = {
        nodes: Array.from(nodesMap.values()),
        edges: edges
    };

    const options = {
        physics: {
            enabled: true,
            barnesHut: {
                gravitationalConstant: -2000,
                centralGravity: 0.3,
                springLength: 95
            }
        },
        interaction: { hover: true }
    };

    new vis.Network(container, data, options);
}