/**
 * [M3] Staff All-in-One POS Dashboard controller (<200 lines).
 * Non-destructive 10s polling, zone tabs, floor plan, booking queue, and inspector.
 */
(function () {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, toast = UI.toast;
    var topbarEl = document.getElementById('pos-topbar');
    var staleEl = document.getElementById('pos-stale-banner');
    var tabsEl = document.getElementById('pos-tabs');
    var leftEl = document.getElementById('pos-left-content');
    var inspectorEl = document.getElementById('pos-inspector');

    var state = {
        user: null, zone: '', knownZones: [], activeTab: 'tables',
        selectedTableId: null, selectedReservationId: null,
        dashboard: null, bookings: [], prevPaymentTables: {},
        secondsLeft: 10, busy: false, staleError: null
    };

    function findActiveOrder(table) {
        var orders = (state.dashboard && state.dashboard.activeOrders) || [];
        return orders.filter(function (o) {
            return (table.activeOrderId && o.orderId === table.activeOrderId) || (o.tableCode && o.tableCode === table.tableCode);
        })[0] || null;
    }

    function findBooking(resId, tableId) {
        return state.bookings.filter(function (b) {
            return (resId && b.id === resId) || (!resId && tableId && b.status === 'RES_CONFIRMED' && b.assignedTableId === tableId);
        })[0] || null;
    }

    function isTypingInInspector() {
        var el = document.activeElement;
        return Boolean(el && inspectorEl.contains(el) && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA'));
    }

    function renderTopbar() {
        var c = (state.dashboard && state.dashboard.counts) || { available: 0, reserved: 0, occupied: 0, paymentRequested: 0 };
        var zones = [''].concat(state.knownZones).map(function (z) {
            return h('button', { type: 'button', class: 'pos-zone-pill', 'aria-pressed': state.zone === z,
                onclick: function () { state.zone = z; refreshNow(true); } }, z || 'All Zones');
        });
        topbarEl.replaceChildren(
            h('div', { class: 'pos-topbar-group' }, h('span', { class: 'pos-brand-badge' }, 'STAFF POS'), zones),
            h('div', { class: 'pos-topbar-group tabular-nums' },
                h('span', { class: 'pos-count-chip' }, '🟢 Free (' + c.available + ')'),
                h('span', { class: 'pos-count-chip' }, '🟡 Reserved (' + c.reserved + ')'),
                h('span', { class: 'pos-count-chip' }, '🔴 Occupied (' + c.occupied + ')'),
                h('span', { class: 'pos-count-chip' }, '🟣 Bill Req (' + c.paymentRequested + ')')),
            h('div', { class: 'pos-topbar-group tabular-nums' },
                h('span', { id: 'pos-countdown', style: 'font-size:13px;opacity:0.88;' }, 'Refresh: ' + String(state.secondsLeft).padStart(2, '0') + 's'),
                h('button', { type: 'button', class: 'pos-top-btn', onclick: function () { refreshNow(true); } }, '↻ Refresh Now'),
                h('button', { type: 'button', class: 'pos-top-btn', onclick: window.StaffViews.openQuickStockModal }, '⚡ Quick Stock'),
                state.user && state.user.role === 'ROLE_ADMIN' && h('a', { class: 'pos-top-btn pos-admin-link', href: '/admin/dashboard' }, 'Admin Portal →'),
                h('button', { type: 'button', class: 'pos-top-btn',
                    onclick: function () { api('POST', '/auth/logout').then(function () { window.location.assign('/'); }); } }, 'Log out'))
        );
    }

    function renderStaleBanner() {
        staleEl.replaceChildren(state.staleError ? h('div', { class: 'pos-stale' },
            h('span', {}, '⚠ Connection issue (' + state.staleError + ') — showing last synced data.'),
            h('button', { type: 'button', class: 'btn btn-outline btn-sm', onclick: function () { refreshNow(true); } }, 'Retry Now')) : null);
    }

    function renderInspector() {
        var cb = {
            refresh: function () { refreshNow(true); },
            onUpdated: function (nextTableId, nextResId) { state.selectedTableId = nextTableId; state.selectedReservationId = nextResId; refreshNow(true); },
            onCheckedOut: function () { state.selectedTableId = null; }
        };
        if (state.selectedReservationId) {
            var bk = findBooking(state.selectedReservationId, null);
            if (bk) { window.StaffViews.renderBookingInspector(inspectorEl, bk, cb); return; }
            state.selectedReservationId = null;
        }
        if (state.selectedTableId && state.dashboard) {
            var table = (state.dashboard.tableGrid || []).filter(function (t) { return t.id === state.selectedTableId; })[0];
            if (table) {
                if (table.status === 'RESERVED') {
                    var conf = findBooking(table.reservationId, table.id);
                    if (conf) { window.StaffViews.renderBookingInspector(inspectorEl, conf, cb); return; }
                }
                if (table.status === 'OCCUPIED' || table.status === 'PAYMENT_REQUESTED') {
                    window.StaffViews.renderOrderInspector(inspectorEl, table, findActiveOrder(table), cb); return;
                }
                inspectorEl.replaceChildren(
                    h('div', { class: 'insp-header' }, h('h2', {}, 'Table ' + table.tableCode), UI.badge(table.status)),
                    h('p', { class: 'text-secondary' }, 'Capacity: ' + table.capacity + ' seats' + (table.zone ? ' • Zone: ' + table.zone : '') + '.'),
                    h('p', { class: 'text-secondary' }, table.status === 'AVAILABLE'
                        ? 'Select a pending booking from the Bookings tab to assign this table.' : 'This table is currently under maintenance.'));
                return;
            }
        }
        inspectorEl.replaceChildren(UI.emptyState('Select a Table or Booking', 'Click any table on the Floor Plan or a reservation in the Bookings tab to manage service.'));
    }

    function renderWorkspace(skipInspector) {
        renderTopbar(); renderStaleBanner();
        var pend = state.bookings.filter(function (b) { return b.status === 'RES_PENDING'; }).length;
        var conf = state.bookings.filter(function (b) { return b.status === 'RES_CONFIRMED'; }).length;
        var tCount = state.dashboard ? (state.dashboard.tableGrid || []).length : 0;
        tabsEl.replaceChildren(
            h('button', { type: 'button', class: 'ui-pill tabular-nums', 'aria-pressed': state.activeTab === 'tables',
                onclick: function () { state.activeTab = 'tables'; renderWorkspace(false); } }, '🪑 Table Map (' + tCount + ')'),
            h('button', { type: 'button', class: 'ui-pill tabular-nums', 'aria-pressed': state.activeTab === 'bookings',
                onclick: function () { state.activeTab = 'bookings'; renderWorkspace(false); } }, '📅 Bookings (' + pend + ' pending • ' + conf + ' upcoming)')
        );
        if (!state.dashboard) { return; }
        leftEl.replaceChildren(state.activeTab === 'tables'
            ? window.StaffViews.renderTableGrid(state.dashboard.tableGrid, state.bookings, state.selectedTableId, function (t) {
                state.selectedTableId = t.id; state.selectedReservationId = null; renderWorkspace(false);
            })
            : window.StaffViews.renderBookingQueue(state.bookings, state.selectedReservationId, function (b) {
                state.selectedReservationId = b.id; state.selectedTableId = null; renderWorkspace(false);
            }));
        if (!skipInspector) { renderInspector(); }
    }

    function refreshNow(manual) {
        if (state.busy || (!manual && (UI.hasOpenDialog() || document.hidden))) { return; }
        state.busy = true;
        var q = state.zone ? '?zone=' + encodeURIComponent(state.zone) : '';
        Promise.all([api('GET', '/staff/dashboard' + q), api('GET', '/staff/reservations')])
            .then(function (res) {
                var dash = res[0]; state.bookings = res[1] || [];
                if (!state.zone) {
                    var seen = {};
                    (dash.tableGrid || []).forEach(function (t) { if (t.zone) { seen[t.zone] = true; } });
                    state.knownZones = Object.keys(seen);
                }
                var nextPay = {};
                (dash.tableGrid || []).forEach(function (t) {
                    if (t.status === 'PAYMENT_REQUESTED') {
                        nextPay[t.tableCode] = true;
                        if (state.dashboard && !state.prevPaymentTables[t.tableCode]) { toast('🔔 Table ' + t.tableCode + ' just requested the bill!', 'warning'); }
                    }
                });
                state.prevPaymentTables = nextPay; state.dashboard = dash; state.staleError = null;
                state.secondsLeft = dash.refreshSeconds || 10;
                renderWorkspace(!manual && isTypingInInspector());
            })
            .catch(function (err) {
                if (err && (err.status === 401 || err.status === 403)) { window.location.replace('/'); return; }
                if (state.dashboard) { state.staleError = err.message; renderStaleBanner(); }
                else { leftEl.replaceChildren(UI.errorState(err.message, function () { refreshNow(true); })); }
            })
            .then(function () { state.busy = false; });
    }

    leftEl.replaceChildren(UI.skeleton(8));
    inspectorEl.replaceChildren(UI.skeleton(3, 'line'));

    api('GET', '/auth/me').then(function (user) {
        if (!user || (user.role !== 'ROLE_STAFF' && user.role !== 'ROLE_ADMIN')) { window.location.replace('/'); return; }
        state.user = user;
        UI.focusPageHeading('Staff POS Dashboard');
        refreshNow(true);
        window.setInterval(function () {
            if (UI.hasOpenDialog() || document.hidden) { return; }
            state.secondsLeft = Math.max(0, state.secondsLeft - 1);
            var cd = document.getElementById('pos-countdown');
            if (cd) { cd.textContent = 'Refresh: ' + String(state.secondsLeft).padStart(2, '0') + 's'; }
            if (state.secondsLeft === 0) { state.secondsLeft = 10; refreshNow(false); }
        }, 1000);
    }).catch(function () { window.location.replace('/'); });
})();
