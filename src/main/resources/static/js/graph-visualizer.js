/**
 * graph-visualizer.js — Renders the debt settlement network graph
 * using the vis-network library.
 *
 * Called from group-details.js after fetching /api/groups/{id}/settlements.
 *
 * @param {string} containerId  - The DOM element ID to render into
 * @param {Array}  settlements  - Array of SettlementDTO:
 *   { fromUserId, fromUserName, toUserId, toUserName, amount }
 */
function renderDebtGraph(containerId, settlements) {
    const container = document.getElementById(containerId);
    if (!container || !settlements || settlements.length === 0) return;

    // Colour palette for different nodes
    const palette = [
        { bg: '#4c1d95', border: '#7c3aed', font: '#ddd6fe' },
        { bg: '#134e4a', border: '#0d9488', font: '#99f6e4' },
        { bg: '#7f1d1d', border: '#dc2626', font: '#fca5a5' },
        { bg: '#1e3a5f', border: '#0ea5e9', font: '#bae6fd' },
        { bg: '#3d2a00', border: '#f59e0b', font: '#fde68a' },
    ];
    let colorIdx = 0;
    const userColorMap = new Map();

    function getUserColor(userId) {
        if (!userColorMap.has(userId)) {
            userColorMap.set(userId, palette[colorIdx % palette.length]);
            colorIdx++;
        }
        return userColorMap.get(userId);
    }

    const nodesMap = new Map();
    const edges    = [];

    settlements.forEach((item, index) => {
        // Build unique nodes
        if (!nodesMap.has(item.fromUserId)) {
            const c = getUserColor(item.fromUserId);
            nodesMap.set(item.fromUserId, {
                id:    item.fromUserId,
                label: item.fromUserName,
                title: `${item.fromUserName}\n(Owes money)`,
                shape: 'ellipse',
                color: { background: c.bg, border: c.border, highlight: { background: c.border, border: c.border } },
                font:  { color: c.font, size: 14, face: 'Inter, sans-serif' },
                borderWidth: 2,
                margin: 10,
            });
        }

        if (!nodesMap.has(item.toUserId)) {
            const c = getUserColor(item.toUserId);
            nodesMap.set(item.toUserId, {
                id:    item.toUserId,
                label: item.toUserName,
                title: `${item.toUserName}\n(Should receive)`,
                shape: 'ellipse',
                color: { background: c.bg, border: c.border, highlight: { background: c.border, border: c.border } },
                font:  { color: c.font, size: 14, face: 'Inter, sans-serif' },
                borderWidth: 2,
                margin: 10,
            });
        }

        // Build directed edges
        edges.push({
            from:   item.fromUserId,
            to:     item.toUserId,
            label:  '₹' + parseFloat(item.amount).toFixed(2),
            arrows: { to: { enabled: true, scaleFactor: 1.2 } },
            font:   { color: '#e2e8f0', size: 12, face: 'Inter, sans-serif', align: 'middle', background: 'rgba(15,15,40,0.85)', strokeWidth: 0 },
            color:  { color: '#6c63ff', highlight: '#a78bfa', hover: '#a78bfa' },
            width:  2.5,
            smooth: { type: 'curvedCW', roundness: 0.15 },
        });
    });

    const data = {
        nodes: new vis.DataSet(Array.from(nodesMap.values())),
        edges: new vis.DataSet(edges),
    };

    const options = {
        layout: {
            improvedLayout: true,
        },
        physics: {
            enabled: true,
            barnesHut: {
                gravitationalConstant: -3000,
                centralGravity:        0.4,
                springLength:          120,
                springConstant:        0.04,
                damping:               0.09,
            },
            stabilization: { iterations: 150 },
        },
        interaction: {
            hover:           true,
            tooltipDelay:    150,
            zoomView:        false,
            dragView:        true,
            navigationButtons: false,
        },
        nodes: {
            widthConstraint: { minimum: 80, maximum: 150 },
        },
    };

    new vis.Network(container, data, options);
}