/**
 * [M3] Staff Operations Portal presentation shell (<160 lines).
 * Renders Admin-matched sidebar, page header, 4 KPI cards, and filter toolbar.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h;

    function renderSidebar(el, props) {
        var navLink = function (tab, icon, label, countNode) {
            return h('a', {
                class: 'staff-nav-link', href: '#' + tab, title: label,
                'aria-current': props.activeTab === tab ? 'page' : null,
                onclick: function (e) { e.preventDefault(); props.onSwitchTab(tab, true); }
            },
                h('span', { class: 'staff-nav-link-main' },
                    h('span', { class: 'staff-nav-icon', 'aria-hidden': 'true' }, icon),
                    h('span', { class: 'staff-nav-label' }, label)),
                countNode);
        };

        el.replaceChildren(
            h('div', {},
                h('a', { class: 'staff-brand', href: '#tables', title: 'TAQ Restaurant Staff POS' },
                    'TAQ ', h('span', { class: 'staff-brand-text' }, 'Staff')),
                h('nav', { class: 'staff-nav tabular-nums', 'aria-label': 'Staff modules' },
                    navLink('tables', '🪑', 'Floor Plan', h('span', { class: 'staff-nav-count' }, String(props.tableCount))),
                    navLink('bookings', '📅', 'Reservations', h('span', {
                        class: 'staff-nav-count' + (props.pendingCount > 0 ? ' alert' : '')
                    }, String(props.pendingCount > 0 ? props.pendingCount : props.bookingTotal))),
                    h('button', {
                        type: 'button', class: 'staff-nav-link', title: 'Quick Dish Stock Toggle',
                        onclick: props.onOpenStock
                    },
                        h('span', { class: 'staff-nav-link-main' },
                            h('span', { class: 'staff-nav-icon', 'aria-hidden': 'true' }, '🍲'),
                            h('span', { class: 'staff-nav-label' }, 'Menu Stock'))))),
            h('div', { class: 'staff-side-footer' },
                props.user && h('div', { class: 'staff-operator-meta' },
                    h('span', { class: 'staff-operator-name' }, props.user.fullName || props.user.email),
                    props.user.role === 'ROLE_ADMIN' ? 'Administrator' : 'Service Operator'),
                props.user && props.user.role === 'ROLE_ADMIN' && h('a', {
                    class: 'staff-nav-link', href: '/admin/dashboard', title: 'Open Admin Portal'
                },
                    h('span', { class: 'staff-nav-link-main' },
                        h('span', { class: 'staff-nav-icon', 'aria-hidden': 'true' }, '📊'),
                        h('span', { class: 'staff-nav-label' }, 'Admin Portal'))),
                h('button', {
                    type: 'button', class: 'btn btn-ghost btn-sm', title: 'Log out', onclick: props.onLogout
                }, h('span', { 'aria-hidden': 'true' }, '⎋'), h('span', { class: 'staff-nav-label' }, 'Log out')))
        );
    }

    function renderHeaderAndKpis(els, props) {
        var onBookings = props.activeTab === 'bookings';
        var c = props.counts;
        els.heading.textContent = onBookings ? 'Reservations & Arrival Queue' : 'Floor Plan & Table Service';
        els.subtitle.textContent = onBookings
            ? 'Approve pending requests, assign free tables, and check in arriving guests'
            : 'Monitor dining tables, coordinate kitchen dishes, and settle counter bills';
        els.actions.replaceChildren(
            h('span', { class: 'pos-sync-pill' },
                h('span', { class: 'pos-sync-dot', 'aria-hidden': 'true' }),
                h('span', { id: 'pos-countdown' }, 'Auto-sync: ' + String(props.secondsLeft).padStart(2, '0') + 's')),
            h('button', { type: 'button', class: 'btn btn-outline btn-sm', onclick: props.onRefresh }, '↻ Refresh Now'),
            h('button', { type: 'button', class: 'btn btn-primary btn-sm', onclick: props.onOpenStock }, '⚡ Quick Stock')
        );

        var kpiCard = function (cls, pressed, onClick, label, badgeCode, value, sub) {
            return h('button', { type: 'button', class: 'staff-kpi-card' + cls, 'aria-pressed': pressed, onclick: onClick },
                h('div', { class: 'staff-kpi-top' }, h('span', { class: 'staff-kpi-label' }, label), UI.badge(badgeCode)),
                h('div', { class: 'staff-kpi-value' }, String(value)),
                h('div', { class: 'staff-kpi-sub' }, sub));
        };

        els.kpis.replaceChildren(
            kpiCard(' highlight', !onBookings && props.statusFilter === 'OCCUPIED',
                function () { props.onToggleTableStatus('OCCUPIED'); },
                'Occupied Dining', 'OCCUPIED', c.occupied, 'Active seated tables'),
            kpiCard('', !onBookings && props.statusFilter === 'AVAILABLE',
                function () { props.onToggleTableStatus('AVAILABLE'); },
                'Available Tables', 'AVAILABLE', c.available, 'Ready to seat guests'),
            kpiCard('', onBookings,
                function () { props.onSwitchTab('bookings', false); },
                'Booking Queue', props.pendingCount > 0 ? 'RES_PENDING' : 'RES_CONFIRMED',
                props.pendingCount + props.confirmedCount,
                props.pendingCount + ' pending • ' + props.confirmedCount + ' confirmed'),
            kpiCard(c.paymentRequested > 0 ? ' payment-alert' : '', !onBookings && props.statusFilter === 'PAYMENT_REQUESTED',
                function () { props.onToggleTableStatus('PAYMENT_REQUESTED'); },
                'Bill Requested', 'PAYMENT_REQUESTED', c.paymentRequested,
                c.paymentRequested > 0 ? 'Awaiting cashier settlement' : 'No pending bill alerts')
        );
    }

    function renderToolbar(el, props) {
        if (props.activeTab === 'bookings') {
            var bFilters = [
                ['', 'All Queue (' + props.bookingTotal + ')'],
                ['RES_PENDING', 'Pending (' + props.pendingCount + ')'],
                ['RES_CONFIRMED', 'Confirmed (' + props.confirmedCount + ')']
            ];
            el.replaceChildren(
                h('div', { class: 'staff-toolbar-group', role: 'group', 'aria-label': 'Filter reservations' },
                    h('span', { class: 'staff-toolbar-label' }, 'Queue'),
                    bFilters.map(function (f) {
                        return h('button', {
                            type: 'button', class: 'ui-pill tabular-nums', 'aria-pressed': props.bookingFilter === f[0],
                            onclick: function () { props.onSetBookingFilter(f[0]); }
                        }, f[1]);
                    })),
                h('div', { class: 'staff-toolbar-group' },
                    h('button', {
                        type: 'button', class: 'btn btn-ghost btn-sm',
                        onclick: function () { props.onSwitchTab('tables', false); }
                    }, '🪑 View Floor Plan →'))
            );
            return;
        }
        var zones = [''].concat(props.knownZones);
        var sFilters = [
            ['', 'All (' + props.tableCount + ')'], ['AVAILABLE', 'Available'],
            ['RESERVED', 'Reserved'], ['OCCUPIED', 'Occupied'], ['PAYMENT_REQUESTED', 'Bill Req']
        ];
        el.replaceChildren(
            h('div', { class: 'staff-toolbar-group', role: 'group', 'aria-label': 'Filter by zone' },
                h('span', { class: 'staff-toolbar-label' }, 'Zone'),
                zones.map(function (z) {
                    return h('button', {
                        type: 'button', class: 'ui-pill', 'aria-pressed': props.zone === z,
                        onclick: function () { props.onSetZone(z); }
                    }, z || 'All Zones');
                })),
            h('div', { class: 'staff-toolbar-group', role: 'group', 'aria-label': 'Filter by table status' },
                sFilters.map(function (sf) {
                    return h('button', {
                        type: 'button', class: 'ui-pill tabular-nums', 'aria-pressed': props.statusFilter === sf[0],
                        onclick: function () { props.onSetStatusFilter(sf[0]); }
                    }, sf[1]);
                }))
        );
    }

    window.StaffViews = window.StaffViews || {};
    window.StaffViews.renderSidebar = renderSidebar;
    window.StaffViews.renderHeaderAndKpis = renderHeaderAndKpis;
    window.StaffViews.renderToolbar = renderToolbar;
})(window);
