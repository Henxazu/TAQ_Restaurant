/**
 * [M3] Staff Operations Portal data container & 10s polling controller (<175 lines).
 */
(function () {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, toast = UI.toast;
    var els = {
        sidebar: document.getElementById('staff-sidebar'),
        heading: document.getElementById('pos-heading'),
        subtitle: document.getElementById('pos-subtitle'),
        actions: document.getElementById('pos-header-actions'),
        stale: document.getElementById('pos-stale-banner'),
        kpis: document.getElementById('pos-kpi-grid'),
        toolbar: document.getElementById('pos-toolbar'),
        panelTitle: document.getElementById('pos-panel-title'),
        panelMeta: document.getElementById('pos-panel-meta'),
        left: document.getElementById('pos-left-content'),
        inspector: document.getElementById('pos-inspector')
    };

    var state = {
        user: null, zone: '', knownZones: [], activeTab: 'tables',
        statusFilter: '', bookingFilter: '',
        selectedTableId: null, selectedReservationId: null,
        dashboard: null, bookings: [], prevPaymentTables: {},
        secondsLeft: 10, busy: false, staleError: null
    };

    function tabFromHash() { return window.location.hash === '#bookings' ? 'bookings' : 'tables'; }

    function switchTab(tab, focusHeading) {
        state.activeTab = tab;
        if (window.location.hash !== '#' + tab) { window.history.replaceState(null, '', '#' + tab); }
        renderWorkspace(false);
        if (focusHeading) { UI.focusPageHeading(tab === 'bookings' ? 'Reservations Queue' : 'Staff POS Dashboard'); }
    }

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
        return Boolean(el && els.inspector.contains(el) && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA'));
    }

    function renderInspector() {
        var cb = {
            refresh: function () { refreshNow(true); },
            onUpdated: function (tId, rId) { state.selectedTableId = tId; state.selectedReservationId = rId; refreshNow(true); },
            onCheckedOut: function () { state.selectedTableId = null; }
        };
        if (state.selectedReservationId) {
            var bk = findBooking(state.selectedReservationId, null);
            if (bk) { window.StaffViews.renderBookingInspector(els.inspector, bk, cb); return; }
            state.selectedReservationId = null;
        }
        if (state.selectedTableId && state.dashboard) {
            var table = (state.dashboard.tableGrid || []).filter(function (t) { return t.id === state.selectedTableId; })[0];
            if (table) {
                if (table.status === 'RESERVED') {
                    var conf = findBooking(table.reservationId, table.id);
                    if (conf) { window.StaffViews.renderBookingInspector(els.inspector, conf, cb); return; }
                }
                if (table.status === 'OCCUPIED' || table.status === 'PAYMENT_REQUESTED') {
                    window.StaffViews.renderOrderInspector(els.inspector, table, findActiveOrder(table), cb); return;
                }
                els.inspector.replaceChildren(
                    h('div', { class: 'insp-header' }, h('h2', {}, 'Table ' + table.tableCode), UI.badge(table.status)),
                    h('dl', { class: 'insp-dl tabular-nums' },
                        h('div', {}, h('dt', {}, 'Seat Capacity'), h('dd', {}, table.capacity + ' seats')),
                        h('div', {}, h('dt', {}, 'Floor / Zone'), h('dd', {}, table.zone || 'Main Dining'))),
                    h('p', { class: 'text-secondary' }, table.status === 'AVAILABLE'
                        ? 'This table is ready for guests. Open Reservations to assign a pending booking.'
                        : 'This table is temporarily marked under maintenance in Admin.'));
                return;
            }
        }
        els.inspector.replaceChildren(UI.emptyState('Select a Table or Booking', 'Choose any table card or reservation on the left to inspect details and take action.'));
    }

    function renderWorkspace(skipInspector) {
        var counts = (state.dashboard && state.dashboard.counts) || { available: 0, reserved: 0, occupied: 0, paymentRequested: 0 };
        var tables = (state.dashboard && state.dashboard.tableGrid) || [];
        var pend = state.bookings.filter(function (b) { return b.status === 'RES_PENDING'; }).length;
        var conf = state.bookings.filter(function (b) { return b.status === 'RES_CONFIRMED'; }).length;
        var props = {
            user: state.user, activeTab: state.activeTab, zone: state.zone, knownZones: state.knownZones,
            statusFilter: state.statusFilter, bookingFilter: state.bookingFilter, counts: counts,
            tableCount: tables.length, pendingCount: pend, confirmedCount: conf, bookingTotal: state.bookings.length,
            secondsLeft: state.secondsLeft, onSwitchTab: switchTab,
            onRefresh: function () { refreshNow(true); },
            onOpenStock: window.StaffViews.openQuickStockModal,
            onLogout: function () { api('POST', '/auth/logout').then(function () { window.location.assign('/'); }); },
            onToggleTableStatus: function (st) {
                state.activeTab = 'tables'; state.statusFilter = state.statusFilter === st ? '' : st;
                window.history.replaceState(null, '', '#tables'); renderWorkspace(false);
            },
            onSetZone: function (z) { state.zone = z; refreshNow(true); },
            onSetStatusFilter: function (st) { state.statusFilter = st; renderWorkspace(false); },
            onSetBookingFilter: function (bf) { state.bookingFilter = bf; renderWorkspace(false); }
        };

        window.StaffViews.renderSidebar(els.sidebar, props);
        window.StaffViews.renderHeaderAndKpis(els, props);
        els.stale.replaceChildren(state.staleError ? h('div', { class: 'pos-stale' },
            h('span', {}, '⚠ Connection issue (' + state.staleError + ') — showing last synced data.'),
            h('button', { type: 'button', class: 'btn btn-outline btn-sm', onclick: function () { refreshNow(true); } }, 'Retry Now')) : null);
        window.StaffViews.renderToolbar(els.toolbar, props);
        if (!state.dashboard) { return; }

        if (state.activeTab === 'tables') {
            var shownTables = state.statusFilter ? tables.filter(function (t) { return t.status === state.statusFilter; }) : tables;
            els.panelTitle.textContent = 'Dining Floor Map' + (state.zone ? ' — ' + state.zone : '');
            els.panelMeta.textContent = shownTables.length + ' of ' + tables.length + ' tables';
            els.left.replaceChildren(window.StaffViews.renderTableGrid(shownTables, state.bookings, state.selectedTableId, function (t) {
                state.selectedTableId = t.id; state.selectedReservationId = null; renderWorkspace(false);
            }, state.statusFilter ? function () { state.statusFilter = ''; renderWorkspace(false); } : null));
        } else {
            var shownBookings = state.bookingFilter ? state.bookings.filter(function (b) { return b.status === state.bookingFilter; }) : state.bookings;
            els.panelTitle.textContent = 'Reservations Queue';
            els.panelMeta.textContent = pend + ' pending • ' + conf + ' confirmed';
            els.left.replaceChildren(window.StaffViews.renderBookingQueue(shownBookings, state.selectedReservationId, function (b) {
                state.selectedReservationId = b.id; state.selectedTableId = null; renderWorkspace(false);
            }, state.bookingFilter ? function () { state.bookingFilter = ''; renderWorkspace(false); } : null));
        }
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
                if (state.dashboard) { state.staleError = err.message; renderWorkspace(true); }
                else { els.left.replaceChildren(UI.errorState(err.message, function () { refreshNow(true); })); }
            })
            .then(function () { state.busy = false; });
    }

    state.activeTab = tabFromHash();
    els.left.replaceChildren(UI.skeleton(6));
    els.inspector.replaceChildren(UI.skeleton(3, 'line'));

    api('GET', '/auth/me').then(function (user) {
        if (!user || (user.role !== 'ROLE_STAFF' && user.role !== 'ROLE_ADMIN')) { window.location.replace('/'); return; }
        state.user = user;
        window.addEventListener('hashchange', function () {
            var next = tabFromHash();
            if (next !== state.activeTab) { state.activeTab = next; renderWorkspace(false); }
        });
        renderWorkspace(false);
        UI.focusPageHeading('Staff POS Dashboard');
        refreshNow(true);
        window.setInterval(function () {
            if (UI.hasOpenDialog() || document.hidden) { return; }
            state.secondsLeft = Math.max(0, state.secondsLeft - 1);
            var cd = document.getElementById('pos-countdown');
            if (cd) { cd.textContent = 'Auto-sync: ' + String(state.secondsLeft).padStart(2, '0') + 's'; }
            if (state.secondsLeft === 0) { state.secondsLeft = 10; refreshNow(false); }
        }, 1000);
    }).catch(function () { window.location.replace('/'); });
})();
