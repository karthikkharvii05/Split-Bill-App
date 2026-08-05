/**
 * dashboard.js — Logic for the index.html dashboard page.
 */

let currentUser = null;

// ===================== INIT =====================
document.addEventListener('DOMContentLoaded', async () => {
    currentUser = await checkAuth();
    if (!currentUser) return;

    // Show user info
    const initials = getInitials(currentUser.name);
    document.getElementById('user-avatar').textContent      = initials;
    document.getElementById('user-name-chip').textContent   = currentUser.name;
    document.getElementById('welcome-name').textContent     = currentUser.name;

    // Setup logout
    document.getElementById('logout-btn').addEventListener('click', performLogout);

    // Setup create group form
    setupCreateGroupForm();

    // Load groups
    loadGroups();
});

// ===================== LOAD GROUPS =====================
async function loadGroups() {
    const loading = document.getElementById('groups-loading');
    const grid    = document.getElementById('group-grid');
    const empty   = document.getElementById('groups-empty');

    loading.style.display = 'flex';
    grid.style.display    = 'none';
    empty.style.display   = 'none';

    try {
        const res = await apiFetch('/api/groups');
        if (!res.ok) throw new Error('Failed to load groups');

        const groups = await res.json();

        loading.style.display = 'none';

        if (groups.length === 0) {
            empty.style.display = 'block';
            return;
        }

        grid.innerHTML = '';
        groups.forEach((group, idx) => {
            const card = createGroupCard(group, idx);
            grid.appendChild(card);
        });
        grid.style.display = 'grid';

    } catch (err) {
        loading.style.display = 'none';
        empty.style.display   = 'block';
        showToast('Failed to load groups. Please refresh.', 'error');
    }
}

// ===================== GROUP CARD =====================
function createGroupCard(group, idx) {
    const card = document.createElement('div');
    card.className = 'group-card';
    card.style.animationDelay = `${idx * 0.08}s`;

    const desc = group.description || 'No description';
    const statusBadge = group.status === 'CLOSED'
        ? `<span class="badge" style="background:rgba(244,63,94,0.12); border-color:rgba(244,63,94,0.25); color:#f87171;">Closed</span>`
        : `<span class="badge">Active</span>`;

    card.innerHTML = `
        <div class="group-icon"><i class="bi bi-wallet2"></i></div>
        <h3>${escapeHtml(group.name)}</h3>
        <p>${escapeHtml(desc)}</p>
        <div class="group-footer">
            <div style="display:flex; align-items:center; gap:0.5rem;">
                <span class="badge">
                    <i class="bi bi-people-fill"></i> ${group.memberCount} member${group.memberCount !== 1 ? 's' : ''}
                </span>
                ${statusBadge}
            </div>
            <a class="group-link" href="/group-details.html?id=${group.id}">
                Open <i class="bi bi-arrow-right"></i>
            </a>
        </div>
    `;

    card.addEventListener('click', (e) => {
        if (e.target.closest('a')) return; // Let links work
        window.location.href = `/group-details.html?id=${group.id}`;
    });

    return card;
}

// ===================== CREATE GROUP FORM =====================
function setupCreateGroupForm() {
    const form = document.getElementById('create-group-form');
    const btn  = document.getElementById('create-btn');

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        clearAlert('create-group-alert');

        const name = document.getElementById('group-name').value.trim();
        const desc = document.getElementById('group-desc').value.trim();

        if (!name) {
            showToast('Group name is required.', 'error');
            return;
        }

        btn.disabled = true;
        btn.innerHTML = '<span class="loader"></span> Creating...';

        try {
            const res = await apiFetch('/api/groups', {
                method: 'POST',
                body: JSON.stringify({ name, description: desc })
            });

            const data = await res.json();

            if (res.ok) {
                // Clear form
                document.getElementById('group-name').value = '';
                document.getElementById('group-desc').value = '';
                showToast(`Group "${name}" created successfully!`, 'success');
                loadGroups(); // Refresh list
            } else {
                showToast(data.error || 'Failed to create group.', 'error');
            }
        } catch (err) {
            showToast('Network error. Please try again.', 'error');
        } finally {
            btn.disabled = false;
            btn.innerHTML = '<i class="bi bi-plus-circle"></i> Create Group';
        }
    });
}

// ===================== UTILITIES =====================
function escapeHtml(text) {
    const d = document.createElement('div');
    d.textContent = text || '';
    return d.innerHTML;
}
