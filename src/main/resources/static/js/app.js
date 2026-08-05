/**
 * app.js — Shared utilities for Smart Bill App
 * All pages include this script first.
 */

// ===================== AUTH =====================

/**
 * Verifies the user is logged in by calling /api/auth/me.
 * Redirects to login.html if session is invalid.
 * Returns the user object { id, name, email } on success.
 */
async function checkAuth() {
    try {
        const res = await fetch('/api/auth/me', { credentials: 'include' });
        if (res.status === 401 || !res.ok) {
            window.location.href = '/login.html';
            return null;
        }
        return await res.json();
    } catch (err) {
        window.location.href = '/login.html';
        return null;
    }
}

// ===================== FETCH HELPER =====================

/**
 * Wrapper around fetch() with JSON content-type set automatically.
 */
async function apiFetch(url, options = {}) {
    const defaults = {
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
    };
    return fetch(url, { ...defaults, ...options, headers: { ...defaults.headers, ...(options.headers || {}) } });
}

// ===================== TOAST NOTIFICATIONS =====================

/**
 * Shows a toast notification at the top-right corner.
 * @param {string} message
 * @param {'success'|'error'|'info'} type
 * @param {number} duration ms
 */
function showToast(message, type = 'success', duration = 3500) {
    const container = document.getElementById('toast-container');
    if (!container) return;

    const iconMap = { success: 'check-circle-fill', error: 'exclamation-circle-fill', info: 'info-circle-fill' };
    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.innerHTML = `<i class="bi bi-${iconMap[type] || 'info-circle-fill'}"></i> ${message}`;
    container.appendChild(toast);

    setTimeout(() => {
        toast.classList.add('slide-out');
        setTimeout(() => toast.remove(), 300);
    }, duration);
}

// ===================== ALERT HELPERS =====================

/**
 * Renders an alert message inside a container element.
 */
function showAlert(containerId, type, message) {
    const el = document.getElementById(containerId);
    if (!el) return;
    const iconMap = { success: 'check-circle-fill', danger: 'exclamation-circle-fill', warning: 'exclamation-triangle-fill', info: 'info-circle-fill' };
    el.innerHTML = `<div class="alert alert-${type}"><i class="bi bi-${iconMap[type] || 'info-circle-fill'}"></i> ${message}</div>`;
}

function clearAlert(containerId) {
    const el = document.getElementById(containerId);
    if (el) el.innerHTML = '';
}

// ===================== URL UTILITIES =====================

/**
 * Reads a query param from the current URL.
 * e.g. getQueryParam('id') from /group-details.html?id=5 returns '5'
 */
function getQueryParam(name) {
    return new URLSearchParams(window.location.search).get(name);
}

// ===================== FORMAT HELPERS =====================

/**
 * Formats a number as ₹ currency.
 */
function formatCurrency(amount) {
    return '₹' + parseFloat(amount).toFixed(2);
}

/**
 * Formats a LocalDateTime string to a readable format.
 */
function formatDate(dateStr) {
    if (!dateStr) return '';
    const d = new Date(dateStr);
    return d.toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
}

/**
 * Returns the initials from a full name (e.g. "Karthik Kumar" → "KK")
 */
function getInitials(name) {
    if (!name) return '?';
    return name.split(' ').map(w => w[0]).join('').toUpperCase().slice(0, 2);
}

// ===================== LOGOUT =====================

async function performLogout() {
    try {
        await fetch('/logout', { method: 'POST', credentials: 'include' });
    } catch (_) {}
    window.location.href = '/login.html?logout=true';
}
