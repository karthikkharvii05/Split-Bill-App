/**
 * group-details.js — All logic for the group-details.html page.
 * Handles: members list, add member, expense list, record expense (with Paid By),
 * and the settlement debt graph.
 */

let currentUser  = null;
let groupId      = null;
let groupMembers = []; // cache for "Paid By" dropdown

// ===================== INIT =====================
document.addEventListener('DOMContentLoaded', async () => {
    currentUser = await checkAuth();
    if (!currentUser) return;

    groupId = getQueryParam('id');
    if (!groupId) {
        showToast('No group ID specified.', 'error');
        setTimeout(() => window.location.href = '/index.html', 2000);
        return;
    }

    // Load everything
    await loadGroupDetails();
    await loadMembers();
    loadExpenses();
    loadSettlements();

    // Setup forms
    setupAddMemberForm();
    setupExpenseForm();

    // Refresh graph button
    document.getElementById('refresh-graph-btn').addEventListener('click', loadSettlements);

    // Close group button
    document.getElementById('close-group-btn').addEventListener('click', initiateVote);
});

// ===================== GROUP DETAILS =====================
async function loadGroupDetails() {
    try {
        const res = await apiFetch(`/api/groups/${groupId}`);
        if (!res.ok) throw new Error();
        const g = await res.json();

        document.title = `${g.name} | Smart Bill`;
        document.getElementById('group-name').textContent = g.name;
        document.getElementById('group-desc').textContent = g.description || '';

        const statusEl = document.getElementById('group-status');
        statusEl.textContent = g.status;
        statusEl.className = `status-badge ${g.status}`;

    } catch (err) {
        showToast('Failed to load group details.', 'error');
    }
}

// ===================== MEMBERS =====================
async function loadMembers() {
    const container   = document.getElementById('members-list');
    const countEl     = document.getElementById('member-count');
    const paidBySelect = document.getElementById('exp-paidby');

    container.innerHTML = '<div class="loading-text"><span class="loader"></span> Loading members...</div>';

    try {
        const res = await apiFetch(`/api/groups/${groupId}/members`);
        if (!res.ok) throw new Error();
        groupMembers = await res.json();

        countEl.textContent = groupMembers.length;

        // Render member list
        if (groupMembers.length === 0) {
            container.innerHTML = '<p style="color:var(--text-muted); font-size:0.85rem;">No members yet.</p>';
        } else {
            container.innerHTML = groupMembers.map(m => `
                <div class="member-item">
                    <div class="member-avatar">${escapeHtml(getInitials(m.fullName))}</div>
                    <div class="member-info">
                        <div class="member-name">${escapeHtml(m.fullName)}</div>
                        <div class="member-email">${escapeHtml(m.email)}</div>
                    </div>
                    ${m.admin ? '<span class="member-admin-badge">ADMIN</span>' : ''}
                </div>
            `).join('');
        }

        // Populate "Paid By" dropdown with member names
        paidBySelect.innerHTML = '<option value="" disabled selected>Select who paid...</option>';
        groupMembers.forEach(m => {
            const opt = document.createElement('option');
            opt.value = m.id;
            opt.textContent = m.fullName + (m.id == currentUser.id ? ' (You)' : '');
            paidBySelect.appendChild(opt);
        });

        // Pre-select current user
        if (currentUser) paidBySelect.value = currentUser.id;

    } catch (err) {
        container.innerHTML = '<p style="color:var(--danger); font-size:0.85rem;">Failed to load members.</p>';
    }
}

// ===================== ADD MEMBER FORM =====================
function setupAddMemberForm() {
    const form = document.getElementById('add-member-form');
    const btn  = document.getElementById('add-member-btn');

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        clearAlert('add-member-alert');

        const email = document.getElementById('member-email').value.trim();
        if (!email) {
            showAlert('add-member-alert', 'danger', 'Email address is required.');
            return;
        }

        btn.disabled = true;
        btn.innerHTML = '<span class="loader"></span> Adding...';

        try {
            const res = await apiFetch(`/api/groups/${groupId}/members`, {
                method: 'POST',
                body: JSON.stringify({ email })
            });

            const data = await res.json();

            if (res.ok) {
                showAlert('add-member-alert', 'success', `✓ ${data.message}`);
                document.getElementById('member-email').value = '';
                // Reload members list and refresh Paid By dropdown
                await loadMembers();
                showToast('Member added successfully!', 'success');
            } else {
                showAlert('add-member-alert', 'danger', data.error || 'Failed to add member.');
            }
        } catch (err) {
            showAlert('add-member-alert', 'danger', 'Network error. Please try again.');
        } finally {
            btn.disabled = false;
            btn.innerHTML = '<i class="bi bi-person-plus"></i> Add Member';
        }
    });
}

// ===================== EXPENSES =====================
async function loadExpenses() {
    const container = document.getElementById('expense-list');
    const countEl   = document.getElementById('expense-count');

    container.innerHTML = '<div class="loading-text"><span class="loader"></span> Loading expenses...</div>';

    try {
        const res = await apiFetch(`/api/groups/${groupId}/expenses`);
        if (!res.ok) throw new Error();
        const expenses = await res.json();

        countEl.textContent = expenses.length;

        if (expenses.length === 0) {
            container.innerHTML = `
                <div class="no-settlements" style="height:120px;">
                    <i class="bi bi-receipt" style="color:var(--text-muted);"></i>
                    <span>No expenses recorded yet.</span>
                </div>`;
            return;
        }

        container.innerHTML = expenses.map(e => `
            <div class="expense-item">
                <div class="expense-icon"><i class="bi bi-receipt"></i></div>
                <div class="expense-info">
                    <div class="expense-desc">${escapeHtml(e.description)}</div>
                    <div class="expense-paid-by">
                        Paid by <span>${escapeHtml(e.paidByName)}</span>
                        &nbsp;·&nbsp; ${formatDate(e.createdAt)}
                    </div>
                </div>
                <div class="expense-amount">${formatCurrency(e.totalAmount)}</div>
            </div>
        `).join('');

    } catch (err) {
        container.innerHTML = '<p style="color:var(--danger); font-size:0.85rem; padding:0.5rem 0;">Failed to load expenses.</p>';
    }
}

// ===================== RECORD EXPENSE FORM =====================
function setupExpenseForm() {
    const form = document.getElementById('expense-form');
    const btn  = document.getElementById('expense-btn');

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        clearAlert('expense-alert');

        const description  = document.getElementById('exp-desc').value.trim();
        const totalAmount  = parseFloat(document.getElementById('exp-amount').value);
        const paidByUserId = parseInt(document.getElementById('exp-paidby').value);

        if (!description) {
            showAlert('expense-alert', 'danger', 'Description is required.');
            return;
        }
        if (!totalAmount || totalAmount <= 0) {
            showAlert('expense-alert', 'danger', 'Enter a valid amount.');
            return;
        }
        if (!paidByUserId) {
            showAlert('expense-alert', 'danger', 'Please select who paid.');
            return;
        }

        btn.disabled = true;
        btn.innerHTML = '<span class="loader"></span> Recording...';

        try {
            const res = await apiFetch('/api/expenses', {
                method: 'POST',
                body: JSON.stringify({
                    description,
                    totalAmount,
                    groupId: parseInt(groupId),
                    paidByUserId,
                    splitType: 'EQUAL'
                })
            });

            const data = await res.json();

            if (res.ok) {
                showAlert('expense-alert', 'success', '✓ Expense recorded!');
                document.getElementById('exp-desc').value   = '';
                document.getElementById('exp-amount').value = '';
                // Reset paid-by to current user
                if (currentUser) document.getElementById('exp-paidby').value = currentUser.id;

                showToast(`Expense "${description}" recorded!`, 'success');

                // Reload expenses and refresh graph
                loadExpenses();
                loadSettlements();
            } else {
                showAlert('expense-alert', 'danger', data.error || 'Failed to record expense.');
            }
        } catch (err) {
            showAlert('expense-alert', 'danger', 'Network error. Please try again.');
        } finally {
            btn.disabled = false;
            btn.innerHTML = '<i class="bi bi-plus-circle"></i> Record Expense';
        }
    });
}

// ===================== SETTLEMENT GRAPH =====================
async function loadSettlements() {
    const container    = document.getElementById('debt-network-container');
    const noSettlement = document.getElementById('no-settlements');

    container.innerHTML = '<div class="loading-text" style="justify-content:center; height:100%; display:flex;"><span class="loader"></span></div>';
    noSettlement.style.display = 'none';

    try {
        const res = await apiFetch(`/api/groups/${groupId}/settlements`);
        if (!res.ok) throw new Error('Failed to fetch settlements');

        const settlements = await res.json();

        container.innerHTML = ''; // Clear loader

        if (settlements.length === 0) {
            container.style.display = 'none';
            noSettlement.style.display = 'flex';
        } else {
            container.style.display = 'block';
            noSettlement.style.display = 'none';
            // renderDebtGraph is defined in graph-visualizer.js
            renderDebtGraph('debt-network-container', settlements);
        }

    } catch (err) {
        container.innerHTML = '<p style="color:var(--danger); font-size:0.85rem; padding:1rem; text-align:center;">Failed to load settlements.</p>';
        showToast('Could not load settlement graph.', 'error');
    }
}

// ===================== VOTE =====================
async function initiateVote() {
    const btn     = document.getElementById('close-group-btn');
    const alertEl = document.getElementById('vote-alert');

    btn.disabled = true;
    btn.innerHTML = '<span class="loader"></span> Initiating...';
    alertEl.innerHTML = '';

    try {
        const res = await apiFetch(`/api/groups/${groupId}/vote/initiate`, { method: 'POST' });
        const data = await res.json();

        if (res.ok) {
            alertEl.innerHTML = `<div class="alert alert-success"><i class="bi bi-check-circle-fill"></i> ${data.message}</div>`;
            showToast('Closure vote initiated!', 'success');
        } else {
            alertEl.innerHTML = `<div class="alert alert-danger"><i class="bi bi-exclamation-circle-fill"></i> ${data.error}</div>`;
        }
    } catch (err) {
        alertEl.innerHTML = `<div class="alert alert-danger"><i class="bi bi-exclamation-circle-fill"></i> Network error.</div>`;
    } finally {
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-check-circle-fill"></i> Initiate Vote';
    }
}

// ===================== UTILITIES =====================
function escapeHtml(text) {
    const d = document.createElement('div');
    d.textContent = text || '';
    return d.innerHTML;
}
