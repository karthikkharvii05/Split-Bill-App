/**
 * group-details.js — All logic for the group details page.
 * Handles: members list, add member, expense list, record expense (with Paid By),
 * trip closure voting visibility & casting votes, and the settlement debt graph.
 */

let currentUser  = null;
let groupId      = null;
let groupMembers = []; // cache for "Paid By" dropdown
let currentGroup = null;

// ===================== INIT =====================
document.addEventListener('DOMContentLoaded', async () => {
    currentUser = await checkAuth();
    if (!currentUser) return;

    // Extract group ID from query param (?id=5) or URL path (e.g. /groups/5 or /groups/5/)
    groupId = getQueryParam('id');
    if (!groupId || isNaN(groupId)) {
        const pathParts = window.location.pathname.split('/').filter(Boolean);
        const lastPart  = pathParts[pathParts.length - 1];
        if (lastPart && !isNaN(lastPart)) {
            groupId = lastPart;
        }
    }

    if (!groupId) {
        showToast('No group ID specified.', 'error');
        setTimeout(() => window.location.href = '/', 2000);
        return;
    }

    // Load everything
    await loadGroupDetails();
    await loadMembers();
    loadExpenses();
    loadSettlements();
    loadVotes();

    // Setup forms & buttons
    setupAddMemberForm();
    setupExpenseForm();
    setupVoteActions();
    setupDeleteGroup();
    setupExcelPreviewModal();

    // Refresh graph button
    document.getElementById('refresh-graph-btn').addEventListener('click', loadSettlements);
});

// ===================== GROUP DETAILS =====================
async function loadGroupDetails() {
    try {
        const res = await apiFetch(`/api/groups/${groupId}`);
        if (!res.ok) throw new Error();
        currentGroup = await res.json();

        document.title = `${currentGroup.name} | Smart Bill`;
        document.getElementById('group-name').textContent = currentGroup.name;
        document.getElementById('group-desc').textContent = currentGroup.description || '';

        const statusEl = document.getElementById('group-status');
        statusEl.textContent = currentGroup.status;
        statusEl.className = `status-badge ${currentGroup.status}`;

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

        // Check if current user is admin
        const isAdmin = currentUser && groupMembers.some(m => m.id == currentUser.id && m.admin);

        // Render member list
        if (groupMembers.length === 0) {
            container.innerHTML = '<p style="color:var(--text-muted); font-size:0.85rem;">No members yet.</p>';
        } else {
            container.innerHTML = groupMembers.map(m => {
                const canRemove = isAdmin && currentUser && m.id != currentUser.id;
                const removeBtn = canRemove ? `
                    <button type="button" class="btn-remove-member" title="Remove ${escapeHtml(m.fullName)}" aria-label="Remove ${escapeHtml(m.fullName)}" onclick="removeMember(${m.id}, '${escapeHtml(m.fullName)}')">
                        <i class="bi bi-trash3"></i>
                    </button>
                ` : '';

                return `
                    <div class="member-item">
                        <div style="display:flex; align-items:center; gap:0.75rem; flex:1; min-width:0;">
                            <div class="member-avatar">${escapeHtml(getInitials(m.fullName))}</div>
                            <div class="member-info">
                                <div class="member-name">${escapeHtml(m.fullName)} ${currentUser && m.id == currentUser.id ? '(You)' : ''}</div>
                                <div class="member-email">${escapeHtml(m.email)}</div>
                            </div>
                        </div>
                        <div style="display:flex; align-items:center; gap:0.4rem;">
                            ${m.admin ? '<span class="member-admin-badge">ADMIN</span>' : ''}
                            ${removeBtn}
                        </div>
                    </div>
                `;
            }).join('');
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

        // Show Delete Group button only for admins
        const deleteBtn = document.getElementById('delete-group-btn');
        if (deleteBtn) {
            deleteBtn.style.display = isAdmin ? 'inline-flex' : 'none';
        }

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
                // Reload members list and refresh Paid By dropdown, votes, & settlement graph
                await loadMembers();
                loadVotes();
                loadSettlements();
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
    const container = document.getElementById('expense-list-content') || document.getElementById('expense-list');
    const countEl   = document.getElementById('expense-count');
    const exportBtn = document.getElementById('btn-export-excel');

    if (!container) return;

    try {
        // Read current URL filter parameters if present
        const queryStr = getActiveExpenseFilterQuery();

        const res = await apiFetch(`/api/groups/${groupId}/expenses${queryStr}`);
        if (!res.ok) throw new Error();
        const data = await res.json();

        // data can be FilteredExpensesDTO or array fallback
        const expenses = Array.isArray(data) ? data : (data.expenses || []);
        const totalMatchingCount = data.totalMatchingCount !== undefined ? data.totalMatchingCount : expenses.length;
        const totalGroupCount = data.totalGroupCount !== undefined ? data.totalGroupCount : expenses.length;
        const hasMore = data.hasMore !== undefined ? data.hasMore : (totalMatchingCount > 5);
        const moreCount = data.moreCount !== undefined ? data.moreCount : Math.max(0, totalMatchingCount - 5);

        if (countEl) countEl.textContent = totalMatchingCount;

        // Update Export Button state
        if (exportBtn) {
            if (totalMatchingCount === 0) {
                exportBtn.disabled = true;
                exportBtn.style.opacity = '0.55';
                exportBtn.style.cursor = 'not-allowed';
            } else {
                exportBtn.disabled = false;
                exportBtn.style.opacity = '1';
                exportBtn.style.cursor = 'pointer';
            }
        }

        if (expenses.length === 0) {
            if (totalGroupCount === 0) {
                container.innerHTML = `
                    <div class="empty-state-container">
                        <div class="empty-state-icon"><i class="bi bi-receipt"></i></div>
                        <div>No expenses recorded yet for this trip.</div>
                        <div style="margin-top:0.4rem;">
                            <a href="#expense-form" onclick="document.getElementById('exp-desc')?.focus(); return true;" class="btn-outline" style="font-size:0.8rem; padding:0.25rem 0.6rem;">
                                <i class="bi bi-plus-circle"></i> Add expense
                            </a>
                        </div>
                    </div>`;
            } else {
                container.innerHTML = `
                    <div class="empty-state-container">
                        <div class="empty-state-icon"><i class="bi bi-search"></i></div>
                        <div>No expenses match your filter criteria.</div>
                        <div style="margin-top:0.4rem;">
                            <a href="/groups/${groupId}" class="btn-outline" style="font-size:0.8rem; padding:0.25rem 0.6rem;">
                                <i class="bi bi-x-circle"></i> Clear filters
                            </a>
                        </div>
                    </div>`;
            }
            return;
        }

        const rowsHtml = expenses.map(e => `
            <div class="compact-expense-row">
                <div class="compact-expense-main">
                    <span class="compact-expense-desc">${escapeHtml(e.description)}</span>
                    <span class="compact-expense-amount">${e.formattedAmount || formatCurrency(e.totalAmount)}</span>
                </div>
                <div class="compact-expense-sub">
                    <span>Paid by <strong>${escapeHtml(e.paidByName)}</strong></span>
                    <span>${formatDate(e.createdAt)}</span>
                </div>
            </div>
        `).join('');

        const moreNoticeHtml = hasMore ? `
            <div class="more-expenses-notice">
                + ${moreCount} more expenses. Click <strong>Export to Excel</strong> to preview or download all.
            </div>
        ` : '';

        container.innerHTML = rowsHtml + moreNoticeHtml;

    } catch (err) {
        container.innerHTML = '<p style="color:var(--color-red); font-size:0.85rem; padding:0.5rem 0;">Failed to load expenses.</p>';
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
    const summaryList  = document.getElementById('settlement-summary-list');

    if (!container) return;

    if (typeof destroyDebtGraph === 'function') {
        destroyDebtGraph('debt-network-container');
    }

    container.style.display = 'block';
    container.innerHTML = '<div class="loading-text" style="justify-content:center; height:100%; display:flex;"><span class="loader"></span></div>';
    if (noSettlement) noSettlement.style.display = 'none';
    if (summaryList) summaryList.innerHTML = '';

    try {
        const res = await apiFetch(`/api/groups/${groupId}/settlements`);
        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.error || `Failed to fetch settlements (${res.status})`);
        }

        const settlements = await res.json();
        container.innerHTML = ''; // Clear loader

        if (!Array.isArray(settlements) || settlements.length === 0) {
            container.style.display = 'none';
            if (noSettlement) noSettlement.style.display = 'flex';
            if (summaryList) summaryList.innerHTML = '';
        } else {
            container.style.display = 'block';
            if (noSettlement) noSettlement.style.display = 'none';

            // renderDebtGraph is defined in graph-visualizer.js (supports vis-network + SVG fallback)
            renderDebtGraph('debt-network-container', settlements);

            if (summaryList) {
                summaryList.innerHTML = settlements.map(s => {
                    const formattedAmt = '₹' + parseFloat(s.amount).toLocaleString('en-IN', {
                        minimumFractionDigits: 2,
                        maximumFractionDigits: 2
                    });
                    return `
                        <div class="settlement-pill">
                            <div class="settlement-pill-route">
                                <strong>${escapeHtml(s.fromUserName)}</strong>
                                <i class="bi bi-arrow-right" style="color:#a78bfa;"></i>
                                <strong>${escapeHtml(s.toUserName)}</strong>
                            </div>
                            <span class="settlement-pill-amount">${formattedAmt}</span>
                        </div>
                    `;
                }).join('');
            }
        }

    } catch (err) {
        container.style.display = 'block';
        container.innerHTML = '<p style="color:#fda4af; font-size:0.85rem; padding:1rem; text-align:center;">Failed to load settlements.</p>';
        if (summaryList) summaryList.innerHTML = '';
        showToast('Could not load settlement graph.', 'error');
    }
}

// ===================== TRIP CLOSURE VOTES =====================
async function loadVotes() {
    const container = document.getElementById('member-votes-list');
    const counterEl = document.getElementById('vote-progress-counter');
    const initiateBtn = document.getElementById('close-group-btn');
    const castControls = document.getElementById('cast-vote-controls');

    if (!container) return;

    try {
        const res = await apiFetch(`/api/groups/${groupId}/votes`);
        if (!res.ok) throw new Error('Failed to fetch votes');

        const votes = await res.json();
        const approvedCount = votes.filter(v => v.approved === true).length;
        const totalCount    = votes.length;

        if (counterEl) {
            counterEl.textContent = `${approvedCount} / ${totalCount} Approved`;
        }

        // Render member votes list showing which users voted to end the trip
        if (votes.length === 0) {
            container.innerHTML = '<p style="color:var(--text-muted); font-size:0.85rem;">No member vote records available.</p>';
        } else {
            container.innerHTML = votes.map(v => {
                let badge = '<span class="badge" style="background:rgba(245,158,11,0.12); color:#fbbf24; border-color:rgba(245,158,11,0.25);"><i class="bi bi-hourglass-split"></i> Pending</span>';
                if (v.approved === true) {
                    badge = '<span class="badge" style="background:rgba(16,185,129,0.12); color:#34d399; border-color:rgba(16,185,129,0.25);"><i class="bi bi-check-circle-fill"></i> Voted to End Trip</span>';
                } else if (v.approved === false) {
                    badge = '<span class="badge" style="background:rgba(244,63,94,0.12); color:#f87171; border-color:rgba(244,63,94,0.25);"><i class="bi bi-x-circle-fill"></i> Voted Keep Open</span>';
                }

                const voteTimeStr = v.votedAt ? `<span style="font-size:0.75rem; color:var(--text-muted); display:block; margin-top:2px;">${formatDate(v.votedAt)}</span>` : '';

                return `
                    <div class="member-item" style="justify-content:space-between; align-items:center;">
                        <div style="display:flex; align-items:center; gap:0.75rem;">
                            <div class="member-avatar">${escapeHtml(getInitials(v.userName))}</div>
                            <div class="member-info">
                                <div class="member-name">${escapeHtml(v.userName)} ${v.userId == currentUser.id ? '(You)' : ''}</div>
                                <div class="member-email">${escapeHtml(v.userEmail)}</div>
                                ${voteTimeStr}
                            </div>
                        </div>
                        <div>${badge}</div>
                    </div>
                `;
            }).join('');
        }

        // Adjust UI controls based on Group status
        const groupStatus = currentGroup ? currentGroup.status : 'ACTIVE';
        if (groupStatus === 'CLOSURE_VOTING') {
            if (initiateBtn) initiateBtn.style.display = 'none';
            if (castControls) castControls.style.display = 'flex';
        } else if (groupStatus === 'SETTLED' || groupStatus === 'CLOSED') {
            if (initiateBtn) {
                initiateBtn.style.display = 'block';
                initiateBtn.disabled = true;
                initiateBtn.innerHTML = '<i class="bi bi-check-all"></i> Trip Settled & Closed';
            }
            if (castControls) castControls.style.display = 'none';
        } else {
            if (initiateBtn) {
                initiateBtn.style.display = 'block';
                initiateBtn.disabled = false;
                initiateBtn.innerHTML = '<i class="bi bi-check-circle-fill"></i> Initiate Closure Vote';
            }
            if (castControls) castControls.style.display = 'none';
        }

    } catch (err) {
        container.innerHTML = '<p style="color:var(--danger); font-size:0.85rem;">Failed to load closure votes.</p>';
    }
}

function setupVoteActions() {
    const initiateBtn  = document.getElementById('close-group-btn');
    const approveBtn   = document.getElementById('vote-approve-btn');
    const rejectBtn    = document.getElementById('vote-reject-btn');

    if (initiateBtn) {
        initiateBtn.addEventListener('click', initiateVote);
    }
    if (approveBtn) {
        approveBtn.addEventListener('click', () => castVote(true));
    }
    if (rejectBtn) {
        rejectBtn.addEventListener('click', () => castVote(false));
    }
}

// ===================== VOTE ACTIONS =====================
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
            await loadGroupDetails();
            await loadVotes();
        } else {
            alertEl.innerHTML = `<div class="alert alert-danger"><i class="bi bi-exclamation-circle-fill"></i> ${data.error}</div>`;
        }
    } catch (err) {
        alertEl.innerHTML = `<div class="alert alert-danger"><i class="bi bi-exclamation-circle-fill"></i> Network error.</div>`;
    } finally {
        btn.disabled = false;
    }
}

async function castVote(approve) {
    const alertEl    = document.getElementById('vote-alert');
    const approveBtn = document.getElementById('vote-approve-btn');
    const rejectBtn  = document.getElementById('vote-reject-btn');

    if (approveBtn) approveBtn.disabled = true;
    if (rejectBtn) rejectBtn.disabled = true;
    alertEl.innerHTML = '';

    try {
        const res = await apiFetch(`/api/groups/${groupId}/vote`, {
            method: 'POST',
            body: JSON.stringify({ approve })
        });
        const data = await res.json();

        if (res.ok) {
            alertEl.innerHTML = `<div class="alert alert-success"><i class="bi bi-check-circle-fill"></i> ${data.message}</div>`;
            showToast(approve ? 'Voted to end trip!' : 'Voted to keep trip open!', 'success');
            await loadGroupDetails();
            await loadVotes();
        } else {
            alertEl.innerHTML = `<div class="alert alert-danger"><i class="bi bi-exclamation-circle-fill"></i> ${data.error || 'Failed to cast vote.'}</div>`;
        }
    } catch (err) {
        alertEl.innerHTML = `<div class="alert alert-danger"><i class="bi bi-exclamation-circle-fill"></i> Network error.</div>`;
    } finally {
        if (approveBtn) approveBtn.disabled = false;
        if (rejectBtn) rejectBtn.disabled = false;
    }
}

// ===================== UTILITIES =====================
function escapeHtml(text) {
    const d = document.createElement('div');
    d.textContent = text || '';
    return d.innerHTML;
}

// ===================== DELETE GROUP =====================
function setupDeleteGroup() {
    const btn = document.getElementById('delete-group-btn');
    if (!btn) return;
    btn.addEventListener('click', deleteGroup);
}

async function deleteGroup() {
    const groupName = currentGroup ? currentGroup.name : 'this group';
    const confirmed = confirm(
        `Are you sure you want to permanently delete "${groupName}"?\n\n` +
        `This will delete ALL expenses, member records, and votes.\n` +
        `This action CANNOT be undone.`
    );
    if (!confirmed) return;

    const btn = document.getElementById('delete-group-btn');
    btn.disabled = true;
    btn.innerHTML = '<span class="loader"></span> Deleting...';

    try {
        const res = await apiFetch(`/api/groups/${groupId}`, { method: 'DELETE' });
        const data = await res.json();

        if (res.ok) {
            showToast('Group deleted successfully. Redirecting...', 'success');
            setTimeout(() => { window.location.href = '/'; }, 1500);
        } else {
            showToast(data.error || 'Failed to delete group.', 'error');
            btn.disabled = false;
            btn.innerHTML = '<i class="bi bi-trash3-fill"></i> Delete Group';
        }
    } catch (err) {
        showToast('Network error. Could not delete group.', 'error');
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-trash3-fill"></i> Delete Group';
    }
}

// ===================== REMOVE MEMBER =====================
window.removeMember = async function(memberUserId, memberName) {
    const confirmed = confirm(`Are you sure you want to remove "${memberName}" from this group?`);
    if (!confirmed) return;

    try {
        const res = await apiFetch(`/api/groups/${groupId}/members/${memberUserId}`, {
            method: 'DELETE'
        });
        const data = await res.json();

        if (res.ok) {
            showToast(data.message || `Removed ${memberName} from group.`, 'success');
            await loadMembers();
            loadVotes();
            loadSettlements();
        } else {
            showToast(data.error || 'Failed to remove member.', 'error');
        }
    } catch (err) {
        showToast('Network error while removing member.', 'error');
    }
};

// ===================== EXCEL PREVIEW & MANUAL DOWNLOAD =====================
function getActiveExpenseFilterQuery() {
    const params = new URLSearchParams();
    const urlParams = new URLSearchParams(window.location.search);

    const paidByEl  = document.getElementById('filter-person');
    const fromEl    = document.getElementById('filter-from');
    const toEl      = document.getElementById('filter-to');
    const keywordEl = document.getElementById('filter-keyword');

    const paidBy  = paidByEl  ? paidByEl.value  : urlParams.get('paidByUserId');
    const from    = fromEl    ? fromEl.value    : urlParams.get('from');
    const to      = toEl      ? toEl.value      : urlParams.get('to');
    const keyword = keywordEl ? keywordEl.value : urlParams.get('keyword');

    if (paidBy && paidBy.trim() !== '')   params.set('paidByUserId', paidBy.trim());
    if (from && from.trim() !== '')       params.set('from', from.trim());
    if (to && to.trim() !== '')           params.set('to', to.trim());
    if (keyword && keyword.trim() !== '') params.set('keyword', keyword.trim());

    const qs = params.toString();
    return qs ? `?${qs}` : '';
}

function setupExcelPreviewModal() {
    const exportBtn   = document.getElementById('btn-export-excel');
    const modal       = document.getElementById('excel-preview-modal');
    const closeXBtn   = document.getElementById('excel-modal-close-x');
    const closeBtn    = document.getElementById('btn-close-excel-preview');
    const downloadBtn = document.getElementById('btn-download-xlsx');

    if (exportBtn) {
        exportBtn.addEventListener('click', (e) => {
            e.preventDefault();
            if (exportBtn.disabled) return;
            openExcelPreview();
        });
    }

    if (closeXBtn) closeXBtn.addEventListener('click', closeExcelPreview);
    if (closeBtn)  closeBtn.addEventListener('click', closeExcelPreview);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeExcelPreview();
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && modal && modal.classList.contains('open')) {
            closeExcelPreview();
        }
    });

    if (downloadBtn) {
        downloadBtn.addEventListener('click', downloadActualExcel);
    }
}

function closeExcelPreview() {
    const modal = document.getElementById('excel-preview-modal');
    if (modal) {
        modal.classList.remove('open');
    }
}

async function openExcelPreview() {
    const modal       = document.getElementById('excel-preview-modal');
    const bodyEl      = document.getElementById('excel-preview-body');
    const fileEl      = document.getElementById('excel-preview-filename');
    const sheetEl     = document.getElementById('excel-sheet-name');
    const countEl     = document.getElementById('excel-preview-count-label');
    const metaEl      = document.getElementById('excel-preview-meta');
    const downloadBtn = document.getElementById('btn-download-xlsx');
    const refEl       = document.getElementById('excel-selected-ref');
    const fxEl        = document.getElementById('excel-selected-fx');

    if (!modal || !bodyEl) return;

    modal.classList.add('open');
    bodyEl.innerHTML = '<div class="loading-text" style="padding:2.5rem; justify-content:center;"><span class="loader"></span> Generating Excel preview...</div>';
    if (downloadBtn) downloadBtn.disabled = true;
    if (refEl) refEl.textContent = 'A1';
    if (fxEl)  fxEl.textContent  = 'ID';

    try {
        const queryStr = getActiveExpenseFilterQuery();
        const res = await apiFetch(`/api/groups/${groupId}/expenses/preview${queryStr}`);
        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.error || 'Could not load Excel preview.');
        }

        const preview = await res.json();

        if (fileEl)  fileEl.textContent  = preview.fileName || 'smart-bill-expenses.xlsx';
        if (sheetEl) sheetEl.textContent = preview.sheetName || 'Expenses';
        if (countEl) countEl.textContent = `${preview.totalRecords} expense${preview.totalRecords === 1 ? '' : 's'}`;
        if (metaEl)  metaEl.textContent  = preview.totalRecords > 0
            ? `Total: ₹${preview.totalAmountFormatted} • Click any cell to inspect its value or formula`
            : 'No expenses match the current filter.';

        renderExcelPreviewGrid(bodyEl, preview);

        if (downloadBtn) {
            downloadBtn.disabled = false;
            downloadBtn.dataset.fileName = preview.fileName || 'smart-bill-expenses.xlsx';
        }
    } catch (err) {
        bodyEl.innerHTML = `<div style="padding:2rem; text-align:center; color:#DC2626; font-size:0.9rem;">
            <i class="bi bi-exclamation-triangle-fill"></i> ${escapeHtml(err.message || 'Failed to load Excel preview.')}
        </div>`;
    }
}

function renderExcelPreviewGrid(container, preview) {
    const colLetters = preview.columnLetters || ['A', 'B', 'C', 'D', 'E'];
    const headers    = preview.headers || ['ID', 'Description', 'Amount (₹)', 'Paid By', 'Date'];
    const rows       = preview.rows || [];

    const colHeaderHtml = `
        <tr>
            <th class="excel-col-letter" style="width:42px;"></th>
            ${colLetters.map(letter => `<th class="excel-col-letter">${escapeHtml(letter)}</th>`).join('')}
        </tr>
    `;

    const headerRowHtml = `
        <tr class="excel-header-row">
            <td class="excel-row-num">1</td>
            ${headers.map((h, idx) => {
                const ref = `${colLetters[idx] || ''}1`;
                const rightCls = (idx === 0 || idx === 2) ? 'excel-cell-right' : '';
                return `<td class="excel-data-cell ${rightCls}" data-ref="${ref}" data-fx="${escapeHtml(h)}">${escapeHtml(h)}</td>`;
            }).join('')}
        </tr>
    `;

    let bodyRowsHtml = '';
    if (rows.length === 0) {
        bodyRowsHtml = `
            <tr>
                <td class="excel-row-num">2</td>
                <td colspan="${headers.length}" style="text-align:center; color:#64748B; padding:1.5rem;">
                    Header-only Excel sheet (0 matching expenses).
                </td>
            </tr>
        `;
    } else {
        bodyRowsHtml = rows.map(row => {
            const rowCls = row.totalRow ? 'excel-total-row' : '';
            const cellsHtml = (row.cells || []).map(cell => {
                const alignCls = cell.rightAligned ? 'excel-cell-right' : '';
                const fxVal = cell.formula ? cell.formula : (cell.displayValue || '');
                return `<td class="excel-data-cell ${alignCls}" data-ref="${escapeHtml(cell.ref)}" data-fx="${escapeHtml(fxVal)}">${escapeHtml(cell.displayValue || '')}</td>`;
            }).join('');

            return `
                <tr class="${rowCls}">
                    <td class="excel-row-num">${row.rowNumber}</td>
                    ${cellsHtml}
                </tr>
            `;
        }).join('');
    }

    container.innerHTML = `
        <table class="excel-sheet-table">
            <thead>
                ${colHeaderHtml}
            </thead>
            <tbody>
                ${headerRowHtml}
                ${bodyRowsHtml}
            </tbody>
        </table>
    `;

    // Bind cell click to update Excel formula bar
    const refEl = document.getElementById('excel-selected-ref');
    const fxEl  = document.getElementById('excel-selected-fx');
    const cells = container.querySelectorAll('.excel-data-cell');

    cells.forEach(cell => {
        cell.addEventListener('click', () => {
            cells.forEach(c => c.classList.remove('selected-cell'));
            cell.classList.add('selected-cell');
            if (refEl) refEl.textContent = cell.dataset.ref || 'A1';
            if (fxEl)  fxEl.textContent  = cell.dataset.fx || '';
        });
    });
}

async function downloadActualExcel() {
    const downloadBtn = document.getElementById('btn-download-xlsx');
    if (!downloadBtn) return;

    const originalHtml = downloadBtn.innerHTML;
    downloadBtn.disabled = true;
    downloadBtn.innerHTML = '<i class="bi bi-hourglass-split"></i> Downloading…';

    try {
        const queryStr = getActiveExpenseFilterQuery();
        const res = await fetch(`/groups/${groupId}/expenses/export${queryStr}`, {
            method: 'GET',
            credentials: 'include'
        });

        if (!res.ok) {
            const errText = await res.text().catch(() => '');
            throw new Error(errText || `Download failed (${res.status})`);
        }

        const blob = await res.blob();
        let filename = downloadBtn.dataset.fileName || 'smart-bill-expenses.xlsx';

        const disposition = res.headers.get('Content-Disposition');
        if (disposition) {
            const match = disposition.match(/filename="?([^"]+)"?/i);
            if (match && match[1]) {
                filename = match[1];
            }
        }

        const blobUrl = window.URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = blobUrl;
        link.download = filename;
        document.body.appendChild(link);
        link.click();
        link.remove();
        window.URL.revokeObjectURL(blobUrl);

        showToast(`Downloaded ${filename}`, 'success');
    } catch (err) {
        showToast(err.message || 'Failed to download Excel file.', 'error');
    } finally {
        downloadBtn.disabled = false;
        downloadBtn.innerHTML = originalHtml;
    }
}



