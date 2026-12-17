/**
 * graph-visualizer.js — Renders the debt settlement network graph
 * in the dark glassmorphic UI theme.
 *
 * Primary engine: vis-network (when loaded from CDN).
 * Built-in fallback engine: self-contained interactive SVG directed graph
 * (guarantees the graph always renders even if external CDNs are blocked/offline).
 *
 * @param {string} containerId  - The DOM element ID to render into
 * @param {Array}  settlements  - Array of SettlementDTO:
 *   { fromUserId, fromUserName, toUserId, toUserName, amount }
 */

const activeNetworks = new Map();

function destroyDebtGraph(containerId) {
    if (activeNetworks.has(containerId)) {
        try {
            activeNetworks.get(containerId).destroy();
        } catch (_) {
            // Ignore cleanup errors if DOM was already cleared
        }
        activeNetworks.delete(containerId);
    }
}

function renderDebtGraph(containerId, settlements) {
    const container = document.getElementById(containerId);
    if (!container) return;

    destroyDebtGraph(containerId);
    container.innerHTML = '';

    if (!settlements || settlements.length === 0) {
        return;
    }

    // Dark glassmorphic node palette matching styles.css
    const palette = [
        { bg: 'rgba(76, 29, 149, 0.78)',  border: '#8b5cf6', font: '#ede9fe', glow: 'rgba(139, 92, 246, 0.45)' },
        { bg: 'rgba(19, 78, 74, 0.78)',   border: '#14b8a6', font: '#ccfbf1', glow: 'rgba(20, 184, 166, 0.45)' },
        { bg: 'rgba(30, 58, 95, 0.80)',   border: '#38bdf8', font: '#e0f2fe', glow: 'rgba(56, 189, 248, 0.45)' },
        { bg: 'rgba(127, 29, 29, 0.78)',  border: '#f43f5e', font: '#ffe4e6', glow: 'rgba(244, 63, 94, 0.45)' },
        { bg: 'rgba(61, 42, 0, 0.80)',    border: '#f59e0b', font: '#fef3c7', glow: 'rgba(245, 158, 11, 0.45)' },
    ];

    let colorIdx = 0;
    const userColorMap = new Map();
    const userMetaMap  = new Map();

    function getUserColor(userId) {
        if (!userColorMap.has(userId)) {
            userColorMap.set(userId, palette[colorIdx % palette.length]);
            colorIdx++;
        }
        return userColorMap.get(userId);
    }

    // Track total outgoing (owes) and incoming (receives) per user for rich tooltips
    settlements.forEach((item) => {
        const amt = parseFloat(item.amount) || 0;
        const fromName = item.fromUserName || 'Member';
        const toName = item.toUserName || 'Member';
        if (!userMetaMap.has(item.fromUserId)) {
            userMetaMap.set(item.fromUserId, { id: item.fromUserId, name: fromName, owes: 0, receives: 0 });
        }
        if (!userMetaMap.has(item.toUserId)) {
            userMetaMap.set(item.toUserId, { id: item.toUserId, name: toName, owes: 0, receives: 0 });
        }
        userMetaMap.get(item.fromUserId).owes += amt;
        userMetaMap.get(item.toUserId).receives += amt;
    });

    // Use vis-network when available, otherwise use built-in SVG dark glassmorphic renderer
    if (typeof vis !== 'undefined' && typeof vis.Network === 'function' && typeof vis.DataSet === 'function') {
        renderWithVisNetwork(containerId, container, settlements, userMetaMap, getUserColor);
    } else {
        renderWithFallbackSvg(container, settlements, userMetaMap, getUserColor);
    }
}

function renderWithVisNetwork(containerId, container, settlements, userMetaMap, getUserColor) {
    const nodes = [];
    const edges = [];

    userMetaMap.forEach((u) => {
        const c = getUserColor(u.id);
        const roleSummary = u.owes > 0 && u.receives === 0
            ? `Owes ₹${u.owes.toFixed(2)}`
            : u.receives > 0 && u.owes === 0
                ? `Receives ₹${u.receives.toFixed(2)}`
                : `Pays ₹${u.owes.toFixed(2)} • Receives ₹${u.receives.toFixed(2)}`;

        nodes.push({
            id: u.id,
            label: u.name,
            title: `${u.name}\n${roleSummary}`,
            shape: 'box',
            color: {
                background: c.bg,
                border: c.border,
                highlight: { background: c.border, border: '#ffffff' },
                hover: { background: c.border, border: '#e2e8f0' },
            },
            font: { color: c.font, size: 13, face: 'Inter, system-ui, sans-serif', bold: { color: '#ffffff' } },
            borderWidth: 2,
            borderWidthSelected: 3,
            shapeProperties: { borderRadius: 12 },
            margin: { top: 10, right: 14, bottom: 10, left: 14 },
            shadow: { enabled: true, color: c.glow, size: 14, x: 0, y: 4 },
        });
    });

    settlements.forEach((item, index) => {
        const amtText = '₹' + parseFloat(item.amount).toLocaleString('en-IN', {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        });

        edges.push({
            id: `edge-${index}`,
            from: item.fromUserId,
            to: item.toUserId,
            label: amtText,
            title: `${item.fromUserName} pays ${item.toUserName} ${amtText}`,
            arrows: { to: { enabled: true, scaleFactor: 1.15, type: 'arrow' } },
            font: {
                color: '#e2e8f0',
                size: 12,
                face: 'Inter, system-ui, sans-serif',
                align: 'middle',
                background: 'rgba(15, 15, 42, 0.92)',
                strokeWidth: 0,
            },
            color: { color: '#6c63ff', highlight: '#a78bfa', hover: '#38bdf8' },
            width: 2.4,
            hoverWidth: 1.2,
            smooth: { type: 'curvedCW', roundness: 0.18 },
        });
    });

    const data = {
        nodes: new vis.DataSet(nodes),
        edges: new vis.DataSet(edges),
    };

    const options = {
        autoResize: true,
        height: '100%',
        width: '100%',
        layout: {
            improvedLayout: true,
        },
        physics: {
            enabled: true,
            barnesHut: {
                gravitationalConstant: -3200,
                centralGravity: 0.35,
                springLength: 145,
                springConstant: 0.045,
                damping: 0.12,
                avoidOverlap: 0.5,
            },
            stabilization: {
                enabled: true,
                iterations: 150,
                fit: true,
            },
        },
        interaction: {
            hover: true,
            tooltipDelay: 120,
            zoomView: true,
            dragView: true,
            dragNodes: true,
            navigationButtons: false,
        },
        nodes: {
            widthConstraint: { minimum: 85, maximum: 165 },
        },
    };

    try {
        const network = new vis.Network(container, data, options);
        activeNetworks.set(containerId, network);

        network.once('stabilizationIterationsDone', () => {
            network.fit({ animation: false });
        });

        // Ensure proper fit after container layout settles (especially after display:none -> block)
        requestAnimationFrame(() => {
            setTimeout(() => {
                if (activeNetworks.get(containerId) === network) {
                    network.redraw();
                    network.fit({ animation: false });
                }
            }, 60);
        });
    } catch (err) {
        // Fallback to built-in SVG renderer if vis-network throws on canvas initialization
        renderWithFallbackSvg(container, settlements, userMetaMap, getUserColor);
    }
}

/**
 * Built-in dark glassmorphic interactive SVG graph renderer.
 * Used automatically whenever vis-network CDN is unavailable or fails.
 */
function renderWithFallbackSvg(container, settlements, userMetaMap, getUserColor) {
    const width = Math.max(container.clientWidth || 560, 420);
    const height = Math.max(container.clientHeight || 320, 320);
    const cx = width / 2;
    const cy = height / 2;

    const users = Array.from(userMetaMap.values());
    const count = users.length;
    const radiusX = count === 2 ? Math.min(width * 0.28, 165) : Math.min(width * 0.34, 175);
    const radiusY = count === 2 ? 0 : Math.min(height * 0.31, 105);

    const posMap = new Map();
    users.forEach((u, idx) => {
        const angle = count === 1
            ? 0
            : count === 2
                ? (idx === 0 ? Math.PI : 0)
                : -Math.PI / 2 + (2 * Math.PI * idx) / count;
        posMap.set(u.id, {
            x: cx + radiusX * Math.cos(angle),
            y: cy + radiusY * Math.sin(angle),
            user: u,
            color: getUserColor(u.id),
        });
    });

    const ns = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(ns, 'svg');
    svg.setAttribute('viewBox', `0 0 ${width} ${height}`);
    svg.setAttribute('width', '100%');
    svg.setAttribute('height', '100%');
    svg.style.display = 'block';

    // Defs: arrowhead markers
    const defs = document.createElementNS(ns, 'defs');
    defs.innerHTML = `
        <marker id="svg-arrow" viewBox="0 0 10 10" refX="8.5" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
            <path d="M 0 1 L 10 5 L 0 9 z" fill="#818cf8" />
        </marker>
        <marker id="svg-arrow-hover" viewBox="0 0 10 10" refX="8.5" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
            <path d="M 0 1 L 10 5 L 0 9 z" fill="#38bdf8" />
        </marker>
    `;
    svg.appendChild(defs);

    // Draw edges with curved quadratic paths + centered amount badges
    const edgeUpdaters = [];
    settlements.forEach((item) => {
        const from = posMap.get(item.fromUserId);
        const to = posMap.get(item.toUserId);
        if (!from || !to) return;

        const edgeGroup = document.createElementNS(ns, 'g');
        edgeGroup.style.cursor = 'pointer';

        const path = document.createElementNS(ns, 'path');
        path.setAttribute('fill', 'none');
        path.setAttribute('stroke', '#6c63ff');
        path.setAttribute('stroke-width', '2.5');
        path.setAttribute('marker-end', 'url(#svg-arrow)');

        const amtText = '₹' + parseFloat(item.amount).toLocaleString('en-IN', {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        });

        const pillW = Math.max(66, amtText.length * 8 + 16);
        const pill = document.createElementNS(ns, 'rect');
        pill.setAttribute('width', pillW);
        pill.setAttribute('height', 24);
        pill.setAttribute('rx', 12);
        pill.setAttribute('fill', 'rgba(15, 15, 42, 0.94)');
        pill.setAttribute('stroke', 'rgba(108, 99, 255, 0.6)');
        pill.setAttribute('stroke-width', '1');

        const label = document.createElementNS(ns, 'text');
        label.setAttribute('text-anchor', 'middle');
        label.setAttribute('fill', '#e2e8f0');
        label.setAttribute('font-size', '11.5');
        label.setAttribute('font-weight', '600');
        label.setAttribute('font-family', 'Inter, system-ui, sans-serif');
        label.textContent = amtText;

        function updateEdgeGeometry() {
            const dx = to.x - from.x;
            const dy = to.y - from.y;
            const dist = Math.hypot(dx, dy) || 1;
            const ux = dx / dist;
            const uy = dy / dist;

            const padStart = Math.min(42, dist * 0.25);
            const padEnd = Math.min(46, dist * 0.28);
            const sx = from.x + ux * padStart;
            const sy = from.y + uy * padStart;
            const ex = to.x - ux * padEnd;
            const ey = to.y - uy * padEnd;

            const nx = -uy;
            const ny = ux;
            const curveOffset = count <= 2 ? -24 : 26;
            const mx = (sx + ex) / 2 + nx * curveOffset;
            const my = (sy + ey) / 2 + ny * curveOffset;

            path.setAttribute('d', `M ${sx} ${sy} Q ${mx} ${my} ${ex} ${ey}`);

            const lx = 0.25 * sx + 0.5 * mx + 0.25 * ex;
            const ly = 0.25 * sy + 0.5 * my + 0.25 * ey;
            pill.setAttribute('x', lx - pillW / 2);
            pill.setAttribute('y', ly - 12);
            label.setAttribute('x', lx);
            label.setAttribute('y', ly + 4);
        }

        updateEdgeGeometry();
        edgeUpdaters.push(updateEdgeGeometry);

        const titleEl = document.createElementNS(ns, 'title');
        titleEl.textContent = `${item.fromUserName || 'Member'} pays ${item.toUserName || 'Member'} ${amtText}`;

        edgeGroup.addEventListener('mouseenter', () => {
            path.setAttribute('stroke', '#38bdf8');
            path.setAttribute('stroke-width', '3.2');
            path.setAttribute('marker-end', 'url(#svg-arrow-hover)');
            pill.setAttribute('stroke', '#38bdf8');
        });
        edgeGroup.addEventListener('mouseleave', () => {
            path.setAttribute('stroke', '#6c63ff');
            path.setAttribute('stroke-width', '2.5');
            path.setAttribute('marker-end', 'url(#svg-arrow)');
            pill.setAttribute('stroke', 'rgba(108, 99, 255, 0.6)');
        });

        edgeGroup.appendChild(titleEl);
        edgeGroup.appendChild(path);
        edgeGroup.appendChild(pill);
        edgeGroup.appendChild(label);
        svg.appendChild(edgeGroup);
    });

    // Draw glassmorphic draggable user nodes on top
    posMap.forEach((pos) => {
        const { user, color } = pos;
        const g = document.createElementNS(ns, 'g');
        g.style.cursor = 'grab';

        const displayName = user.name.length > 15 ? user.name.slice(0, 14) + '…' : user.name;
        const boxW = Math.max(96, displayName.length * 8 + 26);
        const boxH = 40;

        const rect = document.createElementNS(ns, 'rect');
        rect.setAttribute('width', boxW);
        rect.setAttribute('height', boxH);
        rect.setAttribute('rx', 12);
        rect.setAttribute('fill', color.bg);
        rect.setAttribute('stroke', color.border);
        rect.setAttribute('stroke-width', '2');

        const text = document.createElementNS(ns, 'text');
        text.setAttribute('text-anchor', 'middle');
        text.setAttribute('fill', color.font);
        text.setAttribute('font-size', '12.5');
        text.setAttribute('font-weight', '600');
        text.setAttribute('font-family', 'Inter, system-ui, sans-serif');
        text.style.userSelect = 'none';
        text.textContent = displayName;

        function positionNode() {
            rect.setAttribute('x', pos.x - boxW / 2);
            rect.setAttribute('y', pos.y - boxH / 2);
            text.setAttribute('x', pos.x);
            text.setAttribute('y', pos.y + 4.5);
        }
        positionNode();

        const roleText = user.owes > 0 && user.receives === 0
            ? `Owes ₹${user.owes.toFixed(2)}`
            : user.receives > 0 && user.owes === 0
                ? `Receives ₹${user.receives.toFixed(2)}`
                : `Pays ₹${user.owes.toFixed(2)} • Receives ₹${user.receives.toFixed(2)}`;

        const titleEl = document.createElementNS(ns, 'title');
        titleEl.textContent = `${user.name}\n${roleText}`;

        // Allow dragging nodes smoothly inside the SVG canvas
        let dragging = false;
        g.addEventListener('pointerdown', (e) => {
            dragging = true;
            g.style.cursor = 'grabbing';
            g.setPointerCapture(e.pointerId);
        });
        g.addEventListener('pointermove', (e) => {
            if (!dragging) return;
            const ctm = svg.getScreenCTM();
            if (!ctm) return;
            const ptX = (e.clientX - ctm.e) / ctm.a;
            const ptY = (e.clientY - ctm.f) / ctm.d;
            pos.x = Math.max(boxW / 2 + 8, Math.min(width - boxW / 2 - 8, ptX));
            pos.y = Math.max(boxH / 2 + 8, Math.min(height - boxH / 2 - 8, ptY));
            positionNode();
            edgeUpdaters.forEach(fn => fn());
        });
        const stopDrag = () => {
            dragging = false;
            g.style.cursor = 'grab';
        };
        g.addEventListener('pointerup', stopDrag);
        g.addEventListener('pointercancel', stopDrag);

        g.appendChild(titleEl);
        g.appendChild(rect);
        g.appendChild(text);
        svg.appendChild(g);
    });

    container.appendChild(svg);
}
